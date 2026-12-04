package com.iocextractor.bootstrap;

import com.iocextractor.platform.time.TimeEvidence;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributes;
import java.time.Instant;
import java.util.Collections;
import java.util.Set;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.attribute.PosixFilePermission.GROUP_WRITE;
import static java.nio.file.attribute.PosixFilePermission.OTHERS_WRITE;

/**
 * Reads a bounded observation atomically published in a host-owned local directory.
 * The elapsed identity and tick are supplied by the publisher. Reading the same
 * file again never makes the observation newer.
 */
record HostTimeEvidenceFile(Path path) {
    private static final int MAX_BYTES = 512;
    private static final String VERSION = "ioc-host-time-v1";
    private static final String PROVENANCE = "host-time";

    TimeEvidence read() throws IOException {
        var attributes = Files.readAttributes(path, PosixFileAttributes.class, NOFOLLOW_LINKS);
        if (!attributes.isRegularFile() || !Collections.disjoint(attributes.permissions(), Set.of(GROUP_WRITE, OTHERS_WRITE))) {
            throw new IllegalArgumentException("Invalid host time evidence file");
        }
        byte[] bytes;
        try (var stream = Files.newInputStream(path, NOFOLLOW_LINKS)) {
            bytes = stream.readNBytes(MAX_BYTES + 1);
        }
        var fields = new String(bytes, StandardCharsets.US_ASCII).lines().toList();
        if (bytes.length > MAX_BYTES || fields.size() != 5 || !VERSION.equals(fields.getFirst())) {
            throw new IllegalArgumentException("Invalid host time evidence format");
        }
        return new TimeEvidence(fields.get(1), Long.parseLong(fields.get(2)),
                Instant.EPOCH.plusNanos(Long.parseLong(fields.get(3))),
                Instant.EPOCH.plusNanos(Long.parseLong(fields.get(4))), PROVENANCE);
    }
}
