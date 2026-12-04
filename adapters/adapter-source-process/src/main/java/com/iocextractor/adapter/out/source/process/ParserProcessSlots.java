package com.iocextractor.adapter.out.source.process;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Installation-level permits verified against a worker-held liveness lock. */
final class ParserProcessSlots {
    private static final Set<Path> LOCAL_OWNERS = ConcurrentHashMap.newKeySet();
    private final Path directory;
    private final int count;

    ParserProcessSlots(Path directory, int count) {
        this.directory = directory.toAbsolutePath().normalize();
        this.count = count;
    }

    Reservation acquire() throws IOException {
        Files.createDirectories(directory);
        for (int index = 0; index < count; index++) {
            var reservation = acquire(index);
            if (reservation != null) { return reservation; }
        }
        return null;
    }

    private Reservation acquire(int index) throws IOException {
        Path owner = directory.resolve("slot-" + index + ".owner");
        if (!LOCAL_OWNERS.add(owner)) { return null; }
        FileChannel channel = null;
        boolean claimed = false;
        try {
            channel = FileChannel.open(owner, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            if (channel.tryLock() == null) { return null; }
            Path guard = directory.resolve("slot-" + index + ".guard");
            Path generation = directory.resolve("slot-" + index + ".generation");
            Path scratch = directory.resolve("slot-" + index + ".scratch");
            String token = UUID.randomUUID().toString();
            try (var child = FileChannel.open(guard, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                 FileLock lock = child.tryLock()) {
                if (lock == null) { return null; }
                if (Files.exists(scratch, LinkOption.NOFOLLOW_LINKS)) { ParserChild.deleteScratch(scratch); }
                Files.writeString(generation, token);
            }
            claimed = true;
            return new Reservation(owner, channel, scratch, List.of(guard.toString(), generation.toString(), token));
        } catch (OverlappingFileLockException busy) {
            return null;
        } finally {
            if (!claimed) {
                try { if (channel != null) { channel.close(); } }
                finally { LOCAL_OWNERS.remove(owner); }
            }
        }
    }

    record Reservation(Path owner, FileChannel channel, Path scratch, List<String> arguments) implements AutoCloseable {
        @Override
        public void close() throws IOException {
            try { channel.close(); }
            finally { LOCAL_OWNERS.remove(owner); }
        }
    }
}
