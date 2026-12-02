package com.iocextractor.adapter.out.source.process;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import com.iocextractor.application.ingest.admission.DocumentRejection.Budget;
import com.iocextractor.application.ingest.admission.DocumentRejection.Resource;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

/** Owns the worker and its scratch until confirmed exit. Watchdog progress is monotonic. */
final class ParserChild implements AutoCloseable {
    private final Process process;
    private final Path scratch;
    private final ProcessSourceReader.Settings settings;
    private final Thread caller = Thread.currentThread();
    private final Thread watchdog;
    private final long startedAt = System.nanoTime();
    private volatile long parsingAt;
    private volatile long progressedAt = startedAt;
    private volatile boolean writingSpool;
    private volatile boolean timedOut;
    private volatile Budget exceededBudget;
    private long lastScratchCheck;
    private volatile String failureReason = "parser process failed or returned an invalid response";

    private ParserChild(Process process, Path scratch, ProcessSourceReader.Settings settings) {
        this.process = process;
        this.scratch = scratch;
        this.settings = settings;
        watchdog = Thread.ofVirtual().name("ioc-parser-watchdog").start(this::watch);
    }

    static ParserChild start(List<String> javaCommand, Path workerJar, Path source,
                             ProcessSourceReader.Settings settings, ParserProcessSlots.Reservation slot) throws IOException {
        if (workerJar != null && !Files.isRegularFile(workerJar)) {
            throw new IOException("Paired parser worker is missing");
        }
        Path scratch = slot == null
                ? Files.createTempDirectory(Objects.requireNonNull(source.getParent(), "source directory"), "parser-")
                : Files.createDirectory(slot.scratch());
        try {
            var command = new ArrayList<>(javaCommand);
            if (workerJar != null) {
                command.addAll(List.of("-Xmx" + settings.heapMib() + "m", "-Djava.io.tmpdir=" + scratch,
                        "-jar", workerJar.toString()));
                if (slot != null) { command.addAll(slot.arguments()); }
            }
            var builder = new ProcessBuilder(command).directory(scratch.toFile())
                    .redirectError(ProcessBuilder.Redirect.DISCARD);
            builder.environment().clear();
            return new ParserChild(builder.start(), scratch, settings);
        } catch (IOException | RuntimeException failure) {
            try {
                deleteScratch(scratch);
            } catch (IOException cleanup) {
                failure.addSuppressed(cleanup);
            }
            throw failure;
        }
    }

    InputStream output() {
        return process.getInputStream();
    }

    OutputStream input() {
        return process.getOutputStream();
    }

    boolean requestStarted() { return parsingAt != 0; }

    void beginParsing() {
        progressedAt = System.nanoTime();
        parsingAt = progressedAt;
    }

    void writingSpool() {
        progressedAt = System.nanoTime();
        writingSpool = true;
    }

    void readingOutput() {
        progressedAt = System.nanoTime();
        writingSpool = false;
    }

    Budget exceededBudget() { return exceededBudget; }

    String failureReason() {
        return failureReason;
    }

    boolean successfulExit() throws IOException {
        try {
            return process.waitFor(settings.cleanup().toNanos(), TimeUnit.NANOSECONDS)
                    && process.exitValue() == 0 && !caller.isInterrupted() && !timedOut;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            failureReason = "parser process interrupted";
            throw new IOException("Parser process interrupted");
        }
    }

    private void watch() {
        while (!Thread.currentThread().isInterrupted()) {
            long now = System.nanoTime();
            String expired = expiredReason(now);
            if (expired == null && now - lastScratchCheck >= TimeUnit.MILLISECONDS.toNanos(200)) {
                lastScratchCheck = now;
                expired = checkScratch();
            }
            if (expired != null) {
                failureReason = expired;
                timedOut = true;
                process.destroyForcibly();
                return;
            }
            try {
                Thread.sleep(25);
            } catch (InterruptedException stopping) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private String checkScratch() {
        try (var paths = Files.walk(scratch)) {
            var entries = paths.iterator();
            long bytes = 0;
            long files = -1; // The owned root is outside the entry allowance.
            while (entries.hasNext()) {
                Path path = entries.next();
                if (++files > settings.scratchFiles()) {
                    exceededBudget = new Budget(Resource.SCRATCH_FILES, settings.scratchFiles(), files);
                    return "parser scratch file allowance exceeded";
                }
                if (Files.isRegularFile(path, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
                    bytes = Math.addExact(bytes, Files.size(path));
                    if (bytes > settings.scratchBytes()) {
                        exceededBudget = new Budget(Resource.SCRATCH_BYTES, settings.scratchBytes(), bytes);
                        return "parser scratch byte allowance exceeded";
                    }
                }
            }
            return null;
        } catch (java.nio.file.NoSuchFileException transientFile) {
            return null;
        } catch (IOException | java.io.UncheckedIOException io) {
            return "parser scratch could not be accounted";
        }
    }

    private String expiredReason(long now) {
        if (caller.isInterrupted()) {
            return "parser process interrupted";
        }
        long parseStart = parsingAt;
        if (parseStart == 0) {
            return now - startedAt >= settings.startup().toNanos() ? "parser startup deadline exceeded" : null;
        }
        if (now - parseStart >= settings.execution().toNanos()) {
            return writingSpool ? "parser read deadline exceeded while writing workspace"
                    : "parser execution deadline exceeded";
        }
        if (now - progressedAt >= settings.noProgress().toNanos()) {
            return writingSpool ? "parser workspace write made no progress" : "parser output made no progress";
        }
        return null;
    }

    @Override
    public void close() throws IOException {
        watchdog.interrupt();
        boolean interrupted = Thread.interrupted();
        long deadline = System.nanoTime() + settings.cleanup().toNanos();
        try {
            if (process.isAlive()) {
                process.destroyForcibly();
            }
            for (;;) {
                try {
                    if (!process.waitFor(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS)
                            || !watchdog.join(java.time.Duration.ofNanos(Math.max(0, deadline - System.nanoTime())))) {
                        throw new TerminationFailure();
                    }
                    break;
                } catch (InterruptedException cancellation) {
                    interrupted = true;
                }
            }
            try {
                try {
                    output().close();
                } finally {
                    input().close();
                }
            } finally {
                deleteScratch(scratch);
            }
        } finally {
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }

    static void deleteScratch(Path directory) throws IOException {
        Files.walkFileTree(directory, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                Files.delete(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path path, IOException error) throws IOException {
                if (error != null) {
                    throw error;
                }
                Files.delete(path);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    static final class TerminationFailure extends IOException {
        private static final long serialVersionUID = 1L;
    }
}
