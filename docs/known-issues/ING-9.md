---
id: ING-9
status: closed
type: technical-debt
area: ingestion
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Relative archive paths

[Русская версия](ru/ING-9.md) · [Catalog](../KNOWN-ISSUES.md#ing-9)

## Verification evidence

Retention archive preserves relative target paths using baseDir instead of flattening leaves. [Retention tests](../../core/ioc-application/src/test/java/com/iocextractor/application/maintenance/RetentionServiceTest.java)
