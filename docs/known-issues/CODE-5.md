---
id: CODE-5
status: deferred
type: technical-debt
area: processing
owner: Java/build
github:
  publication: exclude
  management: managed
---
# Nullness contracts

[Русская версия](ru/CODE-5.md) · [Catalog](../KNOWN-ISSUES.md#code-5)

## Problem

no uniform explicit nullness contract/build analyzer; JDT automatic annotations differ by module classpath

## Completion criteria

Adopt one incremental contract/analyzer with explicit boundary nullability; preserve useful existing IDE diagnostics

## Ownership and references

Java/build; [JDT preferences](../../tools/eclipse-jdt.prefs)
