---
id: ING-13
status: closed
type: technical-debt
area: ingestion
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Oversized source handling

[Русская версия](ru/ING-13.md) · [Catalog](../KNOWN-ISSUES.md#ing-13)

## Verification evidence

Verified pre-hash and oversized files reach failed storage by observation ID. Ambiguous ownership is held for versioned resume. [Ingestion](../dev/ingestion.md#receipts-and-retry)
