package com.iocextractor.platform.time;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

record TimeAnchor(TimeEvidence evidence, Instant initialEstimate, UUID timeline, UUID proof,
                  TimePolicy policy, boolean revoked, long correctionRemainingNanos) {

    TimeAnchor revoke() {
        return new TimeAnchor(evidence, initialEstimate, timeline, proof, policy, true, correctionRemainingNanos);
    }

    Duration correctionCost(TimeEvidence replacement) {
        long elapsed = age(replacement.tickNanos());
        var lower = Duration.between(evidence.earliest().plusNanos(elapsed), replacement.earliest()).abs();
        var upper = Duration.between(evidence.latest().plusNanos(elapsed), replacement.latest()).abs();
        return lower.compareTo(upper) >= 0 ? lower : upper;
    }

    long correctionAvailable(TimeEvidence replacement, TimePolicy current) {
        long refill = scale(age(replacement.tickNanos()), Math.min(policy.slewPpm(), current.slewPpm()));
        return Math.min(current.maximumCorrection().toNanos(), correctionRemainingNanos + refill);
    }

    long age(long tick) {
        return tick - evidence.tickNanos();
    }

    BoundsAtTick project(long tick, TimePolicy usingPolicy) {
        long elapsed = age(tick);
        long error = uncertainty(elapsed, usingPolicy.driftPpm());
        Instant lower = evidence.earliest().plusNanos(elapsed).minusNanos(error);
        Instant upper = evidence.latest().plusNanos(elapsed).plusNanos(error);
        Instant midpoint = midpointAtAnchor().plusNanos(elapsed);
        long adjustment = Duration.between(midpointAtAnchor(), initialEstimate).toNanos();
        long remaining = Math.max(0, Math.abs(adjustment) - scale(elapsed, policy.slewPpm()));
        Instant estimate = midpoint.plusNanos(adjustment < 0 ? -remaining : remaining);
        return new BoundsAtTick(lower.isAfter(estimate) ? estimate : lower,
                upper.isBefore(estimate) ? estimate : upper, estimate);
    }

    Instant midpointAtAnchor() {
        return evidence.earliest().plusNanos(Duration.between(evidence.earliest(), evidence.latest()).toNanos() / 2);
    }

    static long uncertainty(long elapsed, int rate) {
        // rate bounds error relative to UTC, whereas elapsed is measured locally.
        long denominator = 1_000_000L - rate;
        return elapsed / denominator * rate
                + (elapsed % denominator * rate + denominator - 1) / denominator;
    }

    private static long scale(long elapsed, int rate) {
        return elapsed / 1_000_000 * rate + elapsed % 1_000_000 * rate / 1_000_000;
    }

    record BoundsAtTick(Instant lower, Instant upper, Instant estimate) {
        Duration uncertaintyAt(Instant value) {
            Duration fromLower = Duration.between(lower, value);
            Duration fromUpper = Duration.between(value, upper);
            return fromLower.compareTo(fromUpper) > 0 ? fromLower : fromUpper;
        }
    }
}
