package com.iocextractor.application.export;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * Request to stream one fully resolved export plan from canonical truth.
 *
 * @param plan resolved export plan
 * @param onPublicationGuard receives a transient guard from the successful read attempt
 */
public record SnapshotRequest(ExportPlan plan, Consumer<Runnable> onPublicationGuard) {
    private static final Consumer<Runnable> NO_GUARD = ignored -> { };

    public SnapshotRequest(ExportPlan plan) {
        this(plan, NO_GUARD);
    }

    public SnapshotRequest {
        Objects.requireNonNull(plan, "plan");
        Objects.requireNonNull(onPublicationGuard, "onPublicationGuard");
    }
}
