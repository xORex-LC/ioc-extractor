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

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
