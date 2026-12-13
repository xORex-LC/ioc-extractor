---
id: EXP-7
status: closed
type: technical-debt
area: export
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Pending export revisions

[Русская версия](ru/EXP-7.md) · [Catalog](../KNOWN-ISSUES.md#exp-7)

## Verification evidence

Pending export work compares per-artifact canonical/covered revisions; timestamps control cadence only. Lost-hint/interleaved-write regressions and the clean `f661de51` archive delivered all five workload documents with final 6/1/1/6/6 coverage. [Cadence](../dev/artifact-export.md#cadence-and-retention), [dated qualification](../../.github/release-evidence/0.3.0.md#src-2-candidate-f661de51).
