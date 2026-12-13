---
id: CODE-1
status: partial
type: technical-debt
area: processing
owner: Composition root
github:
  publication: exclude
  management: managed
---
# Remaining extraction cleanup

[Русская версия](ru/CODE-1.md) · [Catalog](../KNOWN-ISSUES.md#code-1)

## Problem

convenience constructors were removed; extraction factory/production constructor still have a long dependency list

## Completion criteria

A meaningful cohesive composition boundary, not a parameter bundle merely to reduce argument count

## Ownership and references

Composition root; [modularization](../MODULARIZATION.md)
