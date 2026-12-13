---
id: TOOL-6
status: closed
type: technical-debt
area: libraries
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Library API compatibility

[Русская версия](ru/TOOL-6.md) · [Catalog](../KNOWN-ISSUES.md#tool-6)

## Verification evidence

Library CI and fresh publication builds use Roseau to compare exact prepared JARs with pinned published baselines. [CI 46920546939](https://github.com/xORex-LC/ioc-extractor/actions/runs/46920546939) qualified all six comparisons with zero source or binary breaks. Retain the report for the exact bundle before signing each new library release. [ADR 0050](../ADR/0050-library-api-compatibility.md) · [Local command](../guides/library-publication.md#library-api-check)
