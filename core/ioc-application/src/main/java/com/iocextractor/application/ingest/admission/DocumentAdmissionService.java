package com.iocextractor.application.ingest.admission;

import com.iocextractor.application.artifact.lifecycle.ObservationId;
import com.iocextractor.application.ingest.SourceKey;
import com.iocextractor.application.observation.ObservationOrigin;
import com.iocextractor.application.observation.ObservationRegistrationPurgeOutcome;
import com.iocextractor.application.observation.RegisteredObservation;
import com.iocextractor.application.port.out.ingest.DocumentAdmissionJournal;
import com.iocextractor.application.port.out.observation.ObservationRegistrationStore;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Coordinates short local transactions without holding service and dataframe locks together. */
public final class DocumentAdmissionService {

    private final DocumentAdmissionJournal journal;
    private final ObservationRegistrationStore registrations;
    private final Clock clock;

    public DocumentAdmissionService(DocumentAdmissionJournal journal,
                                    ObservationRegistrationStore registrations,
                                    Clock clock) {
        this.journal = Objects.requireNonNull(journal, "journal");
        this.registrations = Objects.requireNonNull(registrations, "registrations");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public DocumentAdmission admit(DocumentAdmissionReservation reservation) {
        DocumentAdmission current = journal.reserve(reservation);
        if (current.phase() != DocumentAdmissionPhase.RESERVED) {
            return verifyRegistration(current);
        }
        RegisteredObservation registration = registrations.registerNew(
                current.observationId(), ObservationOrigin.DOCUMENT);
        return advance(current, current.ordered(registration, clock.instant()));
    }

    /** Returns durable admission state so an adapter retry can resume after ownership moved. */
    public Optional<DocumentAdmission> find(ObservationId observationId) {
        return journal.find(Objects.requireNonNull(observationId, "observationId"));
    }

    public DocumentAdmission recordClaim(ObservationId id, DocumentCandidateEvidence evidence) {
        DocumentAdmission current = required(id);
        verifyRegistration(current);
        return advance(current, current.claimed(evidence, clock.instant()));
    }

    /** Updates evidence to the private snapshot used for hashing. */
    public DocumentAdmission recordSnapshot(DocumentAdmission current, DocumentCandidateEvidence evidence) {
        return advance(current, current.snapshot(evidence, clock.instant()));
    }

    /** Records rejection intent using the exact revision used to resolve private ownership. */
    public DocumentAdmission beginRejection(DocumentAdmission current, DocumentRejection intent) {
        return advance(current, current.reject(intent, clock.instant()));
    }

    public DocumentAdmission link(ObservationId id, SourceKey key) {
        DocumentAdmission current = required(id);
        verifyRegistration(current);
        return advance(current, current.linked(key, clock.instant()));
    }

    /** Resumes the exact durable registration linked to a document occurrence. */
    public RegisteredObservation resume(ObservationId id) {
        return verifyRegistration(required(id)).registration().orElseThrow();
    }

    public DocumentAdmission complete(ObservationId id, DocumentTerminalOutcome outcome) {
        return complete(id, outcome, () -> { });
    }

    /**
     * Completes the terminal handshake. The idempotent cleanup runs after the
     * registration is terminal and before publishing final acknowledgement.
     */
    public DocumentAdmission complete(ObservationId id, DocumentTerminalOutcome outcome, Runnable cleanup) {
        DocumentAdmission current = verifyRegistration(required(id));
        if (current.phase() != DocumentAdmissionPhase.TERMINAL) {
            current = advanceTerminal(current, current.terminal(outcome, clock.instant()));
        } else if (current.terminalOutcome().orElseThrow() != outcome) {
            throw new IllegalStateException("Document terminal outcome changed during retry");
        }
        return finalizeRegistration(current, cleanup);
    }

    public List<DocumentAdmission> recover(int limit) {
        if (limit < 1) {
            throw new IllegalArgumentException("Document admission recovery limit must be positive");
        }
        return journal.findRecoverable(limit).stream().map(this::recoverOne).toList();
    }

    /** Read-only queue discovery; workers resume/verify their own durable token. */
    public List<DocumentAdmission> pending(int limit) { return journal.findRecoverable(limit); }

    public DocumentAdmission beginExecution(ObservationId id) {
        DocumentAdmission current = required(id);
        return advance(current, current.execution(new DocumentExecutionState(
                Math.addExact(current.execution().attempts(), 1), Instant.EPOCH, null,
                current.execution().parserAttempt(), current.execution().parserAttemptAt()), clock.instant()));
    }

    /** Releases a charged execution attempt after a reversible time pause. */
    public void releaseExecutionAttempt(ObservationId id) {
        DocumentAdmission current = required(id);
        var execution = current.execution();
        if (execution.attempts() > 0) {
            advance(current, current.execution(new DocumentExecutionState(
                    execution.attempts() - 1, Instant.EPOCH, null,
                    execution.parserAttempt(), execution.parserAttemptAt()), clock.instant()));
        }
    }

    public DocumentAdmission retryExecution(ObservationId id, Instant retryAfter, String failure) {
        DocumentAdmission current = required(id);
        return advance(current, current.execution(new DocumentExecutionState(
                current.execution().attempts(), retryAfter, failure,
                current.execution().parserAttempt(), current.execution().parserAttemptAt()), clock.instant()));
    }

    /** Changes the parser allowance under the admission's versioned journal CAS. */
    public DocumentAdmission parserAttempt(DocumentAdmission current, ParserAttempt attempt) {
        if (current.phase() != DocumentAdmissionPhase.LINKED || current.rejection().isPresent()) {
            throw new IllegalStateException("Parser attempt requires an unsealed linked document");
        }
        Instant now = clock.instant();
        return advance(current, current.execution(current.execution().withParserAttempt(attempt, now), now));
    }

    public int purgeTerminalBefore(Instant cutoff, int limit) {
        Objects.requireNonNull(cutoff, "cutoff");
        if (limit < 1) {
            throw new IllegalArgumentException("Document admission purge limit must be positive");
        }
        int purged = 0;
        for (DocumentAdmission admission : journal.findTerminalBefore(cutoff, limit)) {
            if (!admission.registrationFinalized()) {
                continue;
            }
            ObservationRegistrationPurgeOutcome outcome = registrations.purgeTerminalSafely(
                    admission.registration().orElseThrow());
            if (outcome != ObservationRegistrationPurgeOutcome.REFERENCED
                    && journal.purgeTerminal(admission.observationId(), admission.version())) {
                purged++;
            }
        }
        return purged;
    }

    private DocumentAdmission recoverOne(DocumentAdmission current) {
        if (current.phase() == DocumentAdmissionPhase.RESERVED) {
            RegisteredObservation registration = registrations.registerNew(
                    current.observationId(), ObservationOrigin.DOCUMENT);
            return advance(current, current.ordered(registration, clock.instant()));
        }
        verifyRegistration(current);
        return current.phase() == DocumentAdmissionPhase.TERMINAL
                ? finalizeRegistration(current, () -> { }) : current;
    }

    private DocumentAdmission verifyRegistration(DocumentAdmission admission) {
        RegisteredObservation expected = admission.registration().orElseThrow(
                () -> new IllegalStateException("Document admission has no registration reference"));
        RegisteredObservation actual = registrations.resume(
                admission.observationId(), expected.namespaceId());
        if (!actual.equals(expected)) {
            throw new IllegalStateException("Document admission registration reference changed");
        }
        return admission;
    }

    private DocumentAdmission finalizeRegistration(DocumentAdmission current, Runnable cleanup) {
        if (current.registrationFinalized()) {
            return current;
        }
        RegisteredObservation registration = current.registration().orElseThrow();
        registrations.markTerminal(current.observationId(), registration.namespaceId());
        cleanup.run();
        return advanceTerminal(current, current.registrationFinalized(clock.instant()));
    }

    /** Completion and reconciliation may publish the same terminal facts at different instants. */
    private DocumentAdmission advanceTerminal(DocumentAdmission current, DocumentAdmission updated) {
        if (journal.replace(current, updated)) {
            return updated;
        }
        DocumentAdmission durable = required(current.observationId());
        if (durable.phase() != DocumentAdmissionPhase.TERMINAL
                || durable.version() < updated.version()
                || updated.registrationFinalized() && !durable.registrationFinalized()
                || !sameTerminalFacts(updated, durable)) {
            throw new IllegalStateException("Document admission changed concurrently");
        }
        return verifyRegistration(durable);
    }

    private static boolean sameTerminalFacts(DocumentAdmission expected, DocumentAdmission durable) {
        return expected.observationId().equals(durable.observationId())
                && expected.candidatePath().equals(durable.candidatePath())
                && expected.candidateEvidence().equals(durable.candidateEvidence())
                && expected.claimPath().equals(durable.claimPath())
                && expected.claimedEvidence().equals(durable.claimedEvidence())
                && expected.registration().equals(durable.registration())
                && expected.sourceKey().equals(durable.sourceKey())
                && expected.terminalOutcome().equals(durable.terminalOutcome())
                && expected.createdAt().equals(durable.createdAt())
                && expected.execution().equals(durable.execution())
                && expected.rejection().equals(durable.rejection());
    }

    private DocumentAdmission required(ObservationId id) {
        return journal.find(Objects.requireNonNull(id, "observationId")).orElseThrow(
                () -> new IllegalStateException("Missing document admission"));
    }

    private DocumentAdmission advance(DocumentAdmission current, DocumentAdmission updated) {
        if (!journal.replace(current, updated)) {
            DocumentAdmission durable = required(current.observationId());
            if (durable.equals(updated)) {
                return durable;
            }
            throw new IllegalStateException("Document admission changed concurrently");
        }
        return updated;
    }
}
