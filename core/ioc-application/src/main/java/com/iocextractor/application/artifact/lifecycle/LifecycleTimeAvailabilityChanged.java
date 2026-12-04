package com.iocextractor.application.artifact.lifecycle;

import com.iocextractor.platform.events.ControlEvent;
import com.iocextractor.platform.events.ControlEventMetadata;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Lossy scheduling hint. Consumers read current authorization before acting. */
public record LifecycleTimeAvailabilityChanged(ControlEventMetadata metadata) implements ControlEvent {
    public LifecycleTimeAvailabilityChanged {
        Objects.requireNonNull(metadata, "metadata");
    }

    /** Creates a hint with an operational observation time. */
    public static LifecycleTimeAvailabilityChanged observed(Instant observedAt) {
        String id = UUID.randomUUID().toString();
        return new LifecycleTimeAvailabilityChanged(ControlEventMetadata.withoutCausation(
                id, "canonical.time-availability.changed", 1, observedAt, id));
    }
}
