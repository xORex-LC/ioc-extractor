---
id: OBS-2
status: closed
type: technical-debt
area: processing
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Projection diagnostics

[Русская версия](ru/OBS-2.md) · [Catalog](../KNOWN-ISSUES.md#obs-2)

## Verification evidence

Unmappable mutable projection values yield counted, value-free OPERATION/WARN diagnostics in completion; immutable exports retain REPORT. [CSV contract](../dev/csv-output-format.md)
