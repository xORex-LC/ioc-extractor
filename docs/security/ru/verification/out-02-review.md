# SD-OUT-02 · Неизменяемый экспорт и идентичность

[English](../../verification/out-02-review.md) · [SD-OUT-02](../requirements/SD-OUT-02.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#out-02)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Экспорт, JDBC и CSV

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#out-02) · [THREAT-REGISTER](../THREAT-REGISTER.md#out-02) · [RISK-REGISTER](../RISK-REGISTER.md#out-02)

4–6 · [Варианты решения](../requirements/SD-OUT-02.md#owners) · [Восстановление](../requirements/SD-OUT-02.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Шаблон задаёт var/export и полные профили. Проверяются план, ревизии и содержимое. SliceTreeVerifier сверяет состав и SHA-256. Обнаружение имени не проверяет данные.

[ExportService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/export/ExportService.java), [ExportChangeDetector](../../../../core/ioc-application/src/main/java/com/iocextractor/application/export/ExportChangeDetector.java), [JdbcExportSlotRegistry](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcExportSlotRegistry.java), [CsvArtifactSliceWriter](../../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/out/sink/csv/CsvArtifactSliceWriter.java), [SliceTreeVerifier](../../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/out/sink/csv/SliceTreeVerifier.java), [JacksonSliceManifestCodec](../../../../adapters/adapter-manifest-json-jackson/src/main/java/com/iocextractor/adapter/out/manifest/json/JacksonSliceManifestCodec.java), [FileSystemCompletedSliceCatalog](../../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/out/sink/csv/FileSystemCompletedSliceCatalog.java), [ExportRunRecoveryService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/export/ExportRunRecoveryService.java)

Тесты отклоняют дубли свойств JSON, отсутствие атомарного перемещения и неполное дерево, сохраняют байты при повторе слотов. Экспорту проверить целевую ФС.

[CsvArtifactSliceWriterIT](../../../../adapters/adapter-csv/src/test/java/com/iocextractor/adapter/out/sink/csv/CsvArtifactSliceWriterIT.java), [JacksonSliceManifestCodecIT](../../../../adapters/adapter-manifest-json-jackson/src/test/java/com/iocextractor/adapter/out/manifest/json/JacksonSliceManifestCodecIT.java), [ReusableExportSlotIntegrationIT](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/ReusableExportSlotIntegrationIT.java), [ExportRunRecoveryServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/export/ExportRunRecoveryServiceTest.java)

**FIND-OUT-21** · Medium · Экспорт, JDBC и CSV · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#out-02) · [Условия возврата](../requirements/SD-OUT-02.md#acceptance)

В [G05](out-03-review.md#g05) сопоставлены поиск и строгая проверка двух ревизий с одинаковым CSV. Перед использованием проверить выбранный срез. Получателю нужна отдельная история.

<a id="residual"></a>
### E2 · Восстановление при публикации с Trusted Time

14.12.2026 · `440b1d51` · SI-2 · Частичная проверка B-01. В каждом из трёх локальных опытов использовали две JVM, синтетический документ, срок действия 12 часов, тестовые свидетельства хоста, JDBC и запись CSV. В первой JVM прерывали экспорт после подготовки среза на границе записи. Процессы завершались штатно. Во второй JVM запускали восстановление демона на тех же файлах.

| Граница | Сохранённый результат и следующий экспорт |
|---|---|
| До публикации | В служебном журнале STAGED. Временное дерево с манифестом и `_SUCCESS` удалено. При восстановлении запуск получил FAILED. Новый запуск завершился с другим ID и теми же байтами CSV. |
| После публикации до подтверждения в журнале | В журнале также STAGED. Восстановление завершило исходный видимый срез. Хеши всех файлов сохранились. Следующий экспорт вернул SKIPPED. |
| Отзыв доверия ко времени после подготовки | Существенная коррекция лишила подтверждение силы. Публикация отложена, временные файлы удалены, запуск завершился ошибкой без видимого среза. После [восстановления времени](state-04-review.md#residual) новый запуск прошёл. |

[Чтение снимка](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcSnapshotSliceReader.java#L174) передаёт проверку полномочий на публикацию [компоненту записи](../../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/out/sink/csv/CsvArtifactSliceWriter.java#L214). [Восстановление](../../../../core/ioc-application/src/main/java/com/iocextractor/application/export/ExportRunRecoveryService.java#L177) различает подготовленный и видимый результаты. В первых двух опытах после перезапуска действовал ограниченный режим HOLDOVER без нового файла времени.

Независимо прочитали шесть пар БД. В каждом опыте сохранились каноническая строка, происхождение, слот и ревизии. Для каждого итогового среза совпали маркер, манифест, хеши трёх CSV и три записи прогресса. Вместе с маркером проверять конечное расположение. Для FIND-OUT-21 остаются проверки тома установки, аварийного прерывания и потребителей. Внешнюю доставку и приёмку у получателя не проверяли.

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
