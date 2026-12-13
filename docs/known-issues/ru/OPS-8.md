---
id: OPS-8
---
# Managed SMB import требует квалификации каждой цели

[English](../OPS-8.md) · [Реестр](../../ru/KNOWN-ISSUES.md#ops-8)

## Проблема

**Qualification · владелец: SMB import/целевое развёртывание.** Исторический P8
на Samba не подтверждает поздний двухпользовательский контракт ADR-0025 для любого
семейства серверов. Каждая заявленная цель требует разных producer/service
identities, capability gate, producer-denial, server no-replace rename/share modes,
stable file ID, disconnect recovery, exact terminal purge и `CHANGE_NOTIFY`.
Polling заменяет потерянные notifications, но не ownership/retention checks.

## Условия завершения

Сохраняйте managed SMB import выключенным до квалификации настроенного источника.
Закрытие — по каждому заявленному семейству с полными свидетельствами; offline skip
или один family не квалифицирует другой. Этот ID заменил ошибочно повторно
использованный active OPS-7; исторический fast-path OPS-7 остаётся закрытым отдельно.
См. [эксплуатацию import](../../guides/ru/dataframe-import.md) и
[ADR 0025](../../ADR/0025-managed-import-smb-service-namespace-and-terminal-retention.md).
