---
id: OBS-10
status: closed
type: technical-debt
area: processing
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Throwable field mapping

[Русская версия](ru/OBS-10.md) · [Catalog](../KNOWN-ISSUES.md#obs-10)

## Verification evidence

L3-2 removed explicit error.type from the Throwable branch; real encoder tests assert bytes/JSON/no internal errors and retain type-only logging separately. [Migration IT](../../bootstrap/ioc-app/src/test/java/com/iocextractor/observability/LoggingMigrationIT.java)
