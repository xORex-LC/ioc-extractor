package com.iocextractor.bootstrap;

import com.iocextractor.application.artifact.lifecycle.CanonicalDataAdmissionState;
import com.iocextractor.application.artifact.lifecycle.LifecycleDeadline;
import com.iocextractor.application.artifact.lifecycle.LifecycleTimeDeferredException;
import com.iocextractor.application.port.in.artifact.lifecycle.ReconcileExpiredRecordsUseCase;
import com.iocextractor.application.port.out.artifact.lifecycle.ExpiredArtifactStore;
import org.springframework.context.SmartLifecycle;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/** Admission-gated nearest-deadline worker with a periodic durable backstop. */
public final class LifecycleDeadlineScheduler implements SmartLifecycle {

    public static final int PHASE = 50;
    private static final Duration STOP_TIMEOUT = Duration.ofSeconds(5);
    private final CanonicalDataAdmissionState admission;
    private final ExpiredArtifactStore expiredArtifacts;
    private final ReconcileExpiredRecordsUseCase reconciliation;
    private final Duration backstopInterval;
    private final Supplier<Optional<Instant>> cutoff;
    private final LifecycleRuntimeObserver observer;
    private final Supplier<ScheduledExecutorService> executorFactory;
    private final AtomicBoolean reconciling = new AtomicBoolean();
    private final AtomicBoolean nudgePending = new AtomicBoolean();

    private volatile boolean active;
    private volatile ScheduledExecutorService executor;
    private volatile ScheduledFuture<?> deadlineTask;

    public LifecycleDeadlineScheduler(CanonicalDataAdmissionState admission,
                                      ExpiredArtifactStore expiredArtifacts,
                                      ReconcileExpiredRecordsUseCase reconciliation,
                                      Duration backstopInterval,
                                      Clock clock,
                                      LifecycleRuntimeObserver observer) {
        this(admission, expiredArtifacts, reconciliation,
                backstopInterval, () -> Optional.of(clock.instant()), observer, LifecycleDeadlineScheduler::newExecutor);
    }

    LifecycleDeadlineScheduler(CanonicalDataAdmissionState admission,
                               ExpiredArtifactStore expiredArtifacts,
                               ReconcileExpiredRecordsUseCase reconciliation,
                               Duration backstopInterval,
                               Supplier<Optional<Instant>> cutoff,
                               LifecycleRuntimeObserver observer) {
        this(admission, expiredArtifacts, reconciliation,
                backstopInterval, cutoff, observer, LifecycleDeadlineScheduler::newExecutor);
    }

    LifecycleDeadlineScheduler(CanonicalDataAdmissionState admission,
                               ExpiredArtifactStore expiredArtifacts,
                               ReconcileExpiredRecordsUseCase reconciliation,
                               Duration backstopInterval,
                               Clock clock,
                               LifecycleRuntimeObserver observer,
                               Supplier<ScheduledExecutorService> executorFactory) {
        this(admission, expiredArtifacts, reconciliation, backstopInterval,
                () -> Optional.of(clock.instant()), observer, executorFactory);
    }

    LifecycleDeadlineScheduler(CanonicalDataAdmissionState admission,
                               ExpiredArtifactStore expiredArtifacts,
                               ReconcileExpiredRecordsUseCase reconciliation,
                               Duration backstopInterval,
                               Supplier<Optional<Instant>> cutoff,
                               LifecycleRuntimeObserver observer,
                               Supplier<ScheduledExecutorService> executorFactory) {
        this.admission = Objects.requireNonNull(admission, "admission");
        this.expiredArtifacts = Objects.requireNonNull(expiredArtifacts, "expiredArtifacts");
        this.reconciliation = Objects.requireNonNull(reconciliation, "reconciliation");
        this.backstopInterval = requirePositive(backstopInterval);
        this.cutoff = Objects.requireNonNull(cutoff, "cutoff");
        this.observer = Objects.requireNonNull(observer, "observer");
        this.executorFactory = Objects.requireNonNull(executorFactory, "executorFactory");
    }

