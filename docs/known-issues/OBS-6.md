---
id: OBS-6
status: deferred
type: technical-debt
area: processing
owner: Logging/service integration
github:
  publication: exclude
  management: managed
---
# Invalid logging field types

[Русская версия](ru/OBS-6.md) · [Catalog](../KNOWN-ISSUES.md#obs-6)

## Problem

invalid field type intentionally throws before log-level checking; fault-tolerant logging policy is undecided

## Completion criteria

A service needs isolation; define visible bounded failure without recursion/value disclosure. Strict current behavior is a supported contract

## Ownership and references

Logging/service integration; [LogEvent tests](../../platform/platform-logging-slf4j/src/test/java/com/iocextractor/platform/logging/LogEventTest.java)
