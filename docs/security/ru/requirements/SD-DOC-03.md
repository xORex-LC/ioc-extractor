# SD-DOC-03 · Владение файлом и завершение приёма

[English](../../requirements/SD-DOC-03.md) · [Ревью](../verification/doc-03-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-03)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-14 · SI-2 · 440b1d51 |
| Владелец всех пунктов | Приём демона, JDBC и эксплуатация |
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
| SD-DOC-03.3 | REC · MUST · High | RISK-DOC-33 | Каждый поддерживаемый журнал должен сохранять все окончательные решения парсера и сведения о лимитах при перезапуске. При согласованном владении завершить отказ один раз и допустить следующий ранг. |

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
| .3 | [DurableDocumentDispatcher](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/DurableDocumentDispatcher.java#L446), [JdbcDocumentAdmissionJournal](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentAdmissionJournal.java#L94) | [FileSourceMessageHandlerIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/FileSourceMessageHandlerIT.java#L437) · только файловый журнал | B-03, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-03) · [Меры, тесты и ограничения](../verification/doc-03-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | При фиксированных часах проверить исключение старого .part и допуск конечного имени в 2000 мс после отказа в 1999 мс. |
| B-02 | .2 | Прервать после захвата и перемещения. Сверить ранг, хеши и итог с заменой и без неё. Исключить чужое перемещение. |
| B-03 | .3 | Проверить все окончательные исходы парсера с файловым журналом, новой и обновлённой БД JDBC. Добавить следующую заявку и перезапуск. Сверить ранг, попытки парсера, причину, лимит, отчёт и итоговое подтверждение. Подтвердить продвижение без повторного применения прежних операций. |
| C-01 | Все | Эксплуатация подтверждает атомарный перенос на целевых томах и закрывает писателю доступ к захватам, архиву и отчётам отказа. Подать документ .csv и управляемую поставку в соответствующие каталоги. Проверить права записи, закрытие и стабилизацию. Исключить пересечение каталогов и непредусмотренный приём по второму пути. Проверить восстановление ранее удержанной головы на выбранном журнале с сохранением идентичности. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/doc-03-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.

14.12.2026 · Предложены .3 и B-03 для обоих журналов по результатам [локальной проверки](../verification/doc-03-review.md#disposition). Решение открыто.
