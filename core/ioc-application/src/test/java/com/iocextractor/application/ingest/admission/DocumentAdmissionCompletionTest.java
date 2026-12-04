package com.iocextractor.application.ingest.admission;

import com.iocextractor.application.artifact.lifecycle.ObservationId;
import com.iocextractor.application.ingest.SourceKey;
import com.iocextractor.application.observation.ObservationOrder;
import com.iocextractor.application.observation.ObservationOrigin;
import com.iocextractor.application.observation.RegisteredObservation;
import com.iocextractor.application.port.out.ingest.DocumentAdmissionJournal;
import com.iocextractor.application.port.out.observation.ObservationRegistrationStore;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Timeout(20)
class DocumentAdmissionCompletionTest {
    private static final Instant NOW = Instant.parse("2026-10-13T00:00:00Z");
    private static final ObservationId ID = new ObservationId("concurrent-document");
    private static final RegisteredObservation REGISTRATION = new RegisteredObservation(
            ID, "namespace", new ObservationOrder(1), ObservationOrigin.DOCUMENT);

    @Test
    void concurrentCompletionConvergesAcrossBothTerminalWritesWithDifferentUtc() throws Exception {
        var journal = new Journal(linked(REGISTRATION, new SourceKey("digest")));
        var registrations = new Registrations();
        journal.terminalBarrier = new CyclicBarrier(2);
        journal.finalizationBarrier = new CyclicBarrier(2);
        var first = service(journal, registrations, 1);
        var second = service(journal, registrations, 2);

        var replies = concurrent(() -> first.complete(ID, DocumentTerminalOutcome.SUCCEEDED),
                () -> second.complete(ID, DocumentTerminalOutcome.SUCCEEDED));

        assertThat(replies).allSatisfy(reply -> {
            assertThat(reply.registrationFinalized()).isTrue();
            assertThat(reply.terminalOutcome()).contains(DocumentTerminalOutcome.SUCCEEDED);
            assertThat(reply.registration()).contains(REGISTRATION);
            assertThat(reply).isEqualTo(journal.current.get());
        });
        assertThat(journal.current.get().version()).isEqualTo(5);
    }

    @Test
    void normalCompletionAndRecoveryConvergeOnRegistrationHandshake() throws Exception {
        var journal = new Journal(linked(REGISTRATION, new SourceKey("digest"))
                .terminal(DocumentTerminalOutcome.SUCCEEDED, NOW));
        var registrations = new Registrations();
        journal.finalizationBarrier = new CyclicBarrier(2);
        var normal = service(journal, registrations, 1);
        var recovery = service(journal, registrations, 2);

        var replies = concurrent(() -> normal.complete(ID, DocumentTerminalOutcome.SUCCEEDED),
                () -> recovery.recover(1).getFirst());

        assertThat(replies).containsOnly(journal.current.get());
        assertThat(journal.current.get().registrationFinalized()).isTrue();
        assertThat(normal.recover(1)).isEmpty();
        assertThat(normal.complete(ID, DocumentTerminalOutcome.SUCCEEDED)).isEqualTo(journal.current.get());
    }

    @Test
    void conflictingConcurrentTerminalOutcomeIsRejected() {
        var journal = new Journal(linked(REGISTRATION, new SourceKey("digest")));
        journal.concurrentUpdate.set(value -> value
                .reject(rejection(value.claimPath(), value.claimedEvidence().orElseThrow()), NOW)
                .terminal(DocumentTerminalOutcome.REJECTED, NOW.plusSeconds(1)));

        assertThatThrownBy(() -> service(journal, new Registrations(), 2)
                .complete(ID, DocumentTerminalOutcome.SUCCEEDED)).isInstanceOf(IllegalStateException.class);
        assertThat(journal.current.get().terminalOutcome()).contains(DocumentTerminalOutcome.REJECTED);
        assertThat(journal.current.get().registrationFinalized()).isFalse();
    }

    @Test
    void equivalentOutcomeDoesNotPermitChangedSourceAuthority() {
        var journal = new Journal(linked(REGISTRATION, new SourceKey("digest")));
        journal.concurrentUpdate.set(value -> linked(REGISTRATION, new SourceKey("other"))
                .terminal(DocumentTerminalOutcome.SUCCEEDED, NOW.plusSeconds(1)));

        assertThatThrownBy(() -> service(journal, new Registrations(), 2)
                .complete(ID, DocumentTerminalOutcome.SUCCEEDED)).isInstanceOf(IllegalStateException.class);
        assertThat(journal.current.get().registrationFinalized()).isFalse();
    }

