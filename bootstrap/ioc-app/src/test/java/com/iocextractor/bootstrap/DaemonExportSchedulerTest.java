package com.iocextractor.bootstrap;

import com.iocextractor.application.artifact.lifecycle.CanonicalDataAdmissionState;
import com.iocextractor.application.artifact.lifecycle.EffectiveTime;
import com.iocextractor.application.artifact.lifecycle.LifecycleActivationState;
import com.iocextractor.application.artifact.lifecycle.LifecycleAdmissionResult;
import com.iocextractor.application.cadence.CadenceSource;
import com.iocextractor.application.cadence.IntervalCadenceSource;
import com.iocextractor.application.cadence.QuietPeriodCadenceSource;
import com.iocextractor.application.export.ArtifactRevision;
import com.iocextractor.application.export.ExportArtifactSpec;
import com.iocextractor.application.export.ExportFormat;
import com.iocextractor.application.export.ExportMode;
import com.iocextractor.application.export.ExportPlan;
import com.iocextractor.application.export.ExportProfile;
import com.iocextractor.application.export.ExportProgress;
import com.iocextractor.application.export.ExportRunStatus;
import com.iocextractor.application.port.in.export.ExportArtifactsResult;
import com.iocextractor.application.port.out.export.ArtifactRevisionReader;
import com.iocextractor.application.port.out.export.ExportProgressStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Delayed;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Timeout(value = 30, unit = TimeUnit.SECONDS)
class DaemonExportSchedulerTest {

    private static final Instant START = Instant.parse("2026-06-28T00:00:00Z");

    @Test
    void blockedProfileDoesNotPreventAnotherProfileAndHintsStayBounded() throws Exception {
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var secondCompleted = new CountDownLatch(1);
        var firstAttempts = new AtomicInteger();
        var scheduler = new DaemonExportScheduler(
                List.of(plan("one"), plan("two")),
                Map.of("one", alwaysDue(), "two", alwaysDue()),
                artifacts -> nullRevision(artifacts), profile -> List.of(), () -> 0,
                command -> {
                    if (command.profile().equals("one")) {
                        firstAttempts.incrementAndGet();
                        entered.countDown();
                        AsyncTestSupport.awaitOrFail(release, "blocked profile release");
                    } else {
                        secondCompleted.countDown();
                    }
                    return completed(command.profile());
                }, Duration.ofHours(1));
        scheduler.start();
        try {
            scheduler.runOnce();
            assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(secondCompleted.await(5, TimeUnit.SECONDS))
                    .as("independent profile completes before the first is released").isTrue();
            for (int hint = 0; hint < 1000; hint++) {
                scheduler.runOnce();
                assertThat(scheduler.outstandingProfiles()).isLessThanOrEqualTo(2);
            }
            assertThat(firstAttempts).hasValue(1);
        } finally {
            release.countDown();
            scheduler.stop();
        }
        assertThat(scheduler.outstandingProfiles()).isZero();
    }

    @Test
    void startCompletesRecoveryBeforeSchedulingAndStopIsControlled() {
        List<String> calls = new ArrayList<>();
        var scheduler = scheduler(
                List.of(plan("one")), Map.of("one", alwaysDue()),
                () -> {
                    calls.add("recover");
                    return 0;
                }, command -> {
                    calls.add("export");
                    return completed(command.profile());
                });

        scheduler.start();
        try {
            assertThat(calls).containsExactly("recover");
            assertThat(scheduler.isRunning()).isTrue();
        } finally {
            scheduler.stop();
        }
        assertThat(scheduler.isRunning()).isFalse();
    }

    @Test
    void remainsInertUntilCommonCanonicalAdmissionOpens() {
        List<String> calls = new ArrayList<>();
        CanonicalDataAdmissionState admission = new CanonicalDataAdmissionState();
        ManualExecutor executor = new ManualExecutor();
        var scheduler = new DaemonExportScheduler(
                List.of(plan("one")),
                Map.of("one", alwaysDue()),
                artifacts -> nullRevision(artifacts),
                profile -> List.of(),
                () -> {
                    calls.add("recover");
                    return 0;
                },
                command -> completed(command.profile()),
                Duration.ofHours(1),
                ExportNudgePolicy.disabled(),
                admission,
                () -> executor, ManualExecutor::new);

        scheduler.start();
        assertThat(calls).isEmpty();
        assertThat(executor.fixedDelayTasks).isEmpty();

        admission.admitted(new LifecycleAdmissionResult(
                LifecycleActivationState.DISABLED_COMPATIBLE,
                EffectiveTime.at(START), 0, 0));
        try {
            assertThat(calls).containsExactly("recover");
            assertThat(executor.fixedDelayTasks).hasSize(1);
        } finally {
            scheduler.stop();
        }
    }

