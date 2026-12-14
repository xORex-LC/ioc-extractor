# SD-OUT-02 · Неизменяемый экспорт и идентичность

[English](../../requirements/SD-OUT-02.md) · [Ревью](../verification/out-02-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#out-02)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-13 · SI-2 · 6899d35d |
| Владелец всех пунктов | Экспорт, JDBC и CSV |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#out-02) · [RISK-REGISTER](../RISK-REGISTER.md#out-02) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B5 B6 · Экспорт CLI или демона → профиль → канонический снимок → подготовка → срез для E3. Корень экспорта под исключительным контролем.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-OUT-02.1 | DATA · MUST · High | RISK-OUT-21 | Писатель атомарно публикует внутри профиля. Потребители отклоняют расхождение маркера, манифеста или состава файлов. |
| SD-OUT-02.2 | DATA · MUST · High | RISK-OUT-22 | Разрешить SKIPPED только при равных плане, охваченных ревизиях и содержимом. Исключить слот как канонический ID. |

<a id="owners"></a>
## 3. Ответственность и выбор

Владельцу экспорта потребовать закрытые каталоги либо определить удостоверение автора при других писателях. Хеш не удостоверяет автора.

<a id="failure"></a>
## 4. Отказ и восстановление

Восстанавливать проверенную подготовку в том же профиле, если это разрешено. При Trusted Time после рестарта отбросить неопубликованную подготовку и сверить уже видимые срезы. Сохранять прежние срезы при повторе слотов.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [CsvArtifactSliceWriter](../../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/out/sink/csv/CsvArtifactSliceWriter.java), [SliceTreeVerifier](../../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/out/sink/csv/SliceTreeVerifier.java), [JacksonSliceManifestCodec](../../../../adapters/adapter-manifest-json-jackson/src/main/java/com/iocextractor/adapter/out/manifest/json/JacksonSliceManifestCodec.java), [FileSystemCompletedSliceCatalog](../../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/out/sink/csv/FileSystemCompletedSliceCatalog.java), [ExportRunRecoveryService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/export/ExportRunRecoveryService.java) | [CsvArtifactSliceWriterIT](../../../../adapters/adapter-csv/src/test/java/com/iocextractor/adapter/out/sink/csv/CsvArtifactSliceWriterIT.java), [JacksonSliceManifestCodecIT](../../../../adapters/adapter-manifest-json-jackson/src/test/java/com/iocextractor/adapter/out/manifest/json/JacksonSliceManifestCodecIT.java), [ExportRunRecoveryServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/export/ExportRunRecoveryServiceTest.java) | B-01, C-01 |
| .2 | [ExportService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/export/ExportService.java), [ExportChangeDetector](../../../../core/ioc-application/src/main/java/com/iocextractor/application/export/ExportChangeDetector.java), [JdbcExportSlotRegistry](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcExportSlotRegistry.java) | [ReusableExportSlotIntegrationIT](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/ReusableExportSlotIntegrationIT.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#out-02) · [Меры, тесты и ограничения](../verification/out-02-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | Сравнить корректное дерево с изменёнными, лишними и отсутствующими файлами. Строгий поиск отклоняет неверное дерево без новой работы на публикацию. Повторить запуск до и после публикации в P4. При Trusted Time прерванную операцию можно завершить по уже видимому результату. Отозвать доверие ко времени после подготовки. Сверить прогресс, хеши файлов и ID запуска после восстановления и следующего экспорта. |
| B-02 | .2 | Повторить неизменный экспорт, затем вернуть истёкшую строку с теми же байтами и новой ревизией. После восстановления нужен отдельный срез при сохранении прежних байтов. |
| C-01 | Все | Эксплуатация проверяет права, атомарное перемещение и независимую сверку хешей на установленном томе до включения E3. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/out-02-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.

14.12.2026 · Уточнены предложенные проверки после [локального разбора](../verification/out-02-review.md#residual).
