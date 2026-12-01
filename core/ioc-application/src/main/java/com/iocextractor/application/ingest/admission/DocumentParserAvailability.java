package com.iocextractor.application.ingest.admission;

import com.iocextractor.diagnostics.DiagnosticException;
import com.iocextractor.diagnostics.codes.SourceDiagnosticCodes;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Shared document-parser admission state. Consumers may read it without running a probe. */
public final class DocumentParserAvailability {
    public enum State { AVAILABLE, CHECKING, UNAVAILABLE, CAPACITY_PAUSED }

    public record Snapshot(State state, Instant changedAt, Instant lastSuccessfulProbe) {
        public boolean available() { return state == State.AVAILABLE; }
    }

    private final Clock clock;
    private final Predicate<ProbeFormat> probe;
    private final Consumer<Snapshot> publisher;
    private final Duration retryInterval;
    private final LinkedHashSet<ProbeFormat> pending = new LinkedHashSet<>();
    private final EnumMap<ProbeFormat, Instant> successes = new EnumMap<>(ProbeFormat.class);
    private volatile Snapshot current;
    private Instant nextProbe = Instant.EPOCH;
    private boolean probing;

    public DocumentParserAvailability(Clock clock, BooleanSupplier probe, Duration retryInterval) {
        this(clock, ignored -> probe.getAsBoolean(), retryInterval, snapshot -> { }, false);
    }

    public DocumentParserAvailability(Clock clock, Predicate<ProbeFormat> probe, Duration retryInterval,
            Consumer<Snapshot> publisher, boolean initialCheck) {
        this.publisher = Objects.requireNonNull(publisher, "publisher");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.probe = Objects.requireNonNull(probe, "probe");
        this.retryInterval = Objects.requireNonNull(retryInterval, "retryInterval");
        if (initialCheck) { pending.add(ProbeFormat.HTML); }
        current = new Snapshot(initialCheck ? State.CHECKING : State.AVAILABLE, clock.instant(), null);
    }

    public Snapshot snapshot() { return current; }

    public synchronized Instant lastSuccessfulProbe(ProbeFormat family) {
        return successes.get(family);
    }

    /** Establishes the owner's initial snapshot before daemon intake. */
    public synchronized void announce() { publisher.accept(current); }

    /** Coalesces simultaneous checks of the same fixed probe format. */
    public synchronized void requestCheck(ProbeFormat family) {
        pending.add(family);
        if (current.available()) {
            current = new Snapshot(State.CHECKING, clock.instant(), current.lastSuccessfulProbe());
            announce();
        }
    }

    /** Runs one due check. The process probe owns its resource limits. */
    public void check() {
        ProbeFormat family = beginCheck();
        if (family == null) { return; }
        State result = State.UNAVAILABLE;
        Instant started = clock.instant();
        try {
            if (probe.test(family)) { result = State.AVAILABLE; }
        } catch (DiagnosticException failure) {
            if (failure.diagnostic().code() == SourceDiagnosticCodes.PARSER_CAPACITY) { result = State.CAPACITY_PAUSED; }
            else { throw failure; }
        } finally {
            finishCheck(family, result, started);
        }
    }

    private synchronized ProbeFormat beginCheck() {
        if (probing || pending.isEmpty() || clock.instant().isBefore(nextProbe)) { return null; }
        probing = true;
        return pending.iterator().next();
    }

    private synchronized void finishCheck(ProbeFormat family, State result, Instant started) {
        Instant now = clock.instant();
        boolean success = result == State.AVAILABLE;
        if (success) {
            pending.remove(family);
            successes.put(family, started);
        }
        State state = success && !pending.isEmpty() ? State.CHECKING : result;
        Instant changed = state == current.state() ? current.changedAt() : now;
        current = new Snapshot(state, changed, success ? started : current.lastSuccessfulProbe());
        nextProbe = success ? Instant.EPOCH : now.plus(retryInterval);
        probing = false;
        announce();
    }
}
