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
        CONFIRMED, HOLDOVER, PROVISIONAL, UNAVAILABLE
    }

    /** Operational cause independent of the estimate itself. */
    public enum Issue {
        NONE, NO_EVIDENCE, STALE_EVIDENCE, CONTINUITY_LOST, CHECKPOINT_READ_FAILED, CHECKPOINT_WRITE_FAILED,
        CORRECTION_REQUIRED, CORRECTION_BUDGET_EXCEEDED, RECONFIRMATION_REQUIRED, POLICY_CHANGED,
        SOURCE_UNAVAILABLE, WALL_CLOCK_DIVERGED, CLOSED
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
