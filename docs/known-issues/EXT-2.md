---
id: EXT-2
status: partial
type: technical-debt
area: processing
owner: Extraction/classification
github:
  publication: exclude
  management: managed
---
# Onion domain recognition

[Русская версия](ru/EXT-2.md) · [Catalog](../KNOWN-ISSUES.md#ext-2)

## Problem

generic domain detection can emit `.onion`; exact v3 56-character base32 boundaries are not enforced

## Completion criteria

Adopt strict onion validation with positive/negative boundaries on both regex engines

## Ownership and references

Extraction/classification; [pattern contract](../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/PatternEngineConfigurationTest.java)
