# Обзор сервиса · проект и подтверждения

[English](../../verification/service-review.md) · [Связи](../TRACEABILITY-MATRIX.md) · [Меры](../../../SECURITY-ENGINEERING.md)

2026-12-13 · `6899d35d123e82f0070a4fb87016cdf3dd77afcb` · шаблон установки и описанные переопределения. Отключённые пути рассматриваются при явном включении с соблюдением условий. Рассмотрена действующая архитектура, предложения отмечены отдельно. S1–S3 обозначают SMB, D документы, C управляемый CSV, P хранение и координацию, E выдачу, O эксплуатацию, L потребителей библиотек, BLD сборку и распространение.

Исходное ревью SI-2 охватывало действующие полномочия. Изменение доверия или полномочий требует SI-3, включая проект очередей S2. Исходные 37 строк независимо проверил второй агент по реализации и свидетельствам. Это техническая оценка. Квалифицированное ревью и утверждение остаются за назначенными ответственными. Исключения не выдавались.

[Проверка полноты G01–G09](coverage-review.md) добавляет E4 и дополняет исходный разбор. Независимое ревью и выполнение дополнительных проверок открыты.

<a id="gates"></a>
## Проверка и выпуск

На затронутом PR и кандидате владелец карточки сопоставляет свежие отчёты Surefire и Failsafe из `make verify` и указанные проверки скриптов с ревизией и профилем. A подтверждает компонент, B проверяет контракт через вызывающую сторону с границами и ошибками, C проверяет установку или потребителя. Для новых карточек компонентные свидетельства привязаны к B без отдельного номера A. Сверить состояние до и после, побочные эффекты, освобождение ресурсов и очистку. Требуются отсутствие ошибок и выполнение обязательных случаев без пропусков. Наборы подтверждают части B. Для новых случаев нет отдельного гейта CI или полного протокола исполнения.

