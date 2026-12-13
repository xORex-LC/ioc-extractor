---
id: TOOL-1
status: deferred
type: technical-debt
area: ci
owner: Build
github:
  publication: exclude
  management: managed
---
# Affected test selection

[Русская версия](ru/TOOL-1.md) · [Catalog](../KNOWN-ISSUES.md#tool-1)

## Problem

safe affected-test accelerator; existing taxonomy/module targets already work

## Completion criteria

Measured local-cycle cost; include staged/unstaged/untracked paths and upstream/downstream closure, fall back to full gate for unknown/shared changes

## Ownership and references

Build; [testing](../TESTING.md)
