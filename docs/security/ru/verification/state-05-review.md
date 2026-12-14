# SD-STATE-05 · Хранение и очистка свидетельств

[English](../../verification/state-05-review.md) · [SD-STATE-05](../requirements/SD-STATE-05.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-05)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-14 · `440b1d51` · Обслуживание и хранение

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#state-05) · [THREAT-REGISTER](../THREAT-REGISTER.md#state-05) · [RISK-REGISTER](../RISK-REGISTER.md#state-05)

4–6 · [Варианты решения](../requirements/SD-STATE-05.md#owners) · [Восстановление](../requirements/SD-STATE-05.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Шаблон хранит историю и квитанции 30 дней с ежечасной очисткой. Регистрации удаляются пакетами до 1000 завершённых записей каждого вида. Для срезов действуют возраст свыше 7 суток или выход из тройки последних в профиле с проверкой доставки только при включённой публикации демона и служебном JDBC. Очистка отдельных файлов отключена. Для SMB-импорта удалять точный удалённый терминальный файл до локальных данных и квитанции. Рекурсивное удаление не разрешено.

[LifecycleHistoryRetentionScheduler](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/LifecycleHistoryRetentionScheduler.java), [ObservationRegistrationRetentionScheduler](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/ObservationRegistrationRetentionScheduler.java), [SliceRetentionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/export/SliceRetentionService.java), [RetentionPolicy](../../../../core/ioc-application/src/main/java/com/iocextractor/application/maintenance/RetentionPolicy.java), [PublishLedgerSliceRetentionGuard](../../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/PublishLedgerSliceRetentionGuard.java), [sync.md](../../../../docs/dev/sync.md), [JdbcLifecycleHistoryStore](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleHistoryStore.java), [JdbcDocumentPreparationWorkspaceFactory](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentPreparationWorkspaceFactory.java), [DataframeImportRetentionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportRetentionService.java), [SmbManagedImportSourceLifecycle](../../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportSourceLifecycle.java)

Проверены обработка отставания, пакетное удаление истории и закреплённые срезы. Обслуживанию проверить общую нагрузку.

[LifecycleHistoryRetentionSchedulerTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/LifecycleHistoryRetentionSchedulerTest.java), [SliceRetentionServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/export/SliceRetentionServiceTest.java), [JdbcLifecycleRuntimeIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleRuntimeIT.java), [DataframeImportRetentionServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportRetentionServiceTest.java), [SmbManagedImportSourceLifecycleIT](../../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportSourceLifecycleIT.java)

**FIND-STATE-51** · Medium · Обслуживание и хранение · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#state-05) · [Условия возврата](../requirements/SD-STATE-05.md#acceptance)

<a id="replay"></a>
### B-03 · Незавершённый повтор и очистка архива

**FIND-STATE-52 · High · RISK-STATE-51 · SD-STATE-05.1 · FAIL** · Импорт и хранение

После регистрации повтора очистка может удалить единственный доступный ему источник. [JdbcImportDeliveryLedger](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportDeliveryLedger.java#L84) отбирает завершённые поставки по возрасту или количеству без учёта зависимых повторов. [DataframeImportRetentionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportRetentionService.java#L73) удаляет внешние данные до условного удаления записи журнала. Для восстановления через [LocalImportTerminalStore](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalImportTerminalStore.java#L121) ещё нужна исходная поставка. [ManagedDataframeImportRuntime](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/ManagedDataframeImportRuntime.java#L119) запускает восстановление и очистку по независимым расписаниям.

На двух изолированных копиях остановили повтор после регистрации до закрепления снимка. Успешная локальная поставка хранилась 30 дней без ограничения количества. Ровно на границе очистка сохранила поставку, а восстановление в новой JVM закрепило снимок с исходной контрольной суммой. На второй копии через миллисекунду после границы очистка удалила архив с отчётом, снимок, квитанцию и запись исходной поставки. После двух попыток восстановления повтор остался в `CLAIMING` без снимка. Каноническая строка сохранилась. Проверен заданный порядок вызовов. Частоту в эксплуатации, аварийное завершение процесса и SMB не проверяли.

Применить [SD-SMB-02.7](../requirements/SD-SMB-02.md#replay). В общем журнале согласовать право на регистрацию повтора и право на очистку. Если очистка уже получила право удаления, отказать до регистрации. Иначе сохранять защиту при перезапуске до снятия зависимости. Перед первым удалением перепроверять право и при неопределённости останавливать очистку. Продление хранения лишь сдвигает границу. Сценарий независим от лимита количества (FIND-SMB-12) и срока действия IOC (FIND-CSV-42).

<a id="batches"></a>
### B-02 · Очистка регистраций

Для каждого вида подготовили 1001 завершённую и одну незавершённую регистрацию. Ровно на границе не удалено ничего. Следующий проход удалил по 1000 каждого вида, всего 3000. После перезапуска очистка удалила ещё три подходящие записи. Отдельно прервали очистку между удалением из базы данных IOC и обновлением журнала документов. После перезапуска очистка завершилась. Записи самих поставок импорта имеют отдельный срок хранения.

**FIND-STATE-53 · Medium · RISK-STATE-52 · SD-STATE-05.2** · Обслуживание и хранение

Защитили первые 1000 регистраций каждого вида синтетическими ссылками на происхождение полей. За три прохода в двух JVM очистка не дошла до свободной 1001-й записи документа и импорта. [JdbcDocumentAdmissionJournal](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentAdmissionJournal.java#L46) и [JdbcObservationAdmissionReferenceStore](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcObservationAdmissionReferenceStore.java#L159) ограничивают выборку до проверки ссылок в [JdbcObservationRegistrationStore](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcObservationRegistrationStore.java#L142). В режиме oneshot ссылки отфильтрованы заранее, свободная запись удалена сразу. После снятия одной ссылки каждого вида ещё два прохода достигли обеих пропущенных записей. Подтверждена остановка продвижения при стабильных ссылках. Заполнение диска не проверяли.

Сохранить ограничение работы за проход и защиту всех действующих ссылок. Рассмотреть сохранение позиции обхода с возвратом к отложенным записям. Отдельно учитывать просмотренные, защищённые и удалённые записи. В C-01 проверить резерв и устранение отставания при постоянной записи.

<a id="slices"></a>
### B-01 · Завершённые срезы

Из четырёх старых срезов для одного получателя очистка удалила только успешно доставленный. Сохранились ожидающий срез и оба среза без записи журнала. После [перезапуска и сверки](state-06-review.md#delivery) оставшиеся три стали доступны для удаления. Проверены включённая публикация, JDBC, постоянный получатель и имитация транспорта. Отключение синхронизации, смена получателя и отказ от доставки требуют отдельной оценки.

**2026-12-14 · P5 и P6** · JDK 21.0.11, выборочно без сети прошли 242 проверки Surefire и 281 Failsafe в 45 классах без пропусков. Дополнительные временные проверки использовали синтетические данные, SQLite и отдельные JVM. Полный реактор, внешние сервисы и ёмкость целевой среды в прогон не входили.

2026-12-14 · Результат выше ограничен неизменным получателем. [E3 · FIND-OUT-32](out-03-review.md#binding) показывает, почему для повтора и очистки нужна единая проверка привязки.

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **FAIL · FIND-STATE-52**. До утверждения подтвердить защиту повтора, продвижение при ограниченном размере пакета и результаты C-01.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
