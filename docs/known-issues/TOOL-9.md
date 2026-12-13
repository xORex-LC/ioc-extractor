---
id: TOOL-9
status: open
type: technical-debt
area: libraries
owner: Maven/publication tooling
github:
  publication: exclude
  management: managed
---
# Activate independent library versions in Maven and CI

[Русская версия](ru/TOOL-9.md) · [Catalog](../KNOWN-ISSUES.md#tool-9)

## Problem

**Open · owner: Maven/publication tooling.** [ADR 0048](../ADR/0048-independent-library-versions-and-reuse.md)
accepts separate concurrency/diagnostics/logging/configuration versions and one
events core/adapter family version. Current POM dependencies and admission by
`release-X.Y.Z` still use the shared revision; a global `-Drevision` does not
establish independence.

## Completion criteria

Close all [activation criteria](../RELEASE-PROCESS.md#activation-of-independent-versions):
separate version sources, product/library-only scenarios, immutable source/tag/
recovery identity, exact-version events family and service consumption without
local reactor substitution. Trigger: before the first independently versioned
release. A policy change alone is insufficient.