    @Override
    public synchronized void start() {
        if (active) {
            return;
        }
        active = true;
        admission.whenAdmitted(this::openAfterAdmission);
    }

    /** Coalesces hints into one queued read of current time and durable deadline state. */
    public void nudge() {
        var current = executor;
        if (current == null || !nudgePending.compareAndSet(false, true)) {
            return;
        }
        try {
            current.execute(() -> {
                nudgePending.set(false);
                scheduleNearestDeadline();
            });
        } catch (RejectedExecutionException stopped) {
            nudgePending.set(false);
        }
    }

    /** Runs one idempotent due-record reconciliation attempt without overlap. */
    public void runOnce() {
        if (!reconciling.compareAndSet(false, true)) {
            return;
        }
        boolean completed = false;
        try {
            observer.reconciliationCompleted(reconciliation.reconcile());
            completed = true;
        } catch (LifecycleTimeDeferredException deferred) {
            // Periodic refresh or a new proof will rearm the deadline.
            return;
        } catch (RuntimeException failure) {
            observer.reconciliationFailed(failure);
        } finally {
            reconciling.set(false);
            if (completed) {
                scheduleNearestDeadline();
            }
        }
    }

    private synchronized void openAfterAdmission() {
        if (!active || executor != null) {
            return;
        }
        var result = admission.snapshot().result();
        if (result == null || !result.lifecycleActive()) {
            return;
        }
        executor = Objects.requireNonNull(executorFactory.get(), "executor");
        executor.scheduleWithFixedDelay(this::scheduleNearestDeadline,
                backstopInterval.toMillis(), backstopInterval.toMillis(), TimeUnit.MILLISECONDS);
        scheduleNearestDeadline();
    }

    private synchronized void scheduleNearestDeadline() {
        ScheduledExecutorService current = executor;
        if (!active || current == null || current.isShutdown()) {
            return;
        }
        if (deadlineTask != null) {
            deadlineTask.cancel(false);
            deadlineTask = null;
        }
        Optional<LifecycleDeadline> nearest;
        Optional<Instant> now;
        try {
            now = cutoff.get();
            if (now.isEmpty()) {
                return;
            }
            nearest = expiredArtifacts.nearestDeadline();
        } catch (RuntimeException failure) {
            observer.deadlineLookupFailed(failure);
            return;
        }
        if (nearest.isEmpty()) {
            return;
        }
        Duration remaining = Duration.between(now.orElseThrow(), nearest.orElseThrow().validUntil());
        if (remaining.compareTo(backstopInterval) > 0) {
            return;
        }
        try {
            deadlineTask = current.schedule(this::runOnce, Math.max(0L, remaining.toNanos()), TimeUnit.NANOSECONDS);
        } catch (RejectedExecutionException ignored) {
            // Stop won the race; the durable deadline remains discoverable on restart.
        }
    }

    @Override
    public void stop() {
        ScheduledExecutorService current;
        synchronized (this) {
            active = false;
            if (deadlineTask != null) {
                deadlineTask.cancel(false);
                deadlineTask = null;
            }
            current = executor;
            executor = null;
        }
        if (current == null) {
            return;
        }
        current.shutdown();
        try {
            if (!current.awaitTermination(STOP_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS)) {
                current.shutdownNow();
            }
        } catch (InterruptedException interrupted) {
            current.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public boolean isRunning() {
        return active;
    }

    @Override
    public int getPhase() {
        return PHASE;
    }

    private static ScheduledExecutorService newExecutor() {
        var executor = new ScheduledThreadPoolExecutor(1,
                Thread.ofPlatform().name("ioc-lifecycle-deadline-").daemon(true).factory());
        executor.setRemoveOnCancelPolicy(true);
        return executor;
    }

    private static Duration requirePositive(Duration value) {
        Objects.requireNonNull(value, "backstopInterval");
        if (value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException("backstopInterval must be positive");
        }
        return value;
    }
}
