package com.iocextractor.application.dataframeimport;

import com.iocextractor.common.IocExtractorException;

import java.util.Objects;

/**
 * The import summary could not be read reliably. This failure says nothing about delivery
 * outcomes. It carries only a fixed category, without a database message or infrastructure cause.
 */
public final class ImportStatusUnavailableException extends IocExtractorException {

    /** Distinguishes a failed read from a stored representation outside the status contract. */
    public enum Reason {
        ACCESS,
        INVALID_DATA
    }

    private final Reason reason;

    /** Creates a value-free failure for a single status query. */
    public ImportStatusUnavailableException(Reason reason) {
        super("Managed import status is unavailable");
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    /** Returns the internal category for the caller handling this failure. */
    public Reason reason() {
        return reason;
    }
}
