package com.iocextractor.bootstrap;

import com.iocextractor.adapter.out.store.jdbc.JdbcLifecycleClock;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

/** Clock view limited to age-based housekeeping. Missing UTC evidence defers the operation. */
final class LifecycleRetentionClock extends Clock {
    private final Clock wall;
    private final JdbcLifecycleClock lifecycle;

    LifecycleRetentionClock(Clock wall, JdbcLifecycleClock lifecycle) {
        this.wall = wall;
        this.lifecycle = lifecycle;
    }

    @Override
    public ZoneId getZone() {
        return wall.getZone();
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return new LifecycleRetentionClock(wall.withZone(zone), lifecycle);
    }

    @Override
    public Instant instant() {
        return lifecycle.trustedTimeEnabled() ? lifecycle.conservativeTime().value() : wall.instant();
    }
}
