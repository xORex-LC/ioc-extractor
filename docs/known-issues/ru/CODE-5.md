---
id: CODE-5
---
# Контракты допустимости null

[English](../CODE-5.md) · [Реестр](../../ru/KNOWN-ISSUES.md#code-5)

## Проблема

Нет единого явного nullness-контракта/build analyzer; JDT automatic выбирает аннотации по classpath модуля

## Условия завершения

Принять один постепенный контракт/анализатор с явной nullable-границей; сохранить полезные IDE diagnostics

## Владение и ссылки

Java/build; [настройки JDT](../../../tools/eclipse-jdt.prefs)
