package com.iocextractor.sourceprotocol;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Objects;
import java.util.Properties;

/**
 * Internal, single-request IPC contract between the application and parser executable.
 * Owners supply buffered streams and validate the terminal frame, EOF and child exit.
 */
public final class ParserProtocol {
    private static final int MAGIC = 0x494F4350;
    private static final int VERSION = 2;
    private static final int MAX_FIELD_UNITS = 4_096;
    /** Maximum UTF-16 code units in a text frame. */
    public static final int MAX_TEXT_UNITS = 8_192;
    private static final int TEXT = 1;
    private static final int TERMINAL = 2;
    private static final String BUILD = loadBuild();

    private ParserProtocol() {}

    /** Returns the protocol version recorded in release manifests. */
    public static int version() { return VERSION; }

    /** Checks whether the launcher's build metadata agrees with this protocol artifact. */
    public static boolean matchesBuild(String version, String commit) {
        return BUILD.equals(version + ":" + commit);
    }

    /** Request fields refer to an existing private source snapshot and effective parser settings. */
    public record Request(String source, String charset, int htmlRegionUnits, int maximumTextUnits,
                          int maximumArchiveEntries, long maximumArchiveBytes) {
        public Request(String source, String charset, int htmlRegionUnits, int maximumTextUnits) {
            this(source, charset, htmlRegionUnits, maximumTextUnits, 4096, 536_870_912);
        }

        public Request {
            Objects.requireNonNull(source, "source");
            Objects.requireNonNull(charset, "charset");
            if (source.isEmpty() || htmlRegionUnits < 1 || maximumTextUnits < 1 || maximumArchiveEntries < 1 || maximumArchiveBytes < 1) {
                throw new IllegalArgumentException("Invalid parser request");
            }
        }
    }

    /** Finite outcomes. Child-originated exception text never enters these messages. */
    public enum Outcome {
        SUCCESS,
        UNSUPPORTED,
        PASSWORD_REQUIRED,
        NO_PDF_TEXT,
        OPEN_FAILED,
        PARSE_FAILED,
        HTML_REGION_LIMIT,
        HTML_NODE_LIMIT,
        HTML_DEPTH_LIMIT,
        HTML_EMBEDDED_CONTENT,
        TEXT_LIMIT,
        ARCHIVE_ENTRIES_LIMIT,
        ARCHIVE_BYTES_LIMIT,
        ARCHIVE_RATIO_LIMIT
    }

    public enum Format { HTML, TXT, CSV, DOC, DOCX, XLS, XLSX, PDF, UNKNOWN }

    /** Writes the protocol version and the worker's build identity. */
    public static void writeHello(DataOutputStream output) throws IOException {
        output.writeInt(MAGIC);
        output.writeInt(VERSION);
        writeField(output, BUILD);
        output.flush();
    }

    /** Requires the same protocol and build as the calling executable. */
    public static void verifyHello(DataInputStream input) throws IOException {
        if (input.readInt() != MAGIC || input.readInt() != VERSION || !BUILD.equals(readField(input))) {
            throw new IOException("Parser protocol or build mismatch");
        }
    }

    /** Writes one request and flushes it. The caller keeps the stream open as a liveness signal. */
    public static void writeRequest(DataOutputStream output, Request request) throws IOException {
        writeField(output, request.source());
        writeField(output, request.charset());
        output.writeInt(request.htmlRegionUnits());
        output.writeInt(request.maximumTextUnits());
        output.writeInt(request.maximumArchiveEntries());
        output.writeLong(request.maximumArchiveBytes());
        output.flush();
    }

    /** Reads one request with bounded fields. */
    public static Request readRequest(DataInputStream input) throws IOException {
        return new Request(readField(input), readField(input), input.readInt(), input.readInt(),
                input.readInt(), input.readLong());
    }

    /**
     * Writes one block of text, preserving Java UTF-16 code units.
     *
     * @param output borrowed stream
     * @param units source buffer
     * @param length number of units from the start of the buffer
     */
    public static void writeText(DataOutputStream output, char[] units, int length) throws IOException {
        validateTextLength(length, units.length);
        output.writeByte(TEXT);
        output.writeInt(length);
        for (int index = 0; index < length; index++) {
            output.writeChar(units[index]);
        }
        output.flush();
    }

    /** Writes one terminal outcome and flushes it. */
    public static void writeOutcome(DataOutputStream output, Outcome outcome) throws IOException {
        writeOutcome(output, outcome, Format.UNKNOWN, false);
    }

    public static void writeOutcome(DataOutputStream output, Outcome outcome, Format format, boolean mismatch)
            throws IOException {
        output.writeByte(TERMINAL);
        writeField(output, outcome.name());
        writeField(output, format.name());
        output.writeBoolean(mismatch);
        output.flush();
    }

    /**
     * Reads one frame. The caller supplies a reusable buffer and remaining cumulative budget.
     * The text length is validated before the body is read. Terminal frames contain no text.
     */
    public static Frame readFrame(DataInputStream input, char[] buffer, int remaining) throws IOException {
        return switch (input.readUnsignedByte()) {
            case TEXT -> {
                int length = input.readInt();
                validateTextLength(length, Math.min(remaining, buffer.length));
                for (int index = 0; index < length; index++) {
                    buffer[index] = input.readChar();
                }
                yield new Frame(length, null, Format.UNKNOWN, false);
            }
            case TERMINAL -> terminal(input);
            default -> throw new IOException("Invalid parser frame type");
        };
    }

    /** A frame is either a positive count of text units or a terminal outcome. */
    public record Frame(int length, Outcome outcome, Format format, boolean extensionMismatch) {}

    private static Frame terminal(DataInputStream input) throws IOException {
        try {
            Outcome outcome = Outcome.valueOf(readField(input));
            Format format = Format.valueOf(readField(input));
            int mismatch = input.readUnsignedByte();
            if (mismatch > 1 || mismatch == 1 && format == Format.UNKNOWN) {
                throw new IOException("Invalid parser terminal report");
            }
            return new Frame(0, outcome, format, mismatch == 1);
        } catch (IllegalArgumentException invalid) {
            throw new IOException("Invalid parser terminal outcome");
        }
    }

    private static void validateTextLength(int length, int remaining) throws IOException {
        if (length <= 0 || length > MAX_TEXT_UNITS || length > remaining) {
            throw new IOException("Invalid or excessive parser text length");
        }
    }

    private static void writeField(DataOutputStream output, String value) throws IOException {
        if (value.length() > MAX_FIELD_UNITS) {
            throw new IOException("Parser field exceeds limit");
        }
        output.writeInt(value.length());
        output.writeChars(value);
    }

    private static String readField(DataInputStream input) throws IOException {
        int length = input.readInt();
        if (length < 0 || length > MAX_FIELD_UNITS) {
            throw new IOException("Invalid parser field length");
        }
        char[] units = new char[length];
        for (int index = 0; index < length; index++) {
            units[index] = input.readChar();
        }
        return new String(units);
    }

    private static String loadBuild() {
        try (var input = ParserProtocol.class.getResourceAsStream("build.properties")) {
            var properties = new Properties();
            properties.load(Objects.requireNonNull(input, "parser build identity"));
            return properties.getProperty("version") + ":" + properties.getProperty("commit");
        } catch (IOException failure) {
            throw new IllegalStateException("Cannot read parser build identity", failure);
        }
    }
}
