package com.iocextractor.platform.time;

import com.iocextractor.platform.time.TimeObservation.Issue;
import com.iocextractor.platform.time.TimeObservation.Trust;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * An explicitly controlled UTC estimate based on external evidence and an elapsed clock.
 * Readers serialize only with calculations and publication of in-memory state.
 * Evidence updates, checkpoint I/O and close are serialized separately.
 */
public final class TrustedTime implements AutoCloseable {
    private final ElapsedClock elapsed;
    private final Clock wall;
    private final TimePolicy policy;
    private final CheckpointStore store;
    private final String basis;
    private final Object observations = new Object();
    private final Optional<Provisional> provisional;
    private TimeAnchor anchor;
    private Instant floor;
    private long lastTick;
    private boolean continuityFailed;
    private Issue issue = Issue.NO_EVIDENCE;

    /**
     * Opens a clock and takes ownership of the store when construction succeeds.
     * An unreadable or incompatible checkpoint leaves the clock unconfirmed.
     *
     * @param elapsed trusted elapsed-time provider for the current process
     * @param wall clock used for diagnostics and optional provisional initialization
     * @param policy accuracy and age policy
     * @param store dedicated single-writer checkpoint store
     * @param allowProvisional whether to project an initial, unverified estimate from wall UTC
     */
    public TrustedTime(ElapsedClock elapsed, Clock wall, TimePolicy policy,
                       CheckpointStore store, boolean allowProvisional) {
        this.elapsed = Objects.requireNonNull(elapsed, "elapsed");
        this.wall = Objects.requireNonNull(wall, "wall");
        this.policy = Objects.requireNonNull(policy, "policy");
        this.store = Objects.requireNonNull(store, "store");
        basis = elapsed.basis();
        TimeEvidence.requireLabel(basis);
        lastTick = elapsed.readNanos();
        if (lastTick < 0) {
            throw new IllegalArgumentException("Invalid elapsed clock reading");
        }
        provisional = allowProvisional
                ? Optional.of(new Provisional(lastTick, wall.instant(), UUID.randomUUID())) : Optional.empty();
        restore();
    }

    private void restore() {
        try {
            var bytes = store.load();
            if (bytes.isPresent()) {
                var saved = CheckpointCodec.decode(bytes.orElseThrow());
                if (saved.evidence().basis().equals(basis) && saved.age(lastTick) >= 0) {
                    anchor = saved;
                    issue = saved.revoked() ? Issue.CORRECTION_REQUIRED : Issue.NONE;
                } else {
                    issue = Issue.CONTINUITY_LOST;
                }
            }
        } catch (IOException failure) {
            issue = Issue.CHECKPOINT_READ_FAILED;
        }
    }

    /** Returns one consistent observation with no network or checkpoint work. */
    public TimeObservation observe() {
        synchronized (observations) {
            return observe(false);
        }
    }

    /** Returns an observation with wall-clock offset, without advancing the observation floor. */
    public TimeObservation inspect() {
        synchronized (observations) {
            var result = observe(true);
            return result.estimate().map(estimate -> withWallOffset(result, estimate)).orElse(result);
        }
    }

    /**
     * Checks and stores new evidence without stepping a confirmed timeline.
     * A material disagreement suspends the timeline until an explicit rebase.
     * Repeating the exact accepted evidence preserves its original age, proof
     * and status without writing another checkpoint. Observe the clock to
     * determine whether that anchor still permits an operation.
     *
     * @return whether the evidence is now the clock's accepted anchor
     * @throws IOException if a checkpoint cannot be made durable
     */
    public synchronized boolean confirm(TimeEvidence evidence) throws IOException {
        return update(evidence, false);
    }

    /**
     * Explicitly replaces the timeline with a new one backed by independently validated evidence.
     * Strict consumers must treat the new timeline as a discontinuity.
     *
     * @return whether the new timeline was admitted
     * @throws IOException if the checkpoint could not be made durable
     */
    public synchronized boolean rebase(TimeEvidence evidence) throws IOException {
        return update(evidence, true);
    }

