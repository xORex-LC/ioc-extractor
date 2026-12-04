package com.iocextractor.platform.time;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.concurrent.CountDownLatch;

final class ClockChild {
    private ClockChild() {
    }

    public static void main(String[] args) throws Exception {
        var elapsed = new LinuxElapsedClock();
        try (var clock = new TrustedTime(elapsed, Clock.systemUTC(), ClockFixtures.POLICY,
                new FileCheckpointStore(Path.of(args[0])), false)) {
            if (!clock.confirm(ClockFixtures.evidence(elapsed, ClockFixtures.UTC))) {
                throw new IllegalStateException("Expected confirmed time");
            }
            Files.writeString(Path.of(args[1]), clock.observe().proof().orElseThrow().toString());
            new CountDownLatch(1).await();
        }
    }
}
