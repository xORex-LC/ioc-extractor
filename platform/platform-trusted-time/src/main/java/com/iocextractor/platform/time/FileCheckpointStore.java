package com.iocextractor.platform.time;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Optional;
import java.util.Set;

/** Single-writer checkpoint for a private directory on a local Linux filesystem. */
public final class FileCheckpointStore implements CheckpointStore {
    private final Path directory;
    private final Path file;
    private final FileChannel lockChannel;
    // The channel retains the lock until close.
    private final FileLock lock;

    /**
     * Opens a private existing directory and acquires its checkpoint writer lock.
     *
     * @param directory private, owner-accessible POSIX directory
     * @throws IOException if the directory cannot be used or another writer owns it
     */
    public FileCheckpointStore(Path directory) throws IOException {
        this.directory = directory.toRealPath();
        file = this.directory.resolve("clock.state");
        var permissions = Files.getPosixFilePermissions(this.directory);
        if (!Files.isDirectory(this.directory)
                || !PosixFilePermissions.toString(permissions).equals("rwx------")) {
            throw new IOException("Checkpoint directory must have mode 0700");
        }
        lockChannel = FileChannel.open(this.directory.resolve("clock.lock"),
                Set.of(StandardOpenOption.CREATE, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS),
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        try {
            lock = lockChannel.tryLock();
            if (lock == null) {
                throw new IOException("Checkpoint already has a writer");
            }
            Files.deleteIfExists(this.directory.resolve("clock.pending"));
        } catch (IOException | OverlappingFileLockException failure) {
            try {
                lockChannel.close();
            } catch (IOException closing) {
                failure.addSuppressed(closing);
            }
            throw new IOException("Cannot acquire checkpoint writer", failure);
        }
    }

    @Override
    public Optional<byte[]> load() throws IOException {
        if (!lock.isValid()) {
            throw new IOException("Checkpoint writer closed");
        }
        try {
            var attributes = Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (!attributes.isRegularFile() || attributes.size() > MAX_BYTES) {
                throw new IOException("Invalid checkpoint file type or size");
            }
        } catch (NoSuchFileException missing) {
            return Optional.empty();
        }
        try (var input = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
            byte[] data = input.readNBytes(MAX_BYTES + 1);
            if (data.length > MAX_BYTES) {
                throw new IOException("Checkpoint too large");
            }
            return Optional.of(data);
        }
    }

    @Override
    public void save(byte[] contents) throws IOException {
        if (!lock.isValid() || contents.length > MAX_BYTES) {
            throw new IOException("Checkpoint writer unavailable or payload too large");
        }
        Path pending = directory.resolve("clock.pending");
        try {
            try (var channel = FileChannel.open(pending,
                    Set.of(StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE),
                    PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))) {
                ByteBuffer buffer = ByteBuffer.wrap(contents);
                while (buffer.hasRemaining()) {
                    channel.write(buffer);
                }
                channel.force(true);
            }
            Files.move(pending, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            try (var channel = FileChannel.open(directory, StandardOpenOption.READ)) {
                channel.force(true);
            }
        } catch (IOException failure) {
            try {
                Files.deleteIfExists(pending);
            } catch (IOException cleanup) {
                failure.addSuppressed(cleanup);
            }
            throw failure;
        }
    }

    @Override
    public void close() throws IOException {
        lockChannel.close();
    }
}
