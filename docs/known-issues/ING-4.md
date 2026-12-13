---
id: ING-4
status: closed
type: technical-debt
area: ingestion
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Durable ingestion state

[Русская версия](ru/ING-4.md) · [Catalog](../KNOWN-ISSUES.md#ing-4)

## Verification evidence

Service ledger plus canonical JDBC dataframe truth, per-artifact identity and mutable CSV projection; partition staging removed. [Storage](../dev/storage.md)
