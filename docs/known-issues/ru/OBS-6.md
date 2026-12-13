---
id: OBS-6
---
# Ошибочные типы полей журналирования

[English](../OBS-6.md) · [Реестр](../../ru/KNOWN-ISSUES.md#obs-6)

## Проблема

Неверный тип поля намеренно бросает исключение до проверки уровня; отказоустойчивая logging policy не выбрана

## Условия завершения

Потребность сервиса в изоляции: видимый ограниченный отказ без рекурсии/раскрытия значения. Текущая строгость — поддерживаемый контракт

## Владение и ссылки

Logging/service integration; [тесты LogEvent](../../../platform/platform-logging-slf4j/src/test/java/com/iocextractor/platform/logging/LogEventTest.java)
