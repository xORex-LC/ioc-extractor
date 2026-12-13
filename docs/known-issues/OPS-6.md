---
id: OPS-6
status: deferred
type: technical-debt
area: sync
owner: SMB/concurrency
github:
  publication: exclude
  management: managed
---
# Parallel fetch within an endpoint

[Русская версия](ru/OPS-6.md) · [Catalog](../KNOWN-ISSUES.md#ops-6)

## Problem

fetch is serial within an endpoint; cross-endpoint execution exists

## Completion criteria

Measured one-share batch SLO bottleneck; bounded sessions/admission/health and first address OPS-12. Parallel safety is not blanket-proven

## Ownership and references

SMB/concurrency; [sync](../dev/sync.md)
