package com.iocextractor.platform.time;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * An immutable time reading. Estimate and bounds refer to the same elapsed tick.
 * A provisional estimate has no trusted bounds and must never be treated as confirmation.
 *
 * @param trust current usability under the library policy
 * @param estimate projected UTC when available
 * @param bounds inclusive UTC interval under the configured evidence assumptions
 * @param age time since evidence was measured
 * @param timeline identifier changes on explicit discontinuities
 * @param proof identifies the accepted anchor revision
 * @param source evidence provenance when present
 * @param issue reason for loss, degradation or checkpoint failure
 * @param wallOffset wall UTC minus estimated UTC, collected only by inspection
 * @param elapsedValidity observation tick and upper age limit for this proof, when it is usable
 */
public record TimeObservation(Trust trust, Optional<Instant> estimate, Optional<Bounds> bounds,
                              Optional<Duration> age, Optional<UUID> timeline, Optional<UUID> proof,
                              Optional<String> source, Issue issue, Optional<Duration> wallOffset,
                              Optional<ElapsedValidity> elapsedValidity) {

    /**
     * Elapsed bounds for the observed proof. The age cap alone does not grant authorization.
     * Live uncertainty, proof revocation or loss of continuity can make it unusable earlier.
     *
     * @param basis identity of the elapsed scale
     * @param sampledAtNanos tick at which the observation was evaluated
     * @param ageLimitNanos latest tick permitted by the holdover age policy, inclusive
     */
    public record ElapsedValidity(String basis, long sampledAtNanos, long ageLimitNanos) {
    }

    /** Indicates whether an observed estimate still satisfies its age and error policy. */
    public enum Trust {
        /** The accepted anchor satisfies the fresh age and uncertainty budgets. */
        CONFIRMED,
        /** An earlier confirmation remains usable within the holdover budgets. */
        HOLDOVER,
        /** The caller opted in to an estimate derived from wall UTC without confirmation. */
        PROVISIONAL,
        /** The clock cannot return an accepted or provisional estimate. */
        UNAVAILABLE
    }

    /** Operational cause independent of the estimate itself. */
    public enum Issue {
        /** No current issue. */
        NONE,
        /** No evidence has been accepted. */
        NO_EVIDENCE,
        /** The anchor exceeds its holdover age or uncertainty budget. */
        STALE_EVIDENCE,
        /** The elapsed scale is unavailable or discontinuous. */
        CONTINUITY_LOST,
        /** The checkpoint could not be read or decoded. */
        CHECKPOINT_READ_FAILED,
        /** The checkpoint transition could not be confirmed durable. */
        CHECKPOINT_WRITE_FAILED,
        /** A material disagreement requires explicit rebase. */
        CORRECTION_REQUIRED,
        /** A confirmation would exceed the available automatic correction budget. */
        CORRECTION_BUDGET_EXCEEDED,
        /** An interrupted session requires evidence measured after reopening. */
        RECONFIRMATION_REQUIRED,
        /** The checkpoint does not match the current restart policy or clock limits. */
        POLICY_CHANGED,
        /** The evidence provider could not produce a usable sample. */
        SOURCE_UNAVAILABLE,
        /** Inspection found an offset beyond the configured correction limit. */
        WALL_CLOCK_DIVERGED,
        /** The clock has released its checkpoint store. */
        CLOSED
    }

    /**
     * UTC error interval conditional on validated evidence and configured error allowances.
     *
     * @param earliest inclusive lower bound
     * @param latest inclusive upper bound
     */
    public record Bounds(Instant earliest, Instant latest) {
    }
}
