package com.iocextractor.application.ingest.admission;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class ProbeFormatTest {
    @ParameterizedTest
    @CsvSource({
        "incoming/weekly.report.TXT,TXT", "incoming/table.CSV,CSV", "old.DOC,DOC", "new.DOCX,DOCX",
        "old.XLS,XLS", "new.XLSX,XLSX", "text.PDF,PDF", "source.HTML,HTML", "source.bin,HTML", "source,HTML"
    })
    void choosesTheProbeFromTheSourceSuffix(String path, ProbeFormat expected) {
        assertThat(ProbeFormat.forPath(Path.of(path))).isEqualTo(expected);
    }

    @Test
    void fallsBackToHtmlWhenThereIsNoFilename() {
        assertThat(ProbeFormat.forPath(Path.of("").toAbsolutePath().getRoot())).isEqualTo(ProbeFormat.HTML);
    }
}
