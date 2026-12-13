---
id: OUT-3
status: closed
type: technical-debt
area: export
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Fixed lifecycle confirmation

[Русская версия](ru/OUT-3.md) · [Catalog](../KNOWN-ISSUES.md#out-3)

## Verification evidence

Fixed lifecycle confirms one lifecycle per mapped key, retains all accepted KEEP_FIRST observations and replays them in receipt order. Conflicts with another active match roll back the artifact. Dataframe v14 preserves existing typed receipts. [Storage](../dev/storage.md#native-mutation-and-resource-ownership)
