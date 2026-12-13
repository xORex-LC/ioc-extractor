---
id: OPS-15
status: closed
type: technical-debt
area: storage
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Schema migration rollback

[Русская версия](ru/OPS-15.md) · [Catalog](../KNOWN-ISSUES.md#ops-15)

## Verification evidence

The migrator rolls back DDL and schema version on SQL and unchecked failures, including `Error`, before restoring auto-commit. Success diagnostics follow commit. This fixes the partial-DDL incident observed on 2026-11-12. [Migration regression](../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/DataframeSchemaReconcilerIT.java)

## History

`closed` for versioned migrations
