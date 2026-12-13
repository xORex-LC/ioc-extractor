---
id: OPS-6
---
# Параллельная загрузка с одного узла

[English](../OPS-6.md) · [Реестр](../../ru/KNOWN-ISSUES.md#ops-6)

## Проблема

Внутри endpoint fetch последовательный; параллельность между endpoint есть

## Условия завершения

Измеренное нарушение SLO batch одной шары; bounded sessions/admission/health, сначала OPS-12. Полная parallel safety не доказана

## Владение и ссылки

SMB/concurrency; [sync](../../dev/ru/sync.md)
