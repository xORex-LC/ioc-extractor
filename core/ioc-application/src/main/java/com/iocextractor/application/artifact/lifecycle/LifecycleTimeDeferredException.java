package com.iocextractor.application.artifact.lifecycle;

import com.iocextractor.common.IocExtractorException;

/** A reversible denial caused by absence of sufficient evidence for a new time-dependent effect. */
public final class LifecycleTimeDeferredException extends IocExtractorException {
    /** Reports a stable operational reason without including payload or endpoint details. */
    public LifecycleTimeDeferredException(String message) {
        super(message);
    }
}
