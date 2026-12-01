package com.iocextractor.application.ingest.admission;

import java.nio.file.Path;
import java.util.Locale;

/** Synthetic source format used to check independent parser availability. */
public enum ProbeFormat {
    HTML, TXT, CSV, DOC, DOCX, XLS, XLSX, PDF;

    public static ProbeFormat forPath(Path path) {
        Path filename = path.getFileName();
        String name = filename == null ? "" : filename.toString();
        int dot = name.lastIndexOf('.');
        String suffix = dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
        return switch (suffix) {
            case "txt" -> TXT;
            case "csv" -> CSV;
            case "doc" -> DOC;
            case "docx" -> DOCX;
            case "xls" -> XLS;
            case "xlsx" -> XLSX;
            case "pdf" -> PDF;
            default -> HTML;
        };
    }
}
