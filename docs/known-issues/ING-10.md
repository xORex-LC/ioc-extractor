---
id: ING-10
status: closed
type: technical-debt
area: ingestion
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Recovery before polling

[Русская версия](ru/ING-10.md) · [Catalog](../KNOWN-ISSUES.md#ing-10)

## Verification evidence

Recovery-before-poller startup, source-key guard and monotonic transitions; single daemon, not distributed fencing. Checkpoints f4f011e/c3a03e2/a44d10f/7ce5f8f; [ingestion](../dev/ingestion.md)
