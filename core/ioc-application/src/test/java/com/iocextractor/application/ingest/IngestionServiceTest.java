package com.iocextractor.application.ingest;

import com.iocextractor.application.artifact.CanonicalArtifactsChanged;

import com.iocextractor.application.port.in.ingest.IngestSourceCommand;
import com.iocextractor.application.port.in.ingest.IngestionRejectionResult;
import com.iocextractor.application.port.in.ingest.IngestSourceResult;
import com.iocextractor.application.artifact.IngestRun;
import com.iocextractor.application.artifact.IngestRunStatus;
import com.iocextractor.application.port.out.artifact.ArtifactProjection;
import com.iocextractor.application.port.out.artifact.ArtifactProjectionCommand;
import com.iocextractor.application.port.out.artifact.ArtifactProjectionResult;
import com.iocextractor.application.port.out.artifact.RunLedger;
import com.iocextractor.application.port.out.artifact.ArtifactPreparer;
import com.iocextractor.application.port.out.artifact.CanonicalArtifactRepository;
import com.iocextractor.application.artifact.ArtifactIdSequence;
import com.iocextractor.application.artifact.ArtifactIdStrategy;
import com.iocextractor.application.artifact.ArtifactRow;
import com.iocextractor.application.artifact.ArtifactWritePlan;
import com.iocextractor.application.artifact.CanonicalArtifact;
import com.iocextractor.application.artifact.CanonicalWriteResult;
import com.iocextractor.application.artifact.PreparedArtifactRow;
import com.iocextractor.application.artifact.lifecycle.ObservationId;
import com.iocextractor.application.artifact.lifecycle.ConfirmationReceiptReplayCommand;
import com.iocextractor.application.artifact.lifecycle.ConfirmationReceiptReplayResult;
import com.iocextractor.application.artifact.lifecycle.EffectiveTime;
import com.iocextractor.application.artifact.lifecycle.LifecycleWriteResult;
import com.iocextractor.application.artifact.lifecycle.ProjectionGeneration;
import com.iocextractor.platform.diagnostics.result.FailurePolicy;
import com.iocextractor.platform.diagnostics.result.Result;
import com.iocextractor.processing.model.ClassifiedIndicator;
import com.iocextractor.application.observability.NoopPipelineDecisionTracer;
import com.iocextractor.application.port.out.ingest.IngestionLedger;
import com.iocextractor.application.port.out.ingest.SourceLifecycle;
import com.iocextractor.application.service.IocExtractionServiceFactory;
import com.iocextractor.diagnostics.DiagnosticException;
import com.iocextractor.platform.diagnostics.DiagnosticFactory;
import com.iocextractor.platform.diagnostics.DiagnosticSeverity;
import com.iocextractor.diagnostics.codes.PipelineDiagnosticCodes;
import com.iocextractor.diagnostics.codes.IngestDiagnosticCodes;
import com.iocextractor.platform.diagnostics.sink.CollectingDiagnosticSink;
import com.iocextractor.platform.diagnostics.sink.NoopDiagnosticSink;
import com.iocextractor.application.pipeline.CompletionStatus;
import com.iocextractor.domain.extract.RawIndicator;
import com.iocextractor.domain.extract.ExtractionOutcome;
import com.iocextractor.domain.refang.RefangOutcome;
import com.iocextractor.domain.attribute.AttributionDecision;
import com.iocextractor.domain.attribute.AttributionOutcome;
import com.iocextractor.domain.classify.ClassificationDecision;
import com.iocextractor.domain.feature.HostKind;
import com.iocextractor.domain.feature.IndicatorFeatures;
import com.iocextractor.domain.model.MaskMatch;
import com.iocextractor.domain.model.Indicator;
import com.iocextractor.domain.model.IndicatorType;
import com.iocextractor.platform.etl.NoopPipelineObserver;
import com.iocextractor.platform.concurrent.SynchronousKeyedExecutionGuard;
import com.iocextractor.platform.events.RecordingControlEventPublisher;
import com.iocextractor.application.ingest.admission.DocumentAdmission;
import com.iocextractor.application.ingest.admission.DocumentAdmissionReservation;
import com.iocextractor.application.ingest.admission.DocumentCandidateEvidence;
import com.iocextractor.application.observation.ObservationOrder;
import com.iocextractor.application.observation.ObservationOrigin;
import com.iocextractor.application.observation.RegisteredObservation;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IngestionServiceTest {

    private static final Instant EVENT_TIME = Instant.parse("2026-06-22T00:00:05Z");

    private final Clock clock = Clock.fixed(EVENT_TIME, ZoneOffset.UTC);

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"legacy", "owned", "claim-failure"})
    void orderedRecoveryLeavesRankedWorkToTheDispatcher(String scenario) {
        var ledger = new MemoryLedger();
        var record = new IngestionRecord(new SourceKey("legacy"), IngestionStatus.CLAIMED,
                Path.of("inbox/legacy.html"), Path.of("processing/legacy.html"), null,
                Instant.EPOCH, Instant.EPOCH, null);
        ledger.record = record;
        ledger.incompleteRecords = List.of(record);
        var evidence = new DocumentCandidateEvidence(Optional.of("inode"), 1, 1);
        var token = new RegisteredObservation(record.observationId(), "namespace",
                new ObservationOrder(1), ObservationOrigin.DOCUMENT);
        var admission = DocumentAdmission.reserved(new DocumentAdmissionReservation(record.observationId(),
                        record.originalPath(), evidence, record.processingPath(), record.detectedAt()))
                .ordered(token, EVENT_TIME).claimed(evidence, EVENT_TIME).linked(record.key(), EVENT_TIME);
        var journal = new com.iocextractor.application.port.out.ingest.DocumentAdmissionJournal() {
            public Optional<DocumentAdmission> find(ObservationId id) {
                return scenario.equals("legacy") ? Optional.empty() : Optional.of(admission);
            }
            public com.iocextractor.application.ingest.admission.DocumentAdmission reserve(
                    com.iocextractor.application.ingest.admission.DocumentAdmissionReservation reservation) { throw new AssertionError("recovery must not reserve"); }
            public boolean replace(com.iocextractor.application.ingest.admission.DocumentAdmission before,
                    com.iocextractor.application.ingest.admission.DocumentAdmission after) { throw new AssertionError("recovery must not mutate"); }
            public List<com.iocextractor.application.ingest.admission.DocumentAdmission> findRecoverable(int limit) { return List.of(); }
            public List<com.iocextractor.application.ingest.admission.DocumentAdmission> findTerminalBefore(Instant cutoff, int limit) { return List.of(); }
            public boolean purgeTerminal(ObservationId id, long version) { throw new AssertionError("recovery must not purge"); }
        };
        var registrations = (com.iocextractor.application.port.out.observation.ObservationRegistrationStore)
                java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),
                        new Class<?>[]{com.iocextractor.application.port.out.observation.ObservationRegistrationStore.class},
                        (proxy, method, arguments) -> { throw new AssertionError("unranked work must not obtain a new rank"); });
        var runs = new MemoryRunLedger();
        var lifecycle = new MemoryLifecycle();
        var service = new IngestionService(ledger, lifecycle,
                source -> { throw new AssertionError("unranked work must not extract"); }, extractionFactory(),
                runs, new CollectingProjection(), new RecordingControlEventPublisher(), clock,
                NoopDiagnosticSink.INSTANCE, new SynchronousKeyedExecutionGuard(), null,
                new com.iocextractor.application.ingest.admission.DocumentAdmissionService(journal, registrations, clock));
        if (scenario.equals("claim-failure")) {
            ledger.record = null;
            ledger.claimFailure = new IllegalStateException("Interruption before promotion");
            var source = new SourceUnit(record.observationId(), record.key(), record.originalPath(),
                    record.processingPath(), record.detectedAt());
            assertThatThrownBy(() -> service.ingest(new IngestSourceCommand(source, token)))
                    .isInstanceOf(DiagnosticException.class);
            assertThat(ledger.record).isNull();
        } else if (scenario.equals("owned")) {
            assertThat(service.recoverIncomplete()).isEmpty();
            assertThatThrownBy(() -> service.reject(record.observationId(), record.key(), "failure"))
                    .hasMessage("Ordered document rejection belongs to admission disposition");
            assertThat(ledger.record).isEqualTo(record);
        } else {
            assertThatThrownBy(service::recoverIncomplete).isInstanceOfSatisfying(DiagnosticException.class,
                    failure -> assertThat(failure.diagnostic().context().get("reason").toString())
                            .contains("legacy unranked ingestion work", "drain legacy work"));
            assertThat(ledger.record).isEqualTo(record);
        }
        assertThat(runs.starts).isZero();
        assertThat(lifecycle.events).isEmpty();
    }

    @Test
    void processes_claimed_source_into_canonical_storage_projects_and_archives_it() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        var lifecycle = new MemoryLifecycle();
        var sink = new CountingPreparer();
        var runLedger = new MemoryRunLedger();
        var projection = new CollectingProjection();
        var events = new RecordingControlEventPublisher();
        var service = new IngestionService(ledger, lifecycle, source -> new SourcePreparers(List.of(sink)),
                extractionFactory(), runLedger, projection, events, clock);

        var result = service.ingest(new IngestSourceCommand(
                Path.of("inbox/source.html"), key, Instant.parse("2026-06-22T00:00:00Z")));

        assertThat(result.status()).isEqualTo(IngestionStatus.SOURCE_ARCHIVED);
        assertThat(result.duplicate()).isFalse();
        assertThat(result.extractionResultOptional()).get()
                .extracting(extraction -> extraction.runId())
                .isEqualTo("run-1");
        assertThat(sink.written).isEqualTo(1);
        assertThat(projection.requests).singleElement().satisfies(request -> {
            assertThat(request.runId()).isEqualTo("run-1");
            assertThat(request.artifactName()).isEqualTo("masks");
        });
        assertThat(runLedger.status).isEqualTo(IngestRunStatus.COMPLETED);
        assertThat(ledger.find(key)).get()
                .extracting(IngestionRecord::status)
                .isEqualTo(IngestionStatus.SOURCE_ARCHIVED);
        assertThat(lifecycle.events).containsExactly("claim", "archive");
        assertArtifactsChanged(events, "run-1", List.of("masks"));
    }

    @Test
    void carriesExactDiagnosticWhenTerminalLedgerTransitionConflicts() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        ledger.archiveTransition = IngestionLedgerTransition.CONFLICT;
        var service = new IngestionService(
                ledger,
                new MemoryLifecycle(),
                source -> new SourcePreparers(List.of(new CountingPreparer())),
                extractionFactory());

        assertThatThrownBy(() -> service.ingest(new IngestSourceCommand(
                Path.of("inbox/source.html"), key, Instant.EPOCH)))
                .isInstanceOfSatisfying(DiagnosticException.class, failure -> {
                    assertThat(failure.diagnostic().code())
                            .isEqualTo(IngestDiagnosticCodes.STATE_TRANSITION_CONFLICT);
                    assertThat(failure.diagnostic().context())
                            .containsEntry("source", "abc123")
                            .containsEntry("operation", "mark-source-archived")
                            .containsEntry("transition", IngestionLedgerTransition.CONFLICT)
                            .containsEntry("expected", "APPLIED or ALREADY_APPLIED");
                });
    }

    @Test
    void emits_projection_diagnostic_once_and_merges_it_into_daemon_completion() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        var lifecycle = new MemoryLifecycle();
        var runLedger = new MemoryRunLedger();
        var diagnostic = new DiagnosticFactory(clock).create(IngestDiagnosticCodes.SOURCE_UNREADABLE)
                .severity(DiagnosticSeverity.WARN)
                .with("source", "run-1")
                .with("reason", "lossy projection")
                .build();
        var projection = new CollectingProjection(new ArtifactProjectionResult(1, List.of(diagnostic), new com.iocextractor.application.artifact.lifecycle.ProjectionGeneration(0)));
        var diagnosticSink = new CollectingDiagnosticSink();
        var service = new IngestionService(
                ledger,
                lifecycle,
                source -> new SourcePreparers(List.of(new CountingPreparer())),
                extractionFactory(),
                runLedger,
                projection,
                new RecordingControlEventPublisher(),
                clock,
                diagnosticSink);

        var result = service.ingest(new IngestSourceCommand(
                Path.of("inbox/source.html"), key, Instant.parse("2026-06-22T00:00:00Z")));

        assertThat(diagnosticSink.diagnostics()).containsExactly(diagnostic);
        assertThat(result.extractionResultOptional()).get().satisfies(extraction -> {
            assertThat(extraction.completionStatus()).isEqualTo(CompletionStatus.COMPLETED_WITH_WARNINGS);
            assertThat(extraction.diagnostics())
                    .extracting(entry -> entry.code().id())
                    .containsExactly("SOURCE.MARKERS_UNMATCHED", "INGEST.SOURCE_UNREADABLE");
            assertThat(extraction.diagnosticSummary().total()).isEqualTo(2);
            assertThat(extraction.diagnosticSummary().suppressed()).isZero();
            assertThat(extraction.diagnosticSummary().count(DiagnosticSeverity.WARN)).isEqualTo(2);
        });
    }

    @Test
    void leaves_run_recoverable_when_projection_fails_after_db_write() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        var lifecycle = new MemoryLifecycle();
        var runLedger = new MemoryRunLedger();
        var events = new RecordingControlEventPublisher();
        var service = new IngestionService(ledger, lifecycle, source -> new SourcePreparers(List.of(new CountingPreparer())),
                extractionFactory(), runLedger, artifactName -> {
                    throw new IllegalStateException("projection failed");
                }, events, clock);

        assertThatThrownBy(() -> service.ingest(new IngestSourceCommand(
                Path.of("inbox/source.html"), key, Instant.parse("2026-06-22T00:00:00Z"))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("projection failed");

        assertThat(runLedger.status).isEqualTo(IngestRunStatus.DB_COMMITTED);
        assertThat(ledger.find(key)).get()
                .extracting(IngestionRecord::status)
                .isEqualTo(IngestionStatus.CLAIMED);
        assertThat(lifecycle.events).containsExactly("claim");
        assertThat(events.events()).isEmpty();
    }

    @Test
    void preserves_processing_failure_when_marking_run_failed_also_fails() {
        var key = new SourceKey("ABC123");
        var processingFailure = new IllegalStateException("db commit failed");
        var accountingFailure = new IllegalStateException("run ledger unavailable");
        var runLedger = new MemoryRunLedger();
        runLedger.markDbCommittedFailure = processingFailure;
        runLedger.markFailedFailure = accountingFailure;
        var service = new IngestionService(
                new MemoryLedger(),
                new MemoryLifecycle(),
                source -> new SourcePreparers(List.of(new CountingPreparer())),
                extractionFactory(),
                runLedger,
                new CollectingProjection(),
                new RecordingControlEventPublisher(),
                clock);

        assertThatThrownBy(() -> service.ingest(new IngestSourceCommand(
                Path.of("inbox/source.html"), key, Instant.EPOCH)))
                .isSameAs(processingFailure)
                .satisfies(failure -> assertThat(failure.getSuppressed())
                        .containsExactly(accountingFailure));
    }

    @Test
    void does_not_create_sinks_for_a_duplicate_source() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        ledger.record = new IngestionRecord(key, IngestionStatus.SOURCE_ARCHIVED,
                Path.of("old/source.html"), Path.of("processing/source.html"),
                Path.of("done/source.html"),
                Instant.parse("2026-06-22T00:00:00Z"), Instant.parse("2026-06-22T00:00:01Z"), null);
        var events = new RecordingControlEventPublisher();
        var service = new IngestionService(ledger, new MemoryLifecycle(), source -> {
            throw new AssertionError("source sink factory must not be called for duplicate");
        }, extractionFactory(), new MemoryRunLedger(), new CollectingProjection(), events, clock);

        service.ingest(new IngestSourceCommand(
                Path.of("inbox/source-copy.html"), key, Instant.parse("2026-06-22T00:01:00Z")));

        assertThat(events.events()).isEmpty();
    }

    @Test
    void skips_source_when_same_key_was_already_archived() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        ledger.record = new IngestionRecord(key, IngestionStatus.SOURCE_ARCHIVED,
                Path.of("old/source.html"), Path.of("processing/source.html"),
                Path.of("done/source.html"),
                Instant.parse("2026-06-22T00:00:00Z"), Instant.parse("2026-06-22T00:00:01Z"), null);
        var lifecycle = new MemoryLifecycle();
        var events = new RecordingControlEventPublisher();
        var service = new IngestionService(ledger, lifecycle, source -> {
            throw new AssertionError("source sink factory must not be called for duplicate");
        }, extractionFactory(), new MemoryRunLedger(), new CollectingProjection(), events, clock);

        var result = service.ingest(new IngestSourceCommand(
                Path.of("inbox/source-copy.html"), key, Instant.parse("2026-06-22T00:01:00Z")));

        assertThat(result.duplicate()).isTrue();
        assertThat(result.status()).isEqualTo(IngestionStatus.SOURCE_ARCHIVED);
        assertThat(lifecycle.events).containsExactly("archiveDuplicate");
        assertThat(events.events()).isEmpty();
    }

    @Test
    void existing_failed_source_does_not_emit_event() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        ledger.record = new IngestionRecord(key, IngestionStatus.FAILED,
                Path.of("old/source.html"), Path.of("processing/source.html"), null,
                Instant.parse("2026-06-22T00:00:00Z"), Instant.parse("2026-06-22T00:00:01Z"), "failed");
        var events = new RecordingControlEventPublisher();
        var service = new IngestionService(ledger, new MemoryLifecycle(), source -> {
            throw new AssertionError("source sink factory must not be called for failed record");
        }, extractionFactory(), new MemoryRunLedger(), new CollectingProjection(), events, clock);

        var result = service.ingest(new IngestSourceCommand(
                Path.of("inbox/source-copy.html"), key, Instant.parse("2026-06-22T00:01:00Z")));

        assertThat(result.status()).isEqualTo(IngestionStatus.FAILED);
        assertThat(events.events()).isEmpty();
    }

    @Test
    void ingestResumesAnExistingClaimedObservationWithoutClaimingItAgain() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        ledger.record = new IngestionRecord(
                key, IngestionStatus.CLAIMED,
                Path.of("inbox/source.html"), Path.of("processing/source.html"), null,
                Instant.EPOCH, Instant.EPOCH, null);
        var lifecycle = new MemoryLifecycle();
        var service = new IngestionService(
                ledger,
                lifecycle,
                source -> new SourcePreparers(List.of(new CountingPreparer())),
                extractionFactory());

        IngestSourceResult result = service.ingest(new IngestSourceCommand(
                Path.of("inbox/source-copy.html"), key, Instant.EPOCH));

        assertThat(result.status()).isEqualTo(IngestionStatus.SOURCE_ARCHIVED);
        assertThat(result.duplicate()).isFalse();
        assertThat(lifecycle.events).containsExactly("archive");
    }

    @Test
    void leaves_claimed_source_for_retry_and_rejects_only_after_final_failure() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        var lifecycle = new MemoryLifecycle();
        var events = new RecordingControlEventPublisher();
        var service = new IngestionService(ledger, lifecycle, source -> {
            throw new IllegalStateException("source sink unavailable");
        }, extractionFactory(), new MemoryRunLedger(), new CollectingProjection(), events, clock);

        assertThatThrownBy(() -> service.ingest(new IngestSourceCommand(
                Path.of("inbox/source.html"), key, Instant.parse("2026-06-22T00:00:00Z"))))
                .isInstanceOf(IllegalStateException.class);

        assertThat(ledger.find(key)).get()
                .extracting(IngestionRecord::status)
                .isEqualTo(IngestionStatus.CLAIMED);
        assertThat(lifecycle.events).containsExactly("claim");

        IngestionRejectionResult rejection = service.reject(key, "source sink unavailable");

        assertThat(rejection).isEqualTo(IngestionRejectionResult.REJECTED);
        assertThat(ledger.find(key)).get()
                .extracting(IngestionRecord::status)
                .isEqualTo(IngestionStatus.FAILED);
        assertThat(lifecycle.events).containsExactly("claim", "failRecovered");
        assertThat(events.events()).isEmpty();
    }

    @Test
    void claim_failure_does_not_emit_event() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        ledger.claimFailure = new IllegalStateException("ledger unavailable");
        var lifecycle = new MemoryLifecycle();
        var events = new RecordingControlEventPublisher();
        var service = new IngestionService(ledger, lifecycle, source -> new SourcePreparers(List.of(new CountingPreparer())),
                extractionFactory(), new MemoryRunLedger(), new CollectingProjection(), events, clock);

        assertThatThrownBy(() -> service.ingest(new IngestSourceCommand(
                Path.of("inbox/source.html"), key, Instant.parse("2026-06-22T00:00:00Z"))))
                .isInstanceOfSatisfying(DiagnosticException.class, failure -> {
                    assertThat(failure.diagnostic().code()).isEqualTo(IngestDiagnosticCodes.LEDGER_WRITE_FAILED);
                    assertThat(failure).hasRootCauseMessage("ledger unavailable");
                });

        assertThat(ledger.find(key)).get()
                .extracting(IngestionRecord::status)
                .isEqualTo(IngestionStatus.FAILED);
        assertThat(lifecycle.events).containsExactly("claim", "fail");
        assertThat(events.events()).isEmpty();
    }

    @Test
    void claimTransitionConflictPreservesDiagnosticAndBothCleanupFailures() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        ledger.claimTransition = IngestionLedgerTransition.CONFLICT;
        var failedTransition = new IllegalStateException("failed transition unavailable");
        ledger.markFailedFailure = failedTransition;
        var lifecycle = new MemoryLifecycle();
        var physicalCleanup = new IllegalStateException("failed move unavailable");
        lifecycle.failClaimedFailure = physicalCleanup;
        var service = new IngestionService(
                ledger, lifecycle, source -> new SourcePreparers(List.of()), extractionFactory());

        assertThatThrownBy(() -> service.ingest(new IngestSourceCommand(
                Path.of("inbox/source.html"), key, Instant.EPOCH)))
                .isInstanceOfSatisfying(DiagnosticException.class, failure -> {
                    assertThat(failure.diagnostic().code())
                            .isEqualTo(IngestDiagnosticCodes.STATE_TRANSITION_CONFLICT);
                    assertThat(failure.diagnostic().context())
                            .containsEntry("operation", "mark-claimed")
                            .containsEntry("transition", IngestionLedgerTransition.CONFLICT)
                            .containsEntry("expected", "APPLIED");
                    assertThat(failure.getSuppressed())
                            .containsExactly(physicalCleanup, failedTransition);
                });

        assertThat(ledger.find(key)).isEmpty();
        assertThat(lifecycle.events).containsExactly("claim", "fail");
    }

    @Test
    void physicalClaimFailureCarriesExactIngestDiagnosticForFinalRetryBoundary() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        var lifecycle = new MemoryLifecycle();
        lifecycle.claimFailure = new IllegalStateException("processing move failed");
        var service = new IngestionService(
                ledger, lifecycle, source -> new SourcePreparers(List.of()), extractionFactory());

        assertThatThrownBy(() -> service.ingest(new IngestSourceCommand(
                Path.of("inbox/source.html"), key, Instant.parse("2026-06-22T00:00:00Z"))))
                .isInstanceOfSatisfying(DiagnosticException.class, failure -> {
                    assertThat(failure.diagnostic().code()).isEqualTo(IngestDiagnosticCodes.CLAIM_FAILED);
                    assertThat(failure.diagnostic().context())
                            .containsEntry("source", Path.of("inbox/source.html"));
                    assertThat(failure).hasRootCauseMessage("processing move failed");
                });
    }

    @Test
    void recoveryFailureEmitsAfterRecoveryBoundaryAndRemainsTyped() {
        var ledger = new MemoryLedger();
        var lifecycle = new MemoryLifecycle();
        lifecycle.findProcessingFailure = new IllegalStateException("processing scan failed");
        var diagnostics = new CollectingDiagnosticSink();
        var service = new IngestionService(
                ledger, lifecycle, source -> new SourcePreparers(List.of()), extractionFactory(),
                new MemoryRunLedger(), new CollectingProjection(),
                new RecordingControlEventPublisher(), clock, diagnostics);

        assertThatThrownBy(service::recoverIncomplete)
                .isInstanceOfSatisfying(DiagnosticException.class, failure ->
                        assertThat(failure.diagnostic().code()).isEqualTo(IngestDiagnosticCodes.RECOVERY_FAILED));

        assertThat(diagnostics.diagnostics()).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo(IngestDiagnosticCodes.RECOVERY_FAILED);
            assertThat(diagnostic.context()).containsEntry("source", "recovery-scan");
        });
    }

    @Test
    void recoverySkipsAnIncompleteSnapshotThatDisappearedBeforeGuardedReload() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        ledger.incompleteRecords = List.of(new IngestionRecord(
                key, IngestionStatus.CLAIMED,
                Path.of("inbox/source.html"), Path.of("processing/source.html"), null,
                Instant.EPOCH, Instant.EPOCH, null));
        var lifecycle = new MemoryLifecycle();
        var service = new IngestionService(
                ledger, lifecycle, source -> {
                    throw new AssertionError("a vanished observation must not restart extraction");
                }, extractionFactory());

        assertThat(service.recoverIncomplete()).isEmpty();
        assertThat(lifecycle.events).isEmpty();
    }

    @Test
    void recoveryWrapsAnUntypedRecordFailureAtTheRecordBoundary() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        ledger.record = new IngestionRecord(
                key, IngestionStatus.CLAIMED,
                Path.of("inbox/source.html"), Path.of("processing/source.html"), null,
                Instant.EPOCH, Instant.EPOCH, null);
        var diagnostics = new CollectingDiagnosticSink();
        var service = new IngestionService(
                ledger,
                new MemoryLifecycle(),
                source -> {
                    throw new IllegalStateException("preparer unavailable");
                },
                extractionFactory(),
                new MemoryRunLedger(),
                new CollectingProjection(),
                new RecordingControlEventPublisher(),
                clock,
                diagnostics);

        assertThatThrownBy(service::recoverIncomplete)
                .isInstanceOfSatisfying(DiagnosticException.class, failure -> {
                    assertThat(failure.diagnostic().code())
                            .isEqualTo(IngestDiagnosticCodes.RECOVERY_FAILED);
                    assertThat(failure.diagnostic().context())
                            .containsEntry("source", "abc123")
                            .containsEntry("reason", "preparer unavailable");
                });
        assertThat(diagnostics.diagnostics()).hasSize(1);
    }

    @Test
    void recoveryReclassifiesAPipelineDiagnosticAtTheIngestBoundary() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        ledger.record = new IngestionRecord(
                key, IngestionStatus.CLAIMED,
                Path.of("inbox/source.html"), Path.of("processing/source.html"), null,
                Instant.EPOCH, Instant.EPOCH, null);
        var diagnostics = new CollectingDiagnosticSink();
        var service = new IngestionService(
                ledger,
                new MemoryLifecycle(),
                source -> new SourcePreparers(List.of(new CountingPreparer())),
                failingExtractionFactory(),
                new MemoryRunLedger(),
                new CollectingProjection(),
                new RecordingControlEventPublisher(),
                clock,
                diagnostics);

        assertThatThrownBy(service::recoverIncomplete)
                .isInstanceOfSatisfying(DiagnosticException.class, failure -> {
                    assertThat(failure.diagnostic().code())
                            .isEqualTo(IngestDiagnosticCodes.RECOVERY_FAILED);
                    assertThat(failure.diagnostic().context())
                            .containsEntry("source", "abc123");
                    assertThat(failure.diagnostic().context().get("reason"))
                            .asString()
                            .startsWith("PIPELINE.STAGE_FAILED {")
                            .contains("stage=READ_SOURCE", "reason=read failed");
                    assertThat(failure).hasRootCauseMessage("read failed");
                });
        assertThat(diagnostics.diagnostics()).hasSize(1);
    }

    @Test
    void recoveryReclassifiesAGenericDiagnosticWithoutAssumingIocMetadata() {
        var code = new com.iocextractor.platform.diagnostics.DiagnosticCode() {
            public String id() { return "consumer-failed"; }
            public DiagnosticSeverity defaultSeverity() { return DiagnosticSeverity.ERROR; }
            public com.iocextractor.platform.diagnostics.DiagnosticImpact impact() {
                return com.iocextractor.platform.diagnostics.DiagnosticImpact.RUN;
            }
        };
        var original = new DiagnosticException(new DiagnosticFactory(clock).create(code)
                .cause(new IllegalStateException("read failed")).build());
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        ledger.record = new IngestionRecord(
                key, IngestionStatus.CLAIMED,
                Path.of("inbox/source.html"), Path.of("processing/source.html"), null,
                Instant.EPOCH, Instant.EPOCH, null);
        var diagnostics = new CollectingDiagnosticSink();
        var service = new IngestionService(
                ledger,
                new MemoryLifecycle(),
                source -> new SourcePreparers(List.of(new CountingPreparer())),
                failingExtractionFactory(original),
                new MemoryRunLedger(),
                new CollectingProjection(),
                new RecordingControlEventPublisher(),
                clock,
                diagnostics);

        assertThatThrownBy(service::recoverIncomplete)
                .isInstanceOfSatisfying(DiagnosticException.class, failure -> {
                    assertThat(failure.diagnostic().code())
                            .isEqualTo(IngestDiagnosticCodes.RECOVERY_FAILED);
                    assertThat(failure.diagnostic().context())
                            .containsEntry("source", "abc123");
                    assertThat(failure.diagnostic().context().get("reason"))
                            .asString()
                            .isEqualTo("consumer-failed");
                    assertThat(failure).hasRootCauseMessage("read failed");
                });
        assertThat(diagnostics.diagnostics()).hasSize(1);
    }

    @Test
    void recoveryPreservesAnIngestTransitionConflictWithoutDoubleReporting() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        ledger.record = new IngestionRecord(
                key, IngestionStatus.CLAIMED,
                Path.of("inbox/source.html"), Path.of("processing/source.html"), null,
                Instant.EPOCH, Instant.EPOCH, null);
        ledger.archiveTransition = IngestionLedgerTransition.CONFLICT;
        var diagnostics = new CollectingDiagnosticSink();
        var service = new IngestionService(
                ledger,
                new MemoryLifecycle(),
                source -> new SourcePreparers(List.of(new CountingPreparer())),
                extractionFactory(),
                new MemoryRunLedger(),
                new CollectingProjection(),
                new RecordingControlEventPublisher(),
                clock,
                diagnostics);

        assertThatThrownBy(service::recoverIncomplete)
                .isInstanceOfSatisfying(DiagnosticException.class, failure -> {
                    assertThat(failure.diagnostic().code())
                            .isEqualTo(IngestDiagnosticCodes.STATE_TRANSITION_CONFLICT);
                    assertThat(failure.diagnostic().context())
                            .containsEntry("operation", "mark-source-archived");
                });
        assertThat(diagnostics.diagnostics()).isEmpty();
    }

    @Test
    void recoveryIgnoresAnOrphanThatAlreadyHasLedgerOwnership() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        ledger.record = new IngestionRecord(
                key, IngestionStatus.FAILED,
                Path.of("inbox/source.html"), Path.of("processing/source.html"), null,
                Instant.EPOCH, Instant.EPOCH, "already failed");
        var lifecycle = new MemoryLifecycle();
        lifecycle.processingSources = List.of(new ArchivedSourceUnit(
                key, Path.of("processing/source.html"), Instant.EPOCH));
        var service = new IngestionService(
                ledger, lifecycle, source -> new SourcePreparers(List.of()), extractionFactory());

        assertThat(service.recoverIncomplete()).isEmpty();
        assertThat(lifecycle.events).isEmpty();
    }

    @Test
    void orphanRecoveryFailureIsAttributedToTheOrphanKey() {
        var key = new SourceKey("ABC123");
        var lifecycle = new MemoryLifecycle();
        lifecycle.processingSources = List.of(new ArchivedSourceUnit(
                key, Path.of("processing/source.html"), Instant.EPOCH));
        lifecycle.failRecoveredFailure = new IllegalStateException("failed move unavailable");
        var diagnostics = new CollectingDiagnosticSink();
        var service = new IngestionService(
                new MemoryLedger(),
                lifecycle,
                source -> new SourcePreparers(List.of()),
                extractionFactory(),
                new MemoryRunLedger(),
                new CollectingProjection(),
                new RecordingControlEventPublisher(),
                clock,
                diagnostics);

        assertThatThrownBy(service::recoverIncomplete)
                .isInstanceOfSatisfying(DiagnosticException.class, failure -> {
                    assertThat(failure.diagnostic().code())
                            .isEqualTo(IngestDiagnosticCodes.RECOVERY_FAILED);
                    assertThat(failure.diagnostic().context())
                            .containsEntry("source", "abc123");
                });
        assertThat(diagnostics.diagnostics()).hasSize(1);
    }

    @Test
    void deadLetterFailureCarriesExactDiagnosticWithoutPretendingLedgerTransitionSucceeded() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        ledger.record = new IngestionRecord(key, IngestionStatus.CLAIMED,
                Path.of("inbox/source.html"), Path.of("processing/source.html"), null,
                Instant.EPOCH, Instant.EPOCH, null);
        var lifecycle = new MemoryLifecycle();
        lifecycle.failRecoveredFailure = new IllegalStateException("failed move unavailable");
        var service = new IngestionService(
                ledger, lifecycle, source -> new SourcePreparers(List.of()), extractionFactory());

        assertThatThrownBy(() -> service.reject(key, "pipeline failed"))
                .isInstanceOfSatisfying(DiagnosticException.class, failure -> {
                    assertThat(failure.diagnostic().code()).isEqualTo(IngestDiagnosticCodes.DEAD_LETTER_FAILED);
                    assertThat(failure).hasRootCauseMessage("failed move unavailable");
                });

        assertThat(ledger.find(key)).get()
                .extracting(IngestionRecord::status)
                .isEqualTo(IngestionStatus.CLAIMED);
    }

    @Test
    void repeatedTerminalRejectionIsAnIdempotentNoOp() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        ledger.markFailed(key, "unreadable source");
        var lifecycle = new MemoryLifecycle();
        var service = new IngestionService(
                ledger, lifecycle, source -> new SourcePreparers(List.of()), extractionFactory());

        IngestionRejectionResult result = service.reject(key, "unreadable source again");

        assertThat(result).isEqualTo(IngestionRejectionResult.ALREADY_REJECTED);
        assertThat(lifecycle.events).isEmpty();
        assertThat(ledger.find(key)).get()
                .extracting(IngestionRecord::reason)
                .isEqualTo("unreadable source");
    }

    @Test
    void final_rejection_marks_any_partially_committed_canonical_observation_terminal() {
        var key = new SourceKey("ABC123");
        var observation = new ObservationId("delivery-failed");
        var ledger = new MemoryLedger();
        ledger.record = new IngestionRecord(
                observation, key, IngestionStatus.CLAIMED,
                Path.of("inbox/source.html"), Path.of("processing/source.html"), null,
                Instant.EPOCH, Instant.EPOCH, null);
        var terminal = new AtomicReference<ObservationId>();
        var lifecycleSupport = new IngestionLifecycleSupport(
                command -> Optional.empty(),
                (observationId, completedAt, retention) -> terminal.set(observationId),
                () -> EffectiveTime.at(EVENT_TIME),
                "processing-policy-v1",
                java.time.Duration.ofDays(30));
        var service = new IngestionService(
                ledger,
                new MemoryLifecycle(),
                source -> new SourcePreparers(List.of()),
                extractionFactory(),
                new MemoryRunLedger(),
                new CollectingProjection(),
                new RecordingControlEventPublisher(),
                clock,
                NoopDiagnosticSink.INSTANCE,
                new SynchronousKeyedExecutionGuard(),
                lifecycleSupport);

        IngestionRejectionResult result = service.reject(observation, key, "pipeline failed");

        assertThat(result).isEqualTo(IngestionRejectionResult.REJECTED);
        assertThat(terminal).hasValue(observation);
    }

    @Test
    void newRejectionReportsLedgerFailureWithTheExceptionTypeFallback() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        ledger.markFailedFailure = new IllegalStateException();
        var service = new IngestionService(
                ledger, new MemoryLifecycle(), source -> new SourcePreparers(List.of()), extractionFactory());

        assertThatThrownBy(() -> service.reject(key, "invalid source"))
                .isInstanceOfSatisfying(DiagnosticException.class, failure -> {
                    assertThat(failure.diagnostic().code())
                            .isEqualTo(IngestDiagnosticCodes.LEDGER_WRITE_FAILED);
                    assertThat(failure.diagnostic().context())
                            .containsEntry("source", "abc123")
                            .containsEntry("operation", "mark-failed")
                            .containsEntry("reason", "IllegalStateException");
                });
        assertThat(ledger.find(key)).isEmpty();
    }

    @Test
    void terminalizationFailureTurnsARejectionIntoADeadLetterFailure() {
        var key = new SourceKey("ABC123");
        var observation = new ObservationId("delivery-failed");
        var lifecycleSupport = new IngestionLifecycleSupport(
                command -> Optional.empty(),
                (observationId, completedAt, retention) -> {
                    throw new IllegalStateException(" ");
                },
                () -> EffectiveTime.at(EVENT_TIME),
                "processing-policy-v1",
                java.time.Duration.ofDays(30));
        var service = new IngestionService(
                new MemoryLedger(),
                new MemoryLifecycle(),
                source -> new SourcePreparers(List.of()),
                extractionFactory(),
                new MemoryRunLedger(),
                new CollectingProjection(),
                new RecordingControlEventPublisher(),
                clock,
                NoopDiagnosticSink.INSTANCE,
                new SynchronousKeyedExecutionGuard(),
                lifecycleSupport);

        assertThatThrownBy(() -> service.reject(observation, key, "invalid source"))
                .isInstanceOfSatisfying(DiagnosticException.class, failure -> {
                    assertThat(failure.diagnostic().code())
                            .isEqualTo(IngestDiagnosticCodes.DEAD_LETTER_FAILED);
                    assertThat(failure.diagnostic().context())
                            .containsEntry("source", "abc123")
                            .containsEntry("reason", "IllegalStateException");
                });
    }

    @Test
    void extraction_failure_marks_run_failed_and_does_not_emit_event() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        var lifecycle = new MemoryLifecycle();
        var runLedger = new MemoryRunLedger();
        var events = new RecordingControlEventPublisher();
        var service = new IngestionService(ledger, lifecycle, source -> new SourcePreparers(List.of(new CountingPreparer())),
                failingExtractionFactory(), runLedger, new CollectingProjection(), events, clock);

        assertThatThrownBy(() -> service.ingest(new IngestSourceCommand(
                Path.of("inbox/source.html"), key, Instant.parse("2026-06-22T00:00:00Z"))))
                .isInstanceOfSatisfying(DiagnosticException.class, failure -> {
                    assertThat(failure.diagnostic().code()).isEqualTo(PipelineDiagnosticCodes.STAGE_FAILED);
                    assertThat(failure).hasCauseInstanceOf(IllegalStateException.class)
                            .hasRootCauseMessage("read failed");
                });

        assertThat(runLedger.status).isEqualTo(IngestRunStatus.FAILED);
        assertThat(ledger.find(key)).get()
                .extracting(IngestionRecord::status)
                .isEqualTo(IngestionStatus.CLAIMED);
        assertThat(events.events()).isEmpty();
    }

    @Test
    void claimed_recovery_emits_event_through_process_claimed_path() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        ledger.record = new IngestionRecord(key, IngestionStatus.CLAIMED,
                Path.of("inbox/source.html"), Path.of("processing/source.html"), null,
                Instant.parse("2026-06-22T00:00:00Z"), Instant.parse("2026-06-22T00:00:01Z"), null);
        var lifecycle = new MemoryLifecycle();
        var runLedger = new MemoryRunLedger();
        var events = new RecordingControlEventPublisher();
        var service = new IngestionService(ledger, lifecycle, source -> new SourcePreparers(List.of(new CountingPreparer("hashes"))),
                extractionFactory(), runLedger, new CollectingProjection(), events, clock);

        var results = service.recoverIncomplete();

        assertThat(results).singleElement()
                .extracting(IngestSourceResult::status)
                .isEqualTo(IngestionStatus.SOURCE_ARCHIVED);
        assertThat(runLedger.status).isEqualTo(IngestRunStatus.COMPLETED);
        assertArtifactsChanged(events, "run-1", List.of("hashes"));
    }

    @Test
    void publisher_failure_does_not_change_successful_ingest_result() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        var lifecycle = new MemoryLifecycle();
        var runLedger = new MemoryRunLedger();
        var service = new IngestionService(ledger, lifecycle, source -> new SourcePreparers(List.of(new CountingPreparer())),
                extractionFactory(), runLedger, new CollectingProjection(), event -> {
                    throw new IllegalStateException("event bus unavailable");
                }, clock);

        var result = service.ingest(new IngestSourceCommand(
                Path.of("inbox/source.html"), key, Instant.parse("2026-06-22T00:00:00Z")));

        assertThat(result.status()).isEqualTo(IngestionStatus.SOURCE_ARCHIVED);
        assertThat(runLedger.status).isEqualTo(IngestRunStatus.COMPLETED);
        assertThat(ledger.find(key)).get()
                .extracting(IngestionRecord::status)
                .isEqualTo(IngestionStatus.SOURCE_ARCHIVED);
    }

    @Test
    void complete_receipt_confirms_a_new_observation_without_running_etl() {
        var key = new SourceKey("ABC123");
        var observation = new ObservationId("delivery-current");
        var ledger = new MemoryLedger();
        var lifecycle = new MemoryLifecycle();
        var preparer = new CountingPreparer();
        var projection = new CollectingProjection();
        var events = new RecordingControlEventPublisher();
        var terminal = new AtomicReference<ObservationId>();
        var lifecycleSupport = new IngestionLifecycleSupport(
                command -> Optional.of(new ConfirmationReceiptReplayResult(java.util.Map.of(
                        "masks", new LifecycleWriteResult(
                                observation,
                                "masks",
                                EffectiveTime.at(EVENT_TIME),
                                0, 1, 0, 4, new ProjectionGeneration(1), false)))),
                (observationId, completedAt, retention) -> terminal.set(observationId),
                () -> EffectiveTime.at(EVENT_TIME),
                "processing-policy-v1",
                java.time.Duration.ofDays(30));
        var service = new IngestionService(
                ledger,
                lifecycle,
                source -> new SourcePreparers(List.of(preparer)),
                failingExtractionFactory(),
                new MemoryRunLedger(),
                projection,
                events,
                clock,
                NoopDiagnosticSink.INSTANCE,
                new SynchronousKeyedExecutionGuard(),
                lifecycleSupport);

        IngestSourceResult result = service.ingest(new IngestSourceCommand(
                Path.of("inbox/source.html"), observation, key, Instant.EPOCH));

        assertThat(result.duplicate()).isTrue();
        assertThat(result.extractionResultOptional()).isEmpty();
        assertThat(preparer.written).isZero();
        assertThat(projection.requests).isEmpty();
        assertThat(events.events()).isEmpty();
        assertThat(terminal).hasValue(observation);
        assertThat(ledger.find(observation)).get()
                .extracting(IngestionRecord::status)
                .isEqualTo(IngestionStatus.SOURCE_ARCHIVED);
    }

    @Test
    void complete_receipt_reprojects_and_publishes_a_public_field_update() {
        var key = new SourceKey("ABC123");
        var observation = new ObservationId("delivery-current");
        var ledger = new MemoryLedger();
        var lifecycle = new MemoryLifecycle();
        var preparer = new CountingPreparer();
        var projection = new CollectingProjection();
        var events = new RecordingControlEventPublisher();
        var lifecycleSupport = new IngestionLifecycleSupport(
                command -> Optional.of(new ConfirmationReceiptReplayResult(java.util.Map.of(
                        "masks", new LifecycleWriteResult(
                                observation,
                                "masks",
                                EffectiveTime.at(EVENT_TIME),
                                0, 0, 0, 1, 0, 4,
                                new ProjectionGeneration(2), true)))),
                (observationId, completedAt, retention) -> { },
                () -> EffectiveTime.at(EVENT_TIME),
                "processing-policy-v1",
                java.time.Duration.ofDays(30));
        var service = new IngestionService(
                ledger,
                lifecycle,
                source -> new SourcePreparers(List.of(preparer)),
                failingExtractionFactory(),
                new MemoryRunLedger(),
                projection,
                events,
                clock,
                NoopDiagnosticSink.INSTANCE,
                new SynchronousKeyedExecutionGuard(),
                lifecycleSupport);

        IngestSourceResult result = service.ingest(new IngestSourceCommand(
                Path.of("inbox/source.html"), observation, key, Instant.EPOCH));

        assertThat(result.duplicate()).isTrue();
        assertThat(result.extractionResultOptional()).isEmpty();
        assertThat(preparer.written).isZero();
        assertThat(projection.requests).singleElement().satisfies(request -> {
            assertThat(request.runId()).isEqualTo("run-1");
            assertThat(request.artifactName()).isEqualTo("masks");
        });
        assertArtifactsChanged(events, "run-1", List.of("masks"));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(booleans = {true, false})
    void preparedReceiptIsReadOnlyUntilPromotionAndRevalidatedBeforeReuse(boolean stillAvailable) {
        var key = new SourceKey("ABC123");
        var observation = new ObservationId("prepared-delivery");
        var ledger = new MemoryLedger();
        var lifecycle = new MemoryLifecycle();
        var runLedger = new MemoryRunLedger();
        var preparer = new CountingPreparer();
        var replays = new java.util.concurrent.atomic.AtomicInteger();
        var replay = new com.iocextractor.application.port.in.artifact.lifecycle.ReplayConfirmationReceiptUseCase() {
            public boolean hasReusableReceipt(ConfirmationReceiptReplayCommand command) { return true; }
            public Optional<ConfirmationReceiptReplayResult> replay(ConfirmationReceiptReplayCommand command) {
                replays.incrementAndGet();
                return stillAvailable ? Optional.of(new ConfirmationReceiptReplayResult(java.util.Map.of(
                        "masks", new LifecycleWriteResult(observation, "masks", EffectiveTime.at(EVENT_TIME),
                                0, 1, 0, 4, new ProjectionGeneration(1), false)))) : Optional.empty();
            }
        };
        var service = new IngestionService(ledger, lifecycle,
                source -> new SourcePreparers(List.of(preparer)),
                stillAvailable ? failingExtractionFactory() : extractionFactory(confirmation ->
                        new LifecycleWriteResult(observation, confirmation.artifactName(), EffectiveTime.at(EVENT_TIME),
                                1, 0, 0, 1, new ProjectionGeneration(1), true)), runLedger,
                new CollectingProjection(), new RecordingControlEventPublisher(), clock,
                NoopDiagnosticSink.INSTANCE, new SynchronousKeyedExecutionGuard(),
                new IngestionLifecycleSupport(replay, (id, at, retention) -> { },
                        () -> EffectiveTime.at(EVENT_TIME), "processing-policy-v1", java.time.Duration.ofDays(30)));
        var source = new SourceUnit(observation, key, Path.of("inbox/source.html"),
                Path.of("processing/source.html"), Instant.EPOCH);
        try (var prepared = service.prepare(new IngestSourceCommand(source, null))) {
            assertThat(replays).hasValue(0);
            assertThat(ledger.find(observation)).isEmpty();
            assertThat(preparer.written).isZero();
            var result = prepared.promote();
            assertThat(result.duplicate()).isEqualTo(stillAvailable);
            assertThat(result.status()).isEqualTo(IngestionStatus.SOURCE_ARCHIVED);
            assertThat(preparer.written).isEqualTo(stillAvailable ? 0 : 1);
            assertThatThrownBy(prepared::promote).hasMessage("Prepared document is already consumed");
        }
        assertThat(replays).hasValue(1);
        assertThat(lifecycle.events).containsExactly("archive");
        assertThat(runLedger.status).isEqualTo(IngestRunStatus.COMPLETED);
    }

    @Test
    void preparedRetryResumesOwnedClaimWithoutReclaimingOrPreparingTwice() {
        var observation = new ObservationId("prepared-retry");
        var source = new SourceUnit(observation, new SourceKey("ABC123"),
                Path.of("inbox/source.html"), Path.of("processing/source.html"), Instant.EPOCH);
        var ledger = new MemoryLedger();
        ledger.markClaimed(source);
        ledger.claimFailure = new IllegalStateException("An owned retry must not claim again");
        var lifecycle = new MemoryLifecycle();
        var runLedger = new MemoryRunLedger();
        var preparer = new CountingPreparer();
        var service = new IngestionService(ledger, lifecycle,
                unit -> new SourcePreparers(List.of(preparer)), extractionFactory(),
                runLedger, new CollectingProjection(), new RecordingControlEventPublisher(), clock);

        try (var prepared = service.prepare(new IngestSourceCommand(source, null))) {
            assertThat(preparer.written).isEqualTo(1);
            var result = prepared.promote();
            assertThat(result.status()).isEqualTo(IngestionStatus.SOURCE_ARCHIVED);
            assertThat(result.extractionResultOptional()).hasValueSatisfying(extraction ->
                    assertThat(extraction.writtenPerArtifact()).containsEntry("masks", 1));
        }
        assertThat(preparer.written).isEqualTo(1);
        assertThat(lifecycle.events).containsExactly("archive");
        assertThat(runLedger.status).isEqualTo(IngestRunStatus.COMPLETED);
    }

    @Test
    void promotionOfPreparedWorkThatBecameTerminalDoesNotWriteOrArchiveAgain() {
        var observation = new ObservationId("already-settled-delivery");
        var source = new SourceUnit(observation, new SourceKey("ABC123"),
                Path.of("inbox/source.html"), Path.of("processing/source.html"), Instant.EPOCH);
        var ledger = new MemoryLedger();
        var lifecycle = new MemoryLifecycle();
        var runLedger = new MemoryRunLedger();
        var projection = new CollectingProjection();
        var events = new RecordingControlEventPublisher();
        var service = new IngestionService(ledger, lifecycle,
                unit -> new SourcePreparers(List.of(new CountingPreparer())), extractionFactory(),
                runLedger, projection, events, clock);

        try (var prepared = service.prepare(new IngestSourceCommand(source, null))) {
            ledger.markClaimed(source);
            ledger.markFailed(observation, source.key(), "another attempt finished the occurrence");

            var result = prepared.promote();

            assertThat(result.status()).isEqualTo(IngestionStatus.FAILED);
            assertThat(result.extractionResultOptional()).isEmpty();
        }
        assertThat(runLedger.status).isEqualTo(IngestRunStatus.FAILED);
        assertThat(lifecycle.events).isEmpty();
        assertThat(projection.requests).isEmpty();
        assertThat(events.events()).isEmpty();
    }

    @Test
    void cancellingPreparedDocumentClosesRunWithoutClaimingOrWritingCanonicalStorage() {
        var key = new SourceKey("ABC123");
        var observation = new ObservationId("cancelled-delivery");
        var ledger = new MemoryLedger();
        var lifecycle = new MemoryLifecycle();
        var runLedger = new MemoryRunLedger();
        var projection = new CollectingProjection();
        var service = new IngestionService(ledger, lifecycle,
                source -> new SourcePreparers(List.of(new CountingPreparer())), extractionFactory(),
                runLedger, projection, new RecordingControlEventPublisher(), clock);
        var source = new SourceUnit(observation, key, Path.of("inbox/source.html"),
                Path.of("processing/source.html"), Instant.EPOCH);
        var prepared = service.prepare(new IngestSourceCommand(source, null));
        prepared.close();
        prepared.close();
        assertThat(runLedger.status).isEqualTo(IngestRunStatus.FAILED);
        assertThat(ledger.find(observation)).isEmpty();
        assertThat(lifecycle.events).isEmpty();
        assertThat(projection.requests).isEmpty();
        assertThatThrownBy(prepared::promote).hasMessage("Prepared document is already consumed");
    }

    @Test
    void recovery_marks_processing_orphans_as_failed() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        var lifecycle = new MemoryLifecycle();
        lifecycle.processingSources = List.of(new ArchivedSourceUnit(
                key, Path.of("processing/abc123-source.html"), Instant.parse("2026-06-22T00:00:00Z")));
        var service = new IngestionService(ledger, lifecycle, source -> new SourcePreparers(List.of()),
                extractionFactory());

        var results = service.recoverIncomplete();

        assertThat(results).singleElement()
                .extracting(IngestSourceResult::status)
                .isEqualTo(IngestionStatus.FAILED);
        assertThat(ledger.find(key)).get()
                .extracting(IngestionRecord::status)
                .isEqualTo(IngestionStatus.FAILED);
        assertThat(lifecycle.events).containsExactly("failRecovered");
    }

    @Test
    void recoveryReReadsLedgerStateAfterScanningIncompleteRecords() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        var claimedSnapshot = new IngestionRecord(key, IngestionStatus.CLAIMED,
                Path.of("inbox/source.html"), Path.of("processing/source.html"), null,
                Instant.EPOCH, Instant.EPOCH, null);
        ledger.incompleteRecords = List.of(claimedSnapshot);
        ledger.record = new IngestionRecord(key, IngestionStatus.SOURCE_ARCHIVED,
                claimedSnapshot.originalPath(), claimedSnapshot.processingPath(), Path.of("done/source.html"),
                claimedSnapshot.detectedAt(), claimedSnapshot.detectedAt(), null);
        var lifecycle = new MemoryLifecycle();
        var service = new IngestionService(ledger, lifecycle, source -> {
            throw new AssertionError("a stale CLAIMED snapshot must not restart extraction");
        }, extractionFactory());

        var results = service.recoverIncomplete();

        assertThat(results).singleElement()
                .extracting(IngestSourceResult::status)
                .isEqualTo(IngestionStatus.SOURCE_ARCHIVED);
        assertThat(lifecycle.events).isEmpty();
    }

    @Test
    void restartRecoveryDoesNotCreateAnotherRunForTerminalSource() {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        var lifecycle = new MemoryLifecycle();
        var runLedger = new MemoryRunLedger();
        var firstProcess = new IngestionService(
                ledger, lifecycle, source -> new SourcePreparers(List.of(new CountingPreparer())),
                extractionFactory(), runLedger, new CollectingProjection(),
                new RecordingControlEventPublisher(), clock);

        IngestSourceResult first = firstProcess.ingest(new IngestSourceCommand(
                Path.of("inbox/source.html"), key, Instant.EPOCH));
        var restartedProcess = new IngestionService(
                ledger, lifecycle, source -> {
                    throw new AssertionError("terminal source must not be extracted after restart");
                }, extractionFactory(), runLedger, new CollectingProjection(),
                new RecordingControlEventPublisher(), clock);

        assertThat(first.status()).isEqualTo(IngestionStatus.SOURCE_ARCHIVED);
        assertThat(restartedProcess.recoverIncomplete()).isEmpty();
        assertThat(runLedger.starts).isOne();
    }

    @Test
    void serializesConcurrentEntryPointsForTheSameSourceKey() throws Exception {
        var key = new SourceKey("ABC123");
        var ledger = new MemoryLedger();
        var lifecycle = new MemoryLifecycle();
        var guard = new SynchronousKeyedExecutionGuard();
        var factoryEntered = new CountDownLatch(1);
        var releaseFactory = new CountDownLatch(1);
        var factoryCalls = new AtomicInteger();
        var service = new IngestionService(
                ledger,
                lifecycle,
                source -> {
                    factoryCalls.incrementAndGet();
                    factoryEntered.countDown();
                    await(releaseFactory);
                    return new SourcePreparers(List.of(new CountingPreparer()));
                },
                extractionFactory(),
                new MemoryRunLedger(),
                new CollectingProjection(),
                new RecordingControlEventPublisher(),
                clock,
                NoopDiagnosticSink.INSTANCE,
                guard);

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = executor.submit(() -> service.ingest(new IngestSourceCommand(
                    Path.of("inbox/source.html"), key, Instant.EPOCH)));
            assertThat(factoryEntered.await(5, TimeUnit.SECONDS)).isTrue();

            var second = executor.submit(() -> service.ingest(new IngestSourceCommand(
                    Path.of("inbox/source-copy.html"), key, Instant.EPOCH)));
            awaitWaitingCaller(guard);

            assertThat(factoryCalls).hasValue(1);
            releaseFactory.countDown();

            assertThat(first.get(5, TimeUnit.SECONDS).duplicate()).isFalse();
            assertThat(second.get(5, TimeUnit.SECONDS).duplicate()).isTrue();
        } finally {
            releaseFactory.countDown();
        }

        assertThat(factoryCalls).hasValue(1);
        assertThat(lifecycle.events).containsExactly("claim", "archive", "archiveDuplicate");
    }

    private static void awaitWaitingCaller(SynchronousKeyedExecutionGuard guard) {
        long deadline = System.nanoTime() + java.time.Duration.ofSeconds(5).toNanos();
        while (guard.snapshot().waiting() == 0 && System.nanoTime() < deadline) {
            Thread.onSpinWait();
        }
        assertThat(guard.snapshot().waiting()).isOne();
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) {
                throw new AssertionError("timed out waiting for test coordination");
            }
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new AssertionError("test coordination interrupted", failure);
        }
    }

    private IocExtractionServiceFactory extractionFactory() {
        return extractionFactory(null);
    }

    private IocExtractionServiceFactory extractionFactory(
            com.iocextractor.application.port.out.artifact.lifecycle.CanonicalArtifactWriter writer) {
        return new IocExtractionServiceFactory(
                com.iocextractor.application.TestDocumentSourceWorkspace.reader(source -> "example.com"),
                new com.iocextractor.domain.refang.ReplacementRefanger(List.of()),
                com.iocextractor.application.TestDocumentSourceWorkspace.extractor(text -> new ExtractionOutcome(
                        List.of(new RawIndicator("example.com", IndicatorType.DOMAIN, 0)), List.of())),
                com.iocextractor.application.TestDocumentSourceWorkspace.noMarkers(),
                false,
                "daemon",
                new NoopPipelineObserver(),
                NoopDiagnosticSink.INSTANCE,
                FailurePolicy.failFast(), 10_000, new MemoryRepository(), writer,
                (artifact, row) -> Optional.of(new com.iocextractor.application.artifact.ArtifactRowKey(row.value("value"))),
                NoopPipelineDecisionTracer.INSTANCE,
                preparers -> occurrence -> {
                    var classified = new ClassifiedIndicator(occurrence.indicator(),
                            classificationDecision(occurrence.indicator()));
                    return Result.success(preparers.stream().flatMap(preparer ->
                            preparer.prepare(List.of(classified)).value().rows().snapshot().stream().map(row ->
                                    new com.iocextractor.application.artifact.RoutedArtifactCandidate(preparer.name(), row)))
                            .toList());
                }, java.util.Map.of("masks", com.iocextractor.application.artifact.policy.ArtifactWritePolicy.keepFirst(),
                        "hashes", com.iocextractor.application.artifact.policy.ArtifactWritePolicy.keepFirst(),
                        "ip_list", com.iocextractor.application.artifact.policy.ArtifactWritePolicy.keepFirst()),
                com.iocextractor.application.TestDocumentWorkspace.factory((artifact, row) -> Optional.of(
                        new com.iocextractor.application.artifact.ArtifactRowKey(row.value("value")))));
    }

    private IocExtractionServiceFactory failingExtractionFactory() {
        return failingExtractionFactory(new IllegalStateException("read failed"));
    }

    private IocExtractionServiceFactory failingExtractionFactory(RuntimeException failure) {
        return new IocExtractionServiceFactory(
                com.iocextractor.application.TestDocumentSourceWorkspace.reader(source -> {
                    throw failure;
                }),
                new com.iocextractor.domain.refang.ReplacementRefanger(List.of()),
                com.iocextractor.application.TestDocumentSourceWorkspace.extractor(text -> new ExtractionOutcome(
                        List.of(new RawIndicator("example.com", IndicatorType.DOMAIN, 0)), List.of())),
                com.iocextractor.application.TestDocumentSourceWorkspace.noMarkers(),
                false,
                "daemon",
                new NoopPipelineObserver(),
                NoopDiagnosticSink.INSTANCE,
                FailurePolicy.failFast(), 10_000, new MemoryRepository(), null,
                (artifact, row) -> Optional.of(new com.iocextractor.application.artifact.ArtifactRowKey(row.value("value"))),
                NoopPipelineDecisionTracer.INSTANCE,
                preparers -> occurrence -> {
                    var classified = new ClassifiedIndicator(occurrence.indicator(),
                            classificationDecision(occurrence.indicator()));
                    return Result.success(preparers.stream().flatMap(preparer ->
                            preparer.prepare(List.of(classified)).value().rows().snapshot().stream().map(row ->
                                    new com.iocextractor.application.artifact.RoutedArtifactCandidate(preparer.name(), row)))
                            .toList());
                }, java.util.Map.of("masks", com.iocextractor.application.artifact.policy.ArtifactWritePolicy.keepFirst(),
                        "hashes", com.iocextractor.application.artifact.policy.ArtifactWritePolicy.keepFirst(),
                        "ip_list", com.iocextractor.application.artifact.policy.ArtifactWritePolicy.keepFirst()),
                com.iocextractor.application.TestDocumentWorkspace.factory((artifact, row) -> Optional.of(
                        new com.iocextractor.application.artifact.ArtifactRowKey(row.value("value")))));
    }

    private ClassificationDecision classificationDecision(Indicator indicator) {
        return new ClassificationDecision(
                new IndicatorFeatures(indicator.value(), indicator.value(), false, false, false,
                        HostKind.REGISTRABLE),
                0, List.of(), new MaskMatch("u:hAS", "h:dAS"));
    }

    private void assertArtifactsChanged(RecordingControlEventPublisher events,
                                        String runId,
                                        List<String> artifactNames) {
        assertThat(events.events()).singleElement()
                .isInstanceOfSatisfying(CanonicalArtifactsChanged.class, event -> {
                    assertThat(event.operationId()).isEqualTo(runId);
                    assertThat(event.affectedArtifacts()).containsExactlyElementsOf(artifactNames);
                    assertThat(event.metadata().eventId()).isEqualTo("canonical-artifacts-changed:" + runId);
                    assertThat(event.metadata().eventType()).isEqualTo(CanonicalArtifactsChanged.EVENT_TYPE);
                    assertThat(event.metadata().eventVersion()).isEqualTo(CanonicalArtifactsChanged.EVENT_VERSION);
                    assertThat(event.metadata().occurredAt()).isEqualTo(EVENT_TIME);
                    assertThat(event.metadata().correlationId()).isEqualTo(runId);
                    assertThat(event.metadata().causationId()).isNull();
                });
    }

    private static final class CountingPreparer implements ArtifactPreparer {
        private final String name;
        private int written;

        private CountingPreparer() {
            this("masks");
        }

        private CountingPreparer(String name) {
            this.name = name;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public Result<ArtifactWritePlan> prepare(List<ClassifiedIndicator> indicators) {
            written += indicators.size();
            var rows = indicators.stream()
                    .map(indicator -> new PreparedArtifactRow(ArtifactRow.ordered(
                            java.util.Map.of("value", indicator.indicator().value())), Optional.empty()))
                    .toList();
            return Result.success(new ArtifactWritePlan(name, List.of("value"), rows,
                    new ArtifactIdSequence(ArtifactIdStrategy.ASCENDING, 1)));
        }
    }

    private static final class MemoryRepository implements CanonicalArtifactRepository {
        @Override
        public CanonicalArtifact load(String artifactName) {
            throw new UnsupportedOperationException();
        }

        @Override
        public CanonicalWriteResult write(String artifactName, CanonicalArtifact artifact) {
            return new CanonicalWriteResult(artifact.rows().size(), artifact.rows().isEmpty() ? 0 : 1);
        }
    }

    private static final class CollectingProjection implements ArtifactProjection {
        private final List<ArtifactProjectionCommand> requests = new ArrayList<>();
        private final ArtifactProjectionResult outcome;

        private CollectingProjection() {
            this(ArtifactProjectionResult.clean(0));
        }

        private CollectingProjection(ArtifactProjectionResult outcome) {
            this.outcome = outcome;
        }

        @Override
        public ArtifactProjectionResult project(ArtifactProjectionCommand request) {
            requests.add(request);
            return outcome;
        }
    }

    private static final class MemoryRunLedger implements RunLedger {
        private IngestRunStatus status;
        private int starts;
        private RuntimeException markDbCommittedFailure;
        private RuntimeException markFailedFailure;

        @Override
        public IngestRun startIngest(String sourceKey, List<String> artifacts) {
            starts++;
            status = IngestRunStatus.STARTED;
            return new IngestRun("run-" + starts, sourceKey, status, artifacts, Instant.EPOCH, Instant.EPOCH, null);
        }

        @Override
        public void markDbCommitted(String runId) {
            if (markDbCommittedFailure != null) {
                throw markDbCommittedFailure;
            }
            status = IngestRunStatus.DB_COMMITTED;
        }

        @Override
        public void markProjectionCompleted(String runId) {
            status = IngestRunStatus.PROJECTION_COMPLETED;
        }

        @Override
        public void markCompleted(String runId) {
            status = IngestRunStatus.COMPLETED;
        }

        @Override
        public void markFailed(String runId, String reason) {
            if (markFailedFailure != null) {
                throw markFailedFailure;
            }
            status = IngestRunStatus.FAILED;
        }

        @Override
        public List<IngestRun> findIncompleteIngestRuns() {
            return List.of();
        }
    }

    private static final class MemoryLifecycle implements SourceLifecycle {
        private final List<String> events = new ArrayList<>();
        private List<ArchivedSourceUnit> processingSources = List.of();
        private RuntimeException claimFailure;
        private RuntimeException failClaimedFailure;
        private RuntimeException findProcessingFailure;
        private RuntimeException failRecoveredFailure;

        @Override
        public SourceUnit claim(Path source,
                                ObservationId observationId,
                                SourceKey key,
                                Instant detectedAt) {
            events.add("claim");
            if (claimFailure != null) {
                throw claimFailure;
            }
            return new SourceUnit(
                    observationId, key, source, Path.of("processing/" + source.getFileName()), detectedAt);
        }

        @Override
        public Path archive(SourceUnit unit) {
            events.add("archive");
            return Path.of("done/" + unit.processingPath().getFileName());
        }

        @Override
        public Path archive(ArchivedSourceUnit source) {
            events.add("archiveRecovered");
            return Path.of("done/" + source.processingPath().getFileName());
        }

        @Override
        public Path archiveDuplicate(Path source, SourceKey key) {
            events.add("archiveDuplicate");
            return Path.of("done/" + source.getFileName());
        }

        @Override
        public Path fail(SourceUnit unit, String reason) {
            events.add("fail");
            if (failClaimedFailure != null) {
                throw failClaimedFailure;
            }
            return Path.of("failed/" + unit.processingPath().getFileName());
        }

        @Override
        public Path fail(ArchivedSourceUnit source, String reason) {
            events.add("failRecovered");
            if (failRecoveredFailure != null) {
                throw failRecoveredFailure;
            }
            return Path.of("failed/" + source.processingPath().getFileName());
        }

        @Override
        public List<ArchivedSourceUnit> findProcessingSources() {
            if (findProcessingFailure != null) {
                throw findProcessingFailure;
            }
            return processingSources;
        }
    }

    private static final class MemoryLedger implements IngestionLedger {
        private IngestionRecord record;
        private List<IngestionRecord> incompleteRecords;
        private RuntimeException claimFailure;
        private RuntimeException markFailedFailure;
        private IngestionLedgerTransition claimTransition;
        private IngestionLedgerTransition archiveTransition;

        @Override
        public Optional<IngestionRecord> find(ObservationId observationId) {
            return Optional.ofNullable(record)
                    .filter(item -> item.observationId().equals(observationId));
        }

        @Override
        public IngestionLedgerTransition markClaimed(SourceUnit unit) {
            if (claimFailure != null) {
                throw claimFailure;
            }
            if (claimTransition != null) {
                return claimTransition;
            }
            if (record != null) {
                return record.status() == IngestionStatus.CLAIMED
                        ? IngestionLedgerTransition.ALREADY_APPLIED
                        : IngestionLedgerTransition.CONFLICT;
            }
            record = new IngestionRecord(unit.observationId(), unit.key(), IngestionStatus.CLAIMED,
                    unit.originalPath(), unit.processingPath(), null,
                    unit.detectedAt(), unit.detectedAt(), null);
            return IngestionLedgerTransition.APPLIED;
        }

        @Override
        public IngestionLedgerTransition markSourceArchived(ObservationId observationId, Path archivedPath) {
            if (archiveTransition != null) {
                return archiveTransition;
            }
            if (record == null) {
                return IngestionLedgerTransition.MISSING;
            }
            if (record.status() == IngestionStatus.SOURCE_ARCHIVED) {
                return IngestionLedgerTransition.ALREADY_APPLIED;
            }
            if (record.status() != IngestionStatus.CLAIMED) {
                return IngestionLedgerTransition.CONFLICT;
            }
            record = new IngestionRecord(observationId, record.key(), IngestionStatus.SOURCE_ARCHIVED,
                    record.originalPath(), record.processingPath(), archivedPath,
                    record.detectedAt(), record.detectedAt(), null);
            return IngestionLedgerTransition.APPLIED;
        }

        @Override
        public IngestionLedgerTransition markFailed(ObservationId observationId,
                                                     SourceKey key,
                                                     String reason) {
            if (markFailedFailure != null) {
                throw markFailedFailure;
            }
            if (record != null && record.status() == IngestionStatus.FAILED) {
                return IngestionLedgerTransition.ALREADY_APPLIED;
            }
            if (record != null && record.status() == IngestionStatus.SOURCE_ARCHIVED) {
                return IngestionLedgerTransition.CONFLICT;
            }
            Path originalPath = record == null ? Path.of("unknown") : record.originalPath();
            Path processingPath = record == null ? Path.of("unknown") : record.processingPath();
            record = new IngestionRecord(observationId, key, IngestionStatus.FAILED,
                    originalPath, processingPath, null,
                    Instant.EPOCH, Instant.EPOCH, reason);
            return IngestionLedgerTransition.APPLIED;
        }

        @Override
        public IngestionLedgerTransition recordRejected(SourceUnit source, Path failedPath, String code) {
            throw new AssertionError("Ordered rejection belongs to the admission handler");
        }

        @Override
        public List<IngestionRecord> findIncomplete() {
            if (incompleteRecords != null) {
                return incompleteRecords;
            }
            return record != null && record.status() == IngestionStatus.CLAIMED
                    ? List.of(record)
                    : List.of();
        }
    }
}
