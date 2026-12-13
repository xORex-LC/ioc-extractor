---
id: ING-2
status: out-of-scope
type: technical-debt
area: ingestion
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Tail and rotation modes

[Русская версия](ru/ING-2.md) · [Catalog](../KNOWN-ISSUES.md#ing-2)

## Verification evidence

Tail/offset/rotation mode excluded for discrete documents. A future streaming source needs a new source-mode contract, not a dormant promise. [Processing](../dev/processing.md)
