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
import java.util.Base64;
import java.util.UUID;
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
    void unavailableProviderRetainsBoundedHoldoverUntilNewEvidenceIsAccepted() throws IOException {
        try (var clock = open(ticks, false)) {
            assertThat(clock.confirm(evidence(ticks, UTC))).isTrue();
            var proof = clock.observe().proof();
            clock.sourceUnavailable();
            assertThat(clock.observe().trust()).isEqualTo(TimeObservation.Trust.HOLDOVER);
            assertThat(clock.observe().proof()).isEqualTo(proof);
            ticks.advance(Duration.ofSeconds(1));
            assertThat(clock.confirm(evidence(ticks, UTC.plusSeconds(1)))).isTrue();
            assertThat(clock.observe().trust()).isEqualTo(TimeObservation.Trust.CONFIRMED);
        }
    }

    @Test
    void repeatedEvidenceKeepsItsCheckpointAndOriginalAgeAcrossRestart() throws IOException {
        var evidence = evidence(ticks, UTC);
        try (var clock = open(ticks, false)) {
            assertThat(clock.confirm(evidence)).isTrue();
        }
        ticks.advance(Duration.ofSeconds(30));
        store.rejectWrites = true;
        try (var restored = open(ticks, false)) {
            var proof = restored.observe().proof();
            assertThat(restored.confirm(evidence)).isTrue();
            var observation = restored.observe();
            assertThat(observation.proof()).isEqualTo(proof);
            assertThat(observation.age()).contains(Duration.ofSeconds(30));
            assertThat(observation.trust()).isEqualTo(TimeObservation.Trust.HOLDOVER);

            ticks.advance(Duration.ofDays(7));
            assertThat(restored.confirm(evidence)).isTrue();
            assertThat(restored.observe().issue()).isEqualTo(TimeObservation.Issue.STALE_EVIDENCE);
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
            var accepted = evidence(ticks, UTC);
            assertThat(clock.confirm(accepted)).isTrue();
            ticks.value().set(0);
            assertThat(clock.confirm(accepted)).isFalse();
            assertThat(clock.observe().issue()).isEqualTo(TimeObservation.Issue.CONTINUITY_LOST);
            ticks.advance(Duration.ofSeconds(20));
            assertThat(clock.observe().trust()).isEqualTo(TimeObservation.Trust.UNAVAILABLE);
        }
    }

    @Test
    void rejectsWideEvidenceAndReplacesTheTimelineOnlyOnExplicitRebase() throws IOException {
        try (var clock = open(ticks, false)) {
            var prior = evidence(ticks, UTC);
            assertThat(clock.confirm(prior)).isTrue();
            var original = clock.observe();
            ticks.advance(Duration.ofSeconds(1));
            var wide = new TimeEvidence(ticks.basis(), ticks.readNanos(),
                    UTC.minusSeconds(60), UTC.plusSeconds(60), "wide");
            assertThat(clock.confirm(wide)).isFalse();
            assertThat(clock.observe().proof()).isEqualTo(original.proof());

            var replacement = evidence(ticks, UTC.plus(Duration.ofHours(8)));
            assertThat(clock.rebase(replacement)).isTrue();
            assertThat(clock.observe().timeline()).isNotEqualTo(original.timeline());
            assertThat(clock.observe().proof()).isNotEqualTo(original.proof());
            assertThat(clock.confirm(prior)).isFalse();
        }
    }

    @Test
    void capsCumulativeMovementOfEitherUtcBoundAcrossCleanRestart() throws IOException {
        try (var clock = guarded("host-policy-a")) {
            assertThat(clock.confirm(evidence(ticks, UTC))).isTrue();
            ticks.advance(Duration.ofSeconds(1));
            assertThat(clock.confirm(interval(600))).isTrue();
        }
        try (var clock = guarded("host-policy-a")) {
            var accepted = clock.observe();
            assertThat(accepted.bounds()).isPresent();
            ticks.advance(Duration.ofSeconds(1));
            assertThat(clock.confirm(interval(1_100))).isFalse();
            assertThat(clock.observe().issue()).isEqualTo(TimeObservation.Issue.CORRECTION_BUDGET_EXCEEDED);
            assertThat(clock.observe().proof()).isEqualTo(accepted.proof());
            assertThat(clock.observe().bounds()).hasValueSatisfying(bounds ->
                    assertThat(bounds.earliest()).isAfter(UTC.plusMillis(1_390)));
            // Age on the elapsed clock replenishes just enough budget for the same change.
            ticks.advance(Duration.ofSeconds(100));
            assertThat(clock.confirm(interval(1_100))).isTrue();
        }
    }

    @Test
    void requiresFreshConfirmationAfterPolicyChange() throws IOException {
        TimeEvidence original = evidence(ticks, UTC);
        try (var clock = guarded("host-policy-a")) {
            assertThat(clock.confirm(original)).isTrue();
        }
        try (var clock = guarded("host-policy-b")) {
            assertThat(clock.observe().issue()).isEqualTo(TimeObservation.Issue.POLICY_CHANGED);
            assertThat(clock.confirm(original)).isFalse();
            assertThat(clock.observe().bounds()).isEmpty();
            ticks.advance(Duration.ofSeconds(1));
            assertThat(clock.confirm(evidence(ticks, UTC.plusSeconds(1)))).isTrue();
            assertThat(clock.observe().trust()).isEqualTo(TimeObservation.Trust.CONFIRMED);
        }
    }

    @Test
    void upgradesFormatOneCheckpointOnlyAfterFreshConfirmation() throws IOException {
        // Format 1 record for UTC and tick zero, with the original field order and checksum.
        store.data = Base64.getMimeDecoder().decode("""
                SU9DVAAAAAEACXRlc3QtYm9vdAAAAAAAAAAAAAAAAGlVuP87i4fAAAAAAGlVuQAAD0JAAAdmaXh0dXJlAAAAAGlVuQAAAAAA
                ACQ1NzQ4ZDI0YS01OTUxLTQ2MDQtYmMyOC00YmViNmI3YWE4YTYAJGE4MTkzZjE0LTM2MDktNDdmMy04MjFkLWI3NjNi
                NDFjZDc4MAAAAAN+EdYAAAImD/kpAAAAAAAJUC+QAAAAAAA7msoAAAAAMgAAA+gAooRS8Q==
                """);
        ticks.advance(Duration.ofSeconds(1));
        try (var clock = guarded("host-policy-a")) {
            assertThat(clock.observe().issue()).isEqualTo(TimeObservation.Issue.POLICY_CHANGED);
            assertThat(clock.observe().proof()).contains(UUID.fromString("a8193f14-3609-47f3-821d-b763b41cd780"));
            assertThat(clock.confirm(evidence(ticks, UTC.plusSeconds(1)))).isFalse();
            ticks.advance(Duration.ofSeconds(1));
            assertThat(clock.confirm(evidence(ticks, UTC.plusSeconds(2)))).isTrue();
        }
        try (var clock = guarded("host-policy-a")) {
            assertThat(clock.observe().bounds()).isPresent();
        }
    }

    @Test
    void cleanCheckpointMustBeMarkedInUseBeforeRestoringItsBounds() throws IOException {
        try (var clock = guarded("host-policy-a")) {
            assertThat(clock.confirm(evidence(ticks, UTC))).isTrue();
        }
        store.rejectWrites = true;
        try (var clock = guarded("host-policy-a")) {
            assertThat(clock.observe().issue()).isEqualTo(TimeObservation.Issue.CHECKPOINT_WRITE_FAILED);
            assertThat(clock.observe().bounds()).isEmpty();
        }
    }

    @Test
    void deniesOldProofAfterFailedRevocationAndUncleanRestart() throws IOException {
        var original = evidence(ticks, UTC);
        try (var previous = guarded("host-policy-a")) {
            assertThat(previous.confirm(original)).isTrue();
        }
        try (var running = guarded("host-policy-a")) {
            assertThat(running.observe().bounds()).isPresent();
            ticks.advance(Duration.ofSeconds(1));
            var conflict = evidence(ticks, UTC.plusSeconds(60));
            store.rejectWrites = true;
            assertThatThrownBy(() -> running.confirm(conflict)).isInstanceOf(IOException.class);
            assertThat(running.observe().bounds()).isEmpty();
            assertThat(running.revokedProof()).isPresent();

            store.rejectWrites = false;
            // Reopen the last persisted bytes before the running instance can close.
            try (var restored = guarded("host-policy-a")) {
                assertThat(restored.observe().issue()).isEqualTo(TimeObservation.Issue.RECONFIRMATION_REQUIRED);
                assertThat(restored.confirm(original)).isFalse();
                assertThat(restored.confirm(conflict)).isFalse();
                assertThat(restored.observe().bounds()).isEmpty();
                ticks.advance(Duration.ofSeconds(1));
                assertThat(restored.confirm(evidence(ticks, UTC.plusSeconds(2)))).isTrue();
                assertThat(restored.observe().bounds()).isPresent();
            }
        }
    }

    @Test
    void retainsDurableRevocationAcrossBootAndRequiresTheMatchingRecoveryProof() throws IOException {
        UUID revoked;
        try (var clock = guarded("host-policy-a")) {
            assertThat(clock.confirm(evidence(ticks, UTC))).isTrue();
            ticks.advance(Duration.ofSeconds(1));
            assertThat(clock.confirm(evidence(ticks, UTC.plusSeconds(60)))).isFalse();
            revoked = clock.revokedProof().orElseThrow();
        }
        var reboot = new ClockFixtures.Ticks("reboot");
        try (var clock = new TrustedTime(reboot, Clock.fixed(UTC, ZoneOffset.UTC), POLICY,
                store, false, "host-policy-a")) {
            assertThat(clock.revokedProof()).contains(revoked);
            assertThat(clock.rebase(evidence(reboot, UTC), revoked)).isFalse();
            reboot.advance(Duration.ofMillis(1));
            var fresh = evidence(reboot, UTC);
            assertThat(clock.confirm(fresh)).isFalse();
            assertThat(clock.rebase(fresh, UUID.randomUUID())).isFalse();
            assertThat(clock.rebase(fresh, revoked)).isTrue();
            assertThat(clock.revokedProof()).isEmpty();
            assertThat(clock.observe().proof()).hasValueSatisfying(proof -> assertThat(proof).isNotEqualTo(revoked));
        }
    }

    private TrustedTime guarded(String restartPolicy) {
        return new TrustedTime(ticks, Clock.fixed(UTC, ZoneOffset.UTC), POLICY, store, false, restartPolicy);
    }

    private TimeEvidence interval(long radiusMs) {
        Instant midpoint = UTC.plusNanos(ticks.readNanos());
        return new TimeEvidence(ticks.basis(), ticks.readNanos(), midpoint.minusMillis(radiusMs),
                midpoint.plusMillis(radiusMs), "fixture");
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
