package com.iocextractor.platform.time;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/** Linux boot-relative clock with suspend accounting and boot/namespace identity. */
public final class LinuxElapsedClock implements ElapsedClock {
    private final String basis;
    private final LinuxBootTime clock;

    /**
     * Opens the current Linux boot/namespace on a supported 64-bit ABI.
     *
     * @throws IOException when continuity identity or the native clock cannot be established
     */
    public LinuxElapsedClock() throws IOException {
        basis = readBasis();
        try {
            clock = new LinuxBootTime();
            clock.readNanos();
        } catch (LinkageError | IllegalStateException failure) {
            throw new IOException("Linux boot clock unavailable", failure);
        }
    }

    @Override
    public String basis() {
        return basis;
    }

    @Override
    public long readNanos() {
        return clock.readNanos();
    }

    private static String readBasis() throws IOException {
        try {
            var boot = UUID.fromString(Files.readString(Path.of("/proc/sys/kernel/random/boot_id")).strip());
            var namespace = Files.readSymbolicLink(Path.of("/proc/self/ns/time")).toString();
            if (!namespace.matches("time:\\[[0-9]+\\]")) {
                throw new IOException("Unexpected Linux time namespace identity");
            }
            // Offsets can differ when a namespace inode is recycled after its last process exits.
            var offsets = Files.readString(Path.of("/proc/self/timens_offsets")).lines()
                    .map(line -> line.strip().replaceAll("\\s+", " ")).toList();
            TimeEvidence.requireLabel(String.join(" ", offsets));
            return "linux-boottime-v1:" + boot + ":" + namespace + ":" + String.join(" ", offsets);
        } catch (IllegalArgumentException failure) {
            throw new IOException("Invalid Linux clock identity", failure);
        }
    }
}
