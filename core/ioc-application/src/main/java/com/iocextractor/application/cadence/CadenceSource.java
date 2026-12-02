package com.iocextractor.application.cadence;

import java.time.Instant;

/**
 * Framework-free processing-time trigger for one independently checkpointed workload.
 *
 * <p>The caller establishes pending work from durable coverage and supplies its
 * activity/checkpoint facts. Implementations may retain only
 * restart-safe scheduling state; they never perform IO or execute the workload themselves.
 */
public interface CadenceSource {

    /**
     * Returns whether the workload should be attempted at the injected clock's current time.
     * The activity describes work not yet covered; a later checkpoint does not prove coverage.
     * Interval cadence may also be used for unconditional periodic checks with null activity.
     */
    boolean isDue(Instant lastActivity, Instant lastCheckpoint);

    /** Records a successful attempt, including a no-op attempt rejected by a downstream pre-gate. */
    void completed();
}
