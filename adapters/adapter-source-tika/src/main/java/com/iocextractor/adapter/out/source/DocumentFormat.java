package com.iocextractor.adapter.out.source;

import java.util.Locale;

/** Media types admitted by the ordinary document worker. */
public enum DocumentFormat {
    HTML, TXT, CSV, DOC, DOCX, XLS, XLSX, PDF, UNKNOWN;

    static DocumentFormat detected(String type) {
        return switch (type) {
            case "text/html", "application/xhtml+xml" -> HTML;
            case "text/plain" -> TXT;
            case "text/csv" -> CSV;
            case "application/msword" -> DOC;
            case "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> DOCX;
            case "application/vnd.ms-excel" -> XLS;
            case "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" -> XLSX;
            case "application/pdf" -> PDF;
            default -> UNKNOWN;
        };
    }

    boolean matchesExtension(String extension) {
        return name().toLowerCase(Locale.ROOT).equals(extension) || this == HTML && extension.equals("htm");
    }
}
