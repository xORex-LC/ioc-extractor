package com.iocextractor.platform.time;

import java.io.IOException;
import java.util.Optional;
import java.util.UUID;

/**
 * Dedicated single-writer storage for an opaque, versioned Trusted Time record.
 * Implementations own exclusion and storage durability. The clock owns this resource after
 * successful construction. Calls are serialized and never made by observation readers.
 */
public interface CheckpointStore extends AutoCloseable {
    /** Largest checkpoint payload supported by the clock. */
    int MAX_BYTES = 4096;

    /**
     * Reads the current complete record or reports an empty store.
     *
     * @return the complete stored record, if present
     * @throws IOException if the current record cannot be read safely
     */
    Optional<byte[]> load() throws IOException;

    /**
     * Atomically publishes a complete record. An error after publication is permitted if
     * durability cannot be confirmed. Implementations must never expose partial records.
     *
     * @param contents complete record of at most {@link #MAX_BYTES} bytes
     * @throws IOException if publication or durability fails
     */
    void save(byte[] contents) throws IOException;

    /**
     * Atomically publishes a record together with its proof identity when the store supports
     * independent transaction admission. A revoked record carries no usable proof.
     *
     * @param contents complete opaque record
     * @param usableProof identity to persist with the record, empty on revocation
     * @throws IOException if publication or durability fails
     */
    default void save(byte[] contents, Optional<UUID> usableProof) throws IOException {
        save(contents);
    }

    /** Releases any lock and resources owned by the store. */
    @Override
    void close() throws IOException;
}
