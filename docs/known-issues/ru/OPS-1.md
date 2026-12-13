---
id: OPS-1
---
# Проверка нескольких файлов

[English](../OPS-1.md) · [Реестр](../../ru/KNOWN-ISSUES.md#ops-1)

## Результат и подтверждения

Исходная проверка нескольких/новых файлов покрыта записанным intake 100 DOCX; deterministic running-daemon/watch тесты заново прошли 2026-11-07. Полный polling по умолчанию, watcher — ускоритель. Multi-endpoint identity/landing остаются OPS-12. [тесты демона](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/DaemonIngestE2EIT.java) [история batch](../../dev/ru/native-capacity.md)
