---
id: OUT-1
status: deferred
type: technical-debt
area: export
owner: Processing/domain
github:
  publication: exclude
  management: managed
---
# Enrichment providers

[Русская версия](ru/OUT-1.md) · [Catalog](../KNOWN-ISSUES.md#out-1)

## Problem

no general enrichment providers; shipped reputation metadata defaults are NULL, but constants/import can populate configured fields

## Completion criteria

Consumer enrichment contract; public first/last-seen timestamps must not be confused with internal lifecycle validity

## Ownership and references

Processing/domain; [CSV contract](../dev/csv-output-format.md)
