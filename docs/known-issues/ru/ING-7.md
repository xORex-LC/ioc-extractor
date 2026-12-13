---
id: ING-7
---
# Инкрементальное обновление проекций

[English](../ING-7.md) · [Реестр](../../ru/KNOWN-ISSUES.md#ing-7)

## Проблема

При обновлении мутабельная проекция ещё перечитывает и переписывает весь активный артефакт, O(N); immutable export имеет отдельный cadence

## Условия завершения

Измеренная стоимость оправдывает incremental/cache или generation policy; сохранить snapshot/expiry/recovery consistency

## Владение и ссылки

Хранение/проекция; [экспорт](../../dev/ru/artifact-export.md)
