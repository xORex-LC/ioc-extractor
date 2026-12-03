package com.iocextractor.platform.time;

import static com.iocextractor.platform.time.ClockFixtures.UTC;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class NtpEvidenceTest {
    @Test
    void preservesTheOldestEvidenceAgeAndDoesNotMakeItsUncertaintySmallerByAgreement() {
        var before = new TimeEvidence("boot", 0, UTC.minusMillis(2), UTC.plusMillis(2), "a");
        var later = new TimeEvidence("boot", 1_000_000, UTC.minusMillis(3), UTC.plusMillis(3), "b");
        var result = NtpSynchronizer.agree(List.of(before, later)).orElseThrow();
        assertThat(result.tickNanos()).isZero();
        assertThat(result.earliest()).isBeforeOrEqualTo(before.earliest());
        assertThat(result.latest()).isAfterOrEqualTo(before.latest());
    }

    @Test
    void rejectsDisjointEvidenceAndDifferentElapsedScales() {
        var first = new TimeEvidence("boot", 0, UTC, UTC, "a");
        var disjoint = new TimeEvidence("boot", 0, UTC.plusSeconds(1), UTC.plusSeconds(1), "b");
        var otherBoot = new TimeEvidence("other", 0, UTC, UTC, "b");
        assertThat(NtpSynchronizer.agree(List.of(first, disjoint))).isEmpty();
        assertThat(NtpSynchronizer.agree(List.of(first, otherBoot))).isEmpty();
    }

    @Test
    void refusesAnImpossibleQuorumAndUnboundedTimeout() {
        var endpoints = List.of(new NtpConfiguration.Endpoint("127.0.0.1", 123, "same"),
                new NtpConfiguration.Endpoint("127.0.0.2", 123, "same"));
        var second = Duration.ofSeconds(1);
        assertThatThrownBy(() -> new NtpConfiguration(endpoints, Optional.empty(), 2,
                second, second, second, second, second)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NtpConfiguration(endpoints, Optional.empty(), 1,
                Duration.ofSeconds(6), second, second, second, second)).isInstanceOf(IllegalArgumentException.class);
    }
}
