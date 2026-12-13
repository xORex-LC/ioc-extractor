# SD-STATE-02 · Восстановление допуска

[English](../../verification/state-02-review.md) · [SD-STATE-02](../requirements/SD-STATE-02.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-02)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Приложение и JDBC

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#state-02) · [THREAT-REGISTER](../THREAT-REGISTER.md#state-02) · [RISK-REGISTER](../RISK-REGISTER.md#state-02)

4–6 · [Варианты решения](../requirements/SD-STATE-02.md#owners) · [Восстановление](../requirements/SD-STATE-02.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Замена записи проверяет событие, версию и фазу. Импорт сверяет захваты перед обработкой начала общей очереди, ограничивая этапы отдельно (пакет 100 в шаблоне). Для документа сверяются записи с планом.

[DocumentPromotionCoordinator](../../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/DocumentPromotionCoordinator.java), [DataframeImportRecoveryService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportRecoveryService.java), [JdbcDocumentAdmissionJournal](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentAdmissionJournal.java), [JdbcImportDeliveryLedger](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportDeliveryLedger.java), [JdbcImportCommitEvidenceStore](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportCommitEvidenceStore.java)

Проверены этапы восстановления документов, ограниченная обработка импорта и устаревшее завершение регистрации. Владельцу JDBC проверить совместное восстановление при конкуренции.

[DocumentPromotionRecoveryIT](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DocumentPromotionRecoveryIT.java), [DataframeImportRecoveryServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportRecoveryServiceTest.java), [JdbcObservationRegistrationStoreIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcObservationRegistrationStoreIT.java)

**FIND-STATE-21** · Medium · Приложение и JDBC · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#state-02) · [Условия возврата](../requirements/SD-STATE-02.md#acceptance)

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **FAIL · RISK-STATE-21**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
