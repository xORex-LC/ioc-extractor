package com.iocextractor.application.ingest.admission;

/** Restart-safe parser allowance for one observation, independent of generic execution retries. */
public enum ParserAttempt {
    /** A journal entry written before parser attempts were recorded. */
    UNKNOWN,
    NOT_STARTED,
    INITIAL_STARTED,
    RETRY_READY,
    RETRY_STARTED;

    /** Reserves a launch before input reaches a worker. All other states require reconciliation. */
    public ParserAttempt reserve() {
        return switch (this) {
            case NOT_STARTED -> INITIAL_STARTED;
            case RETRY_READY -> RETRY_STARTED;
            default -> throw new IllegalStateException("Parser attempt cannot be started in " + this);
        };
    }

    /** Releases only a launch known to have failed before delivery of a parser request. */
    public ParserAttempt cancelUnstarted() {
        return switch (this) {
            case INITIAL_STARTED -> NOT_STARTED;
            case RETRY_STARTED -> RETRY_READY;
            default -> this;
        };
    }
}
