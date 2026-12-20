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
# Import status and health fail when the head delivery has no retry deadline

[Русская версия](ru/OPS-10.md) · [Catalog](../KNOWN-ISSUES.md#ops-10)

## Problem

With managed dataframe import enabled, the first nonterminal delivery may
have no scheduled retry. Both `ioc import status` and the Actuator import
health indicator fail when they read that delivery.

## Impact

The CLI exits with code 1 without a queue summary. Both
`/actuator/health/dataframeImport` and `/actuator/health` return HTTP 500
even while the ping component reports UP. This loss of visibility leaves
the processing outcome and the canonical commit unconfirmed.

## Reproduction

On a synthetic SQLite service ledger, observe a stable queue whose first
nonterminal delivery is newly reserved (`DETECTED`) or pinned after replay
(`SNAPSHOT_PINNED`), with no retry scheduled. Query the CLI and both local
health endpoints before the next processing step. Compare with an empty
queue and a head with a scheduled retry. Leave stored timestamps intact.

## Completion criteria

Verify SD-CSV-04.3 case B-03 with a fixed clock and the same stable SQLite
state for the CLI and Actuator in each case.

- Cover an empty queue, terminal deliveries alone and every valid delivery state.
  Exclude terminal deliveries from counts and head selection. Match the sum
  of CLI counts and the indicator total to the nonterminal count. Compare
  head details with the first nonterminal delivery in sequence order.
- Where valid, omit the delay for an absent deadline, report zero seconds
  for a deadline at or before the observation time and report the remaining
  whole seconds for a future deadline.
- Simulate a read error. Both channels must explicitly distinguish unavailable
  status from an empty queue, processing success and processing failure.
- In every case verify that querying status leaves deliveries unchanged and
  starts no replay or reprocessing.

## History

**2026-12-20.** Local checks reproduced the failure on both a new reservation
and a pinned replay. A scheduled head remained readable with a later delivery
that had no deadline. The observed ledger entries stayed unchanged during
the queries. OPS-10 remains open.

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
