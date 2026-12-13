---
id: OPS-14
status: closed
type: technical-debt
area: packaging
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Configuration field origins

[Русская версия](ru/OPS-14.md) · [Catalog](../KNOWN-ISSUES.md#ops-14)

## Verification evidence

Ordered fields preserve active values and origins on absent, NULL or whitespace-only input. Document and CSV preparation use the same whitespace rule for `last-nonempty`. Sealed v2/v3 imports retain their selected rows. [SQLite contract](../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriterContractIT.java) · [Import semantics](../dev/dataframe-import.md#cell-presence-merge-and-identity)
