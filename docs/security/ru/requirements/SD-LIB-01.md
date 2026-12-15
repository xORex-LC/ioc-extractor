# SD-LIB-01 · Исполнение по ключам и обратные вызовы событий

[English](../../requirements/SD-LIB-01.md) · [Ревью](../verification/lib-01-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-01)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-14 · SI-2 · 398bdba1 |
| Владелец всех пунктов | Сопровождающие concurrency, events и адаптера Spring |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#lib-01) · [RISK-REGISTER](../RISK-REGISTER.md#lib-01) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B3 B6 · Клиенты библиотек → ключи и пул вызывающего → обработчик. События сервиса → слушатели Spring → P6. Код одной JVM разделяет полномочия.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-LIB-01.1 | RES · MUST · High | RISK-LIB-11 | Исполнитель отклоняет следующую задачу при заполнении очереди и сохраняет последовательность внутри ключа. |
| SD-LIB-01.2 | REC · MUST · High | RISK-LIB-12 | Клиент продвигает состояние только по независимому подтверждению, включая случай сбоя наблюдателя. |

<a id="owners"></a>
## 3. Ответственность и выбор

Предпочтительно ограничить ключи у клиента. Общий предел библиотеки изменит распределение ресурсов. Сопровождающим уточнить отказ пула и восстановление P6 до BLD5.

<a id="failure"></a>
## 4. Отказ и восстановление

При остановке отклонять новые задачи. После потери сигнала сверяться с хранилищем при запуске. Число ключей ограничивать вне исполнителя.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [BoundedKeyedSerialExecutor](../../../../platform/platform-concurrency/src/main/java/com/iocextractor/platform/concurrent/BoundedKeyedSerialExecutor.java), [SyncConfig](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/SyncConfig.java), [DataframeImportRuntimeConfiguration](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportRuntimeConfiguration.java) | [BoundedKeyedSerialExecutorTest](../../../../platform/platform-concurrency/src/test/java/com/iocextractor/platform/concurrent/BoundedKeyedSerialExecutorTest.java) | B-01, C-01 |
| .2 | [SpringControlEventPublisher](../../../../adapters/adapter-events-spring/src/main/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisher.java), [EventCoordinationConfig](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/EventCoordinationConfig.java) | [SpringControlEventPublisherTest](../../../../adapters/adapter-events-spring/src/test/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisherTest.java), [SpringControlEventPublisherIT](../../../../adapters/adapter-events-spring/src/test/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisherIT.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-01) · [Меры, тесты и ограничения](../verification/lib-01-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | Удержать обработчик, заполнить N мест, отклонить N+1, обслужить иной ключ свободным потоком и сверить FIFO после освобождения. Включить нулевой лимит, сбой обработчика и закрытие во время работы. Различать немедленный отказ и потерю ожидающих задач при последующем отказе пула. |
| B-02 | .2 | Сравнить успех и сбой слушателя с потерей события. После рестарта сверить однократное завершение по хранилищу. При исключениях наблюдателя и отказе очереди считать публикации, передачи пулу и записи у получателя отдельно. Повторить уведомления после перезапуска. |
| C-01 | Все | Владелец клиента проверяет опубликованную связку с пулом, сообщающим об отказе исключением, и восстановление без дублей. Измерить общее число активных ключей и исполнителей у клиента при насыщении и восстановлении P6. Зафиксировать срок ожидания завершения, отдельное подтверждение получателя и оставшиеся записи журнала. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/lib-01-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.

2026-12-14 · [Уточнены проверки потребителя по итогам локального разбора](../verification/lib-01-review.md#admission).
