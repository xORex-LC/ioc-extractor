package com.iocextractor.platform.time;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.zip.CRC32C;

final class CheckpointCodec {
    private static final int MAGIC = 0x494F4354;
    private static final int VERSION = 1;

    private CheckpointCodec() {
    }

    static byte[] encode(TimeAnchor anchor) throws IOException {
        var buffer = new ByteArrayOutputStream();
        try (var output = new DataOutputStream(buffer)) {
            output.writeInt(MAGIC);
            output.writeInt(VERSION);
            var evidence = anchor.evidence();
            output.writeUTF(evidence.basis());
            output.writeLong(evidence.tickNanos());
            writeInstant(output, evidence.earliest());
            writeInstant(output, evidence.latest());
            output.writeUTF(evidence.source());
            writeInstant(output, anchor.initialEstimate());
            output.writeUTF(anchor.timeline().toString());
            output.writeUTF(anchor.proof().toString());
            var policy = anchor.policy();
            output.writeLong(policy.freshFor().toNanos());
            output.writeLong(policy.holdoverFor().toNanos());
            output.writeLong(policy.maximumUncertainty().toNanos());
            output.writeLong(policy.maximumCorrection().toNanos());
            output.writeInt(policy.driftPpm());
            output.writeInt(policy.slewPpm());
            output.writeBoolean(anchor.revoked());
            output.writeInt(checksum(buffer.toByteArray(), buffer.size()));
        }
        return buffer.toByteArray();
    }

    static TimeAnchor decode(byte[] contents) throws IOException {
        int length = contents.length - Integer.BYTES;
        if (length < 8 || contents.length > CheckpointStore.MAX_BYTES
                || checksum(contents, length) != ByteBuffer.wrap(contents, length, Integer.BYTES).getInt()) {
            throw new IOException("Invalid checkpoint length or checksum");
        }
        try (var input = new DataInputStream(new ByteArrayInputStream(contents, 0, length))) {
            if (input.readInt() != MAGIC || input.readInt() != VERSION) {
                throw new IOException("Unsupported checkpoint format");
            }
            var evidence = new TimeEvidence(input.readUTF(), input.readLong(), readInstant(input),
                    readInstant(input), input.readUTF());
            var initial = readInstant(input);
            var timeline = UUID.fromString(input.readUTF());
            var proof = UUID.fromString(input.readUTF());
            var policy = new TimePolicy(Duration.ofNanos(input.readLong()), Duration.ofNanos(input.readLong()),
                    Duration.ofNanos(input.readLong()), Duration.ofNanos(input.readLong()),
                    input.readInt(), input.readInt());
            var anchor = new TimeAnchor(evidence, initial, timeline, proof, policy, input.readBoolean());
            if (input.read() != -1 || Duration.between(anchor.midpointAtAnchor(), initial).abs()
                    .compareTo(policy.maximumCorrection()) > 0) {
                throw new IOException("Invalid checkpoint values");
            }
            return anchor;
        } catch (IllegalArgumentException | DateTimeException failure) {
            throw new IOException("Invalid checkpoint payload", failure);
        }
    }

    private static void writeInstant(DataOutputStream output, Instant value) throws IOException {
        output.writeLong(value.getEpochSecond());
        output.writeInt(value.getNano());
    }

    private static Instant readInstant(DataInputStream input) throws IOException {
        long seconds = input.readLong();
        int nanos = input.readInt();
        if (nanos < 0 || nanos >= 1_000_000_000) {
            throw new IOException("Invalid checkpoint nanoseconds");
        }
        return Instant.ofEpochSecond(seconds, nanos);
    }

    private static int checksum(byte[] bytes, int length) {
        var crc = new CRC32C();
        crc.update(bytes, 0, length);
        return (int) crc.getValue();
    }
}
