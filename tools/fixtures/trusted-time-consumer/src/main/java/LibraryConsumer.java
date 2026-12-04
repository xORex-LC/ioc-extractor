import com.iocextractor.platform.time.FileCheckpointStore;
import com.iocextractor.platform.time.LinuxElapsedClock;
import com.iocextractor.platform.time.TimeEvidence;
import com.iocextractor.platform.time.TimeObservation.Issue;
import com.iocextractor.platform.time.TimeObservation.Trust;
import com.iocextractor.platform.time.TimePolicy;
import com.iocextractor.platform.time.TrustedTime;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Clock;
import java.time.Duration;

public final class LibraryConsumer {
    private static final Path STATE = Path.of("target", "checkpoint");
    private static final Path PROOF = Path.of("target", "proof");
    private static final TimePolicy POLICY = new TimePolicy(
            Duration.ofMinutes(2), Duration.ofMinutes(5), Duration.ofSeconds(1),
            Duration.ofSeconds(1), 50, 500);

    public static void main(String[] args) throws Exception {
        String phase = args[0];
        if (phase.equals("seed")) {
            TrustedTimeExample.main(new String[0]);
            Files.createDirectory(STATE,
                    PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
        }
        var elapsed = new LinuxElapsedClock();
        var wall = Clock.systemUTC();
        try (var clock = new TrustedTime(elapsed, wall, POLICY,
                new FileCheckpointStore(STATE), false, "standalone-consumer")) {
            switch (phase) {
                case "seed" -> {
                    require(clock.observe().trust() == Trust.UNAVAILABLE);
                    long tick = elapsed.readNanos();
                    var utc = wall.instant();
                    require(clock.confirm(new TimeEvidence(elapsed.basis(), tick,
                            utc.minusMillis(2), utc.plusMillis(2), "consumer-fixture")));
                    Files.writeString(PROOF, clock.observe().proof().orElseThrow().toString());
                }
                case "restore", "crash" -> {
                    var reading = clock.observe();
                    require(reading.bounds().isPresent());
                    require(reading.proof().orElseThrow().toString().equals(Files.readString(PROOF)));
                    if (phase.equals("crash")) {
                        System.out.println("Trusted Time consumer opened the checkpoint before abrupt exit");
                        Runtime.getRuntime().halt(0);
                    }
                }
                case "reconfirm" -> {
                    var reading = clock.observe();
                    require(reading.issue() == Issue.RECONFIRMATION_REQUIRED);
                    require(reading.bounds().isEmpty());
                }
                default -> throw new IllegalArgumentException(phase);
            }
        }
        System.out.println("Trusted Time consumer passed: " + phase);
    }

    private static void require(boolean accepted) {
        if (!accepted) {
            throw new AssertionError("Trusted Time consumer contract failed");
        }
    }
}