Подтверждённое нарушение MUST или несогласованный остаточный High либо Critical блокирует соответствующее решение. При одной лишь нехватке доказательств действует NOT VERIFIED. Владелец проекта отдельно принимает решение по риску. Пробел подтверждения открыт до записи результатов владельцем и пересмотра риска. Уровень Medium у пробела характеризует нехватку подтверждений. Возможный ущерб оценивается отдельно. См. [правила и исключения](../../../conventions/ru/security-engineering-convention.md#gates).

## Локальные проверки

- Изолированная копия, JDK 21.0.11, Maven 3.9.9. Первый запуск прерван (143). Новый `MAVEN_ARGS=-o JAVA_TOOL_OPTIONS=-XX:ActiveProcessorCount=4 make verify` прошёл, включая SpotBugs. В 331 отчёте XML выполнено 2930 проверок без ошибок и отказов, 8 пропущено (семь SMB и одна нагрузочная JDBC). Покрытие строк 92,27%, ветвей 86,72%. Падения тестов повтором не скрывались.
- Отдельная копия. Прошли `make ci-packaging` и `make library-publication-test` (247 тестов). Для `python3 -B tools/tests/library-api-test.py` сначала отсутствовал Roseau. После предоставления локального Roseau 0.7.0 прошли все шесть проверок. Развёртывание, публикацию, проверку живого SMB и удалённых настроек не проводили. Производственные секреты не использовались.
- Прошёл `./mvnw -o -B -ntp dependency:tree`. Среди разрешённых зависимостей picocli 4.7.6, Boot 4.0.8, RE2/J 1.8, Tika core 3.3.2, Commons CSV 1.14.1, SQLite JDBC 3.54.1.0 и SMBJ 0.14.0. Полный учёт плагинов и проверка установленного JDK остаются отдельными задачами.
- Режим Maven offline помешал запуску Dependency-Check. Штатный `make security-scan` прошёл порог 7.0 на отдельной копии данных без обновления бюллетеней. Оба JSON указывают последнюю проверку NVD API 02.12.2026. Реактор содержит 138 записей, семь совпадений Medium по Camel core engine 4.22.1 (5), ioc-processing 0.3.0 (1) и jbig2-imageio 3.0.5 (1). Для отдельного потребителя 27 записей без совпадений. Владельцам зависимостей проверить идентичность, применимость и свежие результаты вместе с [SRC-3](../../../KNOWN-ISSUES.md#src-3). Числа не подтверждают уязвимость или допуск выпуска.

## Независимое ревью и свидетельства по путям

Указано число выполненных тестов, после косой черты при наличии указаны пропуски. Галочка означает успех скрипта. Отдельная проверка чтения ниже покрывает лишь часть B-03 в C4. В итогах прогона общие наборы учтены однократно. Ниже приведены результаты сверки, уточнения и ограничения, учтённые в ревью.

<a id="smb-01"></a>
### S1 · [SD-SMB-01](smb-fetch-review.md)

RemoteFetchServiceTest проверяет единый бюджет повторов. Для RISK-SMB-02 ещё нужны независимые наблюдения квитанции и срока действия.

RemoteFetchServiceTest 30

<a id="smb-02"></a>
### S2 · [SD-SMB-02](smb-import-queue-review.md)

JdbcImportDeliveryLedger выбирает общий минимум до проверки срока. Тесты простаивающей головы не подтверждают продвижение по источникам или отчёт без снимка.

JdbcImportDeliveryLedgerContractIT 21

<a id="smb-03"></a>
### S3 · [SD-SMB-03](smb-import-copy-review.md)

SMB проверяет размер до и после скачивания. Тесты изменения данных подтверждают только отказ. Лимит потока и отмена остаются открытыми.

SmbManagedImportSourceLifecycleIT 14, SmbManagedImportContractIT 0/3

<a id="doc-01"></a>
### D1 · [SD-DOC-01](document-intake-review.md)

ProcessSourceReader проверяет EOF, завершение и результат. Тесты протокола не доказывают изоляцию ОС или единственную запись во всём потоке.

ParserProtocolTest 5, ProcessSourceReaderIT 38, ParserWorkerIT 14, DocumentPromotionCoordinatorTest 17, JdbcDocumentPreparationWorkspaceIT 98, ParserBundleIT 20, DocumentParserAvailabilityTest 2

<a id="doc-02"></a>
### D2 · [SD-DOC-02](doc-02-review.md)

AppConfig размещает файловый журнал в настроенном каталоге. Удерживаемый успех допускает повтор до подтверждения. Сохранить проверки гонок обоих хранилищ.

EarlyCliLauncherTest 10, DocumentAdmissionCompletionTest 26, FileSourceMessageHandlerIT 50

<a id="doc-03"></a>
### D3 · [SD-DOC-03](doc-03-review.md)

IngestFlowConfiguration ограничивает сканирование через BoundedInboxScanner в обоих режимах. При пороге две секунды всё ещё нужна публикация закрытого файла поставщиком.

IngestFileListFilterIT 8, FileSystemSourceLifecycleIT 49, FileSourceMessageHandlerIT 50

<a id="doc-04"></a>
### D4 · [SD-DOC-04](doc-04-review.md)

Тесты курсора покрывают смещения UTF-16. Низкий риск доверия к ложным заголовкам требует мер у потребителя. Сам заголовок по-прежнему задаёт поставщик.

JdbcDocumentSourceWorkspaceIT 18, PatternEngineContractTest 6

<a id="doc-05"></a>
### D5 · [SD-DOC-05](doc-05-review.md)

Тесты Camel покрывают изоляцию вызовов и отказ компилятора. FailurePolicy различает сохранённые ERROR и FATAL. Отдельно проверить результаты записи.

CamelPlanCompilerTest 7, CamelRuntimeLifecycleTest 10, FailurePolicyTest 5

<a id="csv-01"></a>
### C1 · [SD-CSV-01](csv-01-review.md)

copyBounded считает байты при локальном копировании в отличие от S3. Тесты очистки снимков не подтверждают общее резервирование диска или фактические ACL.

LocalManagedImportSourceLifecycleIT 11, LocalFilesystemImportSnapshotStoreIT 3

<a id="csv-02"></a>
### C2 · [SD-CSV-02](csv-02-review.md)

ImportHeaderPlan отклоняет коллизии псевдонимов и неверную ширину строки. Проверить при перестановке сохранение идентичности контракта, а не хеша файла, и неизменность обеих БД после проверки.

DataframeImportRecognizerTest 3, CommonsCsvDelimitedRecordReaderTest 12, DataframeImportRowMapperTest 21

<a id="csv-03"></a>
### C3 · [SD-CSV-03](csv-03-review.md)

JdbcCanonicalImportWriter проверяет идентичность квитанции до повторного использования рабочей области. Тесты обратного завершения опираются на порядок регистрации и не подтверждают будущую политику S2.

DataframeImportCatalogCompilerTest 8, JdbcCanonicalImportWriterContractIT 39, DataframeImportPromotionServiceTest 7

<a id="csv-04"></a>
### C4 · [SD-CSV-04](csv-04-review.md)

Повтор проверяет TERMINAL и связывает новый ID. Успех CLI означает только допуск. Учесть OPS-10 с пустым и заданным сроком повтора до использования статуса для сверки.

DataframeImportAdmissionServiceTest 9, LocalImportTerminalStoreIT 11, DataframeImportHealthIndicatorTest 4

<a id="state-01"></a>
### P1 · [SD-STATE-01](state-01-review.md)

Сверены откат последнего артефакта жизненного цикла и всего импорта в тестах JDBC. Сохранить разные границы восстановления.

SqlTrustBoundaryTest 3, JdbcCanonicalLifecycleWriterIT 49, JdbcCanonicalImportWriterContractIT 39

<a id="state-02"></a>
### P2 · [SD-STATE-02](state-02-review.md)

Подтверждены условия версии и фазы журнала и отдельные пределы восстановления. При изменении S2 пересмотреть зависимость от общей очереди.

DocumentPromotionRecoveryIT 6, DataframeImportRecoveryServiceTest 2, JdbcObservationRegistrationStoreIT 9

<a id="state-03"></a>
### P3 · [SD-STATE-03](state-03-review.md)

Сверены версии 19 и 15 и тесты запрета понижения. Две успешные миграции не доказывают совместимость восстановленных файлов.

SqliteUserVersionSchemaMigratorIT 8, DataframeSchemaReconcilerIT 20

<a id="state-04"></a>
### P4 · [SD-STATE-04](state-04-review.md)

Сверены 12 ч в шаблоне, перекос 2 с, ограничение 30 с и тесты отката. Опциональное доверенное время влияет на восстановление E2.

JdbcLifecycleRuntimeIT 16, DocumentPromotionRecoveryIT 6, HostTimeEvidenceFileTest 7

<a id="state-05"></a>
### P5 · [SD-STATE-05](state-05-review.md)

Проверены пакет регистраций 1000 и зависимость защиты от настроенных назначений. Для повтора C4 также нужны сохранённые итоговые свидетельства до очистки импорта.

LifecycleHistoryRetentionSchedulerTest 2, SliceRetentionServiceTest 2, JdbcLifecycleRuntimeIT 16, DataframeImportRetentionServiceTest 3, SmbManagedImportSourceLifecycleIT 14

<a id="state-06"></a>
### P6 · [SD-STATE-06](state-06-review.md)

Сверены тесты объединения сигналов и ожидание закрытия детектора пять секунд. Запрос прерывания не подтверждает остановку транспорта.

RemoteFetchDetectionCoordinatorTest 7, DaemonPublishSchedulerTest 10, LifecycleDeadlineSchedulerTest 8

<a id="out-01"></a>
### E1 · [SD-OUT-01](out-01-review.md)

Проверены локальная блокировка проекции и тесты сбоя подтверждения. Отдельным процессам записи по-прежнему требуется координация владения.

MutableProjectionOwnershipIT 9, CsvArtifactProjectionIT 10, GenerationOwnedArtifactProjectionTest 7

<a id="out-02"></a>
### E2 · [SD-OUT-02](out-02-review.md)

Уточнить восстановление по P4. Тест trustedRecoveryDiscardsUnpublishedStagingAndCompletesAlreadyVisibleSlice подтверждает удаление неопубликованной подготовки и завершение видимой выдачи при доверенном времени.

CsvArtifactSliceWriterIT 21, JacksonSliceManifestCodecIT 8, ReusableExportSlotIntegrationIT 1, ExportRunRecoveryServiceTest 18

<a id="out-03"></a>
### E3 · [SD-OUT-03](out-03-review.md)

Проверены тесты восстановления после сбоя и несовпадения маркера. При совпадении существующего маркера полную проверку содержимого выполняет получатель.

ArtifactPublishServiceTest 23, JdbcPublishLedgerIT 11, SmbFileTransportIT 14

<a id="out-04"></a>
### E4 · [SD-OUT-04](out-04-review.md)

Проект SI-3. Проверить решение фактического получателя. Независимое ревью открыто.

B-01, B-02, C-01 ожидают выполнения.

<a id="ops-01"></a>
### O1 · [SD-OPS-01](ops-01-review.md)

Проверены выход 78 при неполном списке и отказ для индексированных источников бинов в IocConfigurationContextIT. Переопределения зависят от установки.

IocConfigurationContextIT 11

<a id="ops-02"></a>
### O2 · [SD-OPS-02](ops-02-review.md)

Проверены блокировка flock и контроль активности и здоровья после обеих попыток запуска в apply. Базы этим не восстанавливаются.

packaging-contract-test.sh ✓, IocConfigurationContextIT 11

<a id="ops-03"></a>
### O3 · [SD-OPS-03](ops-03-review.md)

Обе фабрики проверяют шифрование до открытия ресурса. Модульные тесты охватывают отказ без шифрования. Права проверяются на стенде.

SmbjShareClientFactoryTest 9, SmbjChangeNotifySessionFactoryTest 7, SmbEncryptionContractIT 0/1

<a id="ops-04"></a>
### O4 · [SD-OPS-04](ops-04-review.md)

Сопоставлены HTTP 200 для DEGRADED и проверка общего статуса CLI. После тестов DOWN и отсутствующего статуса остаётся проверка точного профиля деградации.

HealthCommandTest 11, SyncHealthIndicatorTest 16, DataframeImportHealthIndicatorTest 4

<a id="ops-05"></a>
### O5 · [SD-OPS-05](ops-05-review.md)

Подтверждены условия TRACE и передача причин. Тесты маскировки полей не подтверждают безопасность свободного текста исключений.

RedactingDiagnosticContextFormatterTest 16, LoggingPipelineDecisionTracerTest 5, LoggingDiagnosticSinkTest 17

<a id="ops-06"></a>
### O6 · [SD-OPS-06](ops-06-review.md)

Проверены варианты закрепления Java, ограничения службы и тесты пары с парсером. Сопутствующая контрольная сумма сама по себе не подтверждает происхождение.

packaging-contract-test.sh ✓, ParserBundleIT 20

<a id="ops-07"></a>
### O7 · [SD-OPS-07](ops-07-review.md)

Подтверждены необязательный успех остановки перед удалением и отдельные блокировки развёртывания. Перед удалением нужно независимое подтверждение остановки писателей.

deploy-local-activation-test.sh ✓, packaging-contract-test.sh ✓

<a id="lib-01"></a>
### L1 · [SD-LIB-01](lib-01-review.md)

Лимит исключает уже переданную задачу даже до её запуска. Ноль допускает одну задачу на ключ. Проверка со свободным потоком не подтверждает общего предела ключей.

BoundedKeyedSerialExecutorTest 14, SpringControlEventPublisherTest 16, SpringControlEventPublisherIT 4

<a id="lib-02"></a>
### L2 · [SD-LIB-02](lib-02-review.md)

При бюджете один проверено сохранение сводных сигналов. Детали OPERATION вне бюджета, urlComponents сохраняет фрагменты. Общий объём и полное маскирование проверить отдельно.

BoundedNotificationTest 31, LogRedactionTest 22, MdcScopeTest 9

<a id="lib-03"></a>
### L3 · [SD-LIB-03](lib-03-review.md)

PropertyInspection отделяет полноту перечисления от неоднозначных и неизвестных имён. Ошибки перечисления передаются вызывающему. Полнота и тесты составных источников не подтверждают успешное связывание.

PropertyInspectionTest 13, PropertySchemaTest 6, MigrationInspectionTest 13

<a id="lib-04"></a>
### L4 · [SD-LIB-04](lib-04-review.md)

TrustedTime проверяет свежесть новых свидетельств. Повтор того же основания допускает успех без обновления возраста или доказательства. Проверить обе ветви и оценивать доверие независимо от confirm.

TrustedTimeTest 17, LinuxCheckpointIT 1

<a id="effects"></a>
## Обратная проверка и оставшиеся решения

- **Входной каталог и парсер.** В D3 сходятся локальные писатели и S1. Сканер продолжает обход в обоих режимах. Сохранить [OPS-12](../../../ru/KNOWN-ISSUES.md#ops-12) для конкурирующих писателей. D2 меняет версию журнала. D1 использует снимок и IPC согласованной пары перед D4 и D5. SEC-INP-2 и [SRC-2](../../../ru/KNOWN-ISSUES.md#src-2) подтверждены на ограниченном профиле. До сравнения явного набора модулей по [SRC-1](../../../ru/KNOWN-ISSUES.md#src-1) сохраняется широкий состав Tika. У парсера 24 записи метаданных Tika. Это не доказывает вызов и квалификацию каждого парсера. [QUAL-REVIEW-1](../../../ru/KNOWN-ISSUES.md#qual-review-1) остаётся отдельно.
- **SQLite и очистка.** От P1 вернулись к прямому извлечению и управляемой записи документа по артефактам либо общей записи C3. P2 сверяет служебный журнал с каноническими квитанциями. P3 и O7 восстанавливают обе БД. C1 и S3 предполагают неизменность содержимого при копировании. Размер и время не удостоверяют намерение поставщика. Повтор C4 зависит от сохранённых свидетельств. По SEC-DATA-3 в P5 удаляют точные терминальные объекты до освобождения локальных свидетельств ([OPS-9](../../../ru/KNOWN-ISSUES.md#ops-9)). Семантику сервера и запрет доступа поставщику проверяют отдельно по [OPS-8](../../../ru/KNOWN-ISSUES.md#ops-8). При изменении порядка S2 пересмотреть C3, C4 и P2.
- **Время и выдача.** Издатель хоста и идентичность загрузки дают вход L4. P4 отвечает за нижнюю границу UTC, активацию и допуск E1 и E2. Потеря доверия должна быть видна в O4. Сохранить [ING-16](../../../ru/KNOWN-ISSUES.md#ing-16) независимо от успеха контрольной точки. От файла потребителя E3 проверять манифест, маркер, назначение и сохранённый срез. O3 защищает транспорт. Потребитель сверяет байты. P6 и L1 ускоряют работу без замены долговременных свидетельств. O1/O2 задают действующую политику. L2/O5 и L3 ограничивают раскрытие в диагностике.
- **Выпуск.** От O6 и потребителей библиотек вернулись к BLD4 и BLD5, затем к BLD1–3. Локальный аннотированный тег v0.3.0 указывает на b98072e2. [Запись выпуска](../../../../.github/release-evidence/0.3.0.md#published-release-2026-12-05) подтверждает SEC-REL-1 для того архива и SEC-REL-2 для того кандидата. Действующие настройки сервера и среду заново не квалифицировали. Клиенты библиотек работают в своей области доверия. Пересмотреть B3/B6 при добавлении удалённого API, брокера или новых полномочий публикации.

- **Проект применения.** От решения [E4](out-04-review.md) проследить получателя, назначение, ревизию и срок до исходных полномочий и действующего исправления. Зафиксировать разрывы. До предоставления права блокировки провести независимую проверку E4.

<a id="probe"></a>
### C4 and O4 · [OPS-10](../../../ru/KNOWN-ISSUES.md#ops-10)

Локальная проверка использовала JdbcImportStatusReader из пакета, SQLite JDBC 3.54.1.0, таблицу в памяти, часы на 1000 мс от начала эпохи и одну запись SNAPSHOT_PINNED. На JDK 21.0.11 и 21.0.13.1 до вставки счётчики пусты, после вставки получена единица с задержкой 2 с для срока 3000 или 0 с для 500. SQL NULL вызвал `java.sql.SQLException: Bad value for type Long`. Воспроизведён сбой чтения. Совместную проверку CLI и Actuator ещё предстоит провести. Решение об отсрочке сохраняется.
