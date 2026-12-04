package com.iocextractor.platform.time;

import java.time.Duration;
import java.util.Objects;

/**
 * Limits for admitting and projecting an anchor. Durations use elapsed time.
 *
 * @param freshFor age above which a confirmed sample becomes holdover
 * @param holdoverFor maximum total age of the same confirmation, including the fresh interval
 * @param maximumUncertainty largest supported elapsed UTC error about the returned estimate
 * @param maximumCorrection largest offset eligible for automatic slew and cap on the interval correction budget
 * @param driftPpm upper bound on the magnitude of the elapsed clock's frequency error
 * @param slewPpm automatic slew and budget refill rate per unit of elapsed time, in parts per million
 */
public record TimePolicy(Duration freshFor, Duration holdoverFor, Duration maximumUncertainty,
                         Duration maximumCorrection, int driftPpm, int slewPpm) {

    /** Requires positive durations up to one year and positive rates below one million ppm. */
    public TimePolicy {
        validate(freshFor);
        validate(holdoverFor);
        validate(maximumUncertainty);
        validate(maximumCorrection);
        if (freshFor.compareTo(holdoverFor) > 0
                || driftPpm < 1 || driftPpm > 100_000 || slewPpm < 1 || slewPpm > 100_000) {
            throw new IllegalArgumentException("Invalid trusted time policy");
        }
    }

    private static void validate(Duration duration) {
        Objects.requireNonNull(duration, "duration");
        if (duration.isZero() || duration.isNegative() || duration.compareTo(Duration.ofDays(365)) > 0) {
            throw new IllegalArgumentException("Time policy durations must be positive and at most one year");
        }
    }
}
