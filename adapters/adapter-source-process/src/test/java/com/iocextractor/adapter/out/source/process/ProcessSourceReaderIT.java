package com.iocextractor.adapter.out.source.process;

import com.iocextractor.application.ingest.admission.DocumentRejection.Budget;
import com.iocextractor.application.ingest.admission.DocumentRejection.Resource;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
@Timeout(30)
class ProcessSourceReaderIT {
    @TempDir
    Path directory;

    @Test
    void streamsExactUnitsIntoTheBorrowedWriterAndRemovesScratch() throws Exception {
        Path source = source();
        var output = new BorrowedWriter();
        reader("success", 100).readText(source, output);
        assertThat(output.toString()).isEqualTo("x\r\n🚀");
        assertThat(output.closed).isFalse();
        assertScratchRemoved();
    }

    @Test
    void availabilityRejectsAReadableFixtureWithAMismatchedFormat() throws Exception {
        assertThat(reader("probe-mismatch", 100).checkAvailability(ProbeFormat.PDF)).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"scratch-bytes,SCRATCH_BYTES", "scratch-files,SCRATCH_FILES"})
    void stopsTheWorkerWhenItsScratchAllowanceIsExceeded(String mode, Resource resource) throws Exception {
        Path source = source();
        var settings = new ProcessSourceReader.Settings(null, 100, 100,
                Duration.ofSeconds(5), Duration.ofSeconds(5), Duration.ofSeconds(4), Duration.ofSeconds(2),
                64, 1, 1, 8, 1024);
        var reader = new ProcessSourceReader(command(mode), null, settings, new DiagnosticFactory(Clock.systemUTC()));
        var output = new BorrowedWriter();

        assertThatThrownBy(() -> reader.readText(source, output))
                .isInstanceOfSatisfying(DiagnosticException.class, failure -> {
                    assertThat(failure.diagnostic().code()).isEqualTo(SourceDiagnosticCodes.PARSER_LIMIT);
                    assertThat(failure.diagnostic().context()).containsEntry("budget", new Budget(resource, 1, 2L).encode());
                });
        assertThat(output.toString()).isEmpty();
        assertThat(output.closed).isFalse();
        assertScratchRemoved();
        assertThat(reader("success", 100).readText(source)).isEqualTo("x\r\n🚀");
    }

    @Test
    void enforcesTheAbsoluteExecutionDeadlineWhileWaitingForText() throws Exception {
        Path source = source();
        var settings = new ProcessSourceReader.Settings(null, 100, 100, Duration.ofSeconds(5),
                Duration.ofMillis(500), Duration.ofSeconds(5), Duration.ofSeconds(2));
        var reader = new ProcessSourceReader(command("stalled-output"), null, settings, new DiagnosticFactory(Clock.systemUTC()));

        assertThatThrownBy(() -> reader.readText(source))
                .isInstanceOf(DiagnosticException.class).hasMessageContaining("parser execution deadline exceeded");
        assertScratchRemoved();
    }

    @Test
    void distinguishesMissingAndPausedWorkersAtTheAdmissionBoundary() throws Exception {
        Path source = source();
        Path missing = directory.resolve("absent-worker.jar");
        var settings = new ProcessSourceReader.Settings(null, 100, 100,
                Duration.ofSeconds(3), Duration.ofSeconds(4), Duration.ofSeconds(1), Duration.ofSeconds(2));
        var diagnostics = new DiagnosticFactory(Clock.systemUTC());
        var paused = new ProcessSourceReader(missing, settings, diagnostics, probe -> false);
        assertThatThrownBy(() -> paused.readText(source)).isInstanceOfSatisfying(DiagnosticException.class, failure -> {
            assertThat(failure.diagnostic().code()).isEqualTo(SourceDiagnosticCodes.PARSER_UNAVAILABLE);
            assertThat(failure).hasMessageContaining("paused by the owning daemon");
        });
        var missingWorker = new ProcessSourceReader(missing, settings, diagnostics);
        assertThat(missingWorker.checkAvailability()).isFalse();
        assertThat(missingWorker.checkReleaseBuild("different", "different")).isEmpty();
        assertScratchRemoved();
    }

    @Test
    void distinguishesAnOccupiedInstallationSlotFromAnInaccessibleSlotDirectory() throws Exception {
        Path slotRoot = directory.resolve("slots");
        Path missing = directory.resolve("absent-worker.jar");
        var settings = new ProcessSourceReader.Settings(null, 100, 100,
                Duration.ofSeconds(3), Duration.ofSeconds(4), Duration.ofSeconds(1), Duration.ofSeconds(2));
        var diagnostics = new DiagnosticFactory(Clock.systemUTC());
        var busy = new ProcessSourceReader(missing, settings, diagnostics, probe -> true, slotRoot, 1);
        try (var occupied = new ParserProcessSlots(slotRoot, 1).acquire()) {
            assertThat(occupied).isNotNull();
            assertThatThrownBy(() -> busy.checkAvailability(ProbeFormat.TXT))
                    .isInstanceOfSatisfying(DiagnosticException.class, failure ->
                            assertThat(failure.diagnostic().code()).isEqualTo(SourceDiagnosticCodes.PARSER_CAPACITY));
        }
        Path file = Files.createFile(directory.resolve("not-a-directory"));
        var blocked = new ProcessSourceReader(missing, settings, diagnostics, probe -> true, file, 1);
        assertThatThrownBy(() -> blocked.readText(source())).isInstanceOfSatisfying(DiagnosticException.class, failure -> {
            assertThat(failure.diagnostic().code()).isEqualTo(SourceDiagnosticCodes.PARSER_UNAVAILABLE);
            assertThat(failure).hasMessageContaining("slot coordination failed");
        });
    }

    @ParameterizedTest
    @CsvSource({
        "0,100,64,100,4,8,100,1", "100,0,64,100,4,8,100,1", "100,100,63,100,4,8,100,1",
        "100,100,64,0,4,8,100,1", "100,100,64,100,0,8,100,1", "100,100,64,100,4,0,100,1",
        "100,100,64,100,4,8,0,1", "100,100,64,100,4,8,100,0", "100,100,64,100,4,8,100,-1"
    })
    void rejectsEachInvalidParserWorkingLimit(int region, int text, int heap, long scratch, int files,
            int entries, long archive, int readSeconds) {
        var oneSecond = Duration.ofSeconds(1);
        assertThatThrownBy(() -> new ProcessSourceReader.Settings(null, region, text, oneSecond,
                Duration.ofSeconds(readSeconds), oneSecond, oneSecond, heap, scratch, files, entries, archive))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("Invalid parser process settings");
    }

    @ParameterizedTest
    @ValueSource(strings = {"partial", "bad-exit", "trailing", "over-budget", "stalled-output", "stalled-startup"})
    void rejectsInvalidOrIncompleteWorkerExchangesAndAllowsTheNextRead(String behavior) throws Exception {
        Path source = source();
        int limit = behavior.equals("over-budget") ? 1 : 100;
        var output = new BorrowedWriter();
        assertThatThrownBy(() -> reader(behavior, limit).readText(source, output))
                .isInstanceOf(DiagnosticException.class).hasMessageNotContaining("private stderr");
        assertThat(output.closed).isFalse();
        assertScratchRemoved();
        assertThat(reader("success", 100).readText(source)).isEqualTo("x\r\n🚀");
    }

    @Test
    void reportsParserRejectionWithoutLeakingChildStderr() throws Exception {
        Path source = source();
        assertThatThrownBy(() -> reader("rejected", 100).readText(source))
                .isInstanceOf(DiagnosticException.class).hasMessageContaining("could not open input stream")
                .hasMessageNotContaining("private stderr");
        assertScratchRemoved();
    }

    @ParameterizedTest
    @CsvSource({
        "TEXT_LIMIT, DECODED_TEXT, 100",
        "HTML_REGION_LIMIT, HTML_REGION, 100",
        "HTML_NODE_LIMIT, HTML_NODES, 26",
        "HTML_DEPTH_LIMIT, HTML_DEPTH, 256",
        "ARCHIVE_ENTRIES_LIMIT, ARCHIVE_ENTRIES, 4096",
        "ARCHIVE_BYTES_LIMIT, ARCHIVE_BYTES, 536870912"
    })
    void exposesTheOwningBudgetForControlledWorkerLimits(String outcome, Resource resource, long maximum)
            throws Exception {
        Path source = source();
        var reader = reader("outcome-" + outcome, 100);
        assertThatThrownBy(() -> reader.readText(source)).isInstanceOfSatisfying(DiagnosticException.class, failure -> {
            assertThat(failure.diagnostic().code()).isEqualTo(SourceDiagnosticCodes.PARSER_LIMIT);
            assertThat(failure).hasMessageNotContaining("private stderr");
            assertThat(failure.diagnostic().context()).containsEntry("budget", new Budget(resource, maximum, null).encode());
        });
        assertScratchRemoved();
    }

    @ParameterizedTest
    @CsvSource({
        "UNSUPPORTED, UNSUPPORTED_FORMAT", "HTML_EMBEDDED_CONTENT, UNSUPPORTED_FORMAT",
        "PASSWORD_REQUIRED, DOCUMENT_PASSWORD_REQUIRED", "NO_PDF_TEXT, PDF_WITHOUT_TEXT",
        "PARSE_FAILED, PARSER_FAILED",
        "ARCHIVE_RATIO_LIMIT, DOCUMENT_ARCHIVE_REJECTED"
    })
    void mapsWorkerRejectionsToSafeOperatorDiagnostics(String outcome, SourceDiagnosticCodes code) throws Exception {
        Path source = source();
        var reader = reader("outcome-" + outcome, 100);
        assertThatThrownBy(() -> reader.readText(source)).isInstanceOfSatisfying(DiagnosticException.class, failure ->
                assertThat(failure.diagnostic().code()).isEqualTo(code));
    }

    @Test
    void interruptsAStalledReaderAndReleasesTheWorker() throws Exception {
        Path source = source();
        var started = new CountDownLatch(1);
        var finished = new CountDownLatch(1);
        var failure = new java.util.concurrent.atomic.AtomicReference<Throwable>();
        var interrupted = new java.util.concurrent.atomic.AtomicBoolean();
        Thread caller = Thread.ofPlatform().start(() -> {
            try {
                reader("stalled-output", 100).readText(source, new StringWriter() {
                    @Override
                    public void write(char[] chars, int offset, int count) {
                        started.countDown();
                    }
                });
            } catch (Exception stopped) {
                failure.set(stopped);
                interrupted.set(Thread.currentThread().isInterrupted());
            } finally {
                finished.countDown();
            }
        });
        try {
            assertThat(started.await(5, TimeUnit.SECONDS)).as("first text frame").isTrue();
            caller.interrupt();
            assertThat(finished.await(5, TimeUnit.SECONDS)).as("bounded interruption").isTrue();
        } finally {
            caller.interrupt();
            assertThat(caller.join(Duration.ofSeconds(5))).as("test-owned caller stopped").isTrue();
        }
        assertThat(failure.get()).isInstanceOf(DiagnosticException.class);
        assertThat(interrupted).isTrue();
        assertScratchRemoved();
    }

    @Test
    void supervisesTheChildWhileTheCallerIsBlockedWritingTheSpool() throws Exception {
        Path source = source();
        var writing = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var output = new StringWriter() {
            @Override
            public void write(char[] chars, int offset, int count) {
                writing.countDown();
                try {
                    assertThat(release.await(10, TimeUnit.SECONDS)).isTrue();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            }
        };
        var read = new FutureTask<>(() -> {
            reader("stalled-output", 100).readText(source, output);
            return null;
        });
        Thread caller = Thread.ofVirtual().start(read);
        try {
            assertThat(writing.await(5, TimeUnit.SECONDS)).as("caller reached its spool").isTrue();
            Path scratch;
            try (var entries = Files.list(directory)) {
                scratch = entries.filter(Files::isDirectory).findFirst().orElseThrow();
            }
            long pid = Long.parseLong(Files.readString(scratch.resolve("worker.pid")));
            var worker = ProcessHandle.of(pid);
            if (worker.isPresent()) {
                worker.orElseThrow().onExit().get(5, TimeUnit.SECONDS);
            }
            assertThat(read.isDone()).as("caller is still writing").isFalse();
            release.countDown();
            assertThatThrownBy(() -> read.get(5, TimeUnit.SECONDS))
                    .isInstanceOf(ExecutionException.class).hasCauseInstanceOf(DiagnosticException.class)
                    .hasMessageContaining("parser workspace write made no progress");
        } finally {
            release.countDown();
            assertThat(caller.join(Duration.ofSeconds(5))).as("test-owned caller stopped").isTrue();
        }
        assertScratchRemoved();
    }

    @Test
    void retainsASlotAfterTheParentLeaseClosesUntilTheWorkerExits() throws Exception {
        Path slotRoot = directory.resolve("slots");
        var slots = new ParserProcessSlots(slotRoot, 1);
        var secondParent = new ParserProcessSlots(slotRoot, 1);
        Process worker = null;
        var parent = slots.acquire();
        assertThat(parent).isNotNull();
        Path scratch = Files.createDirectory(parent.scratch());
        Path partial = Files.writeString(scratch.resolve("partial"), "worker-owned scratch");
        try {
            assertThat(secondParent.acquire()).isNull();
            worker = new ProcessBuilder(command("hold-slot", parent.arguments().getFirst())).start();
            assertThat(worker.onExit().isDone()).isFalse();
            try (var stream = worker.inputReader()) {
                Process child = worker;
                var ready = new FutureTask<>(stream::readLine);
                Thread reader = Thread.ofVirtual().start(ready);
                try {
                    assertThat(ready.get(5, TimeUnit.SECONDS)).isEqualTo("locked");
                    parent.close();
                    assertThat(secondParent.acquire()).isNull();
                    assertThat(partial).exists();
                    child.destroyForcibly();
                    assertThat(child.waitFor(5, TimeUnit.SECONDS)).isTrue();
                } finally {
                    child.destroyForcibly();
                    assertThat(reader.join(Duration.ofSeconds(5))).isTrue();
                }
            }
            try (var next = secondParent.acquire()) {
                assertThat(next).isNotNull();
                assertThat(next.arguments().getLast()).isNotEqualTo(parent.arguments().getLast());
                assertThat(scratch).doesNotExist();
            }
        } finally {
            if (parent.channel().isOpen()) { parent.close(); }
            if (worker != null) {
                worker.destroyForcibly();
                assertThat(worker.waitFor(5, TimeUnit.SECONDS)).isTrue();
            }
        }
    }

    private Path source() throws IOException {
        return Files.writeString(directory.resolve("source.txt"), "synthetic");
    }

    private void assertScratchRemoved() throws IOException {
        try (var files = Files.list(directory)) {
            assertThat(files.map(p -> p.getFileName().toString()).toList()).containsExactly("source.txt");
        }
    }

    private ProcessSourceReader reader(String mode, int limit) throws Exception {
        var settings = new ProcessSourceReader.Settings(null, 100, limit,
                Duration.ofSeconds(3), Duration.ofSeconds(4), Duration.ofSeconds(1), Duration.ofSeconds(2));
        return new ProcessSourceReader(command(mode), null, settings, new DiagnosticFactory(Clock.systemUTC()));
    }

    private static List<String> command(String... arguments) throws Exception {
        String classpath = Path.of(FakeWorker.class.getProtectionDomain().getCodeSource().getLocation().toURI())
                + File.pathSeparator
                + Path.of(ParserProtocol.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        var command = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", classpath, FakeWorker.class.getName()));
        command.addAll(List.of(arguments));
        return command;
    }

    private static final class BorrowedWriter extends StringWriter {
        private boolean closed;

        @Override
        public void close() {
            closed = true;
        }
    }

    /** Test child emits synthetic protocol outcomes and never opens the input document. */
    public static final class FakeWorker {
        public static void main(String[] args) throws Exception {
            String mode = args[0];
            if (mode.equals("hold-slot")) {
                try (var channel = FileChannel.open(Path.of(args[1]), StandardOpenOption.WRITE);
                     var lock = channel.lock()) {
                    System.out.println(lock.isValid() ? "locked" : "invalid");
                    System.in.read();
                }
                return;
            }
            if (mode.equals("stalled-startup")) {
                Thread.sleep(20_000);
                return;
            }
            try (var input = new DataInputStream(new BufferedInputStream(System.in));
                 var output = new DataOutputStream(new BufferedOutputStream(System.out))) {
                ParserProtocol.writeHello(output);
                ParserProtocol.readRequest(input);
                if (mode.equals("scratch-bytes") || mode.equals("scratch-files")) {
                    if (mode.equals("scratch-bytes")) {
                        Files.writeString(Path.of("scratch-1"), "ab");
                    } else {
                        Files.createFile(Path.of("scratch-1"));
                        Files.createFile(Path.of("scratch-2"));
                    }
                    input.read();
                    return;
                }
                if (mode.equals("probe-mismatch")) {
                    var text = "ioc parser check".toCharArray();
                    ParserProtocol.writeText(output, text, text.length);
                    ParserProtocol.writeOutcome(output, ParserProtocol.Outcome.SUCCESS,
                            ParserProtocol.Format.TXT, true);
                    return;
                }
                System.err.println("private stderr");
                if (mode.equals("rejected")) {
                    ParserProtocol.writeOutcome(output, ParserProtocol.Outcome.OPEN_FAILED);
                    return;
                }
                if (mode.startsWith("outcome-")) {
                    ParserProtocol.writeOutcome(output, ParserProtocol.Outcome.valueOf(mode.substring("outcome-".length())));
                    return;
                }
                if (mode.equals("stalled-output")) {
                    Files.writeString(Path.of("worker.pid"), Long.toString(ProcessHandle.current().pid()));
                }
                ParserProtocol.writeText(output, new char[]{'x', '\r', '\n', '\uD83D'}, 4);
                if (mode.equals("stalled-output")) {
                    Thread.sleep(20_000);
                } else if (!mode.equals("partial")) {
                    ParserProtocol.writeText(output, new char[]{'\uDE80'}, 1);
                    ParserProtocol.writeOutcome(output, ParserProtocol.Outcome.SUCCESS);
                }
                if (mode.equals("trailing")) {
                    output.writeByte(33);
                }
            }
            if (mode.equals("bad-exit")) {
                System.exit(3);
            }
        }
    }
}
