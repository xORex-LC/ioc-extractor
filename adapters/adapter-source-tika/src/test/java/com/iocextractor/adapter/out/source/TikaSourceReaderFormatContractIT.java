package com.iocextractor.adapter.out.source;

import com.iocextractor.application.tck.junit.ContractTest;
import com.iocextractor.application.tck.junit.IntegrationTest;
import com.iocextractor.diagnostics.DiagnosticException;
import com.iocextractor.diagnostics.codes.SourceDiagnosticCodes;
import com.iocextractor.platform.diagnostics.DiagnosticFactory;
import org.apache.poi.poifs.crypt.EncryptionInfo;
import org.apache.poi.poifs.crypt.EncryptionMode;
import org.apache.poi.poifs.filesystem.POIFSFileSystem;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.tika.metadata.TikaCoreProperties;
import org.apache.tika.mime.MediaType;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.txt.TXTParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
@ContractTest
@Timeout(20)
class TikaSourceReaderFormatContractIT {

    private static final String PDF_SENTINEL = "TIKA_PDF_SENTINEL";
    private static final String DOCX_SENTINEL = "TIKA_DOCX_SENTINEL";
    private static final String XLSX_SENTINEL = "TIKA_XLSX_SENTINEL";

    @TempDir
    Path tempDir;

    @Test
    void reads_text_from_pdf() throws Exception {
        Path source = tempDir.resolve("source.pdf");
        Files.write(source, minimalPdf(PDF_SENTINEL));

        String text = new TikaDocumentParser().readText(source);

        assertThat(text).contains(PDF_SENTINEL);
    }

    @Test
    void reads_text_from_docx() throws Exception {
        Path source = tempDir.resolve("source.docx");
        writeZip(source, docxEntries(DOCX_SENTINEL));

        var parser = new TikaDocumentParser();
        String text = parser.readText(source);

        assertThat(text).contains(DOCX_SENTINEL);
        var extracted = new StringWriter();
        assertThat(parser.readDocument(source, extracted, 64, 65536))
                .isEqualTo(new TikaDocumentParser.Report(DocumentFormat.DOCX, false));
        assertThat(extracted.toString()).contains(DOCX_SENTINEL);
    }

    @Test
    void reads_text_from_xlsx() throws Exception {
        Path source = tempDir.resolve("source.xlsx");
        writeZip(source, xlsxEntries(XLSX_SENTINEL));

        String text = new TikaDocumentParser().readText(source);

        assertThat(text).contains(XLSX_SENTINEL);
    }

    @ParameterizedTest
    @CsvSource({
        "document, Ordinary text, Ordinary text, TXT, false",
        "report.html, Ordinary text, Ordinary text, TXT, true",
        "report.htm, '<article>Visible text</article>', Visible text, HTML, false",
        "report.csv, 'type,value\nprobe,visible', visible, CSV, false"
    })
    void workerUsesTheDetectedFormatAndReportsOnlyAnExplicitSuffixMismatch(
            String filename, String content, String expectedText, DocumentFormat format, boolean mismatch) throws Exception {
        Path source = Files.writeString(tempDir.resolve(filename), content);
        var text = new StringWriter();

        var report = new TikaDocumentParser().readDocument(source, text, 64, 65536);

        assertThat(report).isEqualTo(new TikaDocumentParser.Report(format, mismatch));
        assertThat(text.toString()).contains(expectedText);
    }

    @Test
    void recognizesAWhitespacePrefixedHtmlFragmentWhenTheDetectorReportsPlainText() throws IOException {
        Path source = Files.writeString(tempDir.resolve("report.htm"), "\t\r\n<section>visible fragment</section>");
        var html = new StreamingHtmlParser(32768);
        var detectedPlainText = new AutoDetectParser((input, metadata) -> {
            String override = metadata.get(TikaCoreProperties.CONTENT_TYPE_USER_OVERRIDE);
            return override == null ? MediaType.TEXT_PLAIN : MediaType.parse(override);
        }, html);
        var parser = new TikaDocumentParser(detectedPlainText, null, new DiagnosticFactory(Clock.systemUTC()));
        var text = new StringWriter();

        assertThat(parser.readDocument(source, text, 64, 65536))
                .isEqualTo(new TikaDocumentParser.Report(DocumentFormat.HTML, false));
        assertThat(text.toString()).contains("visible fragment").doesNotContain("<section>");
    }

