---
id: OBS-9
---
# Поля идентификации событий

[English](../OBS-9.md) · [Реестр](../../ru/KNOWN-ISSUES.md#obs-9)

## Результат и подтверждения

L3-2 перенёс внутренние имена в ioc.event.type, skipped — в ioc.operation.disposition; scalar profile исключает ECS event.type/category. Реальные encoder branches проверены. [migration IT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/observability/LoggingMigrationIT.java)
