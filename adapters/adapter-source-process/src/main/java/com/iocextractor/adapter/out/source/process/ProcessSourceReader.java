package com.iocextractor.adapter.out.source.process;

import com.iocextractor.application.port.out.SourceReader;
import com.iocextractor.diagnostics.DiagnosticException;
import com.iocextractor.diagnostics.codes.SourceDiagnosticCodes;
import com.iocextractor.observability.EventAction;
import com.iocextractor.observability.EventOutcome;
import com.iocextractor.observability.LogField;
import com.iocextractor.observability.logging.LogEvents;
import com.iocextractor.platform.diagnostics.DiagnosticFactory;
import com.iocextractor.sourceprotocol.ParserProtocol;
import com.iocextractor.sourceprotocol.ParserProtocol.Outcome;
import org.slf4j.LoggerFactory;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.StringWriter;
import java.io.Writer;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Streams a private source through a supervised parser JVM.
 * The caller owns the writer and discards partial output on failure.
 */
public final class ProcessSourceReader implements SourceReader {
    private static final Semaphore SLOTS = new Semaphore(1, true);
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger(ProcessSourceReader.class);
    private final List<String> command;
    private final Path workerJar;
    private final Settings settings;
    private final DiagnosticFactory diagnostics;

    /** Effective parity policy and process time bounds. Text is counted in UTF-16 code units. */
    public record Settings(Charset charset, int htmlRegionUnits, int maximumTextUnits,
                           Duration startup, Duration execution, Duration noProgress, Duration cleanup) {
        public Settings {
            if (htmlRegionUnits < 1 || maximumTextUnits < 1
                    || List.of(startup, execution, noProgress, cleanup).stream().anyMatch(d -> d.isNegative() || d.isZero())) {
                throw new IllegalArgumentException("Invalid parser process settings");
            }
        }
    }

    /**
     * Creates a reader for the worker paired with this application's release.
     * JAR resolution and worker startup are deferred until an actual read.
     */
    public ProcessSourceReader(Path workerJar, Settings settings, DiagnosticFactory diagnostics) {
        this(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString()), workerJar,
                settings, diagnostics);
    }

    ProcessSourceReader(List<String> command, Path workerJar, Settings settings, DiagnosticFactory diagnostics) {
        this.command = List.copyOf(command);
        this.workerJar = workerJar;
        this.settings = Objects.requireNonNull(settings, "settings");
        this.diagnostics = Objects.requireNonNull(diagnostics, "diagnostics");
    }

    @Override
    public String readText(Path source) {
        var output = new StringWriter();
        readText(source, output);
        return output.toString();
    }

    @Override
    public void readText(Path source, Writer output) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(output, "output");
        if (source.getFileName() == null) {
            throw readFailure(source, "invalid source path");
        }
        try {
            if (!SLOTS.tryAcquire(settings.execution().toNanos(), TimeUnit.NANOSECONDS)) {
                throw readFailure(source, "parser process capacity unavailable");
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw readFailure(source, "parser process interrupted");
        }
        runWithSlot(source, output);
        LogEvents.info(LOG)
                .action(EventAction.SOURCE_READ)
                .outcome(EventOutcome.SUCCESS)
                .field(LogField.IOC_SOURCE_PATH, source)
                .message("source read")
                .log();
    }

    private void runWithSlot(Path source, Writer output) {
        try (var worker = ParserChild.start(command, workerJar, source.toAbsolutePath().normalize(), settings)) {
            try {
                Outcome outcome = exchange(worker, source, output);
                if (outcome != Outcome.SUCCESS) {
                    throw rejected(source, outcome);
                }
            } catch (IOException failure) {
                throw readFailure(source, worker.failureReason());
            }
        } catch (ParserChild.TerminationFailure unconfirmed) {
            // Keep the permit occupied while the previous writer may still exist.
            throw readFailure(source, "parser process termination unconfirmed");
        } catch (IOException launchOrCleanup) {
            SLOTS.release();
            throw readFailure(source, "parser process could not start or clean scratch");
        } catch (RuntimeException | Error failure) {
            if (java.util.Arrays.stream(failure.getSuppressed()).anyMatch(ParserChild.TerminationFailure.class::isInstance)) {
                throw readFailure(source, "parser process termination unconfirmed");
            }
            SLOTS.release();
            throw failure;
        }
        SLOTS.release();
    }

    private Outcome exchange(ParserChild child, Path source, Writer spool) throws IOException {
        var response = new DataInputStream(new BufferedInputStream(child.output()));
        var request = new DataOutputStream(new BufferedOutputStream(child.input()));
        ParserProtocol.verifyHello(response);
        String charset = settings.charset() == null ? "" : settings.charset().name();
        ParserProtocol.writeRequest(request, new ParserProtocol.Request(source.toAbsolutePath().normalize().toString(),
                charset, settings.htmlRegionUnits(), settings.maximumTextUnits()));
        child.beginParsing();
        Outcome outcome = receive(child, response, spool);
        if (response.read() != -1 || !child.successfulExit()) {
            throw new IOException("Incomplete or unsuccessful parser process");
        }
        return outcome;
    }

    private Outcome receive(ParserChild child, DataInputStream response, Writer spool) throws IOException {
        char[] units = new char[ParserProtocol.MAX_TEXT_UNITS];
        int remaining = settings.maximumTextUnits();
        for (;;) {
            var frame = ParserProtocol.readFrame(response, units, remaining);
            if (frame.outcome() != null) {
                return frame.outcome();
            }
            remaining -= frame.length();
            child.writingSpool();
            spool.write(units, 0, frame.length());
            child.readingOutput();
        }
    }

    private DiagnosticException rejected(Path source, Outcome outcome) {
        if (outcome == Outcome.UNSUPPORTED) {
            String name = Objects.requireNonNull(source.getFileName(), "source filename").toString();
            int dot = name.lastIndexOf('.');
            String extension = dot < 0 ? "unknown" : name.substring(dot + 1);
            return new DiagnosticException(diagnostics.create(SourceDiagnosticCodes.UNSUPPORTED_FORMAT)
                    .with("source", source).with("format", extension).build());
        }
        return readFailure(source, switch (outcome) {
            case OPEN_FAILED -> "could not open input stream";
            case HTML_REGION_LIMIT -> "HTML region exceeds admitted parser working limit";
            case HTML_NODE_LIMIT -> "HTML node count exceeds admitted parser working limit";
            case HTML_DEPTH_LIMIT -> "HTML nesting exceeds admitted parser working limit";
            case HTML_EMBEDDED_CONTENT -> "Embedded HTML attributes require a bounded separate document";
            case TEXT_LIMIT -> "Decoded source text exceeds admitted disk or UTF-16 offset limit";
            default -> "document parsing or text streaming failed";
        });
    }

    private DiagnosticException readFailure(Path source, String reason) {
        return new DiagnosticException(diagnostics.create(SourceDiagnosticCodes.READ_FAILED)
                .with("source", source).with("reason", reason).build());
    }
}
