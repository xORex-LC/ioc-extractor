package com.iocextractor.platform.time;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

final class ClockFixtures {
    static final Instant UTC = Instant.parse("2026-01-01T00:00:00Z");
    static final TimePolicy POLICY = new TimePolicy(Duration.ofSeconds(15), Duration.ofDays(7),
            Duration.ofSeconds(40), Duration.ofSeconds(1), 50, 1_000);

    private ClockFixtures() {
    }

    static TimeEvidence evidence(ElapsedClock elapsed, Instant time) {
        return new TimeEvidence(elapsed.basis(), elapsed.readNanos(),
                time.minusMillis(1), time.plusMillis(1), "fixture");
    }

    record Ticks(String basis, AtomicLong value) implements ElapsedClock {
        Ticks(String basis) {
            this(basis, new AtomicLong());
        }

        @Override
        public long readNanos() {
            return value.get();
        }

        void advance(Duration interval) {
            value.addAndGet(interval.toNanos());
        }
    }

    static final class Store implements CheckpointStore {
        byte[] data;
        boolean rejectWrites;

        @Override
        public Optional<byte[]> load() {
            return Optional.ofNullable(data).map(byte[]::clone);
        }

        @Override
        public void save(byte[] contents) throws IOException {
            if (rejectWrites) {
                throw new IOException("Fixture write failure");
            }
            data = contents.clone();
        }

        @Override
        public void close() {
            // In-memory test fixture has no external resource.
        }
    }
}
