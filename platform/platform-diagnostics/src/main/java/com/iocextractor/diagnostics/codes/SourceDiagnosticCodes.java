package com.iocextractor.diagnostics.codes;

import com.iocextractor.diagnostics.DiagnosticCategory;
import com.iocextractor.diagnostics.IocDiagnosticCode;
import com.iocextractor.platform.diagnostics.DiagnosticImpact;
import com.iocextractor.platform.diagnostics.DiagnosticSeverity;

/**
 * Diagnostic codes for source document reading.
 */
public enum SourceDiagnosticCodes implements IocDiagnosticCode {
    READ_FAILED(DiagnosticSeverity.FATAL, DiagnosticImpact.RUN, "source.read-failed",
            "Source {source} could not be read: {reason}"),
    PARSER_LIMIT(DiagnosticSeverity.FATAL, DiagnosticImpact.RUN, "source.parser-limit",
            "Source {source} exceeded a parser limit: {reason}"),
    PARSER_CAPACITY(DiagnosticSeverity.FATAL, DiagnosticImpact.RUN, "source.parser-capacity",
            "Source {source} is waiting for parser capacity: {reason}"),
    PARSER_UNAVAILABLE(DiagnosticSeverity.FATAL, DiagnosticImpact.RUN, "source.parser-unavailable",
            "Source {source} is waiting for the parser: {reason}"),
    PARSER_CHECK_REQUIRED(DiagnosticSeverity.FATAL, DiagnosticImpact.RUN, "source.parser-check-required",
            "Source {source} requires an independent parser check"),
    PARSER_RETRY_EXHAUSTED(DiagnosticSeverity.FATAL, DiagnosticImpact.RUN, "source.parser-retry-exhausted",
            "Source {source} exhausted its parser retry"),
    PARSER_FAILED(DiagnosticSeverity.FATAL, DiagnosticImpact.RUN, "source.parser-failed",
            "Parser failed for source {source}: {reason}"),
    UNSUPPORTED_FORMAT(DiagnosticSeverity.ERROR, DiagnosticImpact.RUN, "source.unsupported-format",
            "Source {source} has unsupported format {format}"),
    DOCUMENT_POLICY_CHANGED(DiagnosticSeverity.FATAL, DiagnosticImpact.RUN, "source.document-policy-changed",
            "Source {source} requires recovery under its pinned document policy"),
    DOCUMENT_PASSWORD_REQUIRED(DiagnosticSeverity.FATAL, DiagnosticImpact.RUN, "source.document-password-required",
            "Source {source} requires a password. Supply a readable copy"),
    DOCUMENT_ARCHIVE_REJECTED(DiagnosticSeverity.FATAL, DiagnosticImpact.RUN, "source.document-archive-rejected",
            "Source {source} exceeds the archive compression ratio safety limit. Supply smaller text-bearing documents"),
    PDF_WITHOUT_TEXT(DiagnosticSeverity.FATAL, DiagnosticImpact.RUN, "source.pdf-without-text",
            "PDF {source} has no extractable text. Supply a text-bearing copy"),
    DOCUMENT_FORMAT_MISMATCH(DiagnosticSeverity.WARN, DiagnosticImpact.RUN, "source.document-format-mismatch",
            "Source {source} was read as {format} based on its contents"),
    PDF_TEXT_LAYER(DiagnosticSeverity.INFO, DiagnosticImpact.RUN, "source.pdf-text-layer",
            "PDF {source} was read from its text layer"),
    EMPTY_TEXT(DiagnosticSeverity.WARN, DiagnosticImpact.RUN, "source.empty-text",
            "Source {source} produced empty text"),
    MARKERS_UNMATCHED(DiagnosticSeverity.WARN, DiagnosticImpact.RUN, "source.markers-unmatched",
            "No section marker matched {unattributed} of {total} indicator(s); source left empty (extend ioc.source.section-markers)");

    private final DiagnosticSeverity defaultSeverity;
    private final DiagnosticImpact impact;
    private final String messageKey;
    private final String defaultMessageTemplate;

    SourceDiagnosticCodes(DiagnosticSeverity defaultSeverity, DiagnosticImpact impact,
                          String messageKey, String defaultMessageTemplate) {
        this.defaultSeverity = defaultSeverity;
        this.impact = impact;
        this.messageKey = messageKey;
        this.defaultMessageTemplate = defaultMessageTemplate;
    }

    @Override
    public String id() {
        return "SOURCE." + name();
    }

    @Override
    public DiagnosticCategory category() {
        return DiagnosticCategory.SOURCE;
    }

    @Override
    public DiagnosticSeverity defaultSeverity() {
        return defaultSeverity;
    }

    @Override
    public DiagnosticImpact impact() {
        return impact;
    }

    @Override
    public String messageKey() {
        return messageKey;
    }

    @Override
    public String defaultMessageTemplate() {
        return defaultMessageTemplate;
    }
}
