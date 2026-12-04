package com.iocextractor.application.port.out;

import com.iocextractor.application.ingest.admission.ProbeFormat;
import com.iocextractor.diagnostics.DiagnosticException;

import java.nio.file.Path;

/**
 * Secondary (driven) port: extract plain text from a source document,
 * regardless of its format. Implementations must not leak parser-specific
 * exceptions; stopping failures are reported as a typed
 * {@link DiagnosticException}.
 */
public interface SourceReader {

    /**
     * Extracts plain text from the supplied source document.
     *
     * @param source source document path
     * @return extracted plain text
     * @throws DiagnosticException if the source cannot be read or parsed
     */
    String readText(Path source);

    /** Checks whether an independent small read can complete. In-process readers can use the default. */
    default boolean checkAvailability() { return true; }

    /** Checks independently using the closest qualified synthetic document for this filename hint. */
    default boolean checkAvailability(ProbeFormat format) { return checkAvailability(); }

    /** Controlled facts reported for a complete read. A legacy reader may omit format information. */
    record ReadResult(String format, boolean extensionMismatch, boolean pdfTextLayer) { }

    default ReadResult read(Path source, java.io.Writer output) {
        readText(source, output);
        return new ReadResult("UNKNOWN", false, false);
    }

    /** Streams decoded text; the caller owns and closes the output writer. */
    default void readText(Path source, java.io.Writer output) {
        throw new UnsupportedOperationException("Streaming source read is required for document processing");
    }
}