    @Test
    void treatsTheXhtmlMediaTypeAsHtml() throws IOException {
        Path source = Files.writeString(tempDir.resolve("report.xhtml"),
                "<html xmlns=\"http://www.w3.org/1999/xhtml\"><body>visible XHTML</body></html>");
        var html = new StreamingHtmlParser(32768);
        var tika = new AutoDetectParser((input, metadata) -> MediaType.application("xhtml+xml"), html);
        var parser = new TikaDocumentParser(tika, StandardCharsets.UTF_8, new DiagnosticFactory(Clock.systemUTC()));
        var text = new StringWriter();

        assertThat(parser.readDocument(source, text, 64, 65536))
                .isEqualTo(new TikaDocumentParser.Report(DocumentFormat.HTML, true));
        assertThat(text.toString()).contains("visible XHTML");
    }

    @Test
    void doesNotInferHtmlFromAnEmptyDocumentWithAnHtmlSuffix() throws IOException {
        Path source = Files.createFile(tempDir.resolve("empty.htm"));
        var text = new StringWriter();

        assertThatThrownBy(() -> new TikaDocumentParser().readDocument(source, text, 64, 65536))
                .isInstanceOfSatisfying(DiagnosticException.class, failure ->
                        assertThat(failure.diagnostic().code()).isEqualTo(SourceDiagnosticCodes.UNSUPPORTED_FORMAT));
        assertThat(text.toString()).isEmpty();
    }

    @Test
    void rejectsTheHtmlFragmentHintWhenThePreviewContainsAnUnsupportedControlCharacter() throws IOException {
        Path source = Files.writeString(tempDir.resolve("mixed.htm"), "<p>text</p>\b");
        var tika = new AutoDetectParser((input, metadata) -> MediaType.TEXT_PLAIN, new TXTParser());
        var parser = new TikaDocumentParser(tika, StandardCharsets.UTF_8, new DiagnosticFactory(Clock.systemUTC()));
        var text = new StringWriter();

        assertThat(parser.readDocument(source, text, 64, 65536))
                .isEqualTo(new TikaDocumentParser.Report(DocumentFormat.TXT, true));
        assertThat(text.toString()).contains("<p>text</p>");
    }

    @Test
    void keepsPlainTextClassificationWhenTheCsvHintDoesNotChangeDetectedContent() throws IOException {
        Path source = Files.writeString(tempDir.resolve("report.csv"), "ordinary plain text");
        var tika = new AutoDetectParser((input, metadata) -> MediaType.TEXT_PLAIN,
                new TXTParser());
        var parser = new TikaDocumentParser(tika, StandardCharsets.UTF_8, new DiagnosticFactory(Clock.systemUTC()));
        var text = new StringWriter();

        assertThat(parser.readDocument(source, text, 64, 65536))
                .isEqualTo(new TikaDocumentParser.Report(DocumentFormat.TXT, true));
        assertThat(text.toString()).contains("ordinary plain text");
    }

    @Test
    void repetitiveOfficeXmlHasAControlledCompressionRatioRejection() throws Exception {
        Path source = tempDir.resolve("repetitive.docx");
        writeZip(source, docxEntries(("ordinary text ".repeat(1000)
                + "</w:t></w:r></w:p><w:p><w:r><w:t>").repeat(1000)));
        var parser = new TikaDocumentParser();
        for (boolean qualified : List.of(false, true)) {
            var output = new StringWriter();
            assertThatThrownBy(() -> {
                if (qualified) { parser.readDocument(source, output, 64, 33554432); }
                else { parser.readText(source, output); }
            }).isInstanceOfSatisfying(DiagnosticException.class, failure -> {
                assertThat(failure.diagnostic().code()).isEqualTo(SourceDiagnosticCodes.DOCUMENT_ARCHIVE_REJECTED);
                assertThat(failure.diagnostic().context()).containsOnlyKeys("source");
                assertThat(failure).hasNoCause();
                assertThat(failure.getSuppressed()).isEmpty();
            });
        }
    }

    @Test
    void protectedOfficeContainerProducesAPasswordDiagnosticWithoutWritingText() throws Exception {
        Path source = tempDir.resolve("protected.docx");
        try (var plain = new ByteArrayOutputStream()) {
            try (var document = new XWPFDocument()) {
                document.createParagraph().createRun().setText("encrypted document text");
                document.write(plain);
            }
            try (var storage = new POIFSFileSystem()) {
                var encryptor = new EncryptionInfo(EncryptionMode.agile).getEncryptor();
                encryptor.confirmPassword("fixture-password");
                try (var encrypted = encryptor.getDataStream(storage)) {
                    plain.writeTo(encrypted);
                }
                try (var output = Files.newOutputStream(source)) {
                    storage.writeFilesystem(output);
                }
            }
        }
        var text = new StringWriter();
        assertThatThrownBy(() -> new TikaDocumentParser().readDocument(source, text, 64, 65536))
                .isInstanceOfSatisfying(DiagnosticException.class, failure ->
                        assertThat(failure.diagnostic().code()).isEqualTo(SourceDiagnosticCodes.DOCUMENT_PASSWORD_REQUIRED));
        assertThat(text.toString()).isEmpty();
    }

