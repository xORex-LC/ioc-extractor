package com.iocextractor.application.ingest;

import com.iocextractor.application.artifact.CanonicalArtifactsChanged;
import com.iocextractor.application.port.in.ExtractionCommand;
import com.iocextractor.application.port.in.ExtractionResult;
import com.iocextractor.application.port.in.ingest.IngestSourceCommand;
import com.iocextractor.application.port.in.ingest.IngestSourceResult;
import com.iocextractor.application.port.in.ingest.IngestSourceUseCase;
import com.iocextractor.application.port.in.ingest.IngestionRejectionResult;
import com.iocextractor.application.port.in.ingest.RejectIngestionUseCase;
import com.iocextractor.application.port.in.ingest.RecoverIngestionUseCase;
import com.iocextractor.application.artifact.NoopArtifactProjection;
import com.iocextractor.application.artifact.NoopRunLedger;
import com.iocextractor.application.port.out.artifact.ArtifactProjection;
import com.iocextractor.application.port.out.artifact.ArtifactProjectionCommand;
import com.iocextractor.application.port.out.artifact.RunLedger;
import com.iocextractor.application.port.out.ingest.IngestionLedger;
import com.iocextractor.application.port.out.ingest.SourceLifecycle;
import com.iocextractor.application.port.out.ingest.SourcePreparerFactory;
import com.iocextractor.application.artifact.lifecycle.ConfirmationReceiptReplayCommand;
import com.iocextractor.application.artifact.lifecycle.ObservationId;
import com.iocextractor.application.ingest.admission.DocumentAdmissionService;
import com.iocextractor.application.ingest.admission.DocumentTerminalOutcome;
import com.iocextractor.application.observation.RegisteredObservation;
import com.iocextractor.application.service.IocExtractionServiceFactory;
import com.iocextractor.platform.concurrent.KeyedExecutionGuard;
import com.iocextractor.platform.concurrent.SynchronousKeyedExecutionGuard;
import com.iocextractor.platform.concurrent.WorkKey;
import com.iocextractor.platform.events.ControlEventPublisher;
import com.iocextractor.platform.events.NoopControlEventPublisher;
import com.iocextractor.platform.diagnostics.Diagnostic;
import com.iocextractor.diagnostics.DiagnosticCategory;
import com.iocextractor.diagnostics.IocDiagnosticCode;
import com.iocextractor.diagnostics.DiagnosticException;
import com.iocextractor.platform.diagnostics.DiagnosticFactory;
import com.iocextractor.diagnostics.codes.IngestDiagnosticCodes;
import com.iocextractor.platform.diagnostics.sink.DiagnosticSink;
import com.iocextractor.platform.diagnostics.sink.NoopDiagnosticSink;

import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Application orchestration for whole-file ingest. It coordinates source
 * ownership, durable status updates and the existing IOC extraction pipeline;
 * adapters remain responsible for file discovery, hashing and physical storage.
 * Instances that share a source namespace and ingestion ledger must also share
 * one {@link KeyedExecutionGuard}. Convenience constructors create a private
 * guard and therefore provide exclusion only among calls to that service instance.
 */
