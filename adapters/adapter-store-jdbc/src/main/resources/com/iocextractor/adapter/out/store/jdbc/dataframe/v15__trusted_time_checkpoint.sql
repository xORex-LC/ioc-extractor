CREATE TABLE canonical_time_checkpoint (
    singleton_id INTEGER PRIMARY KEY CHECK (singleton_id = 1),
    checkpoint BLOB NOT NULL CHECK (length(checkpoint) BETWEEN 1 AND 4096),
    usable_proof TEXT CHECK (usable_proof IS NULL OR length(usable_proof) = 36)
);
