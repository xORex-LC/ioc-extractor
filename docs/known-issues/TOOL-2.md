---
id: TOOL-2
status: deferred
type: technical-debt
area: ci
owner: Build/style
github:
  publication: exclude
  management: managed
---
# Java formatting

[Русская версия](ru/TOOL-2.md) · [Catalog](../KNOWN-ISSUES.md#tool-2)

## Problem

deterministic Java formatter/fmt-check absent; SpotBugs/CPD/PMD gates already exist separately

## Completion criteria

Dedicated mechanical-change slice after formatter/diff review; introduce check only after clean baseline

## Ownership and references

Build/style; [build quality](../dev/build-quality.md)
