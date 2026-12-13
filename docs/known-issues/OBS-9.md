---
id: OBS-9
status: closed
type: technical-debt
area: processing
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Event identity fields

[Русская версия](ru/OBS-9.md) · [Catalog](../KNOWN-ISSUES.md#obs-9)

## Verification evidence

L3-2 moved internal names to ioc.event.type and skipped disposition to ioc.operation.disposition; scalar profile excludes ECS event.type/category. Real encoder branches are tested. [Migration IT](../../bootstrap/ioc-app/src/test/java/com/iocextractor/observability/LoggingMigrationIT.java)
