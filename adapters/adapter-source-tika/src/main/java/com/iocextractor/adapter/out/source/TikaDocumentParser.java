package com.iocextractor.adapter.out.source;

import com.iocextractor.diagnostics.DiagnosticException;
import com.iocextractor.platform.diagnostics.DiagnosticFactory;
import com.iocextractor.diagnostics.codes.SourceDiagnosticCodes;
import com.iocextractor.observability.EventAction;
import com.iocextractor.observability.EventOutcome;
import com.iocextractor.observability.LogField;
import com.iocextractor.observability.logging.LogEvents;
import org.apache.tika.detect.EncodingDetector;
import org.apache.tika.exception.TikaException;
import org.apache.tika.exception.EncryptedDocumentException;
import org.apache.tika.extractor.EmbeddedDocumentExtractor;
import org.apache.tika.io.TikaInputStream;
import org.apache.tika.exception.UnsupportedFormatException;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.metadata.TikaCoreProperties;
import org.apache.tika.mime.MediaType;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.parser.Parser;
import org.apache.tika.parser.microsoft.OfficeParserConfig;
import org.apache.tika.parser.ocr.TesseractOCRConfig;
import org.apache.tika.parser.pdf.PDFParserConfig;
import org.apache.tika.sax.BodyContentHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.SAXException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Document text extraction backed by Apache Tika. Auto-detects the
 * document type (.docx / .htm / .pdf / .xlsx …) and writes plain text into the
 * caller-owned writer without Tika's default 100k-character truncation. HTML
 * prunes completed subtrees; DOCX uses the SAX extractor. The finite-batch
 * convenience overload explicitly materializes a String. Read failures expose
 * the source path and controlled diagnostic details for use in logs and status
 * records. Parser messages and exception chains stay within the adapter.
 *
 * <p>Charset handling (boundary 1 of {@code ioc.source.charset}): with
 * {@code auto} the text/HTML charset is detected by Tika/ICU; an explicit charset
 * <em>forces</em> decoding of text/HTML by installing a constant
 * {@link EncodingDetector}. Binary formats (docx/pdf) carry their own internal
 * encoding via POI/PDFBox and ignore this knob by design. Output is Unicode;
 * the document workspace preserves absolute UTF-16 offsets.
 */
public final class TikaDocumentParser {

    private static final Logger log = LoggerFactory.getLogger(TikaDocumentParser.class);
    private static final int HTML_PREFIX_BYTES = 1024;
    private static final Pattern HTML_FRAGMENT = Pattern.compile(
            "^\\uFEFF?\\s*<(?:address|article|aside|blockquote|br|div|dl|h[1-6]|head|hr|li|main"
                    + "|meta|nav|ol|p|pre|section|span|table|tbody|td|th|title|tr|ul)(?=[\\s/>])",
            Pattern.CASE_INSENSITIVE);

    private final Parser parser;

    /** Forced input charset for text/HTML, or {@code null} for Tika auto-detect. */
    private final Charset forcedCharset;
    private final DiagnosticFactory diagnosticFactory;

    public TikaDocumentParser() {
        this(null, new DiagnosticFactory(Clock.systemUTC()));
    }

    public TikaDocumentParser(Charset forcedCharset) {
        this(forcedCharset, new DiagnosticFactory(Clock.systemUTC()));
    }

    public TikaDocumentParser(Charset forcedCharset, DiagnosticFactory diagnosticFactory) {
        this(productionParser(262_144), forcedCharset, diagnosticFactory);
    }

    TikaDocumentParser(Parser parser, Charset forcedCharset, DiagnosticFactory diagnosticFactory) {
        this.parser = Objects.requireNonNull(parser, "parser");
        this.forcedCharset = forcedCharset;
        this.diagnosticFactory = Objects.requireNonNull(diagnosticFactory, "diagnosticFactory");
    }

    public TikaDocumentParser(Charset forcedCharset, DiagnosticFactory diagnostics, int maximumParserRegionCharacters) {
        this(productionParser(maximumParserRegionCharacters), forcedCharset, diagnostics);
    }

    private static Parser productionParser(int maximumRegionCharacters) {
        var parser = new AutoDetectParser();
        var parsers = new java.util.HashMap<>(parser.getParsers());
        var html = new StreamingHtmlParser(maximumRegionCharacters);
        html.getSupportedTypes(new ParseContext()).forEach(type -> parsers.put(type, html));
        parser.setParsers(parsers);
        return parser;
    }

    public String readText(Path source) {
        var output = new java.io.StringWriter();
        readText(source, output);
        return output.toString();
    }

    public void readText(Path source, java.io.Writer output) {
        String resourceName;
        try {
            resourceName = resourceName(source);
        } catch (RuntimeException failure) {
            throw readFailure(source, "invalid source path");
        }

        InputStream input = openSource(source);
        try (input) {
            BodyContentHandler handler = new BodyContentHandler(output);
            Metadata metadata = new Metadata();
            metadata.set(TikaCoreProperties.RESOURCE_NAME_KEY, resourceName);
            parser.parse(input, handler, metadata, parseContext());
        } catch (UnsupportedFormatException failure) {
            var diagnostic = diagnosticFactory.create(SourceDiagnosticCodes.UNSUPPORTED_FORMAT)
                    .with("source", source)
                    .with("format", extension(resourceName))
                    .build();
            throw new DiagnosticException(diagnostic);
        } catch (IOException | SAXException | TikaException | RuntimeException failure) {
            throw readFailure(source, failure);
        }
        LogEvents.info(log)
                .action(EventAction.SOURCE_READ)
                .outcome(EventOutcome.SUCCESS)
                .field(LogField.IOC_SOURCE_PATH, source)
                .message("source read")
                .log();
    }