    private boolean update(TimeEvidence evidence, boolean rebase) throws IOException {
        Objects.requireNonNull(evidence, "evidence");
        TimeAnchor next;
        TimeAnchor revocation = null;
        synchronized (observations) {
            long tick = readTick();
            if (canReuseAnchor(evidence, tick, rebase)) {
                return true;
            }
            if (!eligible(evidence, tick, rebase)) {
                return false;
            }
            next = nextAnchor(evidence, tick, rebase);
            if (next.revoked()) {
                anchor = next;
                issue = Issue.CORRECTION_REQUIRED;
            } else if (rebase && anchor != null && !anchor.revoked()) {
                revocation = anchor.revoke();
                anchor = revocation;
                issue = Issue.CORRECTION_REQUIRED;
            }
        }
        if (revocation != null) {
            store(revocation);
        }
        store(next);
        synchronized (observations) {
            if (continuityFailed) {
                return false;
            }
            if (anchor == null || !next.timeline().equals(anchor.timeline())) {
                floor = null;
            }
            anchor = next;
            issue = next.revoked() ? Issue.CORRECTION_REQUIRED : Issue.NONE;
            return !next.revoked();
        }
    }

    /** Checks whether the installed confirmation can be replayed without a write. Caller holds observations. */
    private boolean canReuseAnchor(TimeEvidence evidence, long tick, boolean rebase) {
        return !rebase && tick >= 0 && anchor != null && !anchor.revoked() && anchor.evidence().equals(evidence);
    }

    private boolean eligible(TimeEvidence evidence, long tick, boolean rebase) {
        if (tick < 0 || !basis.equals(evidence.basis()) || evidence.tickNanos() > tick
                || tick - evidence.tickNanos() > policy.freshFor().toNanos()) {
            return false;
        }
        long evidenceAge = tick - evidence.tickNanos();
        Duration radius = Duration.between(evidence.earliest(), evidence.latest()).dividedBy(2)
                .plusNanos(TimeAnchor.uncertainty(evidenceAge, policy.driftPpm()));
        if (radius.compareTo(policy.maximumUncertainty()) > 0) {
            return false;
        }
        return anchor == null || (evidence.tickNanos() > anchor.evidence().tickNanos()
                && (rebase || !anchor.revoked()));
    }

    private TimeAnchor nextAnchor(TimeEvidence evidence, long tick, boolean rebase) {
        Instant midpoint = evidence.earliest().plus(Duration.between(evidence.earliest(), evidence.latest()).dividedBy(2));
        if (anchor == null || rebase) {
            return new TimeAnchor(evidence, midpoint, UUID.randomUUID(), UUID.randomUUID(), policy, false);
        }
        long age = tick - evidence.tickNanos();
        Instant prior = atLeastFloor(anchor.project(tick, anchor.policy()).estimate()).minusNanos(age);
        boolean requiresRebase = Duration.between(midpoint, prior).abs().compareTo(policy.maximumCorrection()) > 0;
        if (requiresRebase) {
            return anchor.revoke();
        }
        return new TimeAnchor(evidence, prior, anchor.timeline(), UUID.randomUUID(), policy, false);
    }

    private void store(TimeAnchor next) throws IOException {
        try {
            store.save(CheckpointCodec.encode(next), next.revoked() ? Optional.empty() : Optional.of(next.proof()));
        } catch (IOException failure) {
            synchronized (observations) {
                issue = Issue.CHECKPOINT_WRITE_FAILED;
            }
            throw failure;
        }
    }

    private long readTick() {
        if (issue == Issue.CLOSED || continuityFailed) {
            return -1;
        }
        try {
            long tick = elapsed.readNanos();
            if (tick >= lastTick) {
                lastTick = tick;
                return tick;
            }
        } catch (IllegalStateException | ArithmeticException unavailable) {
            return loseContinuity();
        }
        return loseContinuity();
    }

    private long loseContinuity() {
        continuityFailed = true;
        issue = Issue.CONTINUITY_LOST;
        return -1;
    }

