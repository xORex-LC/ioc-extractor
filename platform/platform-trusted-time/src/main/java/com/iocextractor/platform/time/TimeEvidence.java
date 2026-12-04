package com.iocextractor.platform.time;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Validated external evidence at an elapsed tick. The bounds are conditional on the source
 * policy. Callers supplying their own evidence own the source validation and trust decision.
 *
 * @param basis elapsed clock identity, no longer than 256 characters
 * @param tickNanos nonnegative elapsed tick at which the bounds apply
 * @param earliest earliest supported UTC at that tick, inclusive
 * @param latest latest supported UTC at that tick, inclusive
 * @param source bounded provenance label safe for diagnostics
 */
public record TimeEvidence(String basis, long tickNanos, Instant earliest, Instant latest, String source) {

    private static final Instant LIMIT = Instant.parse("2200-01-01T00:00:00Z");

    /** Rejects inverted bounds and unsupported times or label sizes. */
    public TimeEvidence {
        requireLabel(basis);
        requireLabel(source);
        if (tickNanos < 0 || earliest.compareTo(latest) > 0
                || earliest.isBefore(Instant.EPOCH) || latest.isAfter(LIMIT)
                || Duration.between(earliest, latest).compareTo(Duration.ofDays(365)) > 0) {
            throw new IllegalArgumentException("Invalid time evidence");
        }
    }

    static void requireLabel(String label) {
        Objects.requireNonNull(label, "label");
        if (label.isBlank() || label.length() > 256 || label.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Invalid time label");
        }
    }
}
