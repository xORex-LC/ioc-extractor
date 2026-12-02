package com.iocextractor.bootstrap.worker;

import com.iocextractor.application.tck.junit.IntegrationTest;
import com.iocextractor.sourceprotocol.ParserProtocol;
import com.iocextractor.sourceprotocol.ParserProtocol.Outcome;
import com.iocextractor.sourceprotocol.ParserProtocol.Request;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
@Timeout(30)
class ParserWorkerIT {
    @TempDir
    Path directory;

    @Test
    void rejectsAnIncompleteOrSupersededSlotHandoff() throws IOException {
        Path guard = Files.createFile(directory.resolve("slot.guard"));
        Path generation = Files.writeString(directory.resolve("slot.generation"), "current");

        assertThatThrownBy(() -> ParserWorker.main(new String[]{guard.toString()}))
                .isInstanceOf(IOException.class).hasMessage("Invalid parser slot request");
        assertThatThrownBy(() -> ParserWorker.main(new String[]{guard.toString(), generation.toString(), "old"}))
                .isInstanceOf(IOException.class).hasMessage("Parser slot generation is unavailable");
    }

    @ParameterizedTest
    @CsvSource({"input.txt,SUCCESS", "input.csv,SUCCESS", "missing.txt,OPEN_FAILED", "limited.txt,TEXT_LIMIT"})
    void streamsTextAndReportsControlledOutcomes(String filename, Outcome expected) throws IOException {
        Path source = directory.resolve(filename);
        if (expected != Outcome.OPEN_FAILED) {
            Files.writeString(source, "signal,198.51.100.42\nnext,line\n");
        }
        int budget = expected == Outcome.TEXT_LIMIT ? 1 : 1000;
        var bytes = new ByteArrayOutputStream();
        ParserWorker.parse(new Request(source.toString(), "UTF-8", 8192, budget), new DataOutputStream(bytes));

        var input = new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()));
        var units = new char[8192];
        var text = new StringBuilder();
        for (;;) {
            var frame = ParserProtocol.readFrame(input, units, budget);
            if (frame.outcome() != null) {
                assertThat(frame.outcome()).isEqualTo(expected);
                break;
            }
            text.append(units, 0, frame.length());
        }
        if (expected == Outcome.SUCCESS) {
            assertThat(text.toString()).contains("198.51.100.42", "next", "line");
        } else {
            assertThat(text).isEmpty();
        }
        assertThat(input.read()).isEqualTo(-1);
    }
    @Test
    void streamsMoreThanOneTextFrameInOrderAndTerminatesExactlyOnce() throws IOException {
        String text = "first section\n" + "ordinary text ".repeat(ParserProtocol.MAX_TEXT_UNITS)
                + "\nlast section";
        Path source = Files.writeString(directory.resolve("long-report.txt"), text);
        var bytes = new ByteArrayOutputStream();
        int declaredBudget = text.length() + 16;
        ParserWorker.parse(new Request(source.toString(), "UTF-8", 8192, declaredBudget), new DataOutputStream(bytes));

        try (var input = new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            var units = new char[ParserProtocol.MAX_TEXT_UNITS];
            var restored = new StringBuilder();
            int frames = 0;
            for (;;) {
                var frame = ParserProtocol.readFrame(input, units, declaredBudget);
                if (frame.outcome() != null) {
                    assertThat(frame.outcome()).isEqualTo(Outcome.SUCCESS);
                    assertThat(frame.format()).isEqualTo(ParserProtocol.Format.TXT);
                    break;
                }
                restored.append(units, 0, frame.length());
                frames++;
            }
            assertThat(frames).isGreaterThan(1);
            assertThat(restored.toString().strip()).isEqualTo(text);
            assertThat(input.read()).isEqualTo(-1);
        }
    }

    @Test
    void officeCompressionRejectionIsTerminalAndCarriesNoParserDetails() throws IOException {
        Path source = directory.resolve("repetitive.docx");
        try (var document = new org.apache.poi.xwpf.usermodel.XWPFDocument();
             var output = Files.newOutputStream(source)) {
            for (int paragraph = 0; paragraph < 1000; paragraph++) {
                document.createParagraph().createRun().setText("ordinary text ".repeat(1000));
            }
            document.write(output);
        }

        assertThat(parse(new Request(source.toString(), "UTF-8", 8192, 33554432)).report().outcome())
                .isEqualTo(Outcome.ARCHIVE_RATIO_LIMIT);
    }

    @Test
    void detectsContentIndependentOfTheFilenameAndRejectsUnknownDocuments() throws IOException {
        Path renamed = Files.writeString(directory.resolve("renamed.pdf"), "ordinary plain text");
        assertThat(parse(renamed).report()).satisfies(report -> {
            assertThat(report.outcome()).isEqualTo(Outcome.SUCCESS);
            assertThat(report.format()).isEqualTo(ParserProtocol.Format.TXT);
            assertThat(report.extensionMismatch()).isTrue();
        });
        Path unknown = Files.write(directory.resolve("opaque.docx"), new byte[]{0, 1, 2, 3, 4, 5});
        assertThat(parse(unknown).report().outcome()).isEqualTo(Outcome.UNSUPPORTED);
    }

    @Test
    void extractsLegacyHtmlFragmentsWithTheConfiguredEncoding() throws IOException {
        var charset = java.nio.charset.Charset.forName("windows-1251");
        Path fragment = Files.writeString(directory.resolve("legacy.htm"),
                "<p>Письмо ФСТЭК России</p><p>198.51.100.42</p>", charset);

        var document = parse(fragment, charset.name());
        assertThat(document.report().outcome()).isEqualTo(Outcome.SUCCESS);
        assertThat(document.report().format()).isEqualTo(ParserProtocol.Format.HTML);
        assertThat(document.report().extensionMismatch()).isFalse();
        assertThat(document.text()).contains("Письмо ФСТЭК России", "198.51.100.42");

        Path renamed = Files.writeString(directory.resolve("renamed.htm"), "ordinary plain text");
        assertThat(parse(renamed).report().format()).isEqualTo(ParserProtocol.Format.TXT);
    }

    @Test
    void reportsTheHtmlRegionLimitBeforeReturningAnyTextFromThatRegion() throws IOException {
        Path source = Files.writeString(directory.resolve("long-paragraph.html"),
                "<!doctype html><html><body><p>" + "ordinary text ".repeat(100) + "</p></body></html>");

        var result = parse(new Request(source.toString(), "UTF-8", 512, 8192));

        assertThat(result.report().outcome()).isEqualTo(Outcome.HTML_REGION_LIMIT);
        assertThat(result.text()).isEmpty();
    }

    @Test
    void preservesTextAndOffsetsInUtf8HtmlFragmentsThatStartWithCharsetMetadata() throws IOException {
        Path fragment = Files.writeString(directory.resolve("unicode.html"),
                "<meta charset=utf-8><p>Письмо ФСТЭК России</p><p>🚀 198.51.100.42</p>");

        var document = parse(fragment, "");
        assertThat(document.report().format()).isEqualTo(ParserProtocol.Format.HTML);
        assertThat(document.text()).isEqualTo("Письмо ФСТЭК России\n🚀 198.51.100.42\n");
    }

    @Test
    void classifiesOfficeContainerMetadataLimitsBeforeReadingItsContents() throws IOException {
        Path workbook = directory.resolve("sample.xlsx");
        try (var document = new org.apache.poi.xssf.usermodel.XSSFWorkbook();
             var output = Files.newOutputStream(workbook)) {
            document.createSheet().createRow(0).createCell(0).setCellValue("ordinary workbook");
            document.write(output);
        }

        var prefix = workbook.toString();
        assertThat(parse(new Request(prefix, "", 8192, 8192, 1, 536_870_912)).report().outcome())
                .isEqualTo(Outcome.ARCHIVE_ENTRIES_LIMIT);
        assertThat(parse(new Request(prefix, "", 8192, 8192, 4096, 1)).report().outcome())
                .isEqualTo(Outcome.ARCHIVE_BYTES_LIMIT);
        assertThat(parse(workbook).report().format()).isEqualTo(ParserProtocol.Format.XLSX);
    }

    @Test
    void extractsLegacyWordAndExcelText() throws IOException {
        Path word = directory.resolve("legacy.doc");
        try (var template = java.util.Objects.requireNonNull(getClass().getResourceAsStream("/legacy-word/empty.doc"));
             var document = new org.apache.poi.hwpf.HWPFDocument(template);
             var output = Files.newOutputStream(word)) {
            document.getRange().insertBefore("ordinary legacy word fixture");
            document.write(output);
        }
        var legacyWord = parse(word);
        assertThat(legacyWord.report().format()).isEqualTo(ParserProtocol.Format.DOC);
        assertThat(legacyWord.text()).contains("ordinary legacy word fixture");

        Path excel = directory.resolve("legacy.xls");
        try (var workbook = new org.apache.poi.hssf.usermodel.HSSFWorkbook();
             var output = Files.newOutputStream(excel)) {
            workbook.createSheet().createRow(0).createCell(0).setCellValue("ordinary legacy excel fixture");
            workbook.write(output);
        }
        var legacyExcel = parse(excel);
        assertThat(legacyExcel.report().format()).isEqualTo(ParserProtocol.Format.XLS);
        assertThat(legacyExcel.text()).contains("ordinary legacy excel fixture");
    }

    @Test
    void readsOnlyThePdfTextLayerAndRejectsTextlessOrPasswordProtectedPdf() throws IOException {
        Path source = directory.resolve("sample.pdf");
        assertThat(parse(pdf(source, false, false, true)).report().outcome()).isEqualTo(Outcome.NO_PDF_TEXT);
        assertThat(parse(pdf(source, false, true, false)).report().outcome()).isEqualTo(Outcome.PASSWORD_REQUIRED);

        var mixed = parse(pdf(source, true, false, true));
        assertThat(mixed.report().format()).isEqualTo(ParserProtocol.Format.PDF);
        assertThat(mixed.report().outcome()).isEqualTo(Outcome.SUCCESS);
        assertThat(mixed.text()).contains("Ordinary PDF text").doesNotContain("embedded text sentinel");
    }

    private Path pdf(Path source, boolean text, boolean password, boolean image) throws IOException {
        try (var document = new org.apache.pdfbox.pdmodel.PDDocument()) {
            var page = new org.apache.pdfbox.pdmodel.PDPage();
            document.addPage(page);
            addAttachment(document);
            try (var contents = new org.apache.pdfbox.pdmodel.PDPageContentStream(document, page)) {
                if (text) {
                    contents.beginText();
                    contents.setFont(new org.apache.pdfbox.pdmodel.font.PDType1Font(
                            org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName.HELVETICA), 12);
                    contents.newLineAtOffset(72, 700);
                    contents.showText("Ordinary PDF text");
                    contents.endText();
                }
                if (image) {
                    var bitmap = new java.awt.image.BufferedImage(4, 4, java.awt.image.BufferedImage.TYPE_INT_RGB);
                    var picture = org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory.createFromImage(document, bitmap);
                    contents.drawImage(picture, 72, 600, 20, 20);
                }
            }
            if (password) {
                document.protect(new org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy(
                        "fixture-owner", "fixture-password", new org.apache.pdfbox.pdmodel.encryption.AccessPermission()));
            }
            document.save(source.toFile());
        }
        return source;
    }

    private void addAttachment(org.apache.pdfbox.pdmodel.PDDocument document) throws IOException {
        var files = new org.apache.pdfbox.pdmodel.PDEmbeddedFilesNameTreeNode();
        var entry = new org.apache.pdfbox.pdmodel.common.filespecification.PDComplexFileSpecification();
        entry.setFile("notes.txt");
        var content = "embedded text sentinel".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        entry.setEmbeddedFile(new org.apache.pdfbox.pdmodel.common.filespecification.PDEmbeddedFile(
                document, new ByteArrayInputStream(content)));
        files.setNames(java.util.Map.of("notes.txt", entry));
        var names = new org.apache.pdfbox.pdmodel.PDDocumentNameDictionary(document.getDocumentCatalog());
        names.setEmbeddedFiles(files);
        document.getDocumentCatalog().setNames(names);
    }

    private Result parse(Path source) throws IOException {
        return parse(source, "UTF-8");
    }

    private Result parse(Path source, String charset) throws IOException {
        return parse(new Request(source.toString(), charset, 8192, 8192));
    }

    private Result parse(Request request) throws IOException {
        var bytes = new ByteArrayOutputStream();
        ParserWorker.parse(request, new DataOutputStream(bytes));
        var input = new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()));
        var text = new StringBuilder();
        var units = new char[8192];
        for (;;) {
            var frame = ParserProtocol.readFrame(input, units, units.length);
            if (frame.outcome() != null) { return new Result(frame, text.toString()); }
            text.append(units, 0, frame.length());
        }
    }

    private record Result(ParserProtocol.Frame report, String text) { }
}
