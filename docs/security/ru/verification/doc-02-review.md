# SD-DOC-02 · Просмотр и возобновление приёма документов

[English](../../verification/doc-02-review.md) · [SD-DOC-02](../requirements/SD-DOC-02.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-02)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Владельцы CLI и приёма

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#doc-02) · [THREAT-REGISTER](../THREAT-REGISTER.md#doc-02) · [RISK-REGISTER](../RISK-REGISTER.md#doc-02)

4–6 · [Варианты решения](../requirements/SD-DOC-02.md#owners) · [Восстановление](../requirements/SD-DOC-02.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

AppConfig выбирает файловый журнал ./var/ledger/document-admission по шаблону установки либо JDBC по настройке. Status выбирает указанное наблюдение или первое доступное для восстановления. Замена защищена файловой блокировкой либо условием SQL по наблюдению, версии и фазе. Ту же запись меняет демон. Привязка результата к субъекту через аудит хоста предложена отдельно. Команда выдаёт поля статуса.

[IngestCommand](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/IngestCommand.java), [AppConfig](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/AppConfig.java), [DocumentAdmissionOperations](../../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/admission/DocumentAdmissionOperations.java), [FileDocumentAdmissionJournal](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/FileDocumentAdmissionJournal.java), [JdbcDocumentAdmissionJournal](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentAdmissionJournal.java), [application.yml](../../../../packaging/templates/application.yml)

EarlyCliLauncherTest проверяет обязательные аргументы. DocumentAdmissionCompletionTest охватывает приостановленный успех и конкурентное изменение. FileSourceMessageHandlerIT проверяет устаревшую и актуальную версии. Приёму проверить оба хранилища между процессами.

[EarlyCliLauncherTest](../../../../adapters/adapter-cli-picocli/src/test/java/com/iocextractor/adapter/in/cli/EarlyCliLauncherTest.java), [DocumentAdmissionCompletionTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/ingest/admission/DocumentAdmissionCompletionTest.java), [FileSourceMessageHandlerIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/FileSourceMessageHandlerIT.java)

**FIND-DOC-21** · Medium · Владельцы CLI и приёма · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#doc-02) · [Условия возврата](../requirements/SD-DOC-02.md#acceptance)

В [G08](ops-05-review.md#g08) проверены статус, устаревший и повторный запросы продолжения для файлового и JDBC-журналов в последовательных JVM. Открыты конкуренция, роли хоста и аудит.

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
