---
id: ING-16
status: partial
type: technical-debt
area: storage
owner: service coordination/canonical clock/operations
github:
  publication: exclude
  management: managed
---
# UTC versus durable high-water discrepancy

[Русская версия](ru/ING-16.md) · [Catalog](../KNOWN-ISSUES.md#ing-16)

## Problem

**Partial · owner: service coordination/canonical clock/operations.** Admission,
import retry, terminalization and retention progress now clamp timestamps to the
stored `updatedAt`; backward UTC no longer breaks those transitions. Canonical
safe-clock checks remain independent and still reject unsafe skew. The cause of
the historical raw-UTC/high-water discrepancy is not established; logs do not
prove a host-clock adjustment. The original 2.061-s failure and later
2.073–2.363-s rejections remain historical failures.

## Completion criteria

Optional Trusted Time now bounds automatic UTC corrections and requires fresh
host evidence after an unclean restart. Qualify the policy under load and on the
target deployment before enabling it. Close the remaining investigation with
clock/progress evidence and disposition.
See [ingestion](../dev/ingestion.md#receipts-and-retry) and
[lifecycle](../dev/canonical-record-lifecycle.md#trusted-time-admission).
