package com.iocextractor.bootstrap;

import com.iocextractor.application.ingest.admission.DocumentParserAvailability.Snapshot;
import com.iocextractor.application.ingest.admission.DocumentParserAvailability.State;
import com.iocextractor.application.ingest.admission.DocumentParserAvailability;
import com.iocextractor.application.ingest.admission.ProbeFormat;
import com.iocextractor.application.tck.junit.IntegrationTest;
import com.iocextractor.diagnostics.DiagnosticException;
import com.iocextractor.diagnostics.codes.SourceDiagnosticCodes;
import com.iocextractor.platform.diagnostics.DiagnosticFactory;
import com.iocextractor.sourceprotocol.ParserProtocol;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
@Timeout(30)
class ParserBundleIT {
    @TempDir
    Path directory;

    @Test
    void stagedCheckRequiresItsSiblingWorkerAndLeavesRuntimeStateUntouched() throws Exception {
        String version = System.getProperty("test.project.version");
        Path release = Files.createDirectory(directory.resolve("release"));
        Path app = Files.copy(Path.of("target", "ioc-app-" + version + ".jar"), release.resolve("ioc-app.jar"));
        Path output = directory.resolve("check.log");
        assertThat(stagedCheck(app, output)).isEqualTo(78);
        assertThat(Files.readString(output)).contains("SOURCE.PARSER_UNAVAILABLE");

        Files.copy(Path.of("target", "ioc-parser-worker.jar"), release.resolve("ioc-parser-worker.jar"));
        assertThat(stagedCheck(app, output)).isZero();
        assertThat(Files.readAllLines(output)).contains("build.version=" + version,
                "parser.protocol=" + ParserProtocol.version());
        assertThat(directory.resolve("var")).doesNotExist();
        assertThat(directory.resolve("dataframe")).doesNotExist();
    }

