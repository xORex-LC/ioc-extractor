package com.iocextractor.platform.time;

import java.io.IOException;
import java.net.InetAddress;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * An explicitly started, single-round NTP poller with bounded probing and retry.
 * Close this resource before closing its clock. A caller not starting a poller
 * performs no NTP or DNS activity.
 */
public final class NtpSynchronizer implements AutoCloseable {
    private final TrustedTime time;
    private final ElapsedClock elapsed;
    private final NtpConfiguration configuration;
    private final NtpClient client;
    private final ScheduledExecutorService executor;
    private long backoff;
    private volatile boolean closed;

    private NtpSynchronizer(TrustedTime time, NtpConfiguration configuration) {
        this.time = Objects.requireNonNull(time, "time");
        elapsed = time.elapsedClock();
        this.configuration = Objects.requireNonNull(configuration, "configuration");
        client = new NtpClient(elapsed, configuration);
        executor = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform()
                .name("trusted-time-ntp").daemon(true).factory());
        backoff = configuration.refreshInterval().toNanos();
    }

    /**
     * Starts polling approved endpoints using the target clock's elapsed scale.
     *
     * @param time clock receiving validated NTP evidence
     * @param configuration endpoint and budget policy
     * @return owned synchronizer
     */
    public static NtpSynchronizer start(TrustedTime time, NtpConfiguration configuration) {
        var synchronizer = new NtpSynchronizer(time, configuration);
        synchronizer.executor.execute(synchronizer::poll);
        return synchronizer;
    }

    private void poll() {
        boolean success = synchronize();
        if (!success) {
            time.sourceUnavailable();
        }
        schedule(success);
    }

    private boolean synchronize() {
        try {
            var evidence = collect();
            return !closed && evidence.isPresent() && time.confirm(evidence.orElseThrow());
        } catch (IOException | IllegalArgumentException | IllegalStateException failure) {
            return false;
        }
    }

    private Optional<TimeEvidence> collect() {
        long deadline = System.nanoTime() + configuration.cycleTimeout().toNanos();
        var groups = new HashSet<String>();
        var peers = new HashSet<InetAddress>();
        var evidence = new ArrayList<TimeEvidence>();
        for (var endpoint : configuration.endpoints()) {
            if (closed || Thread.currentThread().isInterrupted() || deadline - System.nanoTime() <= 0) {
                return Optional.empty();
            }
            if (!groups.contains(endpoint.sourceGroup())) {
                probe(deadline, endpoint).filter(sample -> peers.add(sample.address())).ifPresent(sample -> {
                    groups.add(endpoint.sourceGroup());
                    evidence.add(sample.evidence());
                });
            }
        }
        if (evidence.size() < configuration.quorum() || deadline - System.nanoTime() <= 0) {
            return Optional.empty();
        }
        return agree(evidence);
    }

    private Optional<NtpClient.Sample> probe(long deadline, NtpConfiguration.Endpoint endpoint) {
        try {
            long until = System.nanoTime() + Math.min(NtpClient.remaining(deadline),
                    configuration.probeTimeout().toNanos());
            return Optional.of(client.probe(endpoint, until));
        } catch (IOException invalidPeer) {
            return Optional.empty();
        }
    }

    static Optional<TimeEvidence> agree(List<TimeEvidence> evidence) {
        long tick = evidence.stream().mapToLong(TimeEvidence::tickNanos).min().orElseThrow();
        Instant latestLower = Instant.MIN;
        Instant earliestUpper = Instant.MAX;
        Instant lower = Instant.MAX;
        Instant upper = Instant.MIN;
        var basis = evidence.getFirst().basis();
        for (TimeEvidence sample : evidence) {
            if (!basis.equals(sample.basis())) {
                return Optional.empty();
            }
            long age = sample.tickNanos() - tick;
            long error = TimeAnchor.uncertainty(age, 100_000);
            Instant start = sample.earliest().minusNanos(age).minusNanos(error);
            Instant end = sample.latest().minusNanos(age).plusNanos(error);
            latestLower = latestLower.isAfter(start) ? latestLower : start;
            earliestUpper = earliestUpper.isBefore(end) ? earliestUpper : end;
            lower = lower.isBefore(start) ? lower : start;
            upper = upper.isAfter(end) ? upper : end;
        }
        if (latestLower.isAfter(earliestUpper)) {
            return Optional.empty();
        }
        return Optional.of(new TimeEvidence(basis, tick, lower, upper,
                evidence.size() == 1 ? evidence.getFirst().source() : "ntp-quorum"));
    }

    private void schedule(boolean success) {
        if (closed) {
            return;
        }
        long initial = configuration.refreshInterval().toNanos();
        long delay = success ? initial : backoff;
        backoff = success ? initial : Math.min(backoff * 2, configuration.maxBackoff().toNanos());
        try {
            executor.schedule(this::poll, delay, TimeUnit.NANOSECONDS);
        } catch (RejectedExecutionException stopped) {
            if (!closed) {
                throw stopped;
            }
        }
    }

    /**
     * Closes the active UDP socket and cancels polling. Waits for up to five seconds
     * for the polling worker. A dependency that cannot stop within that budget is reported.
     *
     * @throws IllegalStateException if the worker has not stopped or the join is interrupted
     */
    @Override
    public void close() {
        closed = true;
        client.close();
        executor.shutdownNow();
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("NTP worker did not stop");
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted waiting for NTP worker", interrupted);
        }
    }
}
