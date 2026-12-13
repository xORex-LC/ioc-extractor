---
id: SRC-1
status: deferred
type: technical-debt
area: ingestion
owner: Source/packaging
github:
  publication: exclude
  management: managed
---
# Parser dependency scope

[Русская версия](ru/SRC-1.md) · [Catalog](../KNOWN-ISSUES.md#src-1)

## Problem

Tika umbrella parser set exceeds the qualified HTML/PDF/DOCX/XLSX baseline

## Completion criteria

Measured size/security benefit justifies loss of best-effort formats; compare explicit modules and extraction quality

## Ownership and references

Source/packaging; [source reader](../../adapters/adapter-source-tika/src/main/java/com/iocextractor/adapter/out/source/TikaDocumentParser.java)
