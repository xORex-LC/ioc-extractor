ALTER TABLE document_admission ADD COLUMN parser_attempt TEXT NOT NULL DEFAULT 'UNKNOWN'
    CHECK (parser_attempt IN ('UNKNOWN', 'NOT_STARTED', 'INITIAL_STARTED', 'RETRY_READY', 'RETRY_STARTED'));
ALTER TABLE document_admission ADD COLUMN parser_attempt_at_ms INTEGER NOT NULL DEFAULT 0;
ALTER TABLE document_admission ADD COLUMN rejection_budget TEXT;
