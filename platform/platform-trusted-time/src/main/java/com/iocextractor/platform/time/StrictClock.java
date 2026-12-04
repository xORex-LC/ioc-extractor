package com.iocextractor.platform.time;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

final class StrictClock extends Clock {
    private final TrustedTime source;
    private final ZoneId zone;

    StrictClock(TrustedTime source, ZoneId zone) {
        this.source = source;
        this.zone = zone;
    }

    @Override
    public ZoneId getZone() {
        return zone;
    }

    @Override
    public Clock withZone(ZoneId otherZone) {
        return source.clock(otherZone);
    }

    @Override
    public Instant instant() {
        var observation = source.observe();
        if (observation.bounds().isEmpty()) {
            throw new TimeUnavailableException(observation.issue());
        }
        return observation.estimate().orElseThrow();
    }
}