    private TimeObservation observe(boolean inspection) {
        long previous = lastTick;
        long tick = readTick();
        if (inspection && tick >= 0) {
            lastTick = previous;
        }
        if (tick < 0 || (anchor != null && anchor.revoked())) {
            return unavailable(issue, tick);
        }
        if (anchor == null) {
            return provisional.map(value -> new TimeObservation(Trust.PROVISIONAL,
                    Optional.of(value.utc().plusNanos(tick - value.tick())),
                    Optional.empty(), Optional.empty(), Optional.of(value.timeline()), Optional.empty(),
                    Optional.empty(), issue, Optional.empty(), Optional.empty())).orElseGet(() -> unavailable(issue, tick));
        }
        long age = anchor.age(tick);
        long ageLimit = Math.min(policy.holdoverFor().toNanos(), anchor.policy().holdoverFor().toNanos());
        if (age < 0 || age > ageLimit) {
            return unavailable(Issue.STALE_EVIDENCE, tick);
        }
        TimePolicy errorPolicy = policy.driftPpm() >= anchor.policy().driftPpm() ? policy : anchor.policy();
        var projection = anchor.project(tick, errorPolicy);
        Instant estimate = atLeastFloor(projection.estimate());
        Duration bound = projection.uncertaintyAt(estimate);
        if (bound.compareTo(policy.maximumUncertainty()) > 0
                || bound.compareTo(anchor.policy().maximumUncertainty()) > 0) {
            return unavailable(Issue.STALE_EVIDENCE, tick);
        }
        if (!inspection) {
            floor = estimate;
        }
        Trust trust = age <= Math.min(policy.freshFor().toNanos(), anchor.policy().freshFor().toNanos())
                && issue == Issue.NONE ? Trust.CONFIRMED : Trust.HOLDOVER;
        long evidenceTick = anchor.evidence().tickNanos();
        long maximumTick = evidenceTick + Math.min(ageLimit, Long.MAX_VALUE - evidenceTick);
        var validity = new TimeObservation.ElapsedValidity(basis, tick, maximumTick);
        return new TimeObservation(trust, Optional.of(estimate),
                Optional.of(new TimeObservation.Bounds(projection.lower(), projection.upper())),
                Optional.of(Duration.ofNanos(age)), Optional.of(anchor.timeline()), Optional.of(anchor.proof()),
                Optional.of(anchor.evidence().source()), issue, Optional.empty(), Optional.of(validity));
    }

    private Instant atLeastFloor(Instant estimate) {
        return floor == null || estimate.isAfter(floor) ? estimate : floor;
    }

    private TimeObservation withWallOffset(TimeObservation observation, Instant estimate) {
        Duration offset = Duration.between(estimate, wall.instant());
        Issue reported = observation.issue() == Issue.NONE && offset.abs().compareTo(policy.maximumCorrection()) > 0
                ? Issue.WALL_CLOCK_DIVERGED : observation.issue();
        return new TimeObservation(observation.trust(), observation.estimate(), observation.bounds(),
                observation.age(), observation.timeline(), observation.proof(), observation.source(),
                reported, Optional.of(offset), observation.elapsedValidity());
    }

    private TimeObservation unavailable(Issue cause, long tick) {
        Optional<Duration> age = anchor != null && tick >= anchor.evidence().tickNanos()
                ? Optional.of(Duration.ofNanos(anchor.age(tick))) : Optional.empty();
        var lastAnchor = Optional.ofNullable(anchor);
        return new TimeObservation(Trust.UNAVAILABLE, Optional.empty(), Optional.empty(), age,
                lastAnchor.map(TimeAnchor::timeline), lastAnchor.map(TimeAnchor::proof),
                lastAnchor.map(value -> value.evidence().source()), cause, Optional.empty(), Optional.empty());
    }

    /**
     * Records that the evidence provider could not produce a usable observation.
     * A previously accepted anchor remains available within its holdover limits.
     * The next accepted confirmation clears the source issue.
     */
    public void sourceUnavailable() {
        synchronized (observations) {
            if (issue == Issue.NONE || issue == Issue.NO_EVIDENCE) {
                issue = Issue.SOURCE_UNAVAILABLE;
            }
        }
    }

    /**
     * Returns a Java clock view accepting confirmed and bounded holdover estimates.
     * Reads throw {@link TimeUnavailableException} when no accepted estimate exists.
     */
    public Clock clock(ZoneId zone) {
        return new StrictClock(this, Objects.requireNonNull(zone, "zone"));
    }

    /** Closes the store and makes any view of this clock unavailable. */
    @Override
    public synchronized void close() throws IOException {
        synchronized (observations) {
            if (issue == Issue.CLOSED) {
                return;
            }
            issue = Issue.CLOSED;
        }
        store.close();
    }

    private record Provisional(long tick, Instant utc, UUID timeline) {
    }
}
