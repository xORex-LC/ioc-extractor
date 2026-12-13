---
id: OPS-14
---
# Происхождение полей конфигурации

[English](../OPS-14.md) · [Реестр](../../ru/KNOWN-ISSUES.md#ops-14)

## Результат и подтверждения

Отсутствие, явный NULL и пробельная строка сохраняют значение и происхождение упорядоченного поля. CSV и документы используют одно правило пустоты для `last-nonempty`. Запечатанные стадии v2/v3 сохраняют выбранные строки. [Контракт SQLite](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriterContractIT.java) · [Семантика импорта](../../dev/ru/dataframe-import.md)
