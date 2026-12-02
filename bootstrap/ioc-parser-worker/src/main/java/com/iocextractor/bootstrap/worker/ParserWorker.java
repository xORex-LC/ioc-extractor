package com.iocextractor.bootstrap.worker;

import com.iocextractor.adapter.out.source.TikaDocumentParser;
import com.iocextractor.diagnostics.DiagnosticException;
import com.iocextractor.sourceprotocol.ParserProtocol;
import com.iocextractor.sourceprotocol.ParserProtocol.Outcome;
import com.iocextractor.sourceprotocol.ParserProtocol.Request;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.io.Writer;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

import com.iocextractor.platform.diagnostics.DiagnosticFactory;
import com.iocextractor.diagnostics.codes.SourceDiagnosticCodes;

/** Runs a single parser request in a separate JVM. */
public final class ParserWorker {
    private ParserWorker() {}

    /** Reserves stdout for IPC and monitors stdin for loss of the calling process. */
    public static void main(String[] args) throws IOException {
        if (args.length == 0) {
            serve();
            return;
        }
        if (args.length != 3) { throw new IOException("Invalid parser slot request"); }
        try (var guard = java.nio.channels.FileChannel.open(Path.of(args[0]), java.nio.file.StandardOpenOption.WRITE);
             var lock = guard.tryLock()) {
            if (lock == null || !args[2].equals(java.nio.file.Files.readString(Path.of(args[1])))) {
                throw new IOException("Parser slot generation is unavailable");
            }
            serve();
            // The OS releases the guard when this worker exits.
            Runtime.getRuntime().halt(0);
        }
    }

    private static void serve() throws IOException {
        try (var output = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(FileDescriptor.out)));
             var input = new DataInputStream(new BufferedInputStream(System.in));
             var discarded = new PrintStream(OutputStream.nullOutputStream(), false, StandardCharsets.UTF_8)) {
            System.setOut(discarded);
            ParserProtocol.writeHello(output);
            Request request = ParserProtocol.readRequest(input);
            var completed = new AtomicBoolean();
            Thread.ofVirtual().start(() -> monitorParent(input, completed));
            try {
                parse(request, output);
            } finally {
                completed.set(true);
            }
        }
    }

    static void parse(Request request, DataOutputStream output) throws IOException {
        Charset charset = request.charset().isEmpty() ? null : Charset.forName(request.charset());
        var parser = new TikaDocumentParser(charset, new DiagnosticFactory(Clock.systemUTC()), request.htmlRegionUnits());
        var writer = new FrameWriter(output, request.maximumTextUnits());
        try {
            var report = parser.readDocument(Path.of(request.source()), writer,
                    request.maximumArchiveEntries(), request.maximumArchiveBytes());
            writer.flush();
            var format = ParserProtocol.Format.valueOf(report.format().name());
            Outcome outcome = format == ParserProtocol.Format.PDF && !writer.nonblank
                    ? Outcome.NO_PDF_TEXT : Outcome.SUCCESS;
            ParserProtocol.writeOutcome(output, outcome, format, report.extensionMismatch());
        } catch (DiagnosticException failure) {
            ParserProtocol.writeOutcome(output, writer.exceeded ? Outcome.TEXT_LIMIT : translate(failure));
        }
    }

    private static void monitorParent(DataInputStream input, AtomicBoolean completed) {
        try {
            input.read();
        } catch (IOException disconnected) {
            stopIfParentDisconnected(completed);
            return;
        }
        stopIfParentDisconnected(completed);
    }

    private static void stopIfParentDisconnected(AtomicBoolean completed) {
        if (!completed.get()) {
            Runtime.getRuntime().halt(1);
        }
    }

    private static Outcome translate(DiagnosticException failure) {
        if (failure.diagnostic().code().equals(SourceDiagnosticCodes.DOCUMENT_ARCHIVE_REJECTED)) {
            return Outcome.ARCHIVE_RATIO_LIMIT;
        }
        if (failure.diagnostic().code().equals(SourceDiagnosticCodes.DOCUMENT_PASSWORD_REQUIRED)) {
            return Outcome.PASSWORD_REQUIRED;
        }
        if (failure.diagnostic().code().equals(SourceDiagnosticCodes.UNSUPPORTED_FORMAT)) {
            return Outcome.UNSUPPORTED;
        }
        return switch (Objects.toString(failure.diagnostic().context().get("reason"), "")) {
            case "could not open input stream" -> Outcome.OPEN_FAILED;
            case "archive entry allowance exceeded" -> Outcome.ARCHIVE_ENTRIES_LIMIT;
            case "archive expanded byte allowance exceeded" -> Outcome.ARCHIVE_BYTES_LIMIT;
            case "HTML region exceeds admitted parser working limit" -> Outcome.HTML_REGION_LIMIT;
            case "HTML node count exceeds admitted parser working limit" -> Outcome.HTML_NODE_LIMIT;
            case "HTML nesting exceeds admitted parser working limit" -> Outcome.HTML_DEPTH_LIMIT;
            case "Embedded HTML attributes require a bounded separate document" -> Outcome.HTML_EMBEDDED_CONTENT;
            default -> Outcome.PARSE_FAILED;
        };
    }

    private static final class FrameWriter extends Writer {
        private final DataOutputStream output;
        private final char[] pending = new char[ParserProtocol.MAX_TEXT_UNITS];
        private int remaining;
        private int used;
        private boolean exceeded;
        private boolean nonblank;

        private FrameWriter(DataOutputStream output, int limit) {
            this.output = output;
            remaining = limit;
        }

        @Override
        public void write(char[] units, int offset, int count) throws IOException {
            Objects.checkFromIndexSize(offset, count, units.length);
            if (exceeded || count > remaining) {
                exceeded = true;
                throw new IOException("Parser text limit exceeded");
            }
            remaining -= count;
            for (int index = offset; !nonblank && index < offset + count; index++) {
                nonblank = !Character.isWhitespace(units[index]);
            }
            while (count > 0) {
                int copied = Math.min(count, pending.length - used);
                System.arraycopy(units, offset, pending, used, copied);
                used += copied;
                offset += copied;
                count -= copied;
                if (used == pending.length) {
                    flush();
                }
            }
        }

        @Override
        public void flush() throws IOException {
            if (used > 0) {
                ParserProtocol.writeText(output, pending, used);
                used = 0;
            }
        }

        @Override
        public void close() throws IOException {
            flush();
        }
    }
}