    /** Qualified worker path. Detects content before applying the format and attachment policy. */
    public Report readDocument(Path source, java.io.Writer output, int maximumArchiveEntries, long maximumArchiveBytes) {
        String filename = resourceName(source);
        String suffix = extension(filename).toLowerCase(java.util.Locale.ROOT);
        Metadata metadata = new Metadata();
        try (var input = TikaInputStream.get(source)) {
            DocumentArchiveBudget.verify(input, source, maximumArchiveEntries, maximumArchiveBytes);
            var detector = ((AutoDetectParser) parser).getDetector();
            var media = detector.detect(input, metadata).getBaseType();
            if (media.toString().equals("application/x-tika-ooxml-protected")) {
                throw new EncryptedDocumentException("Password required");
            }
            if ((media.equals(MediaType.OCTET_STREAM) || media.equals(MediaType.TEXT_PLAIN))
                    && DocumentFormat.HTML.matchesExtension(suffix) && hasHtmlFragmentPrefix(input)) {
                media = MediaType.TEXT_HTML;
            }
            if (media.toString().equals("text/plain") && suffix.equals("csv")) {
                metadata.set(TikaCoreProperties.RESOURCE_NAME_KEY, filename);
                var hinted = detector.detect(input, metadata).getBaseType();
                if (DocumentFormat.detected(hinted.toString()) == DocumentFormat.CSV) { media = hinted; }
            }
            var format = DocumentFormat.detected(media.toString());
            if (format == DocumentFormat.UNKNOWN) {
                throw new UnsupportedFormatException("Unsupported document media");
            }
            metadata.set(TikaCoreProperties.RESOURCE_NAME_KEY, filename);
            metadata.set(TikaCoreProperties.CONTENT_TYPE_USER_OVERRIDE, media.toString());
            var context = parseContext();
            context.set(EmbeddedDocumentExtractor.class, SkipDocumentAttachments.INSTANCE);
            parser.parse(input, new BodyContentHandler(output), metadata, context);
            return new Report(format, !suffix.equals("unknown") && !format.matchesExtension(suffix));
        } catch (DocumentArchiveBudget.Exceeded limit) {
            throw readFailure(source, limit.getMessage());
        } catch (EncryptedDocumentException failure) {
            throw new DiagnosticException(diagnosticFactory.create(SourceDiagnosticCodes.DOCUMENT_PASSWORD_REQUIRED)
                    .with("source", source).build());
        } catch (UnsupportedFormatException failure) {
            throw new DiagnosticException(diagnosticFactory.create(SourceDiagnosticCodes.UNSUPPORTED_FORMAT)
                    .with("source", source).with("format", "unknown").build());
        } catch (java.nio.file.NoSuchFileException failure) {
            throw readFailure(source, "could not open input stream");
        } catch (IOException | SAXException | TikaException | RuntimeException failure) {
            throw readFailure(source, failure);
        }
    }

    public record Report(DocumentFormat format, boolean extensionMismatch) { }

    private boolean hasHtmlFragmentPrefix(TikaInputStream input) throws IOException {
        byte[] bytes = new byte[HTML_PREFIX_BYTES];
        int length = input.peek(bytes);
        if (length <= 0) { return false; }
        Charset charset = forcedCharset == null ? StandardCharsets.ISO_8859_1 : forcedCharset;
        String preview = new String(bytes, 0, length, charset);
        return HTML_FRAGMENT.matcher(preview).find()
                && preview.chars().noneMatch(character ->
                        character < ' ' && character != '\t' && character != '\n' && character != '\r');
    }

    private static String extension(String resourceName) {
        int separator = resourceName.lastIndexOf('.');
        return separator < 0 ? "unknown" : resourceName.substring(separator + 1);
    }

    private static String resourceName(Path source) {
        Path fileName = source.getFileName();
        if (fileName == null) {
            throw new IllegalArgumentException("source path must name a file: " + source);
        }
        return fileName.toString();
    }

    private InputStream openSource(Path source) {
        try {
            return Files.newInputStream(source);
        } catch (IOException | RuntimeException failure) {
            throw readFailure(source, "could not open input stream");
        }
    }

    private DiagnosticException readFailure(Path source, Throwable failure) {
        if (DocumentArchiveBudget.compressionRatioExceeded(failure)) {
            return new DiagnosticException(diagnosticFactory.create(SourceDiagnosticCodes.DOCUMENT_ARCHIVE_REJECTED)
                    .with("source", source).build());
        }
        return readFailure(source, StreamingHtmlParser.controlledFailureReason(failure));
    }

    private DiagnosticException readFailure(Path source, String reason) {
        var diagnostic = diagnosticFactory.create(SourceDiagnosticCodes.READ_FAILED)
                .with("source", source)
                .with("reason", reason)
                .build();
        return new DiagnosticException(diagnostic);
    }

    private ParseContext parseContext() {
        ParseContext context = new ParseContext();
        var office = new OfficeParserConfig();
        office.setUseSAXDocxExtractor(true);
        context.set(OfficeParserConfig.class, office);
        var pdf = new PDFParserConfig();
        pdf.setOcrStrategy(PDFParserConfig.OCR_STRATEGY.NO_OCR);
        context.set(PDFParserConfig.class, pdf);
        var ocr = new TesseractOCRConfig();
        ocr.setSkipOcr(true);
        context.set(TesseractOCRConfig.class, ocr);
        context.set(Parser.class, parser);
        if (forcedCharset != null) {
            // Constant detector: text/HTML parsers honor it; binary parsers ignore it.
            EncodingDetector forced = (input, metadata) -> forcedCharset;
            context.set(EncodingDetector.class, forced);
        }
        return context;
    }
}
