ALTER TABLE confirmation_receipt_artifact
ADD COLUMN row_selection TEXT NOT NULL DEFAULT 'UNIQUE_KEYS'
    CHECK (row_selection IN ('UNIQUE_KEYS', 'RETAINED_OBSERVATIONS'));
