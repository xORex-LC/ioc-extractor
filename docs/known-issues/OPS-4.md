---
id: OPS-4
status: deferred
type: technical-debt
area: sync
owner: Sync/events
github:
  publication: exclude
  management: managed
---
# Durable event delivery

[Русская версия](ru/OPS-4.md) · [Catalog](../KNOWN-ISSUES.md#ops-4)

## Problem

baseline event/reconcile/keyed coordination exists; durable outbox/broker and high/low-water hysteresis do not

## Completion criteria

Real interprocess delivery or measured pressure requiring hysteresis; events remain hints, ledgers/reconcile authority

## Ownership and references

Sync/events; [coordination](../dev/event-coordination.md)
