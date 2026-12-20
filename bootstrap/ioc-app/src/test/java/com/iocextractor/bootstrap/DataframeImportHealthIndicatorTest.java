package com.iocextractor.bootstrap;

import com.iocextractor.application.dataframeimport.DataframeImportSourceReadinessCoordinator;
import com.iocextractor.application.dataframeimport.ImportStatusUnavailableException;
import com.iocextractor.application.dataframeimport.model.ImportDeliverySequence;
import com.iocextractor.application.dataframeimport.model.ImportDeliveryState;
import com.iocextractor.application.dataframeimport.model.ImportDeliveryStatus;
import com.iocextractor.application.dataframeimport.model.ImportSourceId;
import com.iocextractor.application.dataframeimport.model.ImportSourceReadiness;
import com.iocextractor.application.dataframeimport.model.ImportSourceReadinessPhase;
import com.iocextractor.application.dataframeimport.model.ImportSourceReadinessStatus;
import com.iocextractor.platform.concurrent.KeyedSerialExecutor;
import com.iocextractor.platform.concurrent.KeyedSerialExecutorSnapshot;
import com.iocextractor.platform.concurrent.KeyedWorkSnapshot;
import com.iocextractor.platform.concurrent.WorkAdmission;
import com.iocextractor.platform.concurrent.WorkKey;
import org.junit.jupiter.api.Test;
import org.springframework.boot.health.contributor.Status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class DataframeImportHealthIndicatorTest {

    @Test
    void exposesOnlyAggregateValueFreeRuntimeFacts() {
        DataframeImportRuntimeState state = new DataframeImportRuntimeState();
        state.recovering(Instant.parse("2026-08-24T12:00:00Z"));
        state.running(Instant.parse("2026-08-24T12:00:01Z"));
        var status = new ImportDeliveryStatus(
                Map.of(ImportDeliveryState.FINALIZING, 2L),
                Optional.of(new ImportDeliverySequence(41)),
                Optional.of(ImportDeliveryState.FINALIZING),
                Optional.of(Duration.ofSeconds(9)), 0,
                Optional.empty(), Optional.empty(), true);
        var indicator = new DataframeImportHealthIndicator(
                () -> status, state, executorSnapshot(3, true));

        var health = indicator.health();

        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).containsOnlyKeys(
                "phase", "recoveryComplete", "nonterminal", "queuedWork",
                "runningLanes", "headSequence", "headState", "headAgeSeconds");
        assertThat(health.getDetails())
                .containsEntry("nonterminal", 2L)
                .containsEntry("queuedWork", 3)
                .containsEntry("runningLanes", 1L)
                .containsEntry("headSequence", 41L)
                .containsEntry("headState", "FINALIZING")
                .containsEntry("headAgeSeconds", 9L);
        assertThat(health.getDetails().toString())
                .doesNotContain("filename", "path", "digest", "candidate", "contract");
    }

    @Test
    void consistencyFailureIsDownAndPublishesOnlyStableCode() {
        DataframeImportRuntimeState state = new DataframeImportRuntimeState();
        state.recovering(Instant.parse("2026-08-24T12:00:00Z"));
        state.failed(Instant.parse("2026-08-24T12:00:01Z"), "IMPORT.CONSISTENCY_FAILED");
        var indicator = new DataframeImportHealthIndicator(
                () -> new ImportDeliveryStatus(
                        Map.of(), Optional.empty(), Optional.empty(), Optional.empty(),
                        0, Optional.empty(), Optional.empty(), false),
                state, executorSnapshot(0, false));

        var health = indicator.health();

        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        assertThat(health.getDetails())
                .containsEntry("phase", "FAILED")
                .containsEntry("recoveryComplete", false)
                .containsEntry("code", "IMPORT.CONSISTENCY_FAILED");
    }

    @Test
    void retryingHeadIsDegradedAndExposesOnlyBoundedRetryFacts() {
        DataframeImportRuntimeState state = new DataframeImportRuntimeState();
        state.recovering(Instant.parse("2026-08-24T12:00:00Z"));
        state.running(Instant.parse("2026-08-24T12:00:01Z"));
        var status = new ImportDeliveryStatus(
                Map.of(ImportDeliveryState.STAGING, 1L),
                Optional.of(new ImportDeliverySequence(7)),
                Optional.of(ImportDeliveryState.STAGING),
                Optional.of(Duration.ofMinutes(2)), 2,
                Optional.of(Duration.ofSeconds(4)),
                Optional.of("IMPORT.PROCESSING_FAILED"), true);

        var health = new DataframeImportHealthIndicator(
                () -> status, state, executorSnapshot(0, false)).health();

        assertThat(health.getStatus().getCode()).isEqualTo("DEGRADED");
        assertThat(health.getDetails())
                .containsEntry("headRetryCount", 2)
                .containsEntry("headRetryDelaySeconds", 4L)
                .containsEntry("code", "IMPORT.PROCESSING_FAILED");
    }

    @Test
    void incompatibleSourceIsDownWithAggregateValueFreeReadiness() {
        DataframeImportRuntimeState state = new DataframeImportRuntimeState();
        state.running(Instant.parse("2026-08-24T12:00:01Z"));
        ImportSourceId sourceId = new ImportSourceId("smb-source");
        var readiness = new DataframeImportSourceReadinessCoordinator(ignored ->
                new ImportSourceReadiness(sourceId,
                        ImportSourceReadinessPhase.NAMESPACE,
                        ImportSourceReadinessStatus.INCOMPATIBLE,
                        "IMPORT.SOURCE_NAMESPACE_INCOMPATIBLE", false));
        assertThat(readiness.ready(sourceId)).isFalse();

        var health = new DataframeImportHealthIndicator(
                () -> new ImportDeliveryStatus(
                        Map.of(), Optional.empty(), Optional.empty(), Optional.empty(),
                        0, Optional.empty(), Optional.empty(), true),
                state, executorSnapshot(0, false), readiness).health();

        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        assertThat(health.getDetails())
                .containsEntry("readySources", 0L)
                .containsEntry("transientSources", 0L)
                .containsEntry("incompatibleSources", 1L)
                .containsEntry("code", "IMPORT.SOURCE_NAMESPACE_INCOMPATIBLE");
        assertThat(health.getDetails().toString())
                .doesNotContain("smb-source", "path", "endpoint", "credential");
    }

    @Test
    void unreadableStatusTakesPrecedenceOverSourceAndRuntimeFailures() {
        var runtime = new DataframeImportRuntimeState();
        runtime.failed(Instant.EPOCH, "IMPORT.CONSISTENCY_FAILED");
        var incompatible = new ImportSourceId("incompatible");
        var readiness = new DataframeImportSourceReadinessCoordinator(ImportSourceReadiness::namespaceIncompatible);
        readiness.ready(incompatible);
        var indicator = new DataframeImportHealthIndicator(() -> {
            throw new ImportStatusUnavailableException(ImportStatusUnavailableException.Reason.ACCESS);
        }, runtime, executorSnapshot(1, true), readiness);

        var health = indicator.health();

        assertThat(health.getStatus()).isEqualTo(Status.OUT_OF_SERVICE);
        assertThat(health.getDetails()).containsOnly(Map.entry("code", "IMPORT.STATUS_UNAVAILABLE"));
    }

    @Test
    void phaseAndSourcePrioritySurviveSuccessfulReads() {
        var runtime = new DataframeImportRuntimeState();
        var transientSource = new ImportSourceId("transient");
        var readiness = new DataframeImportSourceReadinessCoordinator(id -> id.equals(transientSource)
                ? ImportSourceReadiness.capabilityFailed(id, ImportSourceReadinessPhase.NAMESPACE, true)
                : ImportSourceReadiness.namespaceIncompatible(id));
        var indicator = new DataframeImportHealthIndicator(() -> new ImportDeliveryStatus(
                Map.of(ImportDeliveryState.CLAIMING, 1L), Optional.of(new ImportDeliverySequence(3)),
                Optional.of(ImportDeliveryState.CLAIMING), Optional.of(Duration.ZERO), 0,
                Optional.empty(), Optional.of("IMPORT.CLAIM_FAILED"), runtime.recoveryComplete()),
                runtime, executorSnapshot(0, false), readiness);

        assertThat(indicator.health().getStatus().getCode()).isEqualTo("DEGRADED");
        runtime.recovering(Instant.EPOCH);
        assertThat(indicator.health().getDetails()).containsEntry("recoveryComplete", false);
        runtime.running(Instant.EPOCH);
        assertThat(indicator.health().getStatus()).isEqualTo(Status.UP);
        assertThat(indicator.health().getDetails()).containsEntry("recoveryComplete", true)
                .containsEntry("code", "IMPORT.CLAIM_FAILED");
        runtime.degraded("IMPORT.PROCESSING_FAILED");
        assertThat(indicator.health().getStatus().getCode()).isEqualTo("DEGRADED");
        assertThat(indicator.health().getDetails()).containsEntry("code", "IMPORT.PROCESSING_FAILED");
        runtime.stopped(Instant.EPOCH);
        assertThat(indicator.health().getStatus().getCode()).isEqualTo("DEGRADED");
        runtime.failed(Instant.EPOCH, "IMPORT.CONSISTENCY_FAILED");
        assertThat(indicator.health().getStatus()).isEqualTo(Status.DOWN);
        readiness.ready(transientSource);
        assertThat(indicator.health().getStatus().getCode()).isEqualTo("DEGRADED");
        readiness.ready(new ImportSourceId("incompatible"));
        assertThat(indicator.health().getStatus()).isEqualTo(Status.DOWN);
        assertThat(indicator.health().getDetails()).containsEntry("code", "IMPORT.SOURCE_CAPABILITY_FAILED")
                .containsEntry("incompatibleSources", 1L).containsEntry("transientSources", 1L);
    }

    private KeyedSerialExecutor executorSnapshot(int queued, boolean running) {
        KeyedSerialExecutorSnapshot snapshot = new KeyedSerialExecutorSnapshot(List.of(
                new KeyedWorkSnapshot(new WorkKey("import-global"), queued, running, Duration.ZERO)));
        return new KeyedSerialExecutor() {
            @Override
            public WorkAdmission submit(WorkKey key, Runnable work) {
                throw new UnsupportedOperationException();
            }

            @Override
            public KeyedSerialExecutorSnapshot snapshot() {
                return snapshot;
            }

            @Override
            public void shutdown() {
            }

            @Override
            public boolean awaitTermination(Duration timeout) {
                return true;
            }

            @Override
            public void close() {
            }
        };
    }
}
