# SD-STATE-01 · Каноническая запись

[English](../../verification/state-01-review.md) · [SD-STATE-01](../requirements/SD-STATE-01.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-01)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-14 · 440b1d51 · Хранение и обработка

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#state-01) · [THREAT-REGISTER](../THREAT-REGISTER.md#state-01) · [RISK-REGISTER](../RISK-REGISTER.md#state-01)

4–6 · [Варианты решения](../requirements/SD-STATE-01.md#owners) · [Восстановление](../requirements/SD-STATE-01.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

В режиме совместимости write вызывает отдельный обработчик. При активном TTL confirm фиксирует каждый артефакт отдельно, promote при импорте объединяет их. JdbcSql проверяет имена и очищает параметры. Для основной базы шаблон задаёт `write-max` 1 и `read-max` 2. [SqliteDataSourceFactory](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/SqliteDataSourceFactory.java#L44) суммирует их для одного пула.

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

<a id="local"></a>
### B-01 и B-02 · Восстановление SQLite · 14.12.2026

Использовали файловые базы WAL, тестовые схемы JDBC для масок и хешей, фиксированные часы и размеры пула из шаблона. Оба пути сохранили многоязычный текст с кавычками и переводами строк. С контрольными прогонами без отказа сверили схему, бизнес-ключи, значения, происхождение, сроки, ревизии и квитанции. Посторонняя строка сохранила значения. Блокировка записи другим соединением остановила фиксацию CSV. Перед успешной фиксацией независимый читатель видел прежние строки и квитанции.

| Исчерпание ёмкости SQLite | До восстановления | После повторного открытия пула |
| --- | --- | --- |
| Документ, второй артефакт в [JdbcCanonicalLifecycleWriter](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalLifecycleWriter.java#L248) | Первый зафиксирован, квитанция `STAGING`, второго нет | Добавлен только недостающий артефакт. Одна квитанция `COMPLETE` охватывает оба. |
| CSV в [JdbcCanonicalImportWriter](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriter.java#L267) | Нет обеих новых ветвей и новой квитанции | Обе ветви зафиксированы вместе. После удаления подготовленных данных повтор вернул `ALREADY_COMMITTED`. |

**FIND-STATE-12 · High · Хранение JDBC · B-02 не пройден при повторе через прежний пул.** После снятия ограничения размера базы по страницам две последовательные попытки на каждом пути завершились ошибкой при завершении транзакции. Новый пул позволил восстановить каждую операцию с первой попытки. Результат подтверждён и при немедленном открытии нового пула. Ложного успеха, частичной фиксации CSV и дублирования бизнес-строк не наблюдали. Дополнительные пропуски ID допустимы при отдельном резервировании. Вывод ограничен проверенными соединениями и локальной средой.

Сохранить границы фиксации G01. Если [JdbcLifecycleTransactions](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleTransactions.java#L75) не может подтвердить завершение транзакции и восстановление состояния соединения, исключить это соединение из пула и перед повтором сверить устойчивые свидетельства. Нужна регрессионная проверка обоих путей при возврате ёмкости без остановки службы. По FIND-STATE-11 остаются другие семейства SQL, конкуренция на стенде, физические отказы и проверка перезапуска.

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **FAIL · FIND-STATE-12**. Подтвердить восстановление после возврата ёмкости и пересмотреть открытые риски.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
