# SD-CSV-01 · Захват и снимок локального CSV

[English](../../verification/csv-01-review.md) · [SD-CSV-01](../requirements/SD-CSV-01.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-01)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Допуск импорта и файловый адаптер

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#csv-01) · [THREAT-REGISTER](../THREAT-REGISTER.md#csv-01) · [RISK-REGISTER](../RISK-REGISTER.md#csv-01)

4–6 · [Варианты решения](../requirements/SD-CSV-01.md#owners) · [Восстановление](../requirements/SD-CSV-01.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

В шаблоне импорт выключен, предел снимка 256 МиБ. claim сверяет обычный файл перед атомарным переносом. copyBounded считает байты. materialize сверяет размер, mtime и ключ файла до и после. Публикация атомарная с подтверждением SHA-256.

[DataframeImportAdmissionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java), [LocalManagedImportSourceLifecycle](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalManagedImportSourceLifecycle.java), [StrictAtomicFileOwnership](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/StrictAtomicFileOwnership.java), [LocalFilesystemImportSnapshotStore](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalFilesystemImportSnapshotStore.java), [application.yml](../../../../packaging/templates/application.yml)

unsupportedAtomicOwnershipHasNoCopyFallback и producerMutationAndDiskFullLeaveNoPublishedSnapshot проверяют отказы. Эксплуатации проверить свойства целевого тома.

[LocalManagedImportSourceLifecycleIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalManagedImportSourceLifecycleIT.java), [LocalFilesystemImportSnapshotStoreIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalFilesystemImportSnapshotStoreIT.java)

**FIND-CSV-11** · Medium · Допуск импорта и файловый адаптер · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#csv-01) · [Условия возврата](../requirements/SD-CSV-01.md#acceptance)

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
