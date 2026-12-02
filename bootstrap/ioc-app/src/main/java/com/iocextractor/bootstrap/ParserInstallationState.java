package com.iocextractor.bootstrap;

import com.iocextractor.application.ingest.admission.DocumentParserAvailability.Snapshot;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/** Live daemon ownership and bounded parser state for a shared installation workspace. */
final class ParserInstallationState implements AutoCloseable {
    private static final int MAX_STATE_BYTES = 256;
    private final Path coordination;
    private final Path owner;
    private final Path state;
    private final String release;
    private FileChannel channel;
    private boolean probeAvailable;
    private long lastProbe;

    ParserInstallationState(Path root, Path releaseDirectory) {
        Path workspace = root.toAbsolutePath().normalize();
        coordination = workspace.resolveSibling(workspace.getFileName() + ".parser");
        owner = coordination.resolve("owner");
        state = coordination.resolve("availability");
        release = java.util.UUID.nameUUIDFromBytes(releaseDirectory.toString().getBytes(StandardCharsets.UTF_8)).toString();
    }

    Path slotDirectory() { return coordination.resolve("slots"); }

    synchronized void publish(Snapshot snapshot) {
        try {
            own();
            Path temporary = Files.createTempFile(coordination, ".parser-state-", ".tmp");
            try {
                Files.writeString(temporary, release + "\n" + snapshot.state().name() + "\n" + snapshot.changedAt());
                Files.move(temporary, state, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException failure) {
            throw new UncheckedIOException("Cannot publish parser availability", failure);
        }
    }

    boolean allowsNewWork(java.util.function.BooleanSupplier staleOwnerProbe) {
        return switch (decision()) {
            case ALLOW -> true;
            case DENY -> false;
            case PROBE -> probeStaleOwner(staleOwnerProbe);
        };
    }

    private Decision decision() {
        try (var existing = FileChannel.open(owner, StandardOpenOption.WRITE)) {
            try (FileLock lock = existing.tryLock()) {
                return lock == null ? stateDecision(true) : stateDecision(false);
            } catch (OverlappingFileLockException liveInThisJvm) {
                return stateDecision(true);
            }
        } catch (NoSuchFileException absent) {
            return Files.notExists(owner) ? Decision.ALLOW : Decision.DENY;
        } catch (IOException unavailable) {
            return Decision.DENY;
        }
    }

    private Decision stateDecision(boolean owned) throws IOException {
        try (var input = Files.newInputStream(state)) {
            byte[] data = input.readNBytes(MAX_STATE_BYTES + 1);
            if (data.length > MAX_STATE_BYTES) { return Decision.DENY; }
            var fields = new String(data, StandardCharsets.UTF_8).split("\n", 3);
            if (fields.length != 3) { return Decision.DENY; }
            if (!release.equals(fields[0]) || "AVAILABLE".equals(fields[1])) { return Decision.ALLOW; }
            return owned ? Decision.DENY : Decision.PROBE;
        }
    }

    private synchronized boolean probeStaleOwner(java.util.function.BooleanSupplier probe) {
        if (lastProbe == 0 || System.nanoTime() - lastProbe >= java.time.Duration.ofSeconds(5).toNanos()) {
            try { probeAvailable = probe.getAsBoolean(); }
            catch (com.iocextractor.diagnostics.DiagnosticException unavailable) {
                probeAvailable = false;
            }
            lastProbe = System.nanoTime();
        }
        return probeAvailable;
    }

    private enum Decision { ALLOW, DENY, PROBE }

    private void own() throws IOException {
        if (channel != null) { return; }
        Files.createDirectories(coordination);
        var candidate = FileChannel.open(owner, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        boolean acquired = false;
        try {
            if (candidate.tryLock() == null) { throw new IOException("Parser availability is already owned"); }
            channel = candidate;
            acquired = true;
        } finally {
            if (!acquired) { candidate.close(); }
        }
    }

    @Override
    public synchronized void close() throws IOException {
        if (channel != null) {
            channel.close();
            channel = null;
        }
    }
}
