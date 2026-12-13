# SD-STATE-03 · Обновление и восстановление БД

[English](../../verification/state-03-review.md) · [SD-STATE-03](../requirements/SD-STATE-03.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-03)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Хранилище и эксплуатация

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#state-03) · [THREAT-REGISTER](../THREAT-REGISTER.md#state-03) · [RISK-REGISTER](../RISK-REGISTER.md#state-03)

4–6 · [Варианты решения](../requirements/SD-STATE-03.md#owners) · [Восстановление](../requirements/SD-STATE-03.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

migrate читает user_version и последовательно применяет пропущенные версии. Цели для служебной БД и данных соответственно 19 и 15. Шаблон размещает обе БД и WAL в var/db. Резервирование при установке выполняет эксплуатация.

[SqliteUserVersionSchemaMigrator](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/SqliteUserVersionSchemaMigrator.java), [ServiceSchemaMigrations](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/ServiceSchemaMigrations.java), [DataframeFormatMigrations](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/DataframeFormatMigrations.java), [DataframeSchemaReconciler](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/DataframeSchemaReconciler.java), [deployment.md](../../../../docs/guides/deployment.md), [application.yml](../../../../packaging/templates/application.yml)

Проверены отказ при понижении версии, сохранение версии после отката и опасные изменения схемы. Эксплуатации провести пробное восстановление пары.

[SqliteUserVersionSchemaMigratorIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/SqliteUserVersionSchemaMigratorIT.java), [DataframeSchemaReconcilerIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/DataframeSchemaReconcilerIT.java)

**FIND-STATE-31** · Medium · Хранилище и эксплуатация · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#state-03) · [Условия возврата](../requirements/SD-STATE-03.md#acceptance)

**FIND-STATE-33** · Medium · Хранилище и эксплуатация · Проверки миграции SQLite не подтверждают права на файлы, конфиденциальность носителя и подлинность копии. [G07](coverage-review.md#g07) · [B-03, C-01](../requirements/SD-STATE-03.md#acceptance)

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
