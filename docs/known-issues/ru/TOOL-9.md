---
id: TOOL-9
---
# Активация независимых версий в Maven и CI

[English](../TOOL-9.md) · [Реестр](../../ru/KNOWN-ISSUES.md#tool-9)

## Проблема

**Open · владелец: Maven/publication tooling.** [ADR 0048](../../ADR/0048-independent-library-versions-and-reuse.md)
принимает отдельные версии concurrency/diagnostics/logging/configuration
и одну версию семейства events core/adapter. Текущие POM dependencies и допуск
по `release-X.Y.Z` ещё используют общую revision; глобальный `-Drevision`
не обеспечивает независимости.

## Условия завершения

Закрытие — все [критерии активации](../../ru/RELEASE-PROCESS.md#активация-независимых-версий):
раздельные источники версий, product/library-only сценарии, неизменяемая source/tag/
recovery identity, точная версия events family и потребление сервисом без подмены
локальным кодом реактора. Триггер — до первого независимо версионированного
выпуска. Одной правки политики недостаточно.
