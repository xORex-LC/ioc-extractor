package com.iocextractor.application.sync;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/** One download's byte, wall-clock and no-progress budgets across all transport attempts. */
public final class DownloadBudget {
    public record Limits(long sourceBytes, Duration elapsed, Duration noProgress) {
        public Limits {
            if (sourceBytes < 1 || elapsed.isZero() || elapsed.isNegative()
                    || noProgress.isZero() || noProgress.isNegative()) {
                throw new IllegalArgumentException("Download limits must be positive");
            }
        }
    }

    public enum Limit { SOURCE_BYTES, RETRY_BYTES, ELAPSED, NO_PROGRESS }

    public static final class Exceeded extends RuntimeException {
        private static final long serialVersionUID = 1L;
        private final Limit limit;

        Exceeded(Limit limit) {
            super(limit.name());
            this.limit = limit;
        }

        public Limit limit() { return limit; }
    }

    private final Limits limits;
    private final Object watchLock = new Object();
    private final long started = System.nanoTime();
    private volatile long progress = started;
    private volatile Limit expired;
    private long transferred;

    public DownloadBudget(Limits limits) { this.limits = Objects.requireNonNull(limits, "limits"); }

    /** Supervises the synchronous owner through connection, transfer and retry waits. */
    public void run(Runnable operation) {
        Thread owner = Thread.currentThread();
        AtomicBoolean done = new AtomicBoolean();
        Thread watchdog = Thread.ofVirtual().name("ioc-download-watch").start(() -> watch(owner, done));
        try {
            operation.run();
            verifyTime();
        } catch (RemoteTransportException failure) {
            checkWatchedDeadline();
            throw failure;
        } catch (IllegalStateException failure) {
            checkWatchedDeadline();
            throw failure;
        } finally {
            synchronized (watchLock) {
                done.set(true);
                if (expired != null) { Thread.interrupted(); }
            }
            watchdog.interrupt();
        }
    }

    private void checkWatchedDeadline() {
        Limit deadline = expired;
        if (deadline != null) { throw new Exceeded(deadline); }
    }

    /** Counts received bytes before writing them and checks the enclosing operation deadline. */
    public void copy(InputStream input, OutputStream output) throws IOException {
        var buffer = new byte[16 * 1024];
        long received = 0;
        for (;;) {
            verifyTime();
            int read = input.read(buffer);
            if (read < 0) { return; }
            if (read == 0) { continue; }
            progress = System.nanoTime();
            received = Math.addExact(received, read);
            if (received > limits.sourceBytes()) { throw new Exceeded(Limit.SOURCE_BYTES); }
            transferred = Math.addExact(transferred, read);
            if (transferred > limits.sourceBytes()) { throw new Exceeded(Limit.RETRY_BYTES); }
            output.write(buffer, 0, read);
        }
    }

    public void verifyTime() {
        Limit deadline = expired == null ? timeout() : expired;
        if (deadline != null) { throw new Exceeded(deadline); }
    }

    private void watch(Thread owner, AtomicBoolean done) {
        while (!done.get()) {
            Limit deadline = timeout();
            if (deadline != null) {
                synchronized (watchLock) {
                    if (!done.get()) {
                        expired = deadline;
                        owner.interrupt();
                    }
                }
                return;
            }
            try { Thread.sleep(25); }
            catch (InterruptedException stopping) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private Limit timeout() {
        long now = System.nanoTime();
        if (now - started >= limits.elapsed().toNanos()) { return Limit.ELAPSED; }
        return now - progress >= limits.noProgress().toNanos() ? Limit.NO_PROGRESS : null;
    }
}
