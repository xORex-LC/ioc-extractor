package com.iocextractor.adapter.out.store.jdbc;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * An IOC adapter projection of a usable clock reading.
 *
 * @param proof identity of the durable usable clock checkpoint
 * @param estimate projected UTC
 * @param earliest lower UTC bound
 * @param latest upper UTC bound
 */
public record TrustedLifecycleObservation(UUID proof, Instant estimate, Instant earliest, Instant latest) {
    /** Validates the proof and endpoint ordering. The estimate can be slewing outside the interval. */
    public TrustedLifecycleObservation {
        Objects.requireNonNull(proof, "proof");
        Objects.requireNonNull(estimate, "estimate");
        if (earliest.isAfter(latest)) {
            throw new IllegalArgumentException("Invalid trusted lifecycle interval");
        }
    }
}
