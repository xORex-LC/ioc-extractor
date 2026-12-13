---
id: OUT-2
---
# Формулы в электронных таблицах

[English](../OUT-2.md) · [Реестр](../../ru/KNOWN-ISSUES.md#out-2)

## Проблема

CSV quoting не нейтрализует spreadsheet formulas; штатные source markers ограничивают опасные префиксы, будущий произвольный текст может их допустить

## Условия завершения

Расширенная marker/free-text policy; validate/reject либо явное spreadsheet encoding без скрытого изменения machine-feed values

## Владение и ссылки

Вывод/безопасность; [threat model](../../security/ru/THREAT-MODEL.md)