public final class IngestionService implements IngestSourceUseCase, RecoverIngestionUseCase, RejectIngestionUseCase,
        com.iocextractor.application.port.in.ingest.PrepareIngestionUseCase {

    private final IngestionLedger ledger;
    private final SourceLifecycle sourceLifecycle;
    private final SourcePreparerFactory sourcePreparerFactory;
    private final IocExtractionServiceFactory extractionFactory;
    private final RunLedger runLedger;
    private final ArtifactProjection projection;
    private final ControlEventPublisher eventPublisher;
    private final Clock clock;
    private final DiagnosticSink diagnosticSink;
    private final DiagnosticFactory diagnostics;
    private final KeyedExecutionGuard executionGuard;
    private final IngestionLifecycleSupport lifecycleSupport;
    private final DocumentAdmissionService documentAdmissions;

    public IngestionService(IngestionLedger ledger,
                            SourceLifecycle sourceLifecycle,
                            SourcePreparerFactory sourcePreparerFactory,
                            IocExtractionServiceFactory extractionFactory) {
        this(ledger, sourceLifecycle, sourcePreparerFactory, extractionFactory,
                new NoopRunLedger(), NoopArtifactProjection.INSTANCE);
    }

    public IngestionService(IngestionLedger ledger,
                            SourceLifecycle sourceLifecycle,
                            SourcePreparerFactory sourcePreparerFactory,
                            IocExtractionServiceFactory extractionFactory,
                            RunLedger runLedger,
                            ArtifactProjection projection) {
        this(ledger, sourceLifecycle, sourcePreparerFactory, extractionFactory, runLedger, projection,
                NoopControlEventPublisher.INSTANCE, Clock.systemUTC(), NoopDiagnosticSink.INSTANCE,
                new SynchronousKeyedExecutionGuard());
    }

    public IngestionService(IngestionLedger ledger,
                            SourceLifecycle sourceLifecycle,
                            SourcePreparerFactory sourcePreparerFactory,
                            IocExtractionServiceFactory extractionFactory,
                            RunLedger runLedger,
                            ArtifactProjection projection,
                            ControlEventPublisher eventPublisher,
                            Clock clock) {
        this(ledger, sourceLifecycle, sourcePreparerFactory, extractionFactory, runLedger, projection,
                eventPublisher, clock, NoopDiagnosticSink.INSTANCE, new SynchronousKeyedExecutionGuard());
    }

    public IngestionService(IngestionLedger ledger,
                            SourceLifecycle sourceLifecycle,
                            SourcePreparerFactory sourcePreparerFactory,
                            IocExtractionServiceFactory extractionFactory,
                            RunLedger runLedger,
                            ArtifactProjection projection,
                            ControlEventPublisher eventPublisher,
                            Clock clock,
                            DiagnosticSink diagnosticSink) {
        this(ledger, sourceLifecycle, sourcePreparerFactory, extractionFactory, runLedger, projection,
                eventPublisher, clock, diagnosticSink, new SynchronousKeyedExecutionGuard());
    }

    /**
     * Creates a fully wired service. Callers composing multiple service instances
     * over the same source namespace and ledger must supply the same execution guard.
     */
    public IngestionService(IngestionLedger ledger,
                            SourceLifecycle sourceLifecycle,
                            SourcePreparerFactory sourcePreparerFactory,
                            IocExtractionServiceFactory extractionFactory,
                            RunLedger runLedger,
                            ArtifactProjection projection,
                            ControlEventPublisher eventPublisher,
                            Clock clock,
                            DiagnosticSink diagnosticSink,
                            KeyedExecutionGuard executionGuard) {
        this(ledger, sourceLifecycle, sourcePreparerFactory, extractionFactory,
                runLedger, projection, eventPublisher, clock, diagnosticSink, executionGuard, null, null);
    }

    /** Creates a fully wired service with optional fixed-validity receipt replay. */
    public IngestionService(IngestionLedger ledger,
                            SourceLifecycle sourceLifecycle,
                            SourcePreparerFactory sourcePreparerFactory,
                            IocExtractionServiceFactory extractionFactory,
                            RunLedger runLedger,
                            ArtifactProjection projection,
                            ControlEventPublisher eventPublisher,
                            Clock clock,
                            DiagnosticSink diagnosticSink,
                            KeyedExecutionGuard executionGuard,
                            IngestionLifecycleSupport lifecycleSupport) {
        this(ledger, sourceLifecycle, sourcePreparerFactory, extractionFactory,
                runLedger, projection, eventPublisher, clock, diagnosticSink,
                executionGuard, lifecycleSupport, null);
    }

    /** Creates a fully wired service with optional ordered-document recovery. */
    public IngestionService(IngestionLedger ledger,
                            SourceLifecycle sourceLifecycle,
                            SourcePreparerFactory sourcePreparerFactory,
                            IocExtractionServiceFactory extractionFactory,
                            RunLedger runLedger,
                            ArtifactProjection projection,
                            ControlEventPublisher eventPublisher,
                            Clock clock,
                            DiagnosticSink diagnosticSink,
                            KeyedExecutionGuard executionGuard,
                            IngestionLifecycleSupport lifecycleSupport,
                            DocumentAdmissionService documentAdmissions) {
        this.ledger = Objects.requireNonNull(ledger, "ledger");
        this.sourceLifecycle = Objects.requireNonNull(sourceLifecycle, "sourceLifecycle");
        this.sourcePreparerFactory = Objects.requireNonNull(sourcePreparerFactory, "sourcePreparerFactory");
        this.extractionFactory = Objects.requireNonNull(extractionFactory, "extractionFactory");
        this.runLedger = Objects.requireNonNull(runLedger, "runLedger");
        this.projection = Objects.requireNonNull(projection, "projection");
        this.eventPublisher = Objects.requireNonNull(eventPublisher, "eventPublisher");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.diagnosticSink = Objects.requireNonNull(diagnosticSink, "diagnosticSink");
        this.diagnostics = new DiagnosticFactory(clock);
        this.executionGuard = Objects.requireNonNull(executionGuard, "executionGuard");
        this.lifecycleSupport = lifecycleSupport;
        this.documentAdmissions = documentAdmissions;
    }

    @Override
    public IngestSourceResult ingest(IngestSourceCommand command) {
        Objects.requireNonNull(command, "command");
        return executionGuard.execute(workKey(command.key()), () -> ingestGuarded(command));
    }

    @Override
    public com.iocextractor.application.port.in.ingest.PreparedIngestion prepare(IngestSourceCommand command) {
        Objects.requireNonNull(command, "command");
        SourceUnit unit = command.claimedSourceOptional().orElseThrow(
                () -> new IllegalArgumentException("Parallel preparation requires a durable claimed source"));
        var preparers = sourcePreparerFactory.createFor(unit);
        var run = runLedger.startIngest(unit.key().value(), preparers.artifactNames());
        try {
            // A null context means lifecycle is disabled. A null extraction below means
            // the committed receipt supplies preparation during replay; PreparedDocument handles both.
            var context = lifecycleSupport == null ? null : lifecycleSupport.context(unit, preparers.artifactNames().size());
            boolean reusable = lifecycleSupport != null && lifecycleSupport.receiptReplay()
                    .hasReusableReceipt(new ConfirmationReceiptReplayCommand(context));
            var extraction = reusable ? null : extractionFactory.create(preparers.preparers(), NoopArtifactProjection.INSTANCE)
                    .prepare(new ExtractionCommand(run.runId(), unit.processingPath(), false, context,
                            command.registration(), unit.originalFilename()));
            return new PreparedDocument(command, run, extraction);
        } catch (RuntimeException failure) {
            try { runLedger.markFailed(run.runId(), failure.getMessage()); }
            catch (RuntimeException accounting) { failure.addSuppressed(accounting); }
            throw failure;
        }
    }

    private final class PreparedDocument implements com.iocextractor.application.port.in.ingest.PreparedIngestion {
        private final IngestSourceCommand command;
        private final com.iocextractor.application.artifact.IngestRun run;
        private final com.iocextractor.application.port.in.PreparedExtraction extraction;
        private boolean attempted;
        private boolean closed;

        private PreparedDocument(IngestSourceCommand command, com.iocextractor.application.artifact.IngestRun run,
                                 com.iocextractor.application.port.in.PreparedExtraction extraction) {
            this.command = command;
            this.run = run;
            this.extraction = extraction;
        }

        @Override
        public IngestSourceResult promote() {
            if (attempted || closed) { throw new IllegalStateException("Prepared document is already consumed"); }
            attempted = true;
            return executionGuard.execute(workKey(command.key()), () -> ingestGuarded(command, this));
        }

        @Override
        public void close() {
            if (closed) { return; }
            closed = true;
            try {
                if (!attempted) { runLedger.markFailed(run.runId(), "Preparation cancelled before promotion"); }
            } finally { if (extraction != null) { extraction.close(); } }
        }
    }

    private IngestSourceResult ingestGuarded(IngestSourceCommand command) {
        return ingestGuarded(command, null);
    }

    private IngestSourceResult ingestGuarded(IngestSourceCommand command, PreparedDocument prepared) {
        var existing = ledger.find(command.observationId());
        if (existing.isPresent()) {
            if (prepared != null && existing.orElseThrow().status() == IngestionStatus.CLAIMED) {
                return processClaimed(prepared.command.claimedSource(), command.registration(), prepared);
            }
            if (prepared != null) { runLedger.markFailed(prepared.run.runId(), "Occurrence was already terminal"); }
            return handleExisting(command, existing.get());
        }

        SourceUnit unit = claim(command);
        try {
            IngestionLedgerTransition transition = ledger.markClaimed(unit);
            if (transition != IngestionLedgerTransition.APPLIED) {
                throw transitionFailure(command.key(), "mark-claimed", transition, "APPLIED");
            }
        } catch (RuntimeException e) {
            RuntimeException failure = isIngestDiagnostic(e)
                    ? e : ledgerFailure(command.key(), "mark-claimed", e);
            if (!hasDocumentAdmission(command.observationId())) {
                failLegacyClaim(command, unit, e, failure);
            }
            throw failure;
        }
        return processClaimed(unit, command.registration(), prepared);
    }

    private void failLegacyClaim(IngestSourceCommand command, SourceUnit unit,
                                 RuntimeException cause, RuntimeException failure) {
        try {
            sourceLifecycle.fail(unit, cause.getMessage());
        } catch (RuntimeException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
        }
        try {
            requireCompleted(command.key(), "mark-failed-after-claim-error",
                    ledger.markFailed(command.observationId(), command.key(), cause.getMessage()));
        } catch (RuntimeException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
        }
    }

    @Override
    public List<IngestSourceResult> recoverIncomplete() {
        try {
            List<IngestSourceResult> results = new ArrayList<>();
            for (IngestionRecord record : ledger.findIncomplete()) {
                if (hasDocumentAdmission(record.observationId())) {
                    continue;
                }
                try {
                    IngestSourceResult result = executionGuard.execute(workKey(record.key()), () ->
                            ledger.find(record.observationId()).map(this::recover).orElse(null));
                    if (result != null) {
                        results.add(result);
                    }
                } catch (RuntimeException failure) {
                    if (isIngestDiagnostic(failure)) {
                        throw failure;
                    }
                    throw recoveryFailure(record.key(), failure);
                }
            }
            for (ArchivedSourceUnit orphan : sourceLifecycle.findProcessingSources()) {
                executionGuard.execute(workKey(orphan.key()), () -> {
                    recoverOrphan(orphan, results);
                    return null;
                });
            }
            return results;
        } catch (RuntimeException failure) {
            if (!isIngestDiagnostic(failure)) {
                throw recoveryFailure(new SourceKey("recovery-scan"), failure);
            }
            throw failure;
        }
    }

    @Override
    public IngestionRejectionResult reject(SourceKey key, String reason) {
        Objects.requireNonNull(key, "key");
        return reject(ObservationId.legacy(key.value()), key, reason);
    }

    @Override
    public IngestionRejectionResult reject(
            ObservationId observationId,
            SourceKey key,
            String reason) {
        Objects.requireNonNull(observationId, "observationId");
        Objects.requireNonNull(key, "key");
        return executionGuard.execute(workKey(key), () -> {
            if (hasDocumentAdmission(observationId)) {
                throw new IllegalStateException("Ordered document rejection belongs to admission disposition");
            }
            return rejectGuarded(observationId, key, reason);
        });
    }

    private IngestionRejectionResult rejectGuarded(
            ObservationId observationId,
            SourceKey key,
            String reason) {
        var record = ledger.find(observationId);
        if (record.isPresent()) {
            if (record.orElseThrow().status() == IngestionStatus.FAILED) {
                markTerminalAfterFinalDisposition(observationId, key);
                return IngestionRejectionResult.ALREADY_REJECTED;
            }
            try {
                failRecord(record.get(), reason);
            } catch (RuntimeException failure) {
                throw new DiagnosticException(diagnostics.create(IngestDiagnosticCodes.DEAD_LETTER_FAILED)
                        .with("source", key.value())
                        .with("reason", reason(failure))
                        .cause(failure)
                        .build());
            }
        }
        try {
            if (record.isEmpty()) {
                for (var owned : sourceLifecycle.findProcessingSources()) {
                    if (owned.observationId().equals(observationId)) {
                        sourceLifecycle.fail(owned, reason);
                    }
                }
            }
            requireCompleted(key, "mark-failed", ledger.markFailed(observationId, key, reason));
        } catch (RuntimeException failure) {
            throw ledgerFailure(key, "mark-failed", failure);
        }
        markTerminalAfterFinalDisposition(observationId, key);
        return IngestionRejectionResult.REJECTED;
    }

    private void markTerminalAfterFinalDisposition(ObservationId observationId, SourceKey key) {
        try {
            if (lifecycleSupport != null) {
                lifecycleSupport.markTerminal(observationId);
            }
            completeDocument(observationId, DocumentTerminalOutcome.REJECTED);
        } catch (RuntimeException failure) {
            throw new DiagnosticException(diagnostics.create(IngestDiagnosticCodes.DEAD_LETTER_FAILED)
                    .with("source", key.value())
                    .with("reason", reason(failure))
                    .cause(failure)
                    .build());
        }
    }

    private WorkKey workKey(SourceKey key) {
        return WorkKey.of(key.value());
    }

    private IngestSourceResult handleExisting(IngestSourceCommand command, IngestionRecord record) {
        if (record.status() == IngestionStatus.SOURCE_ARCHIVED) {
            sourceLifecycle.archiveDuplicate(command.source(), command.key());
            completeDocument(command.observationId(), DocumentTerminalOutcome.SUCCEEDED);
            return new IngestSourceResult(command.key(), record.status(), true, null);
        }
        if (record.status() == IngestionStatus.FAILED) {
            completeDocument(command.observationId(), DocumentTerminalOutcome.REJECTED);
            return new IngestSourceResult(command.key(), IngestionStatus.FAILED, false, null);
        }
        return recover(record, command.registration());
    }

    private SourceUnit claim(IngestSourceCommand command) {
        if (command.claimedSourceOptional().isPresent()) {
            return command.claimedSourceOptional().orElseThrow();
        }
        try {
            return sourceLifecycle.claim(
                    command.source(), command.observationId(), command.key(), command.detectedAt());
        } catch (RuntimeException failure) {
            throw new DiagnosticException(diagnostics.create(IngestDiagnosticCodes.CLAIM_FAILED)
                    .with("source", command.source())
                    .with("reason", reason(failure))
                    .cause(failure)
                    .build());
        }
    }

    private void recoverOrphan(ArchivedSourceUnit orphan, List<IngestSourceResult> results) {
        if (ledger.find(orphan.observationId()).isPresent()) {
            return;
        }
        try {
            String reason = "orphan processing source without ledger record";
            sourceLifecycle.fail(orphan, reason);
            requireCompleted(orphan.key(), "mark-orphan-failed",
                    ledger.markFailed(orphan.observationId(), orphan.key(), reason));
            results.add(new IngestSourceResult(orphan.key(), IngestionStatus.FAILED, false, null));
        } catch (RuntimeException failure) {
            throw recoveryFailure(orphan.key(), failure);
        }
    }

    private DiagnosticException ledgerFailure(SourceKey key, String operation, RuntimeException failure) {
        return new DiagnosticException(diagnostics.create(IngestDiagnosticCodes.LEDGER_WRITE_FAILED)
                .with("source", key.value())
                .with("operation", operation)
                .with("reason", reason(failure))
                .cause(failure)
                .build());
    }

    private void requireCompleted(SourceKey key,
                                  String operation,
                                  IngestionLedgerTransition transition) {
        if (!transition.completed()) {
            throw transitionFailure(key, operation, transition, "APPLIED or ALREADY_APPLIED");
        }
    }

    private DiagnosticException transitionFailure(SourceKey key,
                                                  String operation,
                                                  IngestionLedgerTransition transition,
                                                  String expected) {
        return new DiagnosticException(diagnostics.create(IngestDiagnosticCodes.STATE_TRANSITION_CONFLICT)
                .with("source", key.value())
                .with("operation", operation)
                .with("transition", transition)
                .with("expected", expected)
                .build());
    }

    private DiagnosticException recoveryFailure(SourceKey key, RuntimeException failure) {
        var diagnostic = diagnostics.create(IngestDiagnosticCodes.RECOVERY_FAILED)
                .with("source", key.value())
                .with("reason", reason(failure))
                .cause(failure)
                .build();
        diagnosticSink.emit(diagnostic);
        return new DiagnosticException(diagnostic);
    }

    private boolean isIngestDiagnostic(RuntimeException failure) {
        return failure instanceof DiagnosticException diagnosticFailure
                && diagnosticFailure.diagnostic().code() instanceof IocDiagnosticCode code
                && code.category() == DiagnosticCategory.INGEST;
    }

    private String reason(RuntimeException failure) {
        return failure.getMessage() == null || failure.getMessage().isBlank()
                ? failure.getClass().getSimpleName()
                : failure.getMessage();
    }

    private IngestSourceResult recover(IngestionRecord record) {
        if (documentAdmissions != null) {
            throw new IllegalStateException(
                    "Ordered observation recovery found legacy unranked ingestion work; "
                            + "disable enabled latest-registered field policies, drain legacy work, "
                            + "then re-enable them, or restore coordinated pre-upgrade state");
        }
        return recover(record, null);
    }

    private IngestSourceResult recover(IngestionRecord record, RegisteredObservation registration) {
        return switch (record.status()) {
            case CLAIMED -> processClaimed(new SourceUnit(
                    record.observationId(), record.key(), record.originalPath(),
                    record.processingPath(), record.detectedAt()), registration);
            case FAILED, SOURCE_ARCHIVED -> new IngestSourceResult(record.key(), record.status(), false, null);
        };
    }

    private IngestSourceResult processClaimed(SourceUnit unit, RegisteredObservation registration) {
        return processClaimed(unit, registration, null);
    }

    private IngestSourceResult processClaimed(SourceUnit unit, RegisteredObservation registration, PreparedDocument prepared) {
        var sourcePreparers = sourcePreparerFactory.createFor(unit);
        var run = prepared == null ? runLedger.startIngest(unit.key().value(), sourcePreparers.artifactNames()) : prepared.run;
        boolean dbCommitted = false;
        ExtractionResult extraction = null;
        boolean receiptReplayed = false;
        Set<String> changedArtifacts;
        try {
            var lifecycleContext = lifecycleSupport == null
                    ? null : lifecycleSupport.context(unit, sourcePreparers.artifactNames().size());
            var replay = lifecycleSupport == null
                    ? Optional.<com.iocextractor.application.artifact.lifecycle.ConfirmationReceiptReplayResult>empty()
                    : lifecycleSupport.receiptReplay().replay(
                            new ConfirmationReceiptReplayCommand(lifecycleContext));
            if (replay.isPresent()) {
                receiptReplayed = true;
                changedArtifacts = replay.orElseThrow().changedArtifacts();
            } else {
                extraction = extractClaimed(prepared, sourcePreparers, new ExtractionCommand(
                        run.runId(), unit.processingPath(), false, lifecycleContext, registration,
                        unit.originalFilename()));
                changedArtifacts = extraction.changedArtifacts();
            }
            runLedger.markDbCommitted(run.runId());
            dbCommitted = true;
            var projectionDiagnostics = new ArrayList<Diagnostic>();
            List<String> artifactsToProject = lifecycleSupport == null
                    ? sourcePreparers.artifactNames()
                    : List.copyOf(changedArtifacts);
            for (String artifactName : artifactsToProject) {
                var outcome = projection.project(new ArtifactProjectionCommand(run.runId(), artifactName));
                outcome.diagnostics().forEach(diagnosticSink::emit);
                projectionDiagnostics.addAll(outcome.diagnostics());
            }
            if (extraction != null) {
                extraction = extraction.withAdditionalDiagnostics(projectionDiagnostics);
            }
            runLedger.markProjectionCompleted(run.runId());
            if (lifecycleSupport != null) {
                lifecycleSupport.markTerminal(unit);
            }
        } catch (RuntimeException e) {
            if (!dbCommitted) {
                try {
                    runLedger.markFailed(run.runId(), e.getMessage());
                } catch (RuntimeException accountingFailure) {
                    e.addSuppressed(accountingFailure);
                }
            }
            throw e;
        }
        Path archived = sourceLifecycle.archive(unit);
        requireCompleted(unit.key(), "mark-source-archived",
                ledger.markSourceArchived(unit.observationId(), archived));
        completeDocument(unit.observationId(), DocumentTerminalOutcome.SUCCEEDED);
        runLedger.markCompleted(run.runId());
        publishArtifactsChanged(run.runId(), List.copyOf(changedArtifacts));
        return new IngestSourceResult(
                unit.key(), IngestionStatus.SOURCE_ARCHIVED, receiptReplayed, extraction);
    }

    private ExtractionResult extractClaimed(PreparedDocument prepared, SourcePreparers sourcePreparers,
            ExtractionCommand command) {
        if (prepared != null && prepared.extraction != null) {
            return prepared.extraction.promote();
        }
        return extractionFactory.create(sourcePreparers.preparers(), NoopArtifactProjection.INSTANCE).extract(command);
    }

    private boolean hasDocumentAdmission(ObservationId observationId) {
        return documentAdmissions != null && documentAdmissions.find(observationId).isPresent();
    }

    private void completeDocument(ObservationId observationId, DocumentTerminalOutcome outcome) {
        if (hasDocumentAdmission(observationId)) {
            documentAdmissions.complete(observationId, outcome);
        }
    }

    private void publishArtifactsChanged(String runId, List<String> artifactNames) {
        if (artifactNames.isEmpty()) {
            return;
        }
        try {
            eventPublisher.publish(CanonicalArtifactsChanged.from(runId, artifactNames, clock.instant()));
        } catch (RuntimeException ignored) {
            // Event delivery must not affect the durable ingest outcome.
        }
    }

    private void failRecord(IngestionRecord record, String reason) {
        if (record.processingPath() == null) {
            return;
        }
        var source = new ArchivedSourceUnit(
                record.observationId(), record.key(), record.processingPath(), record.detectedAt());
        sourceLifecycle.fail(source, reason);
    }
}
