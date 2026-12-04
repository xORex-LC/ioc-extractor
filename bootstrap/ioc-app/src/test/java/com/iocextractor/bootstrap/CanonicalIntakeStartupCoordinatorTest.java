package com.iocextractor.bootstrap;

import com.iocextractor.adapter.in.ingest.IngestionLifecycleState;
import com.iocextractor.adapter.in.ingest.IngestionStartupObserver;
import com.iocextractor.adapter.in.ingest.DurableDocumentDispatcher;
import com.iocextractor.application.artifact.IngestRun;
import com.iocextractor.application.artifact.IngestRunRecoveryService;
import com.iocextractor.application.artifact.lifecycle.EffectiveTime;
import com.iocextractor.application.artifact.lifecycle.LifecycleActivationState;
import com.iocextractor.application.artifact.lifecycle.LifecycleAdmissionResult;
import com.iocextractor.application.port.in.dataframeimport.RecoverDataframeImportsResult;
import com.iocextractor.application.port.out.artifact.RunLedger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.Lifecycle;
import org.springframework.core.Ordered;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

class CanonicalIntakeStartupCoordinatorTest {

    private static final Instant NOW = Instant.parse("2026-08-24T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Test
    void opensOrdinaryIntakeOnlyAfterBothRecoveryDomainsAndImportRuntimeStart() {
        List<String> events = new ArrayList<>();
        RecordingLifecycle intake = new RecordingLifecycle(events);
        RecordingImportRuntime imports = new RecordingImportRuntime(events, false);
        IngestionLifecycleState state = new IngestionLifecycleState();
        CanonicalIntakeStartupCoordinator coordinator = coordinator(events, intake, imports, state);

        coordinator.run(null);

        assertThat(coordinator.getOrder()).isEqualTo(Ordered.HIGHEST_PRECEDENCE);
        assertThat(events).containsExactly(
                "recovery-started", "ordinary-run-recovery", "ordinary-source-recovery",
                "lifecycle-admission", "import-recovery", "import-start",
                "intake-start", "recovery-completed");
        assertThat(intake.isRunning()).isTrue();
        assertThat(state.snapshot().phase()).isEqualTo(IngestionLifecycleState.Phase.RUNNING);
    }

    @Test
    void importRecoveryFailureClosesBothRuntimesAndLeavesIntakeStopped() {
        List<String> events = new ArrayList<>();
        RecordingLifecycle intake = new RecordingLifecycle(events);
        RecordingImportRuntime imports = new RecordingImportRuntime(events, true);
        IngestionLifecycleState state = new IngestionLifecycleState();
        CanonicalIntakeStartupCoordinator coordinator = coordinator(events, intake, imports, state);

        assertThatThrownBy(() -> coordinator.run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("import recovery failed");

        assertThat(events).containsExactly(
                "recovery-started", "ordinary-run-recovery", "ordinary-source-recovery",
                "lifecycle-admission", "import-recovery", "intake-stop",
                "import-close", "recovery-failed");
        assertThat(intake.isRunning()).isFalse();
        assertThat(state.snapshot().phase()).isEqualTo(IngestionLifecycleState.Phase.FAILED);
    }

    @Test
    void importStartFailureRemainsPrimaryWhenRuntimeCleanupAlsoFails() {
        List<String> events = new ArrayList<>();
        RecordingLifecycle intake = new RecordingLifecycle(events);
        RecordingImportRuntime imports = new RecordingImportRuntime(events, false, true, true);
        IngestionLifecycleState state = new IngestionLifecycleState();
        CanonicalIntakeStartupCoordinator coordinator = coordinator(events, intake, imports, state);

        assertThatThrownBy(() -> coordinator.run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("import start failed")
                .satisfies(failure -> assertThat(failure.getSuppressed())
                        .extracting(Throwable::getMessage)
                        .containsExactly("import close failed"));

        assertThat(events).containsExactly(
                "recovery-started", "ordinary-run-recovery", "ordinary-source-recovery",
                "lifecycle-admission", "import-recovery", "import-start", "intake-stop",
                "import-close", "recovery-failed");
        assertThat(intake.isRunning()).isFalse();
        assertThat(state.snapshot().phase()).isEqualTo(IngestionLifecycleState.Phase.FAILED);
    }

    @Test
    void documentStartupFailureStopsEveryIntakeAndPreservesCleanupFailure() {
        List<String> events = new ArrayList<>();
        var intake = new RecordingLifecycle(events);
        var imports = new RecordingImportRuntime(events, false);
        var state = new IngestionLifecycleState();
        var documents = mock(DurableDocumentDispatcher.class);
        doThrow(new IllegalStateException("document start failed")).when(documents).start();
        doThrow(new IllegalStateException("document close failed")).when(documents).close();
        var coordinator = coordinator(events, intake, imports, state).withDocuments(documents);

        assertThatThrownBy(() -> coordinator.run(null)).hasMessage("document start failed")
                .satisfies(failure -> assertThat(failure.getSuppressed()).extracting(Throwable::getMessage)
                        .containsExactly("document close failed"));

        verify(documents).close();
        assertThat(events).endsWith("intake-stop", "import-close", "recovery-failed");
        assertThat(intake.isRunning()).isFalse();
        assertThat(state.snapshot().phase()).isEqualTo(IngestionLifecycleState.Phase.FAILED);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @org.junit.jupiter.api.Timeout(15)
    void startupPausesWithIntakeClosedAndResumesWithOrWithoutHint(boolean deliverHint) throws InterruptedException {
        var events = new java.util.concurrent.CopyOnWriteArrayList<String>();
        var intake = new RecordingLifecycle(events);
        var admitted = new AtomicBoolean();
        var recovered = new CountDownLatch(1);
        var state = new IngestionLifecycleState();
        var observer = mock(IngestionStartupObserver.class);
        org.mockito.Mockito.doAnswer(invocation -> {
            recovered.countDown();
            return null;
        }).when(observer).recoveryCompleted(NOW, NOW, 0, 0);
        var runner = new CanonicalIntakeStartupCoordinator(
                new IngestRunRecoveryService(new EmptyRunLedger(events),
                        ignored -> { throw new AssertionError("no projection expected"); }, ignored -> { }),
                () -> List.of(),
                () -> {
                    if (!admitted.get()) {
                        throw new com.iocextractor.application.artifact.lifecycle.LifecycleTimeDeferredException("waiting");
                    }
                    return new LifecycleAdmissionResult(LifecycleActivationState.ACTIVE, EffectiveTime.at(NOW), 0, 0);
                }, intake, null, state, observer, CLOCK);
        try (runner) {
            runner.run(null);
            assertThat(intake.isRunning()).isFalse();
            assertThat(state.snapshot().phase()).isEqualTo(IngestionLifecycleState.Phase.RECOVERING);
            admitted.set(true);
            if (deliverHint) {
                runner.nudge();
            }
            assertThat(recovered.await(10, TimeUnit.SECONDS)).isTrue();
            assertThat(intake.isRunning()).isTrue();
            assertThat(state.snapshot().phase()).isEqualTo(IngestionLifecycleState.Phase.RUNNING);
        }
    }

    @Test
    void prematurelyOpenedIntakeIsClosedBeforeAnyRecoveryRuns() {
        List<String> events = new ArrayList<>();
        var intake = new RecordingLifecycle(events);
        intake.start();
        events.clear();
        var state = new IngestionLifecycleState();
        var coordinator = coordinator(events, intake, null, state);

        assertThatThrownBy(() -> coordinator.run(null))
                .hasMessage("Ingestion intake must remain stopped until startup recovery");

        assertThat(events).containsExactly("recovery-started", "intake-stop", "recovery-failed");
        assertThat(intake.isRunning()).isFalse();
        assertThat(state.snapshot().phase()).isEqualTo(IngestionLifecycleState.Phase.FAILED);
    }

    private CanonicalIntakeStartupCoordinator coordinator(
            List<String> events,
            Lifecycle intake,
            DataframeImportRuntimeLifecycle imports,
            IngestionLifecycleState state) {
        IngestRunRecoveryService ordinaryRuns = new IngestRunRecoveryService(
                new EmptyRunLedger(events),
                ignored -> {
                    throw new AssertionError("no projection expected");
                },
                ignored -> {
                });
        return new CanonicalIntakeStartupCoordinator(
                ordinaryRuns,
                () -> {
                    events.add("ordinary-source-recovery");
                    return List.of();
                },
                () -> {
                    events.add("lifecycle-admission");
                    return new LifecycleAdmissionResult(
                            LifecycleActivationState.DISABLED_COMPATIBLE,
                            EffectiveTime.at(NOW), 0, 0);
                },
                intake,
                imports,
                state,
                new RecordingObserver(events),
                CLOCK);
    }

    private static final class RecordingImportRuntime implements DataframeImportRuntimeLifecycle {
        private final List<String> events;
        private final boolean failRecovery;
        private final boolean failStart;
        private final boolean failClose;

        private RecordingImportRuntime(List<String> events, boolean failRecovery) {
            this(events, failRecovery, false, false);
        }

        private RecordingImportRuntime(List<String> events, boolean failRecovery,
                                       boolean failStart, boolean failClose) {
            this.events = events;
            this.failRecovery = failRecovery;
            this.failStart = failStart;
            this.failClose = failClose;
        }

        @Override
        public RecoverDataframeImportsResult recoverBeforeIntake() {
            events.add("import-recovery");
            if (failRecovery) {
                throw new IllegalStateException("import recovery failed");
            }
            return new RecoverDataframeImportsResult(0, 0, 0);
        }

        @Override
        public void start() {
            events.add("import-start");
            if (failStart) {
                throw new IllegalStateException("import start failed");
            }
        }

        @Override
        public boolean recoveryComplete() {
            return !failRecovery;
        }

        @Override
        public void close() {
            events.add("import-close");
            if (failClose) {
                throw new IllegalStateException("import close failed");
            }
        }
    }

    private static final class RecordingLifecycle implements Lifecycle {
        private final List<String> events;
        private boolean running;

        private RecordingLifecycle(List<String> events) {
            this.events = events;
        }

        @Override
        public void start() {
            events.add("intake-start");
            running = true;
        }

        @Override
        public void stop() {
            events.add("intake-stop");
            running = false;
        }

        @Override
        public boolean isRunning() {
            return running;
        }
    }

    private static final class RecordingObserver implements IngestionStartupObserver {
        private final List<String> events;

        private RecordingObserver(List<String> events) {
            this.events = events;
        }

        @Override
        public void recoveryStarted(Instant startedAt) {
            events.add("recovery-started");
        }

        @Override
        public void recoveryCompleted(Instant startedAt, Instant completedAt,
                                      int recoveredRuns, int recoveredSources) {
            events.add("recovery-completed");
        }

        @Override
        public void recoveryFailed(Instant startedAt, Instant failedAt, RuntimeException failure) {
            events.add("recovery-failed");
        }
    }

    private static final class EmptyRunLedger implements RunLedger {
        private final List<String> events;

        private EmptyRunLedger(List<String> events) {
            this.events = events;
        }

        @Override
        public IngestRun startIngest(String sourceKey, List<String> artifacts) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void markDbCommitted(String runId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void markProjectionCompleted(String runId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void markCompleted(String runId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void markFailed(String runId, String reason) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<IngestRun> findIncompleteIngestRuns() {
            events.add("ordinary-run-recovery");
            return List.of();
        }
    }
}