    @Test
    void repeatedStartDoesNotRegisterAnotherRecoveryOrTimer() {
        var calls = new AtomicInteger();
        var timer = new ManualExecutor();
        var scheduler = nudgedScheduler(List.of(plan("one")), Map.of("one", alwaysDue()),
                profile -> List.of(), this::nullRevision, () -> { calls.incrementAndGet(); return 0; },
                command -> completed(command.profile()), ExportNudgePolicy.disabled(), () -> timer);
        try {
            scheduler.start();
            scheduler.start();
            assertThat(calls).hasValue(1);
            assertThat(timer.fixedDelayTasks).hasSize(1);
        } finally { scheduler.stop(); }
    }

    @Test
    void stoppedSchedulerCannotOpenWhenDelayedAdmissionArrives() {
        var admission = new CanonicalDataAdmissionState();
        var timer = new ManualExecutor();
        var scheduler = new DaemonExportScheduler(List.of(plan("one")), Map.of("one", alwaysDue()),
                this::nullRevision, profile -> List.of(),
                () -> { throw new AssertionError("stopped scheduler recovered"); },
                command -> { throw new AssertionError("stopped scheduler exported"); },
                Duration.ofHours(1), ExportNudgePolicy.disabled(), admission, () -> timer, ManualExecutor::new);
        scheduler.start();
        scheduler.stop();

        admission.admitted(new LifecycleAdmissionResult(LifecycleActivationState.DISABLED_COMPATIBLE,
                EffectiveTime.at(START), 0, 0));

        assertThat(scheduler.isRunning()).isFalse();
        assertThat(timer.fixedDelayTasks).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void rejectsAnExportTimerThatCannotMakePeriodicProgress(long millis) {
        assertThatThrownBy(() -> new DaemonExportScheduler(List.of(plan("one")), Map.of("one", alwaysDue()),
                this::nullRevision, profile -> List.of(), () -> 0,
                command -> completed(command.profile()), Duration.ofMillis(millis)))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("pollInterval must be positive");
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void rejectsMissingOrExtraProfileCadences(boolean extra) {
        var cadences = extra ? Map.of("one", alwaysDue(), "other", alwaysDue()) : Map.of("other", alwaysDue());
        assertThatThrownBy(() -> new DaemonExportScheduler(List.of(plan("one")), cadences,
                this::nullRevision, profile -> List.of(), () -> 0,
                command -> completed(command.profile()), Duration.ofHours(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Cadence sources must match configured export profiles");
    }

    @Test
    void eachDueProfileUsesItsOwnCadence() {
        MutableClock clock = new MutableClock(START);
        List<ExportPlan> plans = List.of(plan("one"), plan("two"));
        Map<String, CadenceSource> cadences = new LinkedHashMap<>();
        cadences.put("one", new IntervalCadenceSource(Duration.ofMinutes(1), clock));
        cadences.put("two", new IntervalCadenceSource(Duration.ofMinutes(1), clock));
        List<String> calls = new ArrayList<>();
        var scheduler = scheduler(plans, cadences, () -> 0, command -> {
            calls.add(command.profile());
            return completed(command.profile());
        });

        clock.advance(Duration.ofMinutes(1));
        scheduler.runOnce();

        assertThat(calls).containsExactly("one", "two");
    }

    @Test
    void overlappingPollIsDroppedWhileSlowRunIsActive() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger attempts = new AtomicInteger();
        var scheduler = scheduler(
                List.of(plan("one")), Map.of("one", alwaysDue()), () -> 0, command -> {
                    attempts.incrementAndGet();
                    entered.countDown();
                    AsyncTestSupport.awaitOrFail(release, "release of blocked export cycle");
                    return completed(command.profile());
                });

        try (var first = AsyncTestSupport.startWorker(
                "daemon-export-overlap", scheduler::runOnce, release::countDown)) {
            assertThat(AsyncTestSupport.await(entered))
                    .as("first export cycle should enter the use case")
                    .isTrue();
            scheduler.runOnce();
        }

        assertThat(attempts).hasValue(1);
    }

    @Test
    void failedAttemptDoesNotKillSchedulerAndRetriesNextPoll() {
        AtomicInteger attempts = new AtomicInteger();
        var scheduler = scheduler(
                List.of(plan("one")), Map.of("one", alwaysDue()), () -> 0, command -> {
                    if (attempts.getAndIncrement() == 0) {
                        throw new IllegalStateException("transient");
                    }
                    return completed(command.profile());
                });

        scheduler.runOnce();
        scheduler.runOnce();

        assertThat(attempts).hasValue(2);
    }

    @Test
    void missingProgressBypassesCadenceForInitialExportWithoutCanonicalActivity() {
        AtomicInteger attempts = new AtomicInteger();
        ExportPlan plan = plan("one");
        var scheduler = scheduler(
                List.of(plan), Map.of("one", neverDue()), profile -> List.of(),
                () -> 0, command -> {
                    attempts.incrementAndGet();
                    return completed(command.profile());
                });

        scheduler.runOnce();

        assertThat(attempts).hasValue(1);
    }

    @Test
    void stalePlanProgressBypassesCadenceForDeterministicReEmission() {
        AtomicInteger attempts = new AtomicInteger();
        ExportPlan plan = plan("one");
        ExportProgress stale = progress(plan, "b".repeat(64));
        var scheduler = scheduler(
                List.of(plan), Map.of("one", neverDue()), profile -> List.of(stale),
                () -> 0, command -> {
                    attempts.incrementAndGet();
                    return completed(command.profile());
                });

        scheduler.runOnce();

        assertThat(attempts).hasValue(1);
    }

    @Test
    void matchingPlanProgressStillHonorsCadence() {
        AtomicInteger attempts = new AtomicInteger();
        ExportPlan plan = plan("one");
        ExportProgress current = progress(plan, plan.planHash());
        var scheduler = nudgedScheduler(
                List.of(plan), Map.of("one", neverDue()), profile -> List.of(current),
                artifacts -> changedRevision(artifacts, START.plusSeconds(1)),
                () -> 0, command -> {
                    attempts.incrementAndGet();
                    return completed(command.profile());
                }, ExportNudgePolicy.disabled(), ManualExecutor::new);
        scheduler.start();
        try {
            scheduler.runOnce();
            assertThat(attempts).hasValue(0);
        } finally {
            scheduler.stop();
        }
    }

    @ParameterizedTest
    @CsvSource({"false,false", "false,true", "true,false", "true,true"})
    void periodicPollCoversARevisionCommittedDuringThePreviousExport(boolean quiet, boolean nudges) {
        MutableClock clock = new MutableClock(START);
        ExportPlan plan = plan("one");
        long[] canonical = {1};
        List<ExportProgress> progress = new ArrayList<>();
        List<Long> snapshots = new ArrayList<>();
        CadenceSource cadence = quiet
                ? new QuietPeriodCadenceSource(Duration.ofSeconds(5), Duration.ofSeconds(30), clock)
                : new IntervalCadenceSource(Duration.ofSeconds(5), clock);
        ManualExecutor timer = new ManualExecutor();
        var scheduler = nudgedScheduler(List.of(plan), Map.of("one", cadence),
                profile -> List.copyOf(progress),
                artifacts -> List.of(new ArtifactRevision("one", canonical[0], START.plusSeconds(1))),
                () -> 0, command -> {
                    long snapshot = canonical[0];
                    snapshots.add(snapshot);
                    // A concurrent write is not in this slice; its event is deliberately absent.
                    if (snapshot == 1) {
                        canonical[0] = 2;
                        clock.advance(Duration.ofSeconds(10));
                    }
                    progress.clear();
                    progress.add(new ExportProgress("one", "one", snapshot, "c".repeat(64),
                            "slice-" + snapshot, plan.planHash(), clock.instant()));
                    return completed(command.profile());
                }, new ExportNudgePolicy(nudges, Duration.ofSeconds(1)), () -> timer);
        scheduler.start();
        try {
            scheduler.runOnce();
            assertThat(progress).singleElement().extracting(ExportProgress::lastRevision).isEqualTo(1L);
            clock.advance(Duration.ofSeconds(10));
            // No delayed hint is executed: periodic reconciliation owns correctness.
            scheduler.runOnce();
            clock.advance(Duration.ofSeconds(10));
            scheduler.runOnce();

            assertThat(snapshots).containsExactly(1L, 2L);
            assertThat(progress).singleElement().extracting(ExportProgress::lastRevision).isEqualTo(2L);
        } finally {
            scheduler.stop();
        }
    }

    @Test
    void oneCoveredArtifactCannotHideAnotherArtifactsRevisionLag() {
        String hash = "a".repeat(64);
        ExportPlan plan = new ExportPlan(1,
                new ExportProfile("one", ExportMode.COMPLETE, List.of("masks", "aggregate")),
                new ExportFormat("csv", "UTF-8", ";", "\"", "NULL"),
                List.of(new ExportArtifactSpec("masks", "masks.csv", List.of("id"), 1, hash, hash, hash),
                        new ExportArtifactSpec("aggregate", "aggregate.csv", List.of("id"), 1, hash, hash, hash)));
        List<ExportProgress> progress = List.of(
                new ExportProgress("one", "masks", 6, hash, "slice", plan.planHash(), START.plusSeconds(20)),
                new ExportProgress("one", "aggregate", 5, hash, "slice", plan.planHash(), START.plusSeconds(20)));
        AtomicInteger attempts = new AtomicInteger();
        var scheduler = nudgedScheduler(List.of(plan), Map.of("one", alwaysDue()), profile -> progress,
                artifacts -> artifacts.stream().map(name -> new ArtifactRevision(name, 6, START)).toList(),
                () -> 0, command -> { attempts.incrementAndGet(); return completed(command.profile()); },
                new ExportNudgePolicy(true, Duration.ofSeconds(1)), ManualExecutor::new);
        scheduler.start();
        try {
            scheduler.runOnce();
            assertThat(attempts).hasValue(1);
        } finally {
            scheduler.stop();
        }
    }

    @Test
    void startupNudgeSchedulesCheckThroughPolicyDelay() {
        ManualExecutor executor = new ManualExecutor();
        var scheduler = nudgedScheduler(
                List.of(plan("one")), Map.of("one", alwaysDue()),
                profile -> List.of(), artifacts -> nullRevision(artifacts),
                () -> 0, command -> completed(command.profile()),
                Duration.ofSeconds(7), () -> executor);

        scheduler.start();

        assertThat(executor.fixedDelayTasks).hasSize(1);
        assertThat(executor.delayedTasks).singleElement()
                .extracting(task -> task.delay())
                .isEqualTo(Duration.ofSeconds(7));
    }

    @Test
    void secondNudgeCoalescesWhileCheckIsAlreadyScheduled() {
        ManualExecutor executor = new ManualExecutor();
        var scheduler = nudgedScheduler(
                List.of(plan("one")), Map.of("one", alwaysDue()),
                profile -> List.of(), artifacts -> nullRevision(artifacts),
                () -> 0, command -> completed(command.profile()),
                Duration.ofSeconds(7), () -> executor);
        scheduler.start();

        scheduler.nudge();

        assertThat(executor.delayedTasks).hasSize(1);
    }

    @Test
    void disabledPolicyMakesNudgeNoop() {
        ManualExecutor executor = new ManualExecutor();
        var scheduler = nudgedScheduler(
                List.of(plan("one")), Map.of("one", alwaysDue()),
                profile -> List.of(), artifacts -> nullRevision(artifacts),
                () -> 0, command -> completed(command.profile()),
                ExportNudgePolicy.disabled(), () -> executor);

        scheduler.start();
        scheduler.nudge();

        assertThat(executor.fixedDelayTasks).hasSize(1);
        assertThat(executor.delayedTasks).isEmpty();
    }

    @Test
    void stopAndLateNudgeAreNoop() {
        ManualExecutor executor = new ManualExecutor();
        var scheduler = nudgedScheduler(
                List.of(plan("one")), Map.of("one", alwaysDue()),
                profile -> List.of(), artifacts -> nullRevision(artifacts),
                () -> 0, command -> completed(command.profile()),
                Duration.ofSeconds(7), () -> executor);
        scheduler.start();
        scheduler.stop();

        scheduler.nudge();

        assertThat(executor.delayedTasks).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void failedTimerStopStillStopsWorkersAndPreventsRestart(boolean workerFailure) throws Exception {
        var timer = mock(ScheduledExecutorService.class);
        var workers = mock(ExecutorService.class);
        when(timer.awaitTermination(anyLong(), any())).thenReturn(false);
        when(workers.awaitTermination(anyLong(), any())).thenReturn(!workerFailure);
        var scheduler = lifecycleScheduler(timer, workers);
        scheduler.start();
        try {
            var failure = org.assertj.core.api.Assertions.catchThrowable(scheduler::stop);
            assertThat(failure).isInstanceOf(IllegalStateException.class)
                    .hasMessage("Export workers did not terminate");
            assertThat(failure.getSuppressed()).hasSize(workerFailure ? 1 : 0);
            verify(timer).shutdownNow();
            verify(workers).shutdown();
            assertThat(scheduler.isRunning()).isFalse();
            assertThatThrownBy(scheduler::start).isInstanceOf(IllegalStateException.class)
                    .hasMessage("Previous export executors have not terminated");
        } finally {
            when(timer.awaitTermination(anyLong(), any())).thenReturn(true);
            when(workers.awaitTermination(anyLong(), any())).thenReturn(true);
            scheduler.stop();
        }
        scheduler.start();
        scheduler.stop();
    }

    @Test
    void stopEscalatesToCancellationAndCompletesWhenWorkersTerminate() throws Exception {
        var timer = mock(ScheduledExecutorService.class);
        var workers = mock(ExecutorService.class);
        when(timer.awaitTermination(anyLong(), any())).thenReturn(false, true);
        when(workers.awaitTermination(anyLong(), any())).thenReturn(true);
        var scheduler = lifecycleScheduler(timer, workers);
        scheduler.start();

        scheduler.stop();

        verify(timer).shutdownNow();
        verify(workers).shutdown();
        assertThat(scheduler.isRunning()).isFalse();
    }

    @Test
    void interruptedStopPreservesTheSignalAndStillStopsWorkers() throws Exception {
        var timer = mock(ScheduledExecutorService.class);
        var workers = mock(ExecutorService.class);
        when(timer.awaitTermination(anyLong(), any())).thenThrow(new InterruptedException("stop interrupted"));
        when(workers.awaitTermination(anyLong(), any())).thenReturn(true);
        var scheduler = lifecycleScheduler(timer, workers);
        scheduler.start();
        try {
            assertThatThrownBy(scheduler::stop).isInstanceOf(IllegalStateException.class)
                    .hasCauseInstanceOf(InterruptedException.class);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
            verify(timer).shutdownNow();
            verify(workers).shutdown();
        } finally {
            Thread.interrupted();
            doReturn(true).when(timer).awaitTermination(anyLong(), any());
            scheduler.stop();
        }
    }

    private DaemonExportScheduler lifecycleScheduler(ScheduledExecutorService timer, ExecutorService workers) {
        return new DaemonExportScheduler(List.of(plan("one")), Map.of("one", alwaysDue()),
                this::nullRevision, profile -> List.of(), () -> 0,
                command -> completed(command.profile()), Duration.ofHours(1), ExportNudgePolicy.disabled(),
                CanonicalDataAdmissionState.admittedCompatible(EffectiveTime.at(START)), () -> timer, () -> workers);
    }

    @Test
    void nudgeFlagDoesNotSurviveLifecycleRestart() {
        Queue<ManualExecutor> executors = new ArrayDeque<>();
        ManualExecutor first = new ManualExecutor();
        ManualExecutor second = new ManualExecutor();
        executors.add(first);
        executors.add(second);
        var scheduler = nudgedScheduler(
                List.of(plan("one")), Map.of("one", alwaysDue()),
                profile -> List.of(), artifacts -> nullRevision(artifacts),
                () -> 0, command -> completed(command.profile()),
                Duration.ofSeconds(7), executors::remove);

        scheduler.start();
        scheduler.stop();
        scheduler.start();
        second.runNextDelayed();
        scheduler.nudge();

        assertThat(first.delayedTasks).hasSize(1);
        assertThat(second.delayedTasks).hasSize(1);
    }

    @Test
    void pendingNotDueSchedulesFollowUpButIdleDoesNot() {
        ManualExecutor pendingExecutor = new ManualExecutor();
        ExportPlan plan = plan("one");
        var pendingScheduler = nudgedScheduler(
                List.of(plan), Map.of("one", neverDue()),
                profile -> List.of(progress(plan, plan.planHash())),
                artifacts -> changedRevision(artifacts, START.plusSeconds(1)),
                () -> 0, command -> completed(command.profile()),
                Duration.ofSeconds(7), () -> pendingExecutor);
        pendingScheduler.start();

        pendingExecutor.runNextDelayed();

        assertThat(pendingExecutor.delayedTasks).hasSize(1);

        ManualExecutor idleExecutor = new ManualExecutor();
        var idleScheduler = nudgedScheduler(
                List.of(plan), Map.of("one", neverDue()),
                profile -> List.of(progress(plan, plan.planHash())),
                artifacts -> nullRevision(artifacts),
                () -> 0, command -> completed(command.profile()),
                Duration.ofSeconds(7), () -> idleExecutor);
        idleScheduler.start();

        idleExecutor.runNextDelayed();

        assertThat(idleExecutor.delayedTasks).isEmpty();
    }

    @Test
    void attemptedProfileAndIdleCoveredProfileDoNotCreateFollowUpLoop() {
        ManualExecutor executor = new ManualExecutor();
        ExportPlan active = plan("active");
        ExportPlan idle = plan("idle");
        AtomicInteger attempts = new AtomicInteger();
        var scheduler = nudgedScheduler(
                List.of(active, idle),
                Map.of("active", alwaysDue(), "idle", neverDue()),
                profile -> profile.equals("active")
                        ? List.of()
                        : List.of(progress(idle, idle.planHash())),
                artifacts -> nullRevision(artifacts),
                () -> 0, command -> {
                    attempts.incrementAndGet();
                    return completed(command.profile());
                },
                Duration.ofSeconds(7), () -> executor);
        scheduler.start();

        executor.runNextDelayed();

        assertThat(attempts).hasValue(1);
        assertThat(executor.delayedTasks).isEmpty();
    }

    @Test
    void busyNudgedCheckSchedulesFollowUp() throws Exception {
        ManualExecutor executor = new ManualExecutor();
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger attempts = new AtomicInteger();
        var scheduler = nudgedScheduler(
                List.of(plan("one")), Map.of("one", alwaysDue()),
                profile -> List.of(), artifacts -> nullRevision(artifacts),
                () -> 0, command -> {
                    attempts.incrementAndGet();
                    entered.countDown();
                    AsyncTestSupport.awaitOrFail(release, "release of blocked nudged export check");
                    return completed(command.profile());
                },
                Duration.ofSeconds(7), () -> executor);
        scheduler.start();

        try (var first = AsyncTestSupport.startWorker(
                "daemon-export-nudge", scheduler::runOnce, release::countDown)) {
            assertThat(AsyncTestSupport.await(entered))
                    .as("periodic export should enter before the nudged check")
                    .isTrue();
            executor.runNextDelayed();
        }

        assertThat(attempts).hasValue(1);
        assertThat(executor.delayedTasks).hasSize(1);
    }

    @Test
    void failedNudgedCheckDoesNotScheduleFollowUp() {
        ManualExecutor executor = new ManualExecutor();
        AtomicInteger attempts = new AtomicInteger();
        var scheduler = nudgedScheduler(
                List.of(plan("one")), Map.of("one", alwaysDue()),
                profile -> List.of(), artifacts -> nullRevision(artifacts),
                () -> 0, command -> {
                    attempts.incrementAndGet();
                    throw new IllegalStateException("transient");
                },
                Duration.ofSeconds(7), () -> executor);
        scheduler.start();

        executor.runNextDelayed();

        assertThat(attempts).hasValue(1);
        assertThat(executor.delayedTasks).isEmpty();
    }

    @Test
    void quietPeriodMaxCapFiresThroughFollowUpChecks() {
        MutableClock clock = new MutableClock(START);
        Duration quietPeriod = Duration.ofSeconds(5);
        ExportPlan plan = plan("one");
        ManualExecutor executor = new ManualExecutor();
        AtomicInteger attempts = new AtomicInteger();
        var scheduler = nudgedScheduler(
                List.of(plan),
                Map.of("one", new QuietPeriodCadenceSource(quietPeriod, Duration.ofSeconds(15), clock)),
                profile -> List.of(progress(plan, plan.planHash(), START.minusSeconds(1))),
                artifacts -> artifacts.stream()
                        .map(name -> new ArtifactRevision(name, 1, clock.instant()))
                        .toList(),
                () -> 0, command -> {
                    attempts.incrementAndGet();
                    return completed(command.profile());
                },
                quietPeriod, () -> executor);
        scheduler.start();

        executor.runNextDelayed();
        clock.advance(quietPeriod);
        executor.runNextDelayed();
        clock.advance(quietPeriod);
        executor.runNextDelayed();
        clock.advance(quietPeriod);
        executor.runNextDelayed();

        assertThat(attempts).hasValue(1);
        assertThat(executor.delayedTasks).isEmpty();
    }

    private DaemonExportScheduler scheduler(
            List<ExportPlan> plans,
            Map<String, CadenceSource> cadences,
            com.iocextractor.application.port.in.export.RecoverExportUseCase recovery,
            com.iocextractor.application.port.in.export.ExportArtifactsUseCase exporter) {
        return scheduler(plans, cadences, profile -> List.of(), recovery, exporter);
    }

    private DaemonExportScheduler scheduler(
            List<ExportPlan> plans,
            Map<String, CadenceSource> cadences,
            ExportProgressStore progressStore,
            com.iocextractor.application.port.in.export.RecoverExportUseCase recovery,
            com.iocextractor.application.port.in.export.ExportArtifactsUseCase exporter) {
        var scheduler = new DaemonExportScheduler(
                plans, cadences, artifacts -> nullRevision(artifacts),
                progressStore, recovery, exporter, Duration.ofHours(1), ExportNudgePolicy.disabled(),
                CanonicalDataAdmissionState.admittedCompatible(EffectiveTime.at(START)),
                ManualExecutor::new, ManualExecutor::new);
        scheduler.start();
        return scheduler;
    }

    private DaemonExportScheduler nudgedScheduler(
            List<ExportPlan> plans,
            Map<String, CadenceSource> cadences,
            ExportProgressStore progressStore,
            ArtifactRevisionReader revisionReader,
            com.iocextractor.application.port.in.export.RecoverExportUseCase recovery,
            com.iocextractor.application.port.in.export.ExportArtifactsUseCase exporter,
            Duration delay,
            Supplier<ScheduledExecutorService> executorFactory) {
        return nudgedScheduler(plans, cadences, progressStore, revisionReader, recovery, exporter,
                new ExportNudgePolicy(true, delay), executorFactory);
    }

    private DaemonExportScheduler nudgedScheduler(
            List<ExportPlan> plans,
            Map<String, CadenceSource> cadences,
            ExportProgressStore progressStore,
            ArtifactRevisionReader revisionReader,
            com.iocextractor.application.port.in.export.RecoverExportUseCase recovery,
            com.iocextractor.application.port.in.export.ExportArtifactsUseCase exporter,
            ExportNudgePolicy nudgePolicy,
            Supplier<ScheduledExecutorService> executorFactory) {
        return new DaemonExportScheduler(
                plans, cadences, revisionReader, progressStore, recovery, exporter,
                Duration.ofHours(1), nudgePolicy,
                CanonicalDataAdmissionState.admittedCompatible(EffectiveTime.at(START)),
                executorFactory, ManualExecutor::new);
    }

    private List<ArtifactRevision> nullRevision(List<String> artifacts) {
        return artifacts.stream()
                .map(name -> new ArtifactRevision(name, 0, null))
                .toList();
    }

    private List<ArtifactRevision> changedRevision(List<String> artifacts, Instant changedAt) {
        return artifacts.stream()
                .map(name -> new ArtifactRevision(name, 1, changedAt))
                .toList();
    }

    private ExportPlan plan(String profile) {
        String hash = "a".repeat(64);
        return new ExportPlan(1,
                new ExportProfile(profile, ExportMode.COMPLETE, List.of(profile)),
                new ExportFormat("csv", "UTF-8", ";", "\"", "NULL"),
                List.of(new ExportArtifactSpec(
                        profile, profile + ".csv", List.of("id"), 1, hash, hash, hash)));
    }

    private CadenceSource alwaysDue() {
        return new CadenceSource() {
            @Override
            public boolean isDue(Instant lastActivity, Instant lastCheckpoint) {
                return true;
            }

            @Override
            public void completed() {
            }
        };
    }

    private CadenceSource neverDue() {
        return new CadenceSource() {
            @Override
            public boolean isDue(Instant lastActivity, Instant lastCheckpoint) {
                return false;
            }

            @Override
            public void completed() {
            }
        };
    }

    private ExportProgress progress(ExportPlan plan, String planHash) {
        return progress(plan, planHash, START);
    }

    private ExportProgress progress(ExportPlan plan, String planHash, Instant updatedAt) {
        String artifact = plan.artifacts().getFirst().artifactName();
        return new ExportProgress(
                plan.profile().name(), artifact, 0, "c".repeat(64), "slice-1", planHash, updatedAt);
    }

    private ExportArtifactsResult completed(String profile) {
        return new ExportArtifactsResult(
                "run-1", profile, ExportRunStatus.COMPLETED, "slice-1");
    }

    private static final class ManualExecutor implements ScheduledExecutorService {
        private final Queue<ScheduledTask> delayedTasks = new ArrayDeque<>();
        private final List<Runnable> fixedDelayTasks = new ArrayList<>();
        private boolean shutdown;

        void runNextDelayed() {
            ScheduledTask task = delayedTasks.remove();
            task.command.run();
        }

        @Override
        public ScheduledFuture<?> schedule(Runnable command, long delay, TimeUnit unit) {
            if (shutdown) {
                throw new RejectedExecutionException("executor is stopped");
            }
            ScheduledTask task = new ScheduledTask(command, Duration.ofMillis(unit.toMillis(delay)));
            delayedTasks.add(task);
            return task;
        }

        @Override
        public <V> ScheduledFuture<V> schedule(Callable<V> callable, long delay, TimeUnit unit) {
            throw new UnsupportedOperationException("callable scheduling is not used");
        }

        @Override
        public ScheduledFuture<?> scheduleAtFixedRate(Runnable command,
                                                      long initialDelay,
                                                      long period,
                                                      TimeUnit unit) {
            throw new UnsupportedOperationException("fixed-rate scheduling is not used");
        }

        @Override
        public ScheduledFuture<?> scheduleWithFixedDelay(Runnable command,
                                                         long initialDelay,
                                                         long delay,
                                                         TimeUnit unit) {
            if (shutdown) {
                throw new RejectedExecutionException("executor is stopped");
            }
            fixedDelayTasks.add(command);
            return new ScheduledTask(command, Duration.ofMillis(unit.toMillis(initialDelay)));
        }

        @Override
        public void shutdown() {
            shutdown = true;
        }

        @Override
        public List<Runnable> shutdownNow() {
            shutdown = true;
            return List.of();
        }

        @Override
        public boolean isShutdown() {
            return shutdown;
        }

        @Override
        public boolean isTerminated() {
            return shutdown;
        }

        @Override
        public boolean awaitTermination(long timeout, TimeUnit unit) {
            return true;
        }

        @Override
        public void execute(Runnable command) {
            command.run();
        }

        @Override
        public Future<?> submit(Runnable task) {
            throw new UnsupportedOperationException("submit is not used");
        }

        @Override
        public <T> Future<T> submit(Callable<T> task) {
            throw new UnsupportedOperationException("submit is not used");
        }

        @Override
        public <T> Future<T> submit(Runnable task, T result) {
            throw new UnsupportedOperationException("submit is not used");
        }

        @Override
        public <T> List<Future<T>> invokeAll(Collection<? extends Callable<T>> tasks) {
            throw new UnsupportedOperationException("invokeAll is not used");
        }

        @Override
        public <T> List<Future<T>> invokeAll(Collection<? extends Callable<T>> tasks,
                                             long timeout,
                                             TimeUnit unit) {
            throw new UnsupportedOperationException("invokeAll is not used");
        }

        @Override
        public <T> T invokeAny(Collection<? extends Callable<T>> tasks) {
            throw new UnsupportedOperationException("invokeAny is not used");
        }

        @Override
        public <T> T invokeAny(Collection<? extends Callable<T>> tasks, long timeout, TimeUnit unit) {
            throw new UnsupportedOperationException("invokeAny is not used");
        }
    }

    private record ScheduledTask(Runnable command, Duration delay) implements ScheduledFuture<Object> {

        @Override
        public long getDelay(TimeUnit unit) {
            return unit.convert(delay);
        }

        @Override
        public int compareTo(Delayed other) {
            return Long.compare(getDelay(TimeUnit.MILLISECONDS), other.getDelay(TimeUnit.MILLISECONDS));
        }

        @Override
        public boolean cancel(boolean mayInterruptIfRunning) {
            return false;
        }

        @Override
        public boolean isCancelled() {
            return false;
        }

        @Override
        public boolean isDone() {
            return false;
        }

        @Override
        public Object get() throws InterruptedException, ExecutionException {
            return null;
        }

        @Override
        public Object get(long timeout, TimeUnit unit)
                throws InterruptedException, ExecutionException, TimeoutException {
            return null;
        }
    }

    private static final class MutableClock extends Clock {
        private Instant now;

        private MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
