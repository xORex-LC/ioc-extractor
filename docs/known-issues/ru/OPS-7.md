---
id: OPS-7
---
# Запуск экспорта после фиксации

[English](../OPS-7.md) · [Реестр](../../ru/KNOWN-ISSUES.md#ops-7)

## Результат и подтверждения

После completion CanonicalArtifactsChanged вызывает coalesced quiet-period export; interval/reconcile остаются источником истины. ADR-0014 R2. [координация](../../dev/ru/event-coordination.md)
