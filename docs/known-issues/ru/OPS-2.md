---
id: OPS-2
---
# Политика ротации журналов

[English](../OPS-2.md) · [Реестр](../../ru/KNOWN-ISSUES.md#ops-2)

## Проблема

Нет поставляемой проектом OS logrotate policy; packaged daemon использует Logback rolling files и journald

## Условия завершения

Требование host retention; исключить конкурирующих владельцев ротации, проверить permissions/reopen

## Владение и ссылки

Эксплуатация/упаковка; [наблюдаемость](../../dev/ru/observability.md)
