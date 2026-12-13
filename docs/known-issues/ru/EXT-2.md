---
id: EXT-2
---
# Распознавание доменов onion

[English](../EXT-2.md) · [Реестр](../../ru/KNOWN-ISSUES.md#ext-2)

## Проблема

Общий поиск доменов может выделять `.onion`, но точные границы v3 из 56 base32-символов не проверяются

## Условия завершения

Принять строгую onion validation с положительными/отрицательными границами на обоих regex engines

## Владение и ссылки

Извлечение/классификация; [контракт паттернов](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/PatternEngineConfigurationTest.java)
