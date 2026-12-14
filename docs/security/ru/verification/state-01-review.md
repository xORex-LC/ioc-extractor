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

В [сверке G07](#g07) добавлены обе БД и перечень семейств запросов. Завершить оставшиеся случаи B-01.

13.12.2026 · [Результаты и ограничения G01](state-02-review.md#g01) охватывают часть B-02 на `440b1d51`. Замечание остаётся открытым.

<a id="g07"></a>
### G07 · Структура SQL и значения

14.12.2026 · `440b1d51` · SI-2 · Выборочная проверка [адаптера JDBC](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/README.md). Для каждого семейства разделены источники структуры SQL и данные времени исполнения. Проверка охватывает примеры из каждого семейства. Полнота по каждому запросу остаётся открытой.

| Семейство и реализация | Структура и значения | Проверено и остаётся |
| --- | --- | --- |
| Обе схемы · `SqliteUserVersionSchemaMigrator` 131–149, `DataframeSchemaReconciler` 115–116, 220–260 | Ресурсы миграций приложения и целочисленные версии. Проверяются имена артефактов и столбцов. `DataframeColumn` допускает TEXT, INTEGER, REAL, BLOB или NUMERIC. Внутренние имена могут начинаться с подчёркивания. | Проверены отказы по имени, типу, миграции и сверка схемы. Сопоставить все допустимые объявления с нужным каталогом, включая производные имена. |
| Канонические данные · `JdbcSql` 22–39, `JdbcCanonicalMatchSession`, `JdbcCanonicalMutationSession` | Проверенные имена в кавычках и формируемые места параметров. Ключи, ячейки, отсутствующие значения и время в миллисекундах передаются параметрами. Общий метод привязки очищает прежние параметры. | Прошли тесты поиска, изменения и отката. Дополнительная запись ниже выполнена в режиме совместимости. Повторить сверку посторонних строк для каждой ветви жизненного цикла и импорта. |
| Рабочие области · `JdbcDocumentPreparationWorkspace` 100–104, `JdbcImportWorkspaceWriter` 74–94 | Фиксированные таблицы и варианты PRAGMA, числовые настройки кеша. Подготовленные запросы передают позиции строк, текст ячеек, ключи и коды замечаний. | Прошли оба набора тестов. Проверить сохранённые файлы и посторонние строки после отказа каждого этапа. |
| Квитанции, истечение и экспорт · `JdbcLifecycleHistoryStore`, `JdbcSnapshotSliceReader`, `JdbcExportSlotRegistry` | Имена таблиц артефактов в кавычках, параметры профиля и артефакта, числовые ID и границы времени. | Прошли тесты квитанций, снимка и слотов. Сверить другой профиль и сохранённую историю при очистке и перезапуске. |
| Служебная координация · `JdbcDocumentAdmissionJournal` 94–138, `JdbcImportDeliveryLedger` 131–147, `JdbcRemoteFetchLedger` | Фиксированные таблицы, именованные или позиционные параметры путей, ID, состояний, версий, токенов и времени. Для отбора по сроку хранения задан список столбцов. | Отдельно сверена контрольная запись загрузки. В [G08](ops-05-review.md#g08) проверены статус и переходы. Расширить сверку на остальные записи приёма, запусков, экспорта и публикации. |
| Состояние и диагностика · `JdbcStorageHealthProbe` 55–68, `JdbcImportStatusReader` 35–78 | Фиксированные запросы PRAGMA и выборки статуса. Состояние, коды и необязательные сроки читаются из результата. | Прошли тесты проверки хранилища. [OPS-10](csv-04-review.md#g08) касается чтения отсутствующего времени. Отдельно проверить вывод результата. |

**Локальная сверка.** В новых файловых БД записали синтетический текст с апострофом, кавычками, кириллицей и знаками пунктуации в источник канонической записи, удалённый путь, причину сбоя и локальный путь. Значения прочитаны точно. Неверное имя столбца и неподдерживаемый тип отклонены при объявлении. Содержимое `sqlite_schema` в обеих БД при одинаковой сортировке, посторонняя каноническая строка и контрольная запись загрузки не изменились. SQL-инъекция не установлена. Для B-01 остаются остальные сравнения запросов. Копии и права разобраны в [P3](state-03-review.md#g07).

<a id="residual"></a>
### P1 · Выделенные и зафиксированные ID

14.12.2026 · `440b1d51` · SI-2 · Частичная проверка B-02. После отката [поставка CSV](state-02-review.md#residual) получила ID 3 и 4, в чистом контрольном прогоне были 1 и 2. При [новом запуске CLI](document-intake-review.md#residual) хеш получил ID 2 после предыдущего резервирования. Между независимыми прогонами сравнивать бизнес-ключи. В одном комплекте восстановления требовать сохранения зафиксированных ID, отдельно сверять происхождение, сроки и ревизии. Пропуск номера сам по себе не доказывает дублирования строк. Остаётся проверить одновременную запись и восстановление после сбоя диска.

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
