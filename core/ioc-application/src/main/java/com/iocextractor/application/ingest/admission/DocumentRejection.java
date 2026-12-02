package com.iocextractor.application.ingest.admission;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

/**
 * Evidence and destination for one durable physical rejection. The admission supplies
 * the occurrence and, for a linked document, the content key. Paths are revalidated
 * against the private filesystem layout before every execution.
 */
public record DocumentRejection(Path source, Path target, DocumentCandidateEvidence evidence, Code code,
                                Optional<Budget> budget) {

    public DocumentRejection(Path source, Path target, DocumentCandidateEvidence evidence, Code code) {
        this(source, target, evidence, code, Optional.empty());
    }

    public DocumentRejection {
        Objects.requireNonNull(budget, "budget");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(evidence, "evidence");
        Objects.requireNonNull(code, "code");
        if (!source.isAbsolute() || !target.isAbsolute() || source.equals(target)
                || evidence.fileKey().isEmpty()) {
            throw new IllegalArgumentException("Rejection requires distinct absolute paths and stable file identity");
        }
    }

    /** Numeric proof from an enforcing boundary. An absent observed value means it was not measured. */
    public record Budget(Resource resource, long limit, Long observed) {
        public Budget {
            Objects.requireNonNull(resource, "resource");
            if (limit < 1 || observed != null && observed <= limit) {
                throw new IllegalArgumentException("Invalid document budget evidence");
            }
        }

        public String encode() {
            return resource.name() + ":" + limit + ":" + (observed == null ? "" : observed);
        }

        public static Budget decode(String encoded) {
            String[] fields = encoded.split(":", -1);
            if (fields.length != 3) { throw new IllegalArgumentException("Invalid document budget encoding"); }
            return new Budget(Resource.valueOf(fields[0]), Long.parseLong(fields[1]),
                    fields[2].isEmpty() ? null : Long.valueOf(fields[2]));
        }

        public String render() {
            return "budget=" + resource.name() + "\nunit=" + resource.unit + "\nlimit=" + limit + "\n"
                    + (observed == null ? "" : "observed=" + observed + "\n");
        }
    }

    public enum Resource {
        SOURCE_BYTES("bytes"), DECODED_TEXT("utf16-units"), HTML_REGION("utf16-units"),
        HTML_NODES("nodes"), HTML_DEPTH("levels"), SCRATCH_BYTES("bytes"), SCRATCH_FILES("entries"),
        ARCHIVE_ENTRIES("entries"), ARCHIVE_BYTES("bytes");

        private final String unit;
        Resource(String unit) { this.unit = unit; }
    }

    /** Stable machine codes safe for diagnostics, the source ledger and the sidecar. */
    public enum Code {
        SOURCE_TOO_LARGE,
        SOURCE_HASH_FAILED,
        PARSER_LIMIT,
        UNSUPPORTED_DOCUMENT,
        PASSWORD_REQUIRED,
        ARCHIVE_COMPRESSION_RATIO,
        PDF_WITHOUT_TEXT,
        PARSER_RETRY_EXHAUSTED,
        DOCUMENT_PREPARATION_FAILED
    }
}
