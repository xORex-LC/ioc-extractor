---
id: OPS-15
---
# Откат миграции схемы

[English](../OPS-15.md) · [Реестр](../../ru/KNOWN-ISSUES.md#ops-15)

## Результат и подтверждения

Мигратор откатывает DDL и версию схемы при SQL-сбоях и непроверяемых исключениях, включая `Error`, перед восстановлением auto-commit. Диагностика успеха выходит после фиксации транзакции. Это исправляет частичную фиксацию DDL, наблюдавшуюся 2026-11-12. [Регрессия миграции](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/DataframeSchemaReconcilerIT.java)

## История

`closed` для версионируемых миграций
