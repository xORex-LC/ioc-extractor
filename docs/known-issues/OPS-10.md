---
id: OPS-10
status: open
type: bug
area: import
owner: JDBC status/bootstrap health
github:
  publication: exclude
  management: managed
---
# Import status fails on a NULL retry deadline

[Русская версия](ru/OPS-10.md) · [Catalog](../KNOWN-ISSUES.md#ops-10)

## Problem

The import status command can fail when no retry deadline is set.

## Impact

The status and health views may fail. This does not establish that the canonical transaction failed.

## Reproduction

Inspect import status after replay into SNAPSHOT_PINNED with a NULL retry deadline.

## Completion criteria

Verify the CLI and health read an empty queue and nonterminal work with and without a retry deadline.

## History

**Release disposition, 2026-11-17:** the maintainer deferred remediation beyond
0.3.0. The defect remains open; its impact and completion criteria below apply.

**Open · owner: JDBC status/bootstrap health.** `JdbcImportStatusReader` reads SQL
NULL with `getObject("next_attempt_at_ms", Long.class)`, which the selected SQLite
driver rejects. A real CLI reproduction after replay into `SNAPSHOT_PINNED` failed
with `Bad value for type Long`. `DataframeImportHealthIndicator` shares this reader;
this status failure does not establish that canonical commit failed.

Close with a nullable read and regressions for empty queue, NULL/non-NULL head
and actual CLI/health on nonterminal work. Do not patch database timestamps to
hide the error. See [reader](../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java)
and [import operations](../guides/dataframe-import.md).
