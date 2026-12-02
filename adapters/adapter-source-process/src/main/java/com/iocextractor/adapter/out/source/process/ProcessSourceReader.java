package com.iocextractor.adapter.out.source.process;

import com.iocextractor.application.ingest.admission.DocumentRejection.Budget;
import com.iocextractor.application.ingest.admission.DocumentRejection.Resource;
import com.iocextractor.application.ingest.admission.ProbeFormat;
import com.iocextractor.application.port.out.SourceReader;
import com.iocextractor.diagnostics.DiagnosticException;
import com.iocextractor.diagnostics.codes.SourceDiagnosticCodes;
import com.iocextractor.observability.EventAction;
import com.iocextractor.observability.EventOutcome;
import com.iocextractor.observability.LogField;
import com.iocextractor.observability.logging.LogEvents;
import com.iocextractor.platform.diagnostics.DiagnosticFactory;
import com.iocextractor.sourceprotocol.ParserProtocol.Outcome;
import com.iocextractor.sourceprotocol.ParserProtocol;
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
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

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
    private final ParserProcessSlots slots;
    private final Predicate<BooleanSupplier> admission;

    /** Effective parity policy and process time bounds. Text is counted in UTF-16 code units. */
    public record Settings(Charset charset, int htmlRegionUnits, int maximumTextUnits,
                           Duration startup, Duration execution, Duration noProgress, Duration cleanup,
                           int heapMib, long scratchBytes, int scratchFiles, int maximumArchiveEntries, long maximumArchiveBytes) {
        public Settings(Charset charset, int htmlRegionUnits, int maximumTextUnits, Duration startup,
                Duration execution, Duration noProgress, Duration cleanup) {
            this(charset, htmlRegionUnits, maximumTextUnits, startup, execution, noProgress, cleanup,
                    256, 134_217_728, 128, 4096, 536_870_912);
        }
        public Settings {
            if (htmlRegionUnits < 1 || maximumTextUnits < 1 || heapMib < 64 || scratchBytes < 1 || scratchFiles < 1 || maximumArchiveEntries < 1 || maximumArchiveBytes < 1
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
        this(workerJar, settings, diagnostics, probe -> true);
    }

    /** Uses the installation availability gate before admitting a CLI read. */
    public ProcessSourceReader(Path workerJar, Settings settings, DiagnosticFactory diagnostics,
            Predicate<BooleanSupplier> admission) {
        this(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString()), workerJar,
                settings, diagnostics, admission, null);
    }

    /** Uses release-owned worker slots shared by daemon and CLI JVMs. */
    public ProcessSourceReader(Path workerJar, Settings settings, DiagnosticFactory diagnostics,
            Predicate<BooleanSupplier> admission, Path slotDirectory, int slotCount) {
        this(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString()), workerJar,
                settings, diagnostics, admission, new ParserProcessSlots(slotDirectory, slotCount));
    }

    ProcessSourceReader(List<String> command, Path workerJar, Settings settings, DiagnosticFactory diagnostics) {
        this(command, workerJar, settings, diagnostics, probe -> true, null);
    }

    private ProcessSourceReader(List<String> command, Path workerJar, Settings settings, DiagnosticFactory diagnostics,
            Predicate<BooleanSupplier> admission, ParserProcessSlots slots) {
        this.slots = slots;
        this.admission = Objects.requireNonNull(admission, "admission");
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
    public void readText(Path source, Writer output) { read(source, output); }

    @Override
    public ReadResult read(Path source, Writer output) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(output, "output");
        if (!admission.test(() -> checkAvailability(ProbeFormat.forPath(source)))) {
            throw failure(source, SourceDiagnosticCodes.PARSER_UNAVAILABLE, "parser paused by the owning daemon");
        }
        return readAdmitted(source, output);
    }

    private ReadResult readAdmitted(Path source, Writer output) {
        if (source.getFileName() == null) {
            throw readFailure(source, "invalid source path");
        }
        var report = slots != null ? readWithInstallationSlot(source, output) : readWithLocalSlot(source, output);
        LogEvents.info(LOG)
                .action(EventAction.SOURCE_READ)
                .outcome(EventOutcome.SUCCESS)
                .field(LogField.IOC_SOURCE_PATH, source)
                .message("source read")
                .log();
        return new ReadResult(report.format().name(), report.extensionMismatch(),
                report.format() == ParserProtocol.Format.PDF);
    }

    private ParserProtocol.Frame readWithInstallationSlot(Path source, Writer output) {
        try (var slot = slots.acquire()) {
            if (slot == null) {
                throw failure(source, SourceDiagnosticCodes.PARSER_CAPACITY, "parser process capacity unavailable");
            }
            return runWithSlot(source, output, slot);
        } catch (IOException failure) {
            throw failure(source, SourceDiagnosticCodes.PARSER_UNAVAILABLE, "parser slot coordination failed");
        }
    }

    private ParserProtocol.Frame readWithLocalSlot(Path source, Writer output) {
        try {
            if (!SLOTS.tryAcquire(settings.execution().toNanos(), TimeUnit.NANOSECONDS)) {
                throw failure(source, SourceDiagnosticCodes.PARSER_CAPACITY, "parser process capacity unavailable");
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw failure(source, SourceDiagnosticCodes.PARSER_CAPACITY, "parser process interrupted");
        }
        try { return runWithSlot(source, output, null); }
        finally { SLOTS.release(); }
    }

    private ParserProtocol.Frame runWithSlot(Path source, Writer output, ParserProcessSlots.Reservation slot) {
        ParserChild child = launch(source, slot);
        try (var worker = child) {
            try {
                var report = exchange(worker, source, output);
                if (report.outcome() != Outcome.SUCCESS) {
                    throw rejected(source, report.outcome());
                }
                return report;
            } catch (IOException failure) {
                Budget budget = worker.exceededBudget();
                if (budget != null) { throw budgetFailure(source, worker.failureReason(), budget); }
                var code = worker.requestStarted() ? SourceDiagnosticCodes.PARSER_FAILED
                        : SourceDiagnosticCodes.PARSER_UNAVAILABLE;
                throw failure(source, code, worker.failureReason());
            }
        } catch (ParserChild.TerminationFailure unconfirmed) {
            // Keep the permit occupied while the previous writer may still exist.
            throw failure(source, SourceDiagnosticCodes.PARSER_FAILED, "parser process termination unconfirmed");
        } catch (IOException launchOrCleanup) {
            throw failure(source, SourceDiagnosticCodes.PARSER_FAILED, "parser process could not clean scratch");
        } catch (RuntimeException | Error failure) {
            if (Arrays.stream(failure.getSuppressed()).anyMatch(ParserChild.TerminationFailure.class::isInstance)) {
                throw failure(source, SourceDiagnosticCodes.PARSER_FAILED, "parser process termination unconfirmed");
            }
            throw failure;
        }
    }

    private ParserChild launch(Path source, ParserProcessSlots.Reservation slot) {
        try {
            return ParserChild.start(command, workerJar, source.toAbsolutePath().normalize(), settings, slot);
        } catch (IOException failure) {
            throw failure(source, SourceDiagnosticCodes.PARSER_UNAVAILABLE, "parser process could not start");
        }
    }

    @Override
    public boolean checkAvailability() { return checkAvailability(ProbeFormat.HTML); }

    /**
     * Checks the launcher's version and full commit against the normal worker handshake
     * and a bounded parse. An absent result means the pair failed validation.
     */
    public OptionalInt checkReleaseBuild(String version, String commit) {
        return ParserProtocol.matchesBuild(version, commit) && checkAvailability()
                ? OptionalInt.of(ParserProtocol.version()) : OptionalInt.empty();
    }

    @Override
    public boolean checkAvailability(ProbeFormat format) {
        try {
            Path workspace = Files.createTempDirectory("ioc-parser-probe-");
            try {
                Path fixture = workspace.resolve("probe." + format.name().toLowerCase(Locale.ROOT));
                try {
                    writeProbe(fixture, format);
                    var text = new StringWriter();
                    var result = readAdmitted(fixture, text);
                    if (result.extensionMismatch()) { return false; }
                    return text.toString().contains("ioc parser check");
                } finally {
                    Files.deleteIfExists(fixture);
                }
            } finally {
                Files.delete(workspace);
            }
        } catch (DiagnosticException failed) {
            if (failed.diagnostic().code() == SourceDiagnosticCodes.PARSER_CAPACITY) { throw failed; }
            return false;
        } catch (IOException failed) {
            return false;
        }
    }

    private void writeProbe(Path fixture, ProbeFormat format) throws IOException {
        String text = switch (format) {
            case HTML -> "<html><p>ioc parser check</p></html>";
            case TXT -> "ioc parser check";
            case CSV -> "type,value\nprobe,ioc parser check\n";
            default -> null;
        };
        if (text != null) {
            Files.writeString(fixture, text);
            return;
        }
        try (var resource = getClass().getResourceAsStream("probe/" + fixture.getFileName())) {
            if (resource == null) { throw new IOException("Parser probe fixture is absent"); }
            Files.copy(resource, fixture);
        }
    }

    private ParserProtocol.Frame exchange(ParserChild child, Path source, Writer spool) throws IOException {
        var response = new DataInputStream(new BufferedInputStream(child.output()));
        var request = new DataOutputStream(new BufferedOutputStream(child.input()));
        ParserProtocol.verifyHello(response);
        String charset = settings.charset() == null ? "" : settings.charset().name();
        child.beginParsing();
        ParserProtocol.writeRequest(request, new ParserProtocol.Request(source.toAbsolutePath().normalize().toString(),
                charset, settings.htmlRegionUnits(), settings.maximumTextUnits(),
                settings.maximumArchiveEntries(), settings.maximumArchiveBytes()));
        var report = receive(child, response, spool);
        if (response.read() != -1 || !child.successfulExit()) {
            throw new IOException("Incomplete or unsuccessful parser process");
        }
        return report;
    }

    private ParserProtocol.Frame receive(ParserChild child, DataInputStream response, Writer spool) throws IOException {
        char[] units = new char[ParserProtocol.MAX_TEXT_UNITS];
        int remaining = settings.maximumTextUnits();
        for (;;) {
            var frame = ParserProtocol.readFrame(response, units, remaining);
            if (frame.outcome() != null) {
                return frame;
            }
            remaining -= frame.length();
            child.writingSpool();
            spool.write(units, 0, frame.length());
            child.readingOutput();
        }
    }

    private DiagnosticException rejected(Path source, Outcome outcome) {
        if (outcome == Outcome.ARCHIVE_RATIO_LIMIT) {
            return failure(source, SourceDiagnosticCodes.DOCUMENT_ARCHIVE_REJECTED, "archive compression ratio rejected");
        }
        if (outcome == Outcome.PARSE_FAILED) {
            return failure(source, SourceDiagnosticCodes.PARSER_FAILED, "document parsing or text streaming failed");
        }
        if (outcome == Outcome.PASSWORD_REQUIRED) {
            return failure(source, SourceDiagnosticCodes.DOCUMENT_PASSWORD_REQUIRED, "password required");
        }
        if (outcome == Outcome.NO_PDF_TEXT) {
            return failure(source, SourceDiagnosticCodes.PDF_WITHOUT_TEXT, "no extractable text");
        }
        if (outcome == Outcome.UNSUPPORTED || outcome == Outcome.HTML_EMBEDDED_CONTENT) {
            String name = Objects.requireNonNull(source.getFileName(), "source filename").toString();
            int dot = name.lastIndexOf('.');
            String extension = dot < 0 ? "unknown" : name.substring(dot + 1);
            return new DiagnosticException(diagnostics.create(SourceDiagnosticCodes.UNSUPPORTED_FORMAT)
                    .with("source", source).with("format", extension).build());
        }
        String reason = switch (outcome) {
            case OPEN_FAILED -> "could not open input stream";
            case HTML_REGION_LIMIT -> "HTML region exceeds admitted parser working limit";
            case HTML_NODE_LIMIT -> "HTML node count exceeds admitted parser working limit";
            case HTML_DEPTH_LIMIT -> "HTML nesting exceeds admitted parser working limit";
            case ARCHIVE_ENTRIES_LIMIT -> "archive entry allowance exceeded";
            case ARCHIVE_BYTES_LIMIT -> "archive expanded byte allowance exceeded";
            case TEXT_LIMIT -> "Decoded source text exceeds admitted disk or UTF-16 offset limit";
            default -> "document parsing or text streaming failed";
        };
        Budget budget = switch (outcome) {
            case TEXT_LIMIT -> new Budget(Resource.DECODED_TEXT, settings.maximumTextUnits(), null);
            case HTML_REGION_LIMIT -> new Budget(Resource.HTML_REGION, settings.htmlRegionUnits(), null);
            case HTML_NODE_LIMIT -> new Budget(Resource.HTML_NODES, settings.htmlRegionUnits() / 4 + 1, null);
            case HTML_DEPTH_LIMIT -> new Budget(Resource.HTML_DEPTH, 256, null);
            case ARCHIVE_ENTRIES_LIMIT -> new Budget(Resource.ARCHIVE_ENTRIES, settings.maximumArchiveEntries(), null);
            case ARCHIVE_BYTES_LIMIT -> new Budget(Resource.ARCHIVE_BYTES, settings.maximumArchiveBytes(), null);
            default -> null;
        };
        if (budget != null) {
            return budgetFailure(source, reason, budget);
        }
        return readFailure(source, reason);
    }

    private DiagnosticException budgetFailure(Path source, String reason, Budget budget) {
        return new DiagnosticException(diagnostics.create(SourceDiagnosticCodes.PARSER_LIMIT)
                .with("source", source).with("reason", reason).with("budget", budget.encode()).build());
    }

    private DiagnosticException readFailure(Path source, String reason) {
        return failure(source, SourceDiagnosticCodes.READ_FAILED, reason);
    }

    private DiagnosticException failure(Path source, SourceDiagnosticCodes code, String reason) {
        return new DiagnosticException(diagnostics.create(code)
                .with("source", source).with("reason", reason).build());
    }
}
