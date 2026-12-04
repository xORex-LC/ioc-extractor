package com.iocextractor.bootstrap;

import com.iocextractor.platform.time.TimePolicy;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import java.util.stream.Stream;

/** Opt-in policy for confirmed UTC and an optional host-managed evidence file. */
public record TrustedTimeProperties(boolean enabled, Duration freshFor, Duration holdoverFor,
                                    Duration maximumUncertainty, Duration maximumCorrection,
                                    int driftPpm, int slewPpm, String hostEvidenceFile) {

    TimePolicy policy() {
        if (Stream.of(freshFor, holdoverFor, maximumUncertainty, maximumCorrection).anyMatch(value -> value == null)) {
            throw new IllegalArgumentException("Required Trusted Time configuration is missing");
        }
        return new TimePolicy(freshFor, holdoverFor, maximumUncertainty, maximumCorrection, driftPpm, slewPpm);
    }

    Optional<Path> evidencePath() {
        return Optional.ofNullable(hostEvidenceFile).map(value -> {
            Path path = Path.of(value);
            if (!path.isAbsolute() || path.normalize().getFileName() == null) {
                throw new IllegalArgumentException("Trusted Time evidence requires an absolute file path");
            }
            return path.normalize();
        });
    }
}
