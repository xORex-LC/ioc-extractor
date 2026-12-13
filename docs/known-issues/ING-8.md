---
id: ING-8
status: deferred
type: technical-debt
area: ingestion
owner: Application/web
github:
  publication: exclude
  management: managed
---
# HTTP entry point

[Русская версия](ru/ING-8.md) · [Catalog](../KNOWN-ISSUES.md#ing-8)

## Problem

HTTP use-case driving adapter; loopback actuator is not REST ingest/TAXII/BFF

## Completion criteria

A real API consumer; separate adapter, request correlation and authenticated non-loopback health/details

## Ownership and references

Application/web; [architecture](../ARCHITECTURE.md)
