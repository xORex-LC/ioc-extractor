---
id: ARCH-2
status: deferred
type: technical-debt
area: processing
owner: Domain/platform
github:
  publication: exclude
  management: managed
---
# Pattern engine port ownership

[Русская версия](ru/ARCH-2.md) · [Catalog](../KNOWN-ISSUES.md#arch-2)

## Problem

`PatternEngine` remains an inward domain port, not a shared platform regex API

## Completion criteria

A genuinely generic external consumer; keep framework dependencies outward

## Ownership and references

Domain/platform; [architecture](../ARCHITECTURE.md)
