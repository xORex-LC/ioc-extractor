---
id: TOOL-4
---
# Инфраструктура внешних проверок

[English](../TOOL-4.md) · [Реестр](../../ru/KNOWN-ISSUES.md#tool-4)

## Проблема

External suites ещё требуют fixtures оператора; общего capability/provisioning/evidence control нет

## Условия завершения

До следующего семейства интеграций или обязательного external CI status; критерии ниже

## Владение и ссылки

Инфраструктура интеграционных тестов; [внешние тесты](../../ru/TESTING.md#внешние-и-медленные-проверки)

## Дополнительные условия

### Критерии внешнего harness для TOOL-4

Нужны единый registry suites с lifecycle, capabilities, ожидаемыми counts, timeout,
владельцем, cadence и gate policy; secret-free descriptor подготовленной цели;
readiness/capability checks; изолированный namespace/lease; проверяемая безопасная
очистка при отказе и ограниченный janitor. Credentials поступают только через
secret boundary, не Maven properties или retained reports. Verifier доказывает
равенство ожидаемого и исполненного, отвергает тихие provisioned skips и различает
product/environment/capability/cleanup/inconclusive outcomes. Evidence связывает
commit, версии suite/runner/provider, обезличенную цель, отчёты, diagnostics
и cleanup. Стабильный Make/CI facade должен перевести SMB и второе реальное
семейство интеграций; одних абстракций недостаточно. Offline verify независим.
