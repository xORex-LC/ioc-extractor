---
id: OBS-4
status: deferred
type: technical-debt
area: processing
owner: Diagnostics/application
github:
  publication: exclude
  management: managed
---
# Durable diagnostic records

[Русская версия](ru/OBS-4.md) · [Catalog](../KNOWN-ISSUES.md#obs-4)

## Problem

durable diagnostic occurrence/report/quarantine contract, beyond synchronous best-effort delivery

## Completion criteria

Real audit/reprocess need; define identity, retention and whether report failure affects processing; do not derive durable IDs from MDC

## Ownership and references

Diagnostics/application; [observability](../dev/observability.md)
