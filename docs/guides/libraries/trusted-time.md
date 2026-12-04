# Trusted Time for Java applications

[Русская версия](../ru/libraries/trusted-time.md)

Trusted Time projects an explicitly validated UTC interval using Linux elapsed
time. This release guide targets `io.github.xorex-lc:ioc-platform-trusted-time:0.3.0`.
The [release record](../../../.github/release-notes/ioc-platform-trusted-time-0.3.0.md) covers Maven Central and GitHub Packages.
The library needs Java 21 and resolves JNA 5.19.1 from its POM.
The Linux adapter uses a 64-bit x86-64 or AArch64 ABI, boot identity and the time
namespace. Qualification for a particular kernel and deployment remains with
the consumer.

## Dependency and first reading

```xml
<dependency>
  <groupId>io.github.xorex-lc</groupId>
  <artifactId>ioc-platform-trusted-time</artifactId>
  <version>0.3.0</version>
</dependency>
```

The example supplies a fixed fixture to demonstrate the contract. In production,
the consumer validates its UTC source and supplies the interval and local elapsed
tick that refer to the same observation. This example uses a temporary private
directory. Use a persistent, owner-private local directory for restart recovery.

```java
import com.iocextractor.platform.time.FileCheckpointStore;
import com.iocextractor.platform.time.LinuxElapsedClock;
import com.iocextractor.platform.time.TimeEvidence;
import com.iocextractor.platform.time.TimePolicy;
import com.iocextractor.platform.time.TrustedTime;

import java.nio.file.Files;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

public final class TrustedTimeExample {
    public static void main(String[] args) throws Exception {
        var state = Files.createTempDirectory("trusted-time-",
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
        var elapsed = new LinuxElapsedClock();
        var policy = new TimePolicy(Duration.ofSeconds(30), Duration.ofMinutes(5),
                Duration.ofMillis(100), Duration.ofSeconds(1), 50, 500);
        try {
            var clock = new TrustedTime(elapsed, Clock.systemUTC(), policy,
                    new FileCheckpointStore(state), false, "example-policy");
            try (clock) {
                var utc = Instant.parse("2026-01-01T00:00:00Z");
                long tick = elapsed.readNanos();
                if (!clock.confirm(new TimeEvidence(elapsed.basis(), tick,
                        utc.minusMillis(2), utc.plusMillis(2), "fixture"))) {
                    throw new IllegalStateException("Fixture evidence was rejected");
                }
                System.out.println(clock.observe().bounds().orElseThrow());
            }
        } finally {
            try (var files = Files.list(state)) {
                for (var file : files.toList()) {
                    Files.delete(file);
                }
            }
            Files.delete(state);
        }
    }
}
```

## Availability and recovery

- Use `observe()` when an operation depends on accuracy, age or provenance.
  When the UTC interval is unavailable, defer operations that require it.
- The constructor with a restart policy identity restores a usable checkpoint
  from the same boot and time namespace after a clean stop. After an abrupt
  stop or a policy change, supply evidence measured after opening the clock.
- The consumer owns evidence validation, operator authorization for recovery,
  application transaction boundaries and any persisted high-water mark. Use
  a dedicated directory and a single owner for `FileCheckpointStore`.

See the [library module](../../../platform/platform-trusted-time/README.md)
for API entry points and the [IOC configuration guide](../configuration.md#host-time-evidence)
for host integration.
