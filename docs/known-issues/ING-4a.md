---
id: ING-4a
status: closed
type: technical-debt
area: ingestion
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Run recovery after commit

[Русская версия](ru/ING-4a.md) · [Catalog](../KNOWN-ISSUES.md#ing-4a)

## Verification evidence

Durable STARTED→DB_COMMITTED→PROJECTION_COMPLETED→COMPLETED checkpoints and run recovery; Observation-linked recovery follows ING-11. [Ingestion](../dev/ingestion.md)
