---
id: ING-7
status: deferred
type: technical-debt
area: storage
owner: Storage/projection
github:
  publication: exclude
  management: managed
---
# Incremental projection refresh

[Русская версия](ru/ING-7.md) · [Catalog](../KNOWN-ISSUES.md#ing-7)

## Problem

eligible mutable projection refresh still reads and rewrites the full active artifact, O(N); immutable export has independent cadence

## Completion criteria

Measured projection cost warrants incremental/cache or generation policy; preserve snapshot/expiry/recovery consistency

## Ownership and references

Storage/projection; [export](../dev/artifact-export.md)
