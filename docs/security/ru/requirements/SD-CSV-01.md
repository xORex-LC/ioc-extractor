# SD-CSV-01 · Захват и снимок локального CSV

[English](../../requirements/SD-CSV-01.md) · [Ревью](../verification/csv-01-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-01)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-13 · SI-2 · 6899d35d |
| Владелец всех пунктов | Допуск импорта и файловый адаптер |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#csv-01) · [RISK-REGISTER](../RISK-REGISTER.md#csv-01) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B1 B6 · При включённом импорте демон выполняет обход → резервирование позиции → частный захват → снимок для C2. Писатель закрывает файл до передачи.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-CSV-01.1 | TRUST · MUST · High | RISK-CSV-11 | Остановить спорный захват без перезаписи или копирования. Обрабатывать только частные обычные файлы. |
| SD-CSV-01.2 | RES · MUST · High | RISK-CSV-12 | Ограничить байты в потоке и запретить публикацию при превышении или изменении свидетельств. |

<a id="owners"></a>
## 3. Ответственность и выбор

Эксплуатации предпочесть тома с атомарным переносом копированию. Согласовать порядок S2 и общие лимиты S3 отдельно от таймеров транспорта.

<a id="failure"></a>
## 4. Отказ и восстановление

При повторе сохраняется поставка. Одновременное наличие исходника и захвата означает конфликт. Повторное использование снимка требует защищённого хранения. Общая очередь может задержать другие источники.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [DataframeImportAdmissionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java), [LocalManagedImportSourceLifecycle](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalManagedImportSourceLifecycle.java), [StrictAtomicFileOwnership](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/StrictAtomicFileOwnership.java) | [LocalManagedImportSourceLifecycleIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalManagedImportSourceLifecycleIT.java) | B-01, C-01 |
| .2 | [DataframeImportAdmissionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java), [LocalFilesystemImportSnapshotStore](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalFilesystemImportSnapshotStore.java) | [LocalFilesystemImportSnapshotStoreIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalFilesystemImportSnapshotStoreIT.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-01) · [Меры, тесты и ограничения](../verification/csv-01-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | После переноса перезапустить с заменой и без неё. При конфликте сохранить оба файла, иначе использовать прежний ID поставки. |
| B-02 | .2 | На границе сверить хеш с источником. При лишнем байте и отказе диска проверить отсутствие снимка и квитанции C3. |
| C-01 | Все | Эксплуатация проверяет разделение каталогов, атомарность захвата и недоступность снимков писателю после перезапуска. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/csv-01-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.
