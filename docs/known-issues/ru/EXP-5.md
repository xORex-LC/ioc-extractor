---
id: EXP-5
---
# Режимы инкрементального экспорта

[English](../EXP-5.md) · [Реестр](../../ru/KNOWN-ISSUES.md#exp-5)

## Проблема

Immutable export исполняет только complete; append/update требуют больше, чем словарь модели

## Условия завершения

Durable watermark и явный consumer contract; неподдерживаемый режим отвергается до I/O

## Владение и ссылки

Экспорт; [экспорт артефактов](../../dev/ru/artifact-export.md)
