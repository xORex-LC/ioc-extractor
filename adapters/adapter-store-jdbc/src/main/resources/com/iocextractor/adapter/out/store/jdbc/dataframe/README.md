# SQLite dataframe migrations

Canonical dataframe format resources. These tables own business/identity, lifecycle, receipt, registration, projection and export-slot facts.

## Catalog and contents

The owning [DataframeFormatMigrations](../../../../../../../../java/com/iocextractor/adapter/out/store/jdbc/DataframeFormatMigrations.java) explicitly loads these
classpath resources as UTF-8; the directory is not scanned automatically. The
current catalog ends at version 15. A new file requires a matching catalog entry.

| Resource | Purpose |
|---|---|
| [v1__dataframe_format.sql](v1__dataframe_format.sql) | Initial format marker; dataframe_schema_format is historical base-layout metadata |
| [v2__artifact_identity.sql](v2__artifact_identity.sql) | Artifact identity hash/epoch guard |
| [v3__artifact_revision.sql](v3__artifact_revision.sql) | Artifact revision/change-time metadata |
| [v4__canonical_lifecycle_foundation.sql](v4__canonical_lifecycle_foundation.sql) | Lifecycle control/activation, allocators, projection work, observations and complete-receipt foundation |
| [v5__stable_reusable_export_slots.sql](v5__stable_reusable_export_slots.sql) | Profile/artifact lifecycle-slot assignments, free slots and namespace state |
| [v6__bounded_lifecycle_reconciliation_state.sql](v6__bounded_lifecycle_reconciliation_state.sql) | Constant-cardinality lifecycle reconciliation checkpoint, seeded from earlier cycles |
| [v7__canonical_match_aliases.sql](v7__canonical_match_aliases.sql) | Versioned record/match definitions and indexed complete-key lifecycle aliases |
| [v8__coalesced_export_slot_ranges.sql](v8__coalesced_export_slot_ranges.sql) | Convert individual free slots to coalesced ranges and remove the old free-slot table |
| [v9__managed_import_commit.sql](v9__managed_import_commit.sql) | Canonical import commit, artifact evidence, row rejections and slot resolutions |
| [v10__registered_observation_order.sql](v10__registered_observation_order.sql) | Dataframe namespace/order authority and lifecycle/compatibility ordered-field origins |
| [v11__ordered_field_provenance.sql](v11__ordered_field_provenance.sql) | Receipt payload version/field positions, mutation counters and archived ordered origins |
| [v12__accepted_import_warnings.sql](v12__accepted_import_warnings.sql) | Accepted import row-warning evidence |
| [v13__document_commit_proof.sql](v13__document_commit_proof.sql) | Managed document plan identity on canonical observations and pins on reused receipts |
| [v14__retained_confirmation_rows.sql](v14__retained_confirmation_rows.sql) | Persist receipt row selection and rebuild typed receipt tables around ordered occurrences |
| [v15__trusted_time_checkpoint.sql](v15__trusted_time_checkpoint.sql) | Atomic canonical clock checkpoint and usable proof identity |

Per-artifact business, provenance, lifecycle/history and typed receipt-row tables
are additionally planned from configuration by `DataframeSchemaReconciler` and
`LifecycleArtifactSchemaPlanner`; these SQL files are not the complete configured
schema. The historical `dataframe-v1` marker is not the current user_version.
Service delivery counters/checkpoints cannot replace `import_commit` authority.

## Execution and failure boundaries

[SqliteUserVersionSchemaMigrator](../../../../../../../../java/com/iocextractor/adapter/out/store/jdbc/SqliteUserVersionSchemaMigrator.java)
requires contiguous versions from one, skips applied versions and refuses a
database newer than its target. Each version commits its SQL, catalog-dependent
step and user_version together. The two database roles and separate versions
have independent transactions. SQL, unchecked exceptions and Error exits
before commit roll back before auto-commit is restored. Applied diagnostics
run after commit.

Scripts use a simple semicolon splitter after line-comment removal. Do not add
trigger/BEGIN-END blocks or semicolons inside literals without replacing that
parser and its tests. Applied SQL is upgrade history: append a migration rather
than editing an old script to repair an existing database. The migrator stores
user_version, not historical script checksums; it cannot detect such edits.
Never lower user_version to force an incompatible binary to open a database.

The [migration suite](../../../../../../../../../test/java/com/iocextractor/adapter/out/store/jdbc/SqliteUserVersionSchemaMigratorIT.java)
checks ordered application, current-version skip, supported upgrade preservation,
SQL rollback and downgrade refusal. The dataframe v14 upgrade suite also
checks unchecked and Error rollback while rebuilding receipt tables. See [the other database family](../service/README.md), the
[production package](../../../../../../../../java/com/iocextractor/adapter/out/store/jdbc/README.md) and
[storage capability](../../../../../../../../../../../../docs/dev/storage.md) for ownership/recovery.
