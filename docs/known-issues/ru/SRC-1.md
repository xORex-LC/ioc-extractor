---
id: SRC-1
---
# Состав зависимостей парсера

[English](../SRC-1.md) · [Реестр](../../ru/KNOWN-ISSUES.md#src-1)

## Проблема

Tika umbrella parser set шире квалифицированных HTML/PDF/DOCX/XLSX

## Условия завершения

Измеренная польза размера/безопасности оправдывает потерю best-effort форматов; сравнить явные modules и качество extraction

## Владение и ссылки

Source/packaging; [чтение источника](../../../adapters/adapter-source-tika/src/main/java/com/iocextractor/adapter/out/source/TikaDocumentParser.java)
