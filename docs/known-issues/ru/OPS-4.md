---
id: OPS-4
---
# Гарантии доставки событий

[English](../OPS-4.md) · [Реестр](../../ru/KNOWN-ISSUES.md#ops-4)

## Проблема

Базовая event/reconcile/keyed координация есть; durable outbox/broker и high/low-water hysteresis нет

## Условия завершения

Реальная межпроцессная доставка или измеренное давление; события остаются подсказками, ledgers/reconcile — источником истины

## Владение и ссылки

Sync/events; [координация](../../dev/ru/event-coordination.md)
