---
id: EXP-2
status: deferred
type: technical-debt
area: export
owner: Packaging
github:
  publication: exclude
  management: managed
---
# Debian package lifecycle

[Русская версия](ru/EXP-2.md) · [Catalog](../KNOWN-ISSUES.md#exp-2)

## Problem

no `.deb` lifecycle; shell installer/deployment remain supported

## Completion criteria

Distribution requirement; define upgrade/config/permissions/rollback semantics and package tests

## Ownership and references

Packaging; [deployment](../guides/deployment.md)
