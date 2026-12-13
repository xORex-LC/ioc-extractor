# SD-DOC-03 · Владение файлом и завершение приёма

[English](../../requirements/SD-DOC-03.md) · [Ревью](../verification/doc-03-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-03)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-13 · SI-2 · 6899d35d |
| Владелец всех пунктов | Приём демона и эксплуатация |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#doc-03) · [RISK-REGISTER](../RISK-REGISTER.md#doc-03) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B1 B6 · Локальный писатель или S1 → общий каталог → частный захват → D1 → архив или отказ. Публикация завершает полномочия писателя.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-DOC-03.1 | DATA · MUST · High | RISK-DOC-31 | Поставщик публикует закрытые файлы. Исключить временные имена и отложить файлы моложе настроенного периода по mtime (шаблон 2 с). Равенство удовлетворяет только проверке возраста. |
| SD-DOC-03.2 | REC · MUST · High | RISK-DOC-32 | При неоднозначном восстановлении обработчик останавливает продвижение и сохраняет оба файла до сверки. |

<a id="owners"></a>
## 3. Ответственность и выбор

Писателям согласовать с S1 атомарное переименование из исключённого временного файла. Увеличение паузы задержит приём без гарантии полноты.

<a id="failure"></a>
## 4. Отказ и восстановление

Оставить очередь видимой при насыщении. После перезапуска сверить владение, сохранить противоречивые свидетельства и исключить двойную архивацию.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [IngestFlowConfiguration](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/IngestFlowConfiguration.java), [BoundedInboxScanner](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/BoundedInboxScanner.java), [IngestFileListFilter](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/IngestFileListFilter.java) | [IngestFileListFilterIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/IngestFileListFilterIT.java) | B-01, C-01 |
| .2 | [FileSystemSourceLifecycle](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/FileSystemSourceLifecycle.java), [OrderedDocumentAdmissionHandler](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/OrderedDocumentAdmissionHandler.java), [DocumentAdmissionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/admission/DocumentAdmissionService.java) | [FileSystemSourceLifecycleIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/FileSystemSourceLifecycleIT.java), [FileSourceMessageHandlerIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/FileSourceMessageHandlerIT.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-03) · [Меры, тесты и ограничения](../verification/doc-03-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | При фиксированных часах проверить исключение старого .part и допуск конечного имени в 2000 мс после отказа в 1999 мс. |
| B-02 | .2 | Прервать после захвата и перемещения. Сверить ранг, хеши и итог с заменой и без неё. Исключить чужое перемещение. |
| C-01 | Все | Эксплуатация подтверждает атомарный перенос на целевых томах и закрывает писателю доступ к захватам, архиву и отчётам отказа. Подать документ .csv и управляемую поставку в соответствующие каталоги. Проверить права записи, закрытие и стабилизацию. Исключить пересечение каталогов и непредусмотренный приём по второму пути. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/doc-03-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.
