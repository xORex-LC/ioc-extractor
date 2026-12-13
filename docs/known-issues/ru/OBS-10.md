---
id: OBS-10
---
# Поля исключений

[English](../OBS-10.md) · [Реестр](../../ru/KNOWN-ISSUES.md#obs-10)

## Результат и подтверждения

L3-2 удалил явный error.type из Throwable-ветки; реальный encoder проверен по bytes/JSON/отсутствию внутренних ошибок, type-only остаётся отдельно. [migration IT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/observability/LoggingMigrationIT.java)
