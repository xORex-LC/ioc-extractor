# SD-CSV-01 · Захват и снимок локального CSV

[English](../../verification/csv-01-review.md) · [SD-CSV-01](../requirements/SD-CSV-01.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-01)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-14 · 440b1d51 · Допуск импорта и файловый адаптер

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#csv-01) · [THREAT-REGISTER](../THREAT-REGISTER.md#csv-01) · [RISK-REGISTER](../RISK-REGISTER.md#csv-01)

4–6 · [Варианты решения](../requirements/SD-CSV-01.md#owners) · [Восстановление](../requirements/SD-CSV-01.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

В шаблоне импорт выключен, предел снимка 256 МиБ. claim сверяет обычный файл перед атомарным переносом. copyBounded считает байты. materialize сверяет размер, mtime и ключ файла до и после. Публикация атомарная с подтверждением SHA-256.

[DataframeImportAdmissionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java), [LocalManagedImportSourceLifecycle](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalManagedImportSourceLifecycle.java), [StrictAtomicFileOwnership](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/StrictAtomicFileOwnership.java), [LocalFilesystemImportSnapshotStore](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalFilesystemImportSnapshotStore.java), [application.yml](../../../../packaging/templates/application.yml)

unsupportedAtomicOwnershipHasNoCopyFallback и producerMutationAndDiskFullLeaveNoPublishedSnapshot проверяют отказы. Эксплуатации проверить свойства целевого тома.

[LocalManagedImportSourceLifecycleIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalManagedImportSourceLifecycleIT.java), [LocalFilesystemImportSnapshotStoreIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalFilesystemImportSnapshotStoreIT.java)

**FIND-CSV-11** · Medium · Допуск импорта и файловый адаптер · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#csv-01) · [Условия возврата](../requirements/SD-CSV-01.md#acceptance)

<a id="local"></a>
### Владение локальным файлом · 2026-12-14 · 440b1d51

Обе базы SQLite открывали заново в отдельных JVM. При остановке после атомарного переноса и после копирования до закрепления снимка сохранились ID поставки, номер в очереди, порядок регистрации и хеш оригинала. При пробном лимите 64 байта файлы в 63 и 64 байта дали полные снимки. При 65 байтах, имитации ошибки записи и изменении файла во время копирования снимок не публиковался и не закреплялся. Ни один опыт только с допуском не создал квитанцию фиксации.

**[FIND-SMB-13](smb-import-queue-review.md#finding-13) · High · В B-01 служба нарушает общее [правило владения](smb-import-queue-review.md#ownership).** Расхождение подтверждено и в `CLAIMING`, пока снимка ещё нет. [LocalManagedImportSourceLifecycle](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalManagedImportSourceLifecycle.java#L192) обнаружил два файла и сохранил оба. [DataframeImportAdmissionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java#L145) назначил повторы. Пока замена оставалась на месте, три повтора не закрепили снимок. В отдельном опыте замену убрали из входного каталога. Перед сроком повтора оригинал ещё ждал, в срок служба автоматически закрепила его без разбора конфликта оператором. Подмены и перезаписи не наблюдали.

<a id="queue"></a>
### Продвижение других локальных источников

**[FIND-SMB-03](smb-import-queue-review.md#finding-03) · High · В B-02 служба нарушает [S2](../requirements/SD-SMB-02.md#requirements).** Поставка в 65 байт осталась в `CLAIMING`. Второй локальный источник дошёл до `SNAPSHOT_PINNED`. [DataframeImportProcessingService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportProcessingService.java#L131) выбрал начало общей очереди. Повторные вызовы обработки, в том числе после перезапуска, оставили вторую поставку без квитанции. Отдельно она завершилась с одной квитанцией и одной маской. Лимит файла сработал. Задержка затронула другой источник.

Оба замечания остаются в S2. Требуются устойчивая блокировка до решения оператора и независимое продвижение с FIFO по каждому источнику. Общую ёмкость проверять в S3, восстановление фиксации в C3. FIND-CSV-11 остаётся открытым. Управляемые остановки и имитация ошибок не покрывают потерю питания, реальное заполнение тома, права каталогов и параллельную запись. Атомарный перенос проверить на каждом целевом томе с реальными ролями поставщика и службы.

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **FAIL · FIND-SMB-03, FIND-SMB-13**. До утверждения устранить общие расхождения и пересмотреть оставшийся пробел в свидетельствах и остаточные риски.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
