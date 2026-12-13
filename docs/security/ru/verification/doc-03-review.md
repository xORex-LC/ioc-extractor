# SD-DOC-03 · Владение файлом и завершение приёма

[English](../../verification/doc-03-review.md) · [SD-DOC-03](../requirements/SD-DOC-03.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-03)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Приём демона и эксплуатация

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#doc-03) · [THREAT-REGISTER](../THREAT-REGISTER.md#doc-03) · [RISK-REGISTER](../RISK-REGISTER.md#doc-03)

4–6 · [Варианты решения](../requirements/SD-DOC-03.md#owners) · [Восстановление](../requirements/SD-DOC-03.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Spring Integration просматривает до max(256, maxMessagesPerPoll) записей за вызов сканера. Необязательные уведомления занимают до половины. Обход продолжается в обоих режимах. По шаблону возраст mtime ≥ 2 с. sealClaim закрепляет частную копию для хеширования.

[IngestFlowConfiguration](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/IngestFlowConfiguration.java), [BoundedInboxScanner](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/BoundedInboxScanner.java), [IngestFileListFilter](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/IngestFileListFilter.java), [FileSystemSourceLifecycle](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/FileSystemSourceLifecycle.java), [OrderedDocumentAdmissionHandler](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/OrderedDocumentAdmissionHandler.java), [DocumentAdmissionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/admission/DocumentAdmissionService.java), [application.yml](../../../../packaging/templates/application.yml)

boundedScannerContinuesFromItsLastDirectoryPosition проверяет оба режима. restartDoesNotClaimReplacementAtReservedInboxPath проверяет перезапуск. Эксплуатации подтвердить профиль установки.

[IngestFileListFilterIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/IngestFileListFilterIT.java), [FileSystemSourceLifecycleIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/FileSystemSourceLifecycleIT.java), [FileSourceMessageHandlerIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/FileSourceMessageHandlerIT.java)

**FIND-DOC-31** · Medium · Приём демона и эксплуатация · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#doc-03) · [Условия возврата](../requirements/SD-DOC-03.md#acceptance)

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