    private int stagedCheck(Path jar, Path output) throws IOException, InterruptedException {
        var check = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-jar", jar.toString(), "--ioc.check-parser")
                .directory(directory.toFile()).redirectErrorStream(true).redirectOutput(output.toFile()).start();
        try {
            assertThat(check.waitFor(10, TimeUnit.SECONDS)).isTrue();
            return check.exitValue();
        } finally {
            if (check.isAlive()) {
                check.destroyForcibly();
                assertThat(check.waitFor(5, TimeUnit.SECONDS)).isTrue();
            }
        }
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(com.iocextractor.application.ingest.admission.ProbeFormat.class)
    void independentProbeExtractsTheSentinelThroughThePackagedWorker(
            com.iocextractor.application.ingest.admission.ProbeFormat format) {
        var settings = new com.iocextractor.adapter.out.source.process.ProcessSourceReader.Settings(
                null, 262_144, 100_000, Duration.ofSeconds(10), Duration.ofSeconds(15),
                Duration.ofSeconds(5), Duration.ofSeconds(3));
        var reader = new com.iocextractor.adapter.out.source.process.ProcessSourceReader(
                Path.of("target/ioc-parser-worker.jar").toAbsolutePath(), settings,
                new com.iocextractor.platform.diagnostics.DiagnosticFactory(java.time.Clock.systemUTC()),
                probe -> true, directory.resolve("slots"), 1);
        assertThat(reader.checkAvailability(format)).isTrue();
    }

    @Test
    void liveOwnerPausesSameReleaseAndStaleOwnerRequiresOneProbe() throws IOException {
        Path workspace = directory.resolve("document-preparation");
        Path release = directory.resolve("release");
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        var now = java.time.Instant.EPOCH;
        var unavailable = com.iocextractor.application.ingest.admission.DocumentParserAvailability.State.UNAVAILABLE;
        try (var owner = new ParserInstallationState(workspace, release);
             var same = new ParserInstallationState(workspace, release);
             var other = new ParserInstallationState(workspace, directory.resolve("other"))) {
            assertThat(same.allowsNewWork(() -> false)).isTrue();
            owner.publish(new com.iocextractor.application.ingest.admission.DocumentParserAvailability.Snapshot(
                    unavailable, now, null));
            assertThat(same.allowsNewWork(() -> {
                calls.incrementAndGet();
                return true;
            })).isFalse();
            assertThat(other.allowsNewWork(() -> false)).isTrue();
            owner.close();
            assertThat(same.allowsNewWork(() -> {
                calls.incrementAndGet();
                return true;
            })).isTrue();
            assertThat(same.allowsNewWork(() -> false)).isTrue();
            assertThat(calls).hasValue(1);
        }
    }

    @Test
    void aLiveOwnerPublishesRecoveryWithoutStartingAnIndependentProbe() throws IOException {
        Path workspace = directory.resolve("document-preparation");
        Path release = directory.resolve("release");
        try (var owner = new ParserInstallationState(workspace, release);
             var reader = new ParserInstallationState(workspace, release)) {
            owner.publish(new Snapshot(State.CHECKING, Instant.EPOCH, null));
            assertThat(reader.allowsNewWork(ParserBundleIT::unexpectedProbe)).isFalse();
            owner.publish(new Snapshot(State.AVAILABLE, Instant.EPOCH.plusSeconds(1), Instant.EPOCH));
            assertThat(reader.allowsNewWork(ParserBundleIT::unexpectedProbe)).isTrue();
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 24, 1024})
    void missingOrInvalidAvailabilityDoesNotOpenAdmissions(int size) throws IOException {
        Path workspace = directory.resolve("document-preparation");
        Path release = directory.resolve("release");
        try (var owner = new ParserInstallationState(workspace, release);
             var reader = new ParserInstallationState(workspace, release)) {
            owner.publish(new Snapshot(State.CHECKING, Instant.EPOCH, null));
            Path state = owner.slotDirectory().resolveSibling("availability");
            if (size <= 0) {
                Files.delete(state);
                if (size < 0) { Files.createDirectory(state); }
            } else {
                Files.writeString(state, "x".repeat(size));
            }

            assertThat(reader.allowsNewWork(ParserBundleIT::unexpectedProbe)).isFalse();
            if (size < 0) { Files.delete(state); }
            owner.publish(new Snapshot(State.AVAILABLE, Instant.EPOCH, Instant.EPOCH));
            assertThat(reader.allowsNewWork(ParserBundleIT::unexpectedProbe)).isTrue();
        }
    }

    @Test
    void failedProbeOfAStaleOwnerKeepsNewWorkPausedAndDoesNotProbeAgainImmediately() throws IOException {
        Path workspace = directory.resolve("document-preparation");
        Path release = directory.resolve("release");
        try (var owner = new ParserInstallationState(workspace, release);
             var reader = new ParserInstallationState(workspace, release)) {
            owner.publish(new Snapshot(State.UNAVAILABLE, Instant.EPOCH, null));
            owner.close();
            var failure = new DiagnosticException(new DiagnosticFactory(Clock.systemUTC())
                    .create(SourceDiagnosticCodes.PARSER_UNAVAILABLE)
                    .with("source", "fixture").with("reason", "worker is not ready").build());

            assertThat(reader.allowsNewWork(() -> { throw failure; })).isFalse();
            assertThat(reader.allowsNewWork(ParserBundleIT::unexpectedProbe)).isFalse();
        }
    }

    private static boolean unexpectedProbe() {
        throw new AssertionError("Reader must not start an independent parser probe");
    }

    @Test
    void reportsDegradedParserHealthUntilTheRequiredProbeSucceeds() {
        var now = Instant.parse("2026-01-02T03:04:05Z");
        var availability = new DocumentParserAvailability(Clock.fixed(now, java.time.ZoneOffset.UTC),
                format -> format == ProbeFormat.HTML, Duration.ofSeconds(5), snapshot -> { }, true);
        var indicator = new AppConfig().documentParserHealthIndicator(availability);

        assertThat(indicator.health().getStatus().getCode()).isEqualTo("DEGRADED");
        assertThat(indicator.health().getDetails()).containsEntry("state", "CHECKING")
                .containsEntry("changedAt", now.toString());

        availability.check();

        assertThat(indicator.health().getStatus().getCode()).isEqualTo("UP");
        assertThat(indicator.health().getDetails()).containsEntry("state", "AVAILABLE");
    }

    @Test
    void honorsTheAvailabilityLockOfAnotherProcessBeforeProbing() throws Exception {
        Path workspace = directory.resolve("document-preparation");
        Path release = directory.resolve("release");
        try (var publisher = new ParserInstallationState(workspace, release);
             var reader = new ParserInstallationState(workspace, release)) {
            publisher.publish(new Snapshot(State.UNAVAILABLE, Instant.EPOCH, null));
            publisher.close();
            Path lock = publisher.slotDirectory().resolveSibling("owner");
            Process worker = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                    "-cp", Path.of("target", "test-classes").toAbsolutePath().toString(),
                    LockOwnerFixture.class.getName(), lock.toString())
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            try (var input = worker.getInputStream(); var control = worker.getOutputStream()) {
                var ready = new FutureTask<>(input::read);
                Thread receiver = Thread.ofVirtual().start(ready);
                try {
                    assertThat(ready.get(5, TimeUnit.SECONDS)).isEqualTo(1);
                    assertThat(reader.allowsNewWork(ParserBundleIT::unexpectedProbe)).isFalse();
                    assertThatThrownBy(() -> publisher.publish(new Snapshot(State.AVAILABLE, Instant.EPOCH, null)))
                            .isInstanceOf(UncheckedIOException.class)
                            .hasRootCauseMessage("Parser availability is already owned");
                    control.close();
                    assertThat(worker.waitFor(5, TimeUnit.SECONDS)).isTrue();
                    assertThat(worker.exitValue()).isZero();
                    assertThat(reader.allowsNewWork(() -> true)).isTrue();
                } finally {
                    ready.cancel(true);
                    if (worker.isAlive()) { worker.destroyForcibly(); }
                    assertThat(worker.waitFor(5, TimeUnit.SECONDS)).isTrue();
                    assertThat(receiver.join(Duration.ofSeconds(5))).isTrue();
                }
            }
        }
    }

