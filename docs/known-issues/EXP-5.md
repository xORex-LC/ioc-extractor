---
id: EXP-5
status: deferred
type: technical-debt
area: export
owner: Export
github:
  publication: exclude
  management: managed
---
# Incremental export modes

[Русская версия](ru/EXP-5.md) · [Catalog](../KNOWN-ISSUES.md#exp-5)

## Problem

immutable export only executes `complete`; append/update modes require more than vocabulary

## Completion criteria

Durable watermark and explicit consumer contract; unsupported mode must fail before I/O

## Ownership and references

Export; [artifact export](../dev/artifact-export.md)
