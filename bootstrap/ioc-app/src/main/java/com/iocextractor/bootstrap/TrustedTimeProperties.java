package com.iocextractor.bootstrap;

import com.iocextractor.platform.time.TimePolicy;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/** Opt-in policy for confirmed UTC and an optional host-managed evidence file. */
public record TrustedTimeProperties(boolean enabled, Duration freshFor, Duration holdoverFor,
                                    Duration maximumUncertainty, Duration maximumCorrection,
                                    int driftPpm, int slewPpm, String hostEvidenceFile,
                                    String sourcePolicyId, UUID recoveryProof) {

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

    String restartPolicy() {
        String revision = sourcePolicyId == null ? "default" : sourcePolicyId;
        if (!revision.matches("[A-Za-z0-9._-]{1,64}")) {
            throw new IllegalArgumentException("Invalid Trusted Time source policy ID");
        }
        String identity = revision + "\n" + evidencePath().map(Path::toString).orElse("");
        try {
            var digest = MessageDigest.getInstance("SHA-256").digest(identity.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException("Required SHA-256 implementation is unavailable", unavailable);
        }
    }
}
