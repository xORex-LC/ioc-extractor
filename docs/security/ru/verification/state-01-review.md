# SD-STATE-01 · Каноническая запись

[English](../../verification/state-01-review.md) · [SD-STATE-01](../requirements/SD-STATE-01.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-01)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Хранение и обработка

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#state-01) · [THREAT-REGISTER](../THREAT-REGISTER.md#state-01) · [RISK-REGISTER](../RISK-REGISTER.md#state-01)

4–6 · [Варианты решения](../requirements/SD-STATE-01.md#owners) · [Восстановление](../requirements/SD-STATE-01.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

В режиме совместимости write вызывает отдельный обработчик. При активном TTL confirm фиксирует каждый артефакт отдельно, promote при импорте объединяет их. JdbcSql проверяет имена и очищает параметры. В шаблоне одно соединение записи на БД.

[JdbcCanonicalArtifactRepository](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalArtifactRepository.java), [JdbcCanonicalLifecycleWriter](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalLifecycleWriter.java), [JdbcCanonicalImportWriter](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriter.java), [JdbcSql](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcSql.java), [JdbcCanonicalMatchPlanner](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalMatchPlanner.java)

Тесты SQL отвергают неверные имена и типы. Для TTL проверен откат последнего артефакта при противоречии квитанций, для импорта всех ветвей до записи. Хранилищу проверить конкурентную работу на диске.

[SqlTrustBoundaryTest](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/SqlTrustBoundaryTest.java), [JdbcCanonicalLifecycleWriterIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalLifecycleWriterIT.java), [JdbcCanonicalImportWriterContractIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriterContractIT.java)

**FIND-STATE-11** · Medium · Хранение и обработка · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#state-01) · [Условия возврата](../requirements/SD-STATE-01.md#acceptance)

[SqlTrustBoundaryTest](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/SqlTrustBoundaryTest.java) · [JdbcArtifactRepositoriesIT#repository_binds_sql_shaped_runtime_values_as_data](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcArtifactRepositoriesIT.java) · [SqlitePragmaPolicyTest](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/SqlitePragmaPolicyTest.java)

Проверены отдельные объявления, связывание и варианты PRAGMA. До закрытия B-01 дополнить перечень запросов по [G07](coverage-review.md#g07).

13.12.2026 · [Результаты и ограничения G01](state-02-review.md#g01) охватывают часть B-02 на `440b1d51`. Замечание остаётся открытым.

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
