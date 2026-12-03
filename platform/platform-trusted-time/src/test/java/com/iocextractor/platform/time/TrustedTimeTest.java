package com.iocextractor.platform.time;

import static com.iocextractor.platform.time.ClockFixtures.POLICY;
import static com.iocextractor.platform.time.ClockFixtures.UTC;
import static com.iocextractor.platform.time.ClockFixtures.evidence;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(10)
class TrustedTimeTest {
    private final ClockFixtures.Ticks ticks = new ClockFixtures.Ticks("test-boot");
    private final ClockFixtures.Store store = new ClockFixtures.Store();
    private final AtomicReference<Instant> wall = new AtomicReference<>(UTC);

    @Test
    void ignoresLargeWallStepsInBothDirectionsAndRestoresWithinTheSameBoot() throws IOException {
        try (var clock = open(ticks, false)) {
            assertThat(clock.confirm(evidence(ticks, UTC))).isTrue();
            for (long hours : new long[]{8, -8, 24 * 30, -24 * 30}) {
                wall.set(UTC.plus(Duration.ofHours(hours)));
                ticks.advance(Duration.ofSeconds(1));
                assertThat(clock.observe().estimate()).contains(UTC.plusNanos(ticks.readNanos()));
                assertThat(clock.inspect().issue()).isEqualTo(TimeObservation.Issue.WALL_CLOCK_DIVERGED);
                assertThat(clock.observe().trust()).isEqualTo(TimeObservation.Trust.CONFIRMED);
            }
        }
        ticks.advance(Duration.ofDays(6));
        try (var clock = open(ticks, false)) {
            assertThat(clock.observe().estimate()).contains(UTC.plusNanos(ticks.readNanos()));
            assertThat(clock.observe().trust()).isEqualTo(TimeObservation.Trust.HOLDOVER);
            ticks.advance(Duration.ofDays(1));
            assertThat(clock.observe().issue()).isEqualTo(TimeObservation.Issue.STALE_EVIDENCE);
        }
    }

    @Test
    void rebootRequiresEvidenceAndProvisionalWallTimeCannotPoisonTheConfirmedTimeline() throws IOException {
        try (var prior = open(ticks, false)) {
            assertThat(prior.confirm(evidence(ticks, UTC))).isTrue();
        }
        var reboot = new ClockFixtures.Ticks("new-boot");
        wall.set(UTC.plus(Duration.ofDays(30)));
        try (var clock = open(reboot, true)) {
            assertThat(clock.observe().trust()).isEqualTo(TimeObservation.Trust.PROVISIONAL);
            assertThat(clock.observe().issue()).isEqualTo(TimeObservation.Issue.CONTINUITY_LOST);
            var view = clock.clock(ZoneOffset.UTC).withZone(ZoneId.of("Asia/Irkutsk"));
            assertThatThrownBy(view::instant).isInstanceOf(TimeUnavailableException.class);
            assertThat(clock.confirm(evidence(reboot, UTC.plus(Duration.ofDays(7))))).isTrue();
            assertThat(view.instant()).isEqualTo(UTC.plus(Duration.ofDays(7)));
        }
    }

    @Test
    void slewsSmallCorrectionsAndSuspendsUntilExplicitRebaseOnMaterialConflicts() throws IOException {
        try (var clock = open(ticks, false)) {
            assertThat(clock.confirm(evidence(ticks, UTC))).isTrue();
            var timeline = clock.observe().timeline();
            ticks.advance(Duration.ofSeconds(5));
            Instant previous = clock.observe().estimate().orElseThrow();
            assertThat(clock.confirm(evidence(ticks, previous.minusMillis(20)))).isTrue();
            assertThat(clock.observe().estimate()).contains(previous);
            ticks.advance(Duration.ofSeconds(10));
            assertThat(clock.observe().estimate()).contains(previous.plusSeconds(10).minusMillis(10));
            assertThat(clock.observe().timeline()).isEqualTo(timeline);
            var future = evidence(ticks, previous.plus(Duration.ofHours(8)));
            assertThat(clock.confirm(future)).isFalse();
            assertThat(clock.observe().issue()).isEqualTo(TimeObservation.Issue.CORRECTION_REQUIRED);
        }
        try (var restored = open(ticks, false)) {
            assertThat(restored.observe().trust()).isEqualTo(TimeObservation.Trust.UNAVAILABLE);
            assertThat(restored.confirm(evidence(ticks, UTC))).isFalse();
            assertThat(restored.rebase(evidence(ticks, UTC))).isTrue();
            assertThat(restored.observe().estimate()).contains(UTC);
        }
    }

    @Test
    void failedCheckpointKeepsPriorEvidenceAndCorruptedStateCannotRestoreTrust() throws IOException {
        try (var clock = open(ticks, false)) {
            assertThat(clock.confirm(evidence(ticks, UTC))).isTrue();
            var proof = clock.observe().proof();
            ticks.advance(Duration.ofSeconds(1));
            store.rejectWrites = true;
            assertThatThrownBy(() -> clock.confirm(evidence(ticks, UTC.plusSeconds(1))))
                    .isInstanceOf(IOException.class);
            assertThat(clock.observe().proof()).isEqualTo(proof);
            assertThat(clock.observe().issue()).isEqualTo(TimeObservation.Issue.CHECKPOINT_WRITE_FAILED);
        }
        store.data[0] ^= 1;
        store.rejectWrites = false;
        try (var restored = open(ticks, false)) {
            assertThat(restored.observe().issue()).isEqualTo(TimeObservation.Issue.CHECKPOINT_READ_FAILED);
            assertThat(restored.confirm(evidence(ticks, UTC.plusSeconds(1)))).isTrue();
        }
    }

