package com.iocextractor.adapter.out.source.process;

import com.iocextractor.application.tck.junit.IntegrationTest;
import com.iocextractor.diagnostics.DiagnosticException;
import com.iocextractor.platform.diagnostics.DiagnosticFactory;
import com.iocextractor.sourceprotocol.ParserProtocol;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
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

    private Path source() throws IOException {
        return Files.writeString(directory.resolve("source.txt"), "synthetic");
    }

    private void assertScratchRemoved() throws IOException {
        try (var files = Files.list(directory)) {
            assertThat(files.map(p -> p.getFileName().toString()).toList()).containsExactly("source.txt");
        }
    }

    private ProcessSourceReader reader(String mode, int limit) throws Exception {
        String classpath = Path.of(FakeWorker.class.getProtectionDomain().getCodeSource().getLocation().toURI())
                + File.pathSeparator
                + Path.of(ParserProtocol.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        var command = List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", classpath, FakeWorker.class.getName(), mode);
        var settings = new ProcessSourceReader.Settings(null, 100, limit,
                Duration.ofSeconds(3), Duration.ofSeconds(4), Duration.ofSeconds(1), Duration.ofSeconds(2));
        return new ProcessSourceReader(command, null, settings, new DiagnosticFactory(Clock.systemUTC()));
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
            if (mode.equals("stalled-startup")) {
                Thread.sleep(20_000);
                return;
            }
            try (var input = new DataInputStream(new BufferedInputStream(System.in));
                 var output = new DataOutputStream(new BufferedOutputStream(System.out))) {
                ParserProtocol.writeHello(output);
                ParserProtocol.readRequest(input);
                System.err.println("private stderr");
                if (mode.equals("rejected")) {
                    ParserProtocol.writeOutcome(output, ParserProtocol.Outcome.OPEN_FAILED);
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
