package com.iocextractor.adapter.out.source;

import com.iocextractor.application.tck.junit.IntegrationTest;
import com.iocextractor.diagnostics.DiagnosticException;
import com.iocextractor.platform.diagnostics.DiagnosticFactory;
import com.iocextractor.diagnostics.codes.SourceDiagnosticCodes;
import org.apache.tika.exception.UnsupportedFormatException;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.mime.MediaType;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.parser.Parser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.xml.sax.ContentHandler;
import org.xml.sax.SAXException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
class TikaSourceReaderDiagnosticIT {

    @TempDir
    Path tempDir;

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"sample.unknown", "sample"})
    void preserves_unsupported_format_as_typed_run_failure(String name) throws Exception {
        Path source = Files.writeString(tempDir.resolve(name), "data");
        var failure = new UnsupportedFormatException("test-format-detail");
        var reader = new TikaDocumentParser(new FailingParser(failure), null,
                new DiagnosticFactory(Clock.systemUTC()));

        assertThatThrownBy(() -> reader.readText(source))
                .isInstanceOf(DiagnosticException.class)
                .satisfies(thrown -> {
                    var typed = (DiagnosticException) thrown;
                    assertThat(typed.diagnostic().code()).isEqualTo(SourceDiagnosticCodes.UNSUPPORTED_FORMAT);
                    assertThat(typed.diagnostic().context())
                            .containsEntry("source", source)
                            .containsEntry("format", "unknown");
                    assertThat(typed.diagnostic().cause()).isEmpty();
                    assertThat(typed).hasNoCause().hasMessageNotContaining("test-format-detail");
                });
    }

    @Test
    void archiveClassificationDistinguishesRatioFromNestingAndBoundsCauseInspection() throws Exception {
        assertThat(DocumentArchiveBudget.compressionRatioExceeded(new IOException())).isFalse();
        assertThat(DocumentArchiveBudget.compressionRatioExceeded(new IOException("unrelated parser failure"))).isFalse();
        Path source = Files.writeString(tempDir.resolve("parser.docx"), "source");
        try (var input = org.apache.tika.io.TikaInputStream.get(source)) {
            var handler = new org.apache.tika.sax.SecureContentHandler(new org.xml.sax.helpers.DefaultHandler(), input);
            handler.setMaximumDepth(1);
            assertThatThrownBy(() -> handler.startElement("", "div", "div", new org.xml.sax.helpers.AttributesImpl()))
                    .isInstanceOfSatisfying(SAXException.class,
                            failure -> assertThat(DocumentArchiveBudget.compressionRatioExceeded(failure)).isFalse());
            handler.setOutputThreshold(1);
            assertThatThrownBy(() -> handler.characters(new char[1000], 0, 1000))
                    .isInstanceOfSatisfying(SAXException.class, failure -> {
                        assertThat(DocumentArchiveBudget.compressionRatioExceeded(failure)).isTrue();
                        Throwable deep = failure;
                        for (int index = 0; index < 8; index++) { deep = new IllegalStateException("wrapper", deep); }
                        assertThat(DocumentArchiveBudget.compressionRatioExceeded(deep)).isFalse();
                    });
        }
    }

    @Test
    void preserves_io_failure_as_typed_read_failure() {
        Path missing = tempDir.resolve("missing.html");
        var reader = new TikaDocumentParser(null, new DiagnosticFactory(Clock.systemUTC()));

        assertThatThrownBy(() -> reader.readText(missing))
                .isInstanceOf(DiagnosticException.class)
                .satisfies(thrown -> {
                    var typed = (DiagnosticException) thrown;
                    assertThat(typed.diagnostic().code()).isEqualTo(SourceDiagnosticCodes.READ_FAILED);
                    assertThat(typed.diagnostic().context())
                            .containsEntry("source", missing)
                            .containsEntry("reason", "could not open input stream");
                    assertThat(typed).hasNoCause();
                });
    }

    @Test
    void preserves_filesystem_root_as_typed_read_failure() {
        Path filesystemRoot = tempDir.toAbsolutePath().getRoot();
        var reader = new TikaDocumentParser(null, new DiagnosticFactory(Clock.systemUTC()));

        assertThat(filesystemRoot).isNotNull();
        assertThatThrownBy(() -> reader.readText(filesystemRoot))
                .isInstanceOf(DiagnosticException.class)
                .satisfies(thrown -> {
                    var typed = (DiagnosticException) thrown;
                    assertThat(typed.diagnostic().code()).isEqualTo(SourceDiagnosticCodes.READ_FAILED);
                    assertThat(typed.diagnostic().context())
                            .containsEntry("source", filesystemRoot)
                            .containsEntry("reason", "invalid source path");
                    assertThat(typed).hasNoCause();
                });
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.NullAndEmptySource
    @org.junit.jupiter.params.provider.ValueSource(strings = {" ", "test-parser-detail"})
    void parserFailureReportsOnlyTheControlledReason(String message) throws Exception {
        Path source = Files.writeString(tempDir.resolve("broken.html"), "data");
        var failure = new org.apache.tika.exception.TikaException(message, new IOException("test-cause-detail"));
        failure.addSuppressed(new IOException("test-suppressed-detail"));
        var reader = new TikaDocumentParser(new FailingParser(failure), null, new DiagnosticFactory(Clock.systemUTC()));
        assertThatThrownBy(() -> reader.readText(source)).satisfies(thrown -> {
            var diagnostic = (DiagnosticException) thrown;
            assertThat(diagnostic.diagnostic().code()).isEqualTo(SourceDiagnosticCodes.READ_FAILED);
            assertThat(diagnostic.diagnostic().context())
                    .containsEntry("reason", "document parsing or text streaming failed");
            assertThat(diagnostic.diagnostic().cause()).isEmpty();
            assertThat(diagnostic).hasNoCause().hasMessageNotContaining("test-parser-detail");
            assertThat(diagnostic.getSuppressed()).isEmpty();
        });
    }

    private record FailingParser(org.apache.tika.exception.TikaException failure) implements Parser {

        @Override
        public Set<MediaType> getSupportedTypes(ParseContext context) {
            return Set.of();
        }

        @Override
        public void parse(InputStream stream, ContentHandler handler, Metadata metadata, ParseContext context)
                throws IOException, SAXException, org.apache.tika.exception.TikaException {
            throw failure;
        }
    }
}