    private static byte[] minimalPdf(String text) throws IOException {
        String content = "BT /F1 12 Tf 72 720 Td (" + text + ") Tj ET";
        List<String> objects = List.of(
                "<< /Type /Catalog /Pages 2 0 R >>",
                "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] "
                        + "/Resources << /Font << /F1 5 0 R >> >> /Contents 4 0 R >>",
                "<< /Length " + content.getBytes(StandardCharsets.US_ASCII).length + " >>\n"
                        + "stream\n" + content + "\nendstream",
                "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>"
        );

        ByteArrayOutputStream pdf = new ByteArrayOutputStream();
        writeAscii(pdf, "%PDF-1.4\n");
        int[] offsets = new int[objects.size() + 1];
        for (int index = 0; index < objects.size(); index++) {
            int objectNumber = index + 1;
            offsets[objectNumber] = pdf.size();
            writeAscii(pdf, objectNumber + " 0 obj\n" + objects.get(index) + "\nendobj\n");
        }

        int xrefOffset = pdf.size();
        writeAscii(pdf, "xref\n0 " + offsets.length + "\n");
        writeAscii(pdf, "0000000000 65535 f \n");
        for (int objectNumber = 1; objectNumber < offsets.length; objectNumber++) {
            writeAscii(pdf, String.format(Locale.ROOT, "%010d 00000 n \n", offsets[objectNumber]));
        }
        writeAscii(pdf, "trailer\n<< /Size " + offsets.length + " /Root 1 0 R >>\n"
                + "startxref\n" + xrefOffset + "\n%%EOF\n");
        return pdf.toByteArray();
    }

    static Map<String, String> docxEntries(String text) {
        Map<String, String> entries = new LinkedHashMap<>();
        entries.put("[Content_Types].xml", """
                <?xml version="1.0" encoding="UTF-8"?>
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                  <Default Extension="xml" ContentType="application/xml"/>
                  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
                </Types>
                """);
        entries.put("_rels/.rels", """
                <?xml version="1.0" encoding="UTF-8"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
                </Relationships>
                """);
        entries.put("word/document.xml", """
                <?xml version="1.0" encoding="UTF-8"?>
                <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                  <w:body><w:p><w:r><w:t>%s</w:t></w:r></w:p></w:body>
                </w:document>
                """.formatted(text));
        return entries;
    }

    private static Map<String, String> xlsxEntries(String text) {
        Map<String, String> entries = new LinkedHashMap<>();
        entries.put("[Content_Types].xml", """
                <?xml version="1.0" encoding="UTF-8"?>
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                  <Default Extension="xml" ContentType="application/xml"/>
                  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                </Types>
                """);
        entries.put("_rels/.rels", """
                <?xml version="1.0" encoding="UTF-8"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                </Relationships>
                """);
        entries.put("xl/workbook.xml", """
                <?xml version="1.0" encoding="UTF-8"?>
                <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                          xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                  <sheets><sheet name="Indicators" sheetId="1" r:id="rId1"/></sheets>
                </workbook>
                """);
        entries.put("xl/_rels/workbook.xml.rels", """
                <?xml version="1.0" encoding="UTF-8"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                </Relationships>
                """);
        entries.put("xl/worksheets/sheet1.xml", """
                <?xml version="1.0" encoding="UTF-8"?>
                <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                  <sheetData><row r="1"><c r="A1" t="inlineStr"><is><t>%s</t></is></c></row></sheetData>
                </worksheet>
                """.formatted(text));
        return entries;
    }

    static void writeZip(Path destination, Map<String, String> entries) throws IOException {
        try (ZipOutputStream output = new ZipOutputStream(Files.newOutputStream(destination))) {
            for (Map.Entry<String, String> entry : entries.entrySet()) {
                output.putNextEntry(new ZipEntry(entry.getKey()));
                output.write(entry.getValue().getBytes(StandardCharsets.UTF_8));
                output.closeEntry();
            }
        }
    }

    private static void writeAscii(ByteArrayOutputStream output, String value) throws IOException {
        output.write(value.getBytes(StandardCharsets.US_ASCII));
    }
}
