---
id: OPS-10
---
# Import status падает на NULL retry deadline

[English](../OPS-10.md) · [Реестр](../../ru/KNOWN-ISSUES.md#ops-10)

## Проблема

Команда просмотра статуса импорта может завершиться ошибкой при отсутствии срока повтора.

## Последствия

Возможен отказ просмотра статуса и проверки работоспособности. Это не доказывает ошибку фиксации данных.

## Воспроизведение

Запросить статус импорта после повтора в SNAPSHOT_PINNED с пустым сроком повтора.

## Условия завершения

Проверить CLI и состояние сервиса на пустой очереди и незавершённых заданиях со сроком повтора и без него.

## История

**Решение по релизу, 2026-11-17:** владелец перенёс исправление за пределы
0.3.0. Дефект остаётся открытым; его последствия и критерии закрытия ниже актуальны.

**Open · владелец: JDBC status/bootstrap health.** `JdbcImportStatusReader` читает
SQL NULL через `getObject("next_attempt_at_ms", Long.class)`, что отвергает выбранный
SQLite driver. Реальный CLI после replay в `SNAPSHOT_PINNED` получил
`Bad value for type Long`. `DataframeImportHealthIndicator` использует тот же
reader; этот отказ статуса не доказывает неуспешность canonical commit.

Закрытие: nullable read и регрессии для пустой очереди, головы с NULL/ненулевым
deadline и реальных CLI/health на nonterminal work. Не подменяйте timestamps
в БД для сокрытия ошибки. См. [reader](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java)
и [эксплуатацию import](../../guides/ru/dataframe-import.md).
