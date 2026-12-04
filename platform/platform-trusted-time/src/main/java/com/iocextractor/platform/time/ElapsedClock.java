package com.iocextractor.platform.time;

/** An elapsed-time scale with an identity that can be compared on recovery. */
public interface ElapsedClock {
    /**
     * Returns the stable identity of this scale. Equal identities assert comparable readings,
     * including across instances. Use a unique process identity for JVM-only counters.
     *
     * @return the continuity identity
     */
    String basis();

    /**
     * Returns elapsed nanoseconds on this scale. Values must be nonnegative and nondecreasing.
     * Implementations must support concurrent reads without network or storage calls.
     *
     * @return the elapsed reading in nanoseconds
     */
    long readNanos();
}
