package com.iocextractor.platform.time;

import java.time.DateTimeException;

/** A strict Java clock read could not obtain a confirmed or bounded holdover estimate. */
public final class TimeUnavailableException extends DateTimeException {
    private static final long serialVersionUID = 1L;

    TimeUnavailableException(TimeObservation.Issue issue) {
        super(issue.name());
    }
}
