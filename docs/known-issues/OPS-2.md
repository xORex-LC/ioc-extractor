---
id: OPS-2
status: deferred
type: technical-debt
area: packaging
owner: Operations/packaging
github:
  publication: exclude
  management: managed
---
# Log rotation policy

[Русская версия](ru/OPS-2.md) · [Catalog](../KNOWN-ISSUES.md#ops-2)

## Problem

no project-supplied OS logrotate policy; packaged daemon has Logback rolling files and journald

## Completion criteria

Host retention policy requires it; avoid competing rotation owners and qualify permissions/reopen behavior

## Ownership and references

Operations/packaging; [observability](../dev/observability.md)
