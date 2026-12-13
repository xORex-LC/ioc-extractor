---
id: OPS-11
status: closed
type: technical-debt
area: sync
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Source identity in discovery

[Русская версия](ru/OPS-11.md) · [Catalog](../KNOWN-ISSUES.md#ops-11)

## Verification evidence

Stable source ID scopes listing deduplication, in-flight work and the JDBC ledger. Equal metadata from parallel endpoints lands separate files. Schema v17 removes unscoped history and keeps records with a source ID. [Restart regression](../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/RemoteFetchSourceIsolationIT.java) · [Cutover](../guides/remote-storage-sync.md#cut-over-the-legacy-fetch-ledger)
