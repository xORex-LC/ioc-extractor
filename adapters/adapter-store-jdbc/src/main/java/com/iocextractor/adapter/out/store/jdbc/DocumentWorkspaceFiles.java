package com.iocextractor.adapter.out.store.jdbc;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.nio.file.StandardOpenOption;

/** Durable private metadata and a bounded source copy before a seal can become visible. */
final class DocumentWorkspaceFiles {
    private static final int COPY_BUFFER_BYTES = 16 * 1024;

    private DocumentWorkspaceFiles() { }

    static void write(Path path, String value) throws IOException {
        try (var channel = FileChannel.open(path, StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
            var buffer = ByteBuffer.wrap(value.getBytes(StandardCharsets.UTF_8));
            while (buffer.hasRemaining()) { channel.write(buffer); }
            channel.force(true);
        }
        syncDirectory(java.util.Objects.requireNonNull(path.toAbsolutePath().getParent(), "parent directory"));
    }

    static String copy(Path source, Path target, long maximumBytes) throws IOException {
        try (var output = FileChannel.open(target, StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) {
            String hash = transfer(source, output, maximumBytes);
            output.force(true);
            syncDirectory(Objects.requireNonNull(target.toAbsolutePath().getParent(), "parent directory"));
            return hash;
        }
    }

    static String hashSource(Path source, long maximumBytes) throws IOException {
        return transfer(source, null, maximumBytes);
    }

    private static String transfer(Path source, FileChannel output, long maximumBytes) throws IOException {
        if (Thread.currentThread().isInterrupted()) { throw new IOException("Source pinning interrupted"); }
        var before = Files.readAttributes(source, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        if (!before.isRegularFile()) { throw new IOException("Document source must be a regular file"); }
        if (before.size() > maximumBytes) { throw new SourceSizeExceeded(before.size()); }
        var digest = sha256();
        try (var input = FileChannel.open(source, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS)) {
            var buffer = ByteBuffer.allocate(COPY_BUFFER_BYTES);
            long copied = 0;
            while (input.read(buffer) != -1) {
                if (Thread.currentThread().isInterrupted()) { throw new IOException("Source pinning interrupted"); }
                buffer.flip();
                copied = Math.addExact(copied, buffer.remaining());
                if (copied > maximumBytes) { throw new SourceSizeExceeded(copied); }
                digest.update(buffer.asReadOnlyBuffer());
                if (output != null) {
                    while (buffer.hasRemaining()) { output.write(buffer); }
                }
                buffer.clear();
            }
            if (copied != before.size() || changed(before, Files.readAttributes(
                    source, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS))) {
                throw new IOException("Document source changed while pinning");
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static boolean changed(BasicFileAttributes before, BasicFileAttributes after) {
        return !after.isRegularFile() || before.size() != after.size()
                || !before.lastModifiedTime().equals(after.lastModifiedTime())
                || !Objects.equals(before.fileKey(), after.fileKey());
    }

    private static MessageDigest sha256() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException failure) { throw new IllegalStateException("SHA-256 is unavailable", failure); }
    }

    static final class SourceSizeExceeded extends IOException {
        private static final long serialVersionUID = 1L;
        private final long observed;
        SourceSizeExceeded(long observed) {
            super("Source snapshot exceeds quota");
            this.observed = observed;
        }
        long observed() { return observed; }
    }

    static void syncDirectory(Path directory) throws IOException {
        try (var channel = FileChannel.open(directory, StandardOpenOption.READ)) { channel.force(true); }
    }
}
