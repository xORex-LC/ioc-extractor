# SD-STATE-05 · Хранение и очистка свидетельств

[English](../../verification/state-05-review.md) · [SD-STATE-05](../requirements/SD-STATE-05.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-05)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Обслуживание и хранение

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#state-05) · [THREAT-REGISTER](../THREAT-REGISTER.md#state-05) · [RISK-REGISTER](../RISK-REGISTER.md#state-05)

4–6 · [Варианты решения](../requirements/SD-STATE-05.md#owners) · [Восстановление](../requirements/SD-STATE-05.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Шаблон хранит историю и квитанции 30 дней с ежечасной очисткой. Регистрации удаляются пакетами до 1000 завершённых записей на хранилище. Для срезов действуют возраст свыше 7 суток или выход из тройки последних в профиле с проверкой доставки только при включённой публикации демона и служебном JDBC. Очистка отдельных файлов отключена. Для SMB-импорта удалять точный удалённый терминальный файл до локальных данных и квитанции. Рекурсивное удаление не разрешено.

[LifecycleHistoryRetentionScheduler](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/LifecycleHistoryRetentionScheduler.java), [ObservationRegistrationRetentionScheduler](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/ObservationRegistrationRetentionScheduler.java), [SliceRetentionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/export/SliceRetentionService.java), [RetentionPolicy](../../../../core/ioc-application/src/main/java/com/iocextractor/application/maintenance/RetentionPolicy.java), [PublishLedgerSliceRetentionGuard](../../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/PublishLedgerSliceRetentionGuard.java), [sync.md](../../../../docs/dev/sync.md), [JdbcLifecycleHistoryStore](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleHistoryStore.java), [JdbcDocumentPreparationWorkspaceFactory](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentPreparationWorkspaceFactory.java), [DataframeImportRetentionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportRetentionService.java), [SmbManagedImportSourceLifecycle](../../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportSourceLifecycle.java)

Проверены обработка отставания, пакетное удаление истории и закреплённые срезы. Обслуживанию проверить общую нагрузку.

[LifecycleHistoryRetentionSchedulerTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/LifecycleHistoryRetentionSchedulerTest.java), [SliceRetentionServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/export/SliceRetentionServiceTest.java), [JdbcLifecycleRuntimeIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleRuntimeIT.java), [DataframeImportRetentionServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportRetentionServiceTest.java), [SmbManagedImportSourceLifecycleIT](../../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportSourceLifecycleIT.java)

**FIND-STATE-51** · Medium · Обслуживание и хранение · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#state-05) · [Условия возврата](../requirements/SD-STATE-05.md#acceptance)

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
