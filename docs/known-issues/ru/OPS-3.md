---
id: OPS-3
---
# Проверки возможностей транспорта

[English](../OPS-3.md) · [Реестр](../../ru/KNOWN-ISSUES.md#ops-3)

## Проблема

Generic sync не имеет полного capability gate; managed import уже имеет blocking per-source probes/health

## Условия завершения

Потребность расширить generic preflight; share/ACL принадлежат оператору, producer-denial qualification остаётся OPS-8

## Владение и ссылки

SMB/sync; [import](../../dev/ru/dataframe-import.md)
