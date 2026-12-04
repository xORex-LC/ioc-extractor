package com.iocextractor.bootstrap;

import com.iocextractor.adapter.out.store.jdbc.JdbcLifecycleClock;
import com.iocextractor.application.artifact.lifecycle.LifecycleTimeAvailabilityChanged;
import com.iocextractor.platform.events.ControlEventPublisher;
import org.springframework.context.SmartLifecycle;

import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/** Observes the installed time state outside writer admission and emits only scheduling changes. */
final class LifecycleTimeSignal implements SmartLifecycle {
    private final TrustedTimeRuntime time;
    private final JdbcLifecycleClock lifecycle;
    private final ControlEventPublisher publisher;
    private final Clock wall;
    private Optional<UUID> previous = Optional.empty();
    private final PeriodicDaemonCycle cycle = new PeriodicDaemonCycle("ioc-time-signal", Duration.ofSeconds(1), this::check);

    LifecycleTimeSignal(TrustedTimeRuntime time, JdbcLifecycleClock lifecycle,
                        ControlEventPublisher publisher, Clock wall) {
        this.time = time;
        this.lifecycle = lifecycle;
        this.publisher = publisher;
        this.wall = wall;
    }

    @Override
    public void start() {
        cycle.start();
    }

    private void check() {
        try {
            var installed = time.observe();
            Optional<UUID> current = installed.filter(value -> lifecycle.conservativeNow().isPresent())
                    .map(value -> value.proof());
            if (!previous.equals(current)) {
                previous = current;
                publisher.publish(LifecycleTimeAvailabilityChanged.observed(wall.instant()));
            }
        } catch (RuntimeException unavailable) {
            // Notification is best effort. Each consumer has a periodic correctness path.
            previous = Optional.empty();
        }
    }

    @Override
    public void stop() {
        cycle.stop();
    }

    @Override
    public boolean isRunning() {
        return cycle.isRunning();
    }
}