    public static final class LockOwnerFixture {
        public static void main(String[] args) throws IOException {
            try (var channel = FileChannel.open(Path.of(args[0]), StandardOpenOption.WRITE);
                 var lock = channel.lock()) {
                System.out.write(1);
                System.out.flush();
                System.in.read();
            }
        }
    }

    @Test
    void packagedExecutablesHaveSeparateRuntimeClosures() throws IOException {
        String version = System.getProperty("test.project.version");
        try (var parent = new JarFile(Path.of("target", "ioc-app-" + version + ".jar").toFile());
             var worker = new JarFile(Path.of("target", "ioc-parser-worker.jar").toFile())) {
            assertThat(parent.stream().map(entry -> entry.getName()).filter(name -> name.startsWith("BOOT-INF/lib/")))
                    .noneMatch(name -> name.contains("tika-") || name.contains("/poi-") || name.contains("pdfbox-")
                            || name.contains("ioc-parser-worker-"));
            assertThat(worker.stream().map(entry -> entry.getName()))
                    .noneMatch(name -> name.startsWith("org/springframework/") || name.startsWith("org/sqlite/")
                            || name.startsWith("com/hierynomus/") || name.startsWith("com/iocextractor/application/")
                            || name.startsWith("com/iocextractor/processing/"));
            assertThat(worker.getJarEntry("org/apache/tika/parser/AutoDetectParser.class")).isNotNull();
            assertThat(worker.getJarEntry("META-INF/maven/org.apache.commons/commons-csv/pom.properties")).isNotNull();
            var parsers = worker.getJarEntry("META-INF/services/org.apache.tika.parser.Parser");
            try (var services = worker.getInputStream(parsers)) {
                assertThat(new String(services.readAllBytes(), StandardCharsets.UTF_8))
                        .contains("org.apache.tika.parser.pdf.PDFParser")
                        .doesNotContain("org.apache.tika.parser.ocr.TesseractOCRParser",
                                "org.apache.tika.parser.external.CompositeExternalParser");
            }
        }
    }

    @Test
    void workerStopsWhenItsParentControlPipeDisappears() throws Exception {
        Path source = Files.writeString(directory.resolve("source.html"),
                ("<p>" + "ordinary text ".repeat(200) + "</p>\n").repeat(1000));
        Path workerJar = Path.of("target", "ioc-parser-worker.jar").toAbsolutePath();
        Path guard = Files.createFile(directory.resolve("worker.guard"));
        Path generation = Files.writeString(directory.resolve("worker.generation"), "fixture-owner");
        Process worker = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-Djava.io.tmpdir=" + directory, "-jar", workerJar.toString(),
                guard.toString(), generation.toString(), "fixture-owner")
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        try (var response = new DataInputStream(new BufferedInputStream(worker.getInputStream()));
             var control = new DataOutputStream(worker.getOutputStream())) {
            var firstFrame = new FutureTask<>(() -> {
                ParserProtocol.verifyHello(response);
                ParserProtocol.writeRequest(control, new ParserProtocol.Request(
                        source.toString(), "UTF-8", 32_768, 4_000_000));
                return ParserProtocol.readFrame(response, new char[ParserProtocol.MAX_TEXT_UNITS], 4_000_000);
            });
            Thread receiver = Thread.ofVirtual().start(firstFrame);
            try {
                assertThat(firstFrame.get(8, TimeUnit.SECONDS).length()).isPositive();
                try (var observer = java.nio.channels.FileChannel.open(guard, java.nio.file.StandardOpenOption.WRITE)) {
                    assertThat(observer.tryLock()).as("worker owns its installation guard").isNull();
                    control.close();
                    assertThat(worker.waitFor(5, TimeUnit.SECONDS)).as("worker stop after loss of control pipe").isTrue();
                    assertThat(worker.exitValue()).isNotZero();
                    try (var lock = observer.tryLock()) {
                        assertThat(lock).as("installation guard released after exit").isNotNull();
                    }
                }
            } finally {
                if (worker.isAlive()) {
                    worker.destroyForcibly();
                }
                assertThat(worker.waitFor(5, TimeUnit.SECONDS)).as("test-owned worker terminated").isTrue();
                assertThat(receiver.join(Duration.ofSeconds(5))).as("test pipe reader terminated").isTrue();
            }
        }
    }
}