    @Test
    void declinesFutureAndStaleSamplesAndSuspendsOnCounterRegression() throws IOException {
        try (var clock = open(ticks, false)) {
            assertThat(clock.confirm(new TimeEvidence(ticks.basis(), 1, UTC, UTC, "future"))).isFalse();
            var old = evidence(ticks, UTC);
            ticks.advance(Duration.ofSeconds(16));
            assertThat(clock.confirm(old)).isFalse();
            assertThat(clock.confirm(evidence(ticks, UTC))).isTrue();
            ticks.value().set(0);
            assertThat(clock.observe().issue()).isEqualTo(TimeObservation.Issue.CONTINUITY_LOST);
            ticks.advance(Duration.ofSeconds(20));
            assertThat(clock.observe().trust()).isEqualTo(TimeObservation.Trust.UNAVAILABLE);
        }
    }

    @Test
    void concurrentOrderedReadsNeverFallBehindAnEarlierCompletedObservation() throws Exception {
        try (var clock = open(ticks, false); var workers = Executors.newFixedThreadPool(2)) {
            assertThat(clock.confirm(evidence(ticks, UTC))).isTrue();
            var reading = new CountDownLatch(1);
            var advance = new CountDownLatch(1);
            var first = workers.submit(() -> {
                Instant before = clock.observe().estimate().orElseThrow();
                reading.countDown();
                assertThat(advance.await(3, TimeUnit.SECONDS)).isTrue();
                assertThat(clock.observe().estimate().orElseThrow()).isAfterOrEqualTo(before);
                return before;
            });
            try {
                var second = workers.submit(() -> {
                    assertThat(reading.await(3, TimeUnit.SECONDS)).isTrue();
                    ticks.advance(Duration.ofMillis(20));
                    assertThat(clock.confirm(evidence(ticks, UTC.plusMillis(10)))).isTrue();
                    return clock.observe().estimate().orElseThrow();
                });
                assertThat(second.get(4, TimeUnit.SECONDS)).isAfterOrEqualTo(UTC);
            } finally {
                advance.countDown();
            }
            assertThat(first.get(4, TimeUnit.SECONDS)).isEqualTo(UTC);
        }
    }

    @Test
    void ageLimitIsInclusiveAndInspectionDoesNotExtendTrust() throws IOException {
        var policy = new TimePolicy(Duration.ofSeconds(1), Duration.ofSeconds(2),
                Duration.ofSeconds(1), Duration.ofMillis(100), 50, 1_000);
        try (var clock = new TrustedTime(ticks, Clock.fixed(UTC, ZoneOffset.UTC), policy, store, false)) {
            assertThat(clock.confirm(evidence(ticks, UTC))).isTrue();
            ticks.advance(Duration.ofSeconds(1));
            assertThat(clock.inspect().trust()).isEqualTo(TimeObservation.Trust.CONFIRMED);
            ticks.advance(Duration.ofNanos(1));
            assertThat(clock.observe().trust()).isEqualTo(TimeObservation.Trust.HOLDOVER);
            ticks.advance(Duration.ofNanos(999_999_999));
            assertThat(clock.observe().trust()).isEqualTo(TimeObservation.Trust.HOLDOVER);
            ticks.advance(Duration.ofNanos(1));
            assertThat(clock.observe().issue()).isEqualTo(TimeObservation.Issue.STALE_EVIDENCE);
        }
    }

    @Test
    void aPendingCheckpointDoesNotBlockReadersOrPublishItsProof() throws Exception {
        var pending = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var delayStore = new CheckpointStore() {
            @Override
            public java.util.Optional<byte[]> load() throws IOException {
                return store.load();
            }

            @Override
            public void save(byte[] contents) throws IOException {
                if (store.data != null) {
                    pending.countDown();
                    try {
                        if (!release.await(5, TimeUnit.SECONDS)) {
                            throw new IOException("Fixture checkpoint waited too long");
                        }
                    } catch (InterruptedException stopped) {
                        Thread.currentThread().interrupt();
                        throw new IOException(stopped);
                    }
                }
                store.save(contents);
            }

            @Override
            public void close() {
                store.close();
            }
        };
        try (var clock = new TrustedTime(ticks, Clock.fixed(UTC, ZoneOffset.UTC), POLICY, delayStore, false);
             var workers = Executors.newFixedThreadPool(2)) {
            assertThat(clock.confirm(evidence(ticks, UTC))).isTrue();
            var initial = clock.observe().proof();
            ticks.advance(Duration.ofSeconds(1));
            var write = workers.submit(() -> clock.confirm(evidence(ticks, UTC.plusSeconds(1))));
            try {
                assertThat(pending.await(3, TimeUnit.SECONDS)).isTrue();
                var read = workers.submit(clock::observe);
                assertThat(read.get(3, TimeUnit.SECONDS).proof()).isEqualTo(initial);
            } finally {
                release.countDown();
            }
            assertThat(write.get(3, TimeUnit.SECONDS)).isTrue();
            assertThat(clock.observe().proof()).isNotEqualTo(initial);
        }
    }

    private TrustedTime open(ElapsedClock elapsed, boolean provisional) {
        return new TrustedTime(elapsed, new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return Clock.fixed(wall.get(), zone);
            }

            @Override
            public Instant instant() {
                return wall.get();
            }
        }, POLICY, store, provisional);
    }
}
