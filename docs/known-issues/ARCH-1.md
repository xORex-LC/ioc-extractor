---
id: ARCH-1
status: deferred
type: technical-debt
area: processing
owner: Architecture/platform
github:
  publication: exclude
  management: managed
---
# Platform module granularity

[Русская версия](ru/ARCH-1.md) · [Catalog](../KNOWN-ISSUES.md#arch-1)

## Problem

review platform module granularity only if dependency/release overhead is demonstrated; a tiny module is not a violation

## Completion criteria

Measured maintenance cost and boundary-preserving design; do not merge independent integration families merely by line count

## Ownership and references

Architecture/platform; [module map](../MODULARIZATION.md)
