---
id: ING-14
---
# Восстановление после периода ожидания

[English](../ING-14.md) · [Реестр](../../ru/KNOWN-ISSUES.md#ing-14)

## Результат и подтверждения

Отказы quiet-period возвращаются в WatchService retry set; полный polling остаётся штатным correctness path. [интеграционный тест фильтра](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/IngestFileListFilterIT.java)
