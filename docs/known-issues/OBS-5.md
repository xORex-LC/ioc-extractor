---
id: OBS-5
status: deferred
type: technical-debt
area: processing
owner: Observability/consumer
github:
  publication: exclude
  management: managed
---
# Elasticsearch mappings

[Русская версия](ru/OBS-5.md) · [Catalog](../KNOWN-ISSUES.md#obs-5)

## Problem

generated Elasticsearch mappings and rollover/reindex migration

## Completion criteria

First supported ES/data-stream consumer; install mappings from field metadata before indexing; a producer fix cannot repair old mappings

## Ownership and references

Observability/consumer; [logging](../guides/libraries/logging-slf4j.md)