    @Test
    void equivalentOutcomeDoesNotPermitChangedRegistrationReference() {
        var journal = new Journal(linked(REGISTRATION, new SourceKey("digest")));
        var changed = new RegisteredObservation(ID, "namespace", new ObservationOrder(2), ObservationOrigin.DOCUMENT);
        journal.concurrentUpdate.set(value -> linked(changed, new SourceKey("digest"))
                .terminal(DocumentTerminalOutcome.SUCCEEDED, NOW.plusSeconds(1)));

        assertThatThrownBy(() -> service(journal, new Registrations(), 2)
                .complete(ID, DocumentTerminalOutcome.SUCCEEDED)).isInstanceOf(IllegalStateException.class);
        assertThat(journal.current.get().registrationFinalized()).isFalse();
    }

    @Test
    void finalizedCompletionStillVerifiesDataframeRegistrationPins() {
        var journal = new Journal(linked(REGISTRATION, new SourceKey("digest"))
                .terminal(DocumentTerminalOutcome.SUCCEEDED, NOW).registrationFinalized(NOW));
        var registrations = new Registrations();
        registrations.actual.set(new RegisteredObservation(ID, "namespace", new ObservationOrder(2), ObservationOrigin.DOCUMENT));

        assertThatThrownBy(() -> service(journal, registrations, 2)
                .complete(ID, DocumentTerminalOutcome.SUCCEEDED)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("registration reference changed");
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {
            "path", "candidate-evidence", "claim", "claimed-evidence", "created", "execution", "version"})
    void equivalentOutcomeCannotAcceptChangedDeliveryEvidenceOrStaleVersion(String defect) {
        var journal = new Journal(linked(REGISTRATION, new SourceKey("digest")));
        journal.concurrentUpdate.set(value -> {
            var terminal = value.terminal(DocumentTerminalOutcome.SUCCEEDED, NOW.plusSeconds(1));
            var changedEvidence = new DocumentCandidateEvidence(Optional.of("other-key"), 2, 2);
            return new DocumentAdmission(terminal.observationId(),
                    defect.equals("path") ? Path.of("other.docx") : terminal.candidatePath(),
                    defect.equals("candidate-evidence") ? changedEvidence : terminal.candidateEvidence(),
                    defect.equals("claim") ? Path.of("other.claim") : terminal.claimPath(),
                    defect.equals("claimed-evidence") ? Optional.of(changedEvidence) : terminal.claimedEvidence(),
                    terminal.phase(), defect.equals("version") ? value.version() : terminal.version(),
                    terminal.registration(), terminal.sourceKey(), terminal.terminalOutcome(), false,
                    defect.equals("created") ? NOW.minusSeconds(1) : terminal.createdAt(), terminal.updatedAt(),
                    defect.equals("execution") ? new DocumentExecutionState(1, NOW, "other attempt") : terminal.execution(), terminal.rejection());
        });

        assertThatThrownBy(() -> service(journal, new Registrations(), 2)
                .complete(ID, DocumentTerminalOutcome.SUCCEEDED))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("changed concurrently");
        assertThat(journal.current.get().registrationFinalized()).isFalse();
    }

    @Test
    void rejectedCasWithoutDurableTerminalProgressDoesNotBecomeSuccess() {
        var journal = new Journal(linked(REGISTRATION, new SourceKey("digest")));
        journal.concurrentUpdate.set(UnaryOperator.identity());

        assertThatThrownBy(() -> service(journal, new Registrations(), 2)
                .complete(ID, DocumentTerminalOutcome.SUCCEEDED)).isInstanceOf(IllegalStateException.class);
        assertThat(journal.current.get().phase()).isEqualTo(DocumentAdmissionPhase.LINKED);
    }

    @Test
    void rejectionWithoutKeyRequiresClaimEvidenceAndAnIntent() {
        var evidence = new DocumentCandidateEvidence(Optional.of("file-key"), 1, 1);
        var reservation = new DocumentAdmissionReservation(ID, Path.of("inbox/document.docx"),
                evidence, Path.of("processing/document.docx"), NOW);
        var reserved = DocumentAdmission.reserved(reservation);
        var ordered = reserved.ordered(REGISTRATION, NOW);
        var claimed = ordered.claimed(evidence, NOW);
        var intent = rejection(reservation.claimPath(), evidence);

        assertThatThrownBy(() -> reserved.reject(intent, NOW)).hasMessageContaining("cannot begin rejection");
        assertThatThrownBy(() -> ordered.terminal(DocumentTerminalOutcome.REJECTED, NOW))
                .hasMessageContaining("no eligible terminal disposition");
        assertThatThrownBy(() -> claimed.terminal(DocumentTerminalOutcome.REJECTED, NOW))
                .hasMessageContaining("no eligible terminal disposition");

        var rejecting = claimed.reject(intent, NOW);
        assertThatThrownBy(() -> rejecting.reject(intent, NOW)).hasMessageContaining("cannot begin rejection");
        assertThatThrownBy(() -> rejecting.linked(new SourceKey("digest"), NOW))
                .hasMessage("Rejecting document cannot be linked");
        assertThatThrownBy(() -> rejecting.terminal(DocumentTerminalOutcome.SUCCEEDED, NOW))
                .hasMessageContaining("no eligible terminal disposition");
        var rejected = rejecting.terminal(DocumentTerminalOutcome.REJECTED, NOW);
        assertThatThrownBy(() -> rejected.terminal(DocumentTerminalOutcome.REJECTED, NOW))
                .hasMessageContaining("no eligible terminal disposition");
        assertThat(rejected).satisfies(value -> {
            assertThat(value.registration()).contains(REGISTRATION);
            assertThat(value.sourceKey()).isEmpty();
            assertThat(value.rejection()).contains(intent);
        });

        var linked = claimed.linked(new SourceKey("digest"), NOW).reject(intent, NOW);
        assertThatThrownBy(() -> linked.terminal(DocumentTerminalOutcome.SUCCEEDED, NOW))
                .hasMessageContaining("no eligible terminal disposition");
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({
            "CLAIMED, digest, -, false", "LINKED, -, -, false", "ORDERED, -, -, true",
            "TERMINAL, -, REJECTED, false", "TERMINAL, -, SUCCEEDED, true"
    })
    void journalValueRejectsEvidenceInconsistentWithItsPhase(
            DocumentAdmissionPhase phase, String sourceKey, String outcome, boolean hasIntent) {
        var example = linked(REGISTRATION, new SourceKey("example"));
        var evidence = example.candidateEvidence();
        Optional<SourceKey> key = sourceKey.equals("-") ? Optional.empty() : Optional.of(new SourceKey(sourceKey));
        Optional<DocumentTerminalOutcome> terminal = outcome.equals("-") ? Optional.empty()
                : Optional.of(DocumentTerminalOutcome.valueOf(outcome));
        Optional<DocumentRejection> intent = hasIntent ? Optional.of(rejection(example.claimPath(), evidence))
                : Optional.empty();
        var claimed = phase == DocumentAdmissionPhase.ORDERED ? Optional.<DocumentCandidateEvidence>empty()
                : Optional.of(evidence);

        assertThatThrownBy(() -> new DocumentAdmission(ID, example.candidatePath(), evidence,
                example.claimPath(), claimed, phase, 3, Optional.of(REGISTRATION), key,
                terminal, false, NOW, NOW, DocumentExecutionState.NEW, intent))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectionRequiresDistinctAbsolutePathsAndInodeEvidence() {
        var evidence = new DocumentCandidateEvidence(Optional.of("inode"), 1, 1);
        var source = Path.of("processing/document").toAbsolutePath();
        var target = Path.of("failed/document").toAbsolutePath();
        var code = DocumentRejection.Code.SOURCE_TOO_LARGE;
        assertThatThrownBy(() -> new DocumentRejection(Path.of("relative"), target, evidence, code))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DocumentRejection(source, Path.of("relative"), evidence, code))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DocumentRejection(source, source, evidence, code))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DocumentRejection(source, target,
                new DocumentCandidateEvidence(Optional.empty(), 1, 1), code))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void budgetProofKeepsUnknownMeasurementsAbsentAndRejectsAnUnprovenOverrun() {
        var budget = new DocumentRejection.Budget(DocumentRejection.Resource.ARCHIVE_ENTRIES, 4, null);

        assertThat(DocumentRejection.Budget.decode(budget.encode())).isEqualTo(budget);
        assertThat(budget.render()).isEqualTo("budget=ARCHIVE_ENTRIES\nunit=entries\nlimit=4\n");
        assertThatThrownBy(() -> DocumentRejection.Budget.decode("ARCHIVE_ENTRIES:4"))
                .hasMessage("Invalid document budget encoding");
        assertThatThrownBy(() -> new DocumentRejection.Budget(DocumentRejection.Resource.ARCHIVE_ENTRIES, 4, 4L))
                .hasMessage("Invalid document budget evidence");
        assertThatThrownBy(() -> new DocumentRejection.Budget(DocumentRejection.Resource.ARCHIVE_ENTRIES, 0, null))
                .hasMessage("Invalid document budget evidence");
    }

    @Test
    void onlyAnUndeliveredRequestCanReturnTheReservedParserRetry() {
        var running = ParserAttempt.RETRY_READY.reserve();
        assertThat(running).isEqualTo(ParserAttempt.RETRY_STARTED);
        assertThatThrownBy(running::reserve).hasMessage("Parser attempt cannot be started in RETRY_STARTED");
        assertThat(running.cancelUnstarted()).isEqualTo(ParserAttempt.RETRY_READY);
        assertThat(ParserAttempt.RETRY_READY.cancelUnstarted()).isEqualTo(ParserAttempt.RETRY_READY);
        assertThatThrownBy(ParserAttempt.UNKNOWN::reserve).hasMessage("Parser attempt cannot be started in UNKNOWN");
    }

    @Test
    void operatorCanResumeHeldTerminalSuccessUntilFinalAcknowledgement() {
        var linked = linked(REGISTRATION, new SourceKey("digest"));
        var held = new DocumentExecutionState(3, DocumentExecutionState.HELD,
                DocumentExecutionState.Failure.PROMOTION_RECOVERY_FAILED.name());
        var pending = linked.terminal(DocumentTerminalOutcome.SUCCEEDED, NOW).execution(held, NOW);
        var journal = new Journal(pending);
        var operations = new DocumentAdmissionOperations(() -> journal, Clock.fixed(NOW, ZoneOffset.UTC));

        assertThat(operations.resume(ID, pending.version())).satisfies(resumed -> {
            assertThat(resumed.terminalOutcome()).contains(DocumentTerminalOutcome.SUCCEEDED);
            assertThat(resumed.registration()).contains(REGISTRATION);
            assertThat(resumed.registrationFinalized()).isFalse();
            assertThat(resumed.execution()).isEqualTo(DocumentExecutionState.NEW);
        });

        var finalized = pending.registrationFinalized(NOW);
        journal.current.set(finalized);
        assertThatThrownBy(() -> operations.resume(ID, finalized.version())).hasMessageContaining("not held");

        var rejected = linked.reject(rejection(linked.claimPath(), linked.claimedEvidence().orElseThrow()), NOW)
                .terminal(DocumentTerminalOutcome.REJECTED, NOW).execution(held, NOW);
        journal.current.set(rejected);
        assertThatThrownBy(() -> operations.resume(ID, rejected.version())).hasMessageContaining("not held");
    }

    @Test
    void operatorResumeRejectsMissingActiveAndConcurrentlyChangedAdmissions() {
        var active = linked(REGISTRATION, new SourceKey("digest"));
        var journal = new Journal(active);
        var operations = new DocumentAdmissionOperations(() -> journal, Clock.fixed(NOW, ZoneOffset.UTC));
        var missing = new ObservationId("unknown");
        assertThat(operations.status(Optional.of(missing))).isEmpty();
        assertThat(operations.status(Optional.of(ID))).contains(active);
        assertThatThrownBy(() -> operations.resume(missing, active.version()))
                .hasMessage("Missing document admission");
        assertThatThrownBy(() -> operations.resume(ID, active.version()))
                .hasMessageContaining("not held");
        var held = active.execution(new DocumentExecutionState(2, DocumentExecutionState.HELD, "CLAIM_UNCONFIRMED"), NOW);
        journal.current.set(held);
        journal.concurrentUpdate.set(value -> value.execution(value.execution(), NOW));
        assertThatThrownBy(() -> operations.resume(ID, held.version())).hasMessageContaining("changed concurrently");
        var finished = active.terminal(DocumentTerminalOutcome.SUCCEEDED, NOW).registrationFinalized(NOW);
        journal.current.set(finished);
        assertThat(operations.status(Optional.empty())).isEmpty();
        assertThatThrownBy(() -> operations.resume(ID, finished.version())).hasMessageContaining("not held");
    }

    @Test
    void statusAllowsKnownCodesAndFiltersLegacyFreeText() {
        assertThat(DocumentExecutionState.Failure.isKnownCode("CANDIDATE_REPLACED")).isTrue();
        assertThat(DocumentExecutionState.Failure.isKnownCode("SOURCE_TOO_LARGE")).isTrue();
        assertThat(DocumentExecutionState.Failure.isKnownCode("parser detail with source name")).isFalse();
        assertThatThrownBy(() -> new DocumentExecutionState(-1, Instant.EPOCH, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static DocumentRejection rejection(Path source, DocumentCandidateEvidence evidence) {
        return new DocumentRejection(source, Path.of("failed/document").toAbsolutePath(),
                evidence, DocumentRejection.Code.SOURCE_HASH_FAILED);
    }

    private static DocumentAdmission linked(RegisteredObservation registration, SourceKey key) {
        var evidence = new DocumentCandidateEvidence(Optional.of("file-key"), 1, 1);
        var reservation = new DocumentAdmissionReservation(ID, Path.of("inbox/document.docx"), evidence,
                Path.of("processing/document.docx"), NOW);
        return DocumentAdmission.reserved(reservation).ordered(registration, NOW)
                .claimed(evidence, NOW).linked(key, NOW);
    }

    private static DocumentAdmissionService service(Journal journal, Registrations registrations, int offset) {
        return new DocumentAdmissionService(journal, registrations,
                Clock.fixed(NOW.plusSeconds(offset), ZoneOffset.UTC));
    }

    private static List<DocumentAdmission> concurrent(Callable<DocumentAdmission> first,
                                                     Callable<DocumentAdmission> second) throws Exception {
        var workers = Executors.newFixedThreadPool(2);
        try {
            var one = workers.submit(first);
            var two = workers.submit(second);
            return List.of(one.get(5, TimeUnit.SECONDS), two.get(5, TimeUnit.SECONDS));
        } finally {
            workers.shutdownNow();
            assertThat(workers.awaitTermination(5, TimeUnit.SECONDS)).as("owned completion workers terminate").isTrue();
        }
    }

    private static final class Journal implements DocumentAdmissionJournal {
        private final AtomicReference<DocumentAdmission> current;
        private final AtomicReference<UnaryOperator<DocumentAdmission>> concurrentUpdate = new AtomicReference<>();
        private CyclicBarrier terminalBarrier;
        private CyclicBarrier finalizationBarrier;

        private Journal(DocumentAdmission initial) { current = new AtomicReference<>(initial); }
        @Override public DocumentAdmission reserve(DocumentAdmissionReservation reservation) { throw new UnsupportedOperationException(); }
        @Override public Optional<DocumentAdmission> find(ObservationId id) {
            return Optional.of(current.get()).filter(value -> value.observationId().equals(id));
        }
        @Override public boolean replace(DocumentAdmission expected, DocumentAdmission updated) {
            await(expected.phase() == DocumentAdmissionPhase.LINKED ? terminalBarrier : finalizationBarrier);
            var competing = concurrentUpdate.getAndSet(null);
            if (competing != null) { current.set(competing.apply(expected)); return false; }
            return current.compareAndSet(expected, updated);
        }
        @Override public List<DocumentAdmission> findRecoverable(int limit) {
            var value = current.get();
            return value.registrationFinalized() ? List.of() : List.of(value);
        }
        @Override public List<DocumentAdmission> findTerminalBefore(Instant cutoff, int limit) { return List.of(); }
        @Override public boolean purgeTerminal(ObservationId id, long version) { return false; }

        private static void await(CyclicBarrier barrier) {
            if (barrier == null) { return; }
            try { barrier.await(5, TimeUnit.SECONDS); }
            catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Completion coordination interrupted", interrupted);
            } catch (java.util.concurrent.BrokenBarrierException | java.util.concurrent.TimeoutException failure) {
                throw new IllegalStateException("Completion coordination failed", failure);
            }
        }
    }

    private static final class Registrations implements ObservationRegistrationStore {
        private final AtomicReference<RegisteredObservation> actual = new AtomicReference<>(REGISTRATION);
        @Override public RegisteredObservation registerNew(ObservationId id, ObservationOrigin origin) { throw new UnsupportedOperationException(); }
        @Override public RegisteredObservation resume(ObservationId id, String namespace) {
            var value = actual.get();
            if (!id.equals(value.observationId()) || !namespace.equals(value.namespaceId())) {
                throw new IllegalStateException("Registration identity changed");
            }
            return value;
        }
        @Override public void markTerminal(ObservationId id, String namespace) { resume(id, namespace); }
        @Override public boolean purgeTerminal(RegisteredObservation registration) { return false; }
    }
}
