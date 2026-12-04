package com.iocextractor.platform.time;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

@Tag("integration")
@EnabledOnOs(OS.LINUX)
@Timeout(20)
class LinuxCheckpointIT {
    @TempDir
    Path root;

    @Test
    void recoversAcrossJvmAfterAbruptChildExitAndDiscardsAnInterruptedWrite() throws Exception {
        Path directory = Files.createDirectory(root.resolve("state"),
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
        Path marker = root.resolve("confirmed");
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        var child = new ProcessBuilder(java, "-cp", System.getProperty("surefire.test.class.path"),
                ClockChild.class.getName(), directory.toString(), marker.toString())
                .redirectErrorStream(true).redirectOutput(root.resolve("child.log").toFile()).start();
        UUID proof;
        try {
            long until = System.nanoTime() + Duration.ofSeconds(10).toNanos();
            while ((!Files.exists(marker) || Files.size(marker) < 36)
                    && child.isAlive() && System.nanoTime() < until) {
                Thread.sleep(25);
            }
            assertThat(marker).as(Files.readString(root.resolve("child.log"))).exists();
            proof = UUID.fromString(Files.readString(marker));
            assertThatThrownBy(() -> new FileCheckpointStore(directory))
                    .isInstanceOf(java.io.IOException.class);
            Files.writeString(directory.resolve("clock.pending"), "incomplete");
        } finally {
            child.destroyForcibly();
            assertThat(child.waitFor(5, TimeUnit.SECONDS)).isTrue();
        }
        var elapsed = new LinuxElapsedClock();
        try (var clock = new TrustedTime(elapsed, Clock.systemUTC(), ClockFixtures.POLICY,
                new FileCheckpointStore(directory), false)) {
            var restored = clock.observe();
            assertThat(restored.proof()).contains(proof);
            assertThat(restored.estimate().orElseThrow()).isAfter(ClockFixtures.UTC);
            assertThat(restored.bounds()).isPresent();
            assertThat(restored.estimate().orElseThrow()).isBefore(Instant.now());
            assertThat(directory.resolve("clock.pending")).doesNotExist();
        }
    }
}
