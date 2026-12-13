---
id: ING-14
status: closed
type: technical-debt
area: ingestion
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Quiet-period recovery

[Русская версия](ru/ING-14.md) · [Catalog](../KNOWN-ISSUES.md#ing-14)

## Verification evidence

Quiet-period discards re-enter the WatchService retry set; default full polling remains correctness path. [Filter integration test](../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/IngestFileListFilterIT.java)
