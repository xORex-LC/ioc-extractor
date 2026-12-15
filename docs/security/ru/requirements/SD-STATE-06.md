# SD-STATE-06 · Управляющие события и сверка

[English](../../requirements/SD-STATE-06.md) · [Ревью](../verification/state-06-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-06)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-14 · SI-2 · `440b1d51` |
| Владелец всех пунктов | Bootstrap и приложение |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#state-06) · [RISK-REGISTER](../RISK-REGISTER.md#state-06) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B1 B2 B5 · Сигналы приёма, жизненного цикла и SMB → слушатели Spring и таймеры → разрешённая работа приложения. События инициируют проверку.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-STATE-06.1 | REC · MUST · High | RISK-STATE-61 | Слушатели и таймеры сверяются с единым источником до изменений, пропуски восполняются сверкой. |
| SD-STATE-06.2 | RES · MUST · High | RISK-STATE-62 | Координатор исключает параллельное обнаружение для одного источника и новые запуски после закрытия. |

<a id="owners"></a>
## 3. Ответственность и выбор

Приложению оставить периодическую сверку с затратами на опрос. Работа только по событиям требует гарантий доставки сверх L1 и меняет S1 и E3.

<a id="failure"></a>
## 4. Отказ и восстановление

После запуска восстановиться по сохранённой работе. При закрытии обнаружения отменяется расписание, после ожидания до 5 с запрашивается прерывание. Завершение проверить отдельно.

Предложение для C-01. Закрывать приём новой работы до остановки зависимостей. Позднее событие считать подсказкой и при перезапуске выполнять сверку. Если требуется дождаться работы, сохранять зависимости до завершения потоков и явно сообщать о превышении времени ожидания.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [EventCoordinationConfig](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/EventCoordinationConfig.java), [LifecycleDeadlineScheduler](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/LifecycleDeadlineScheduler.java), [DaemonExportScheduler](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DaemonExportScheduler.java) | [RemoteFetchDetectionCoordinatorTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/RemoteFetchDetectionCoordinatorTest.java), [DaemonPublishSchedulerTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DaemonPublishSchedulerTest.java), [LifecycleDeadlineSchedulerTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/LifecycleDeadlineSchedulerTest.java) | B-01, C-01 |
| .2 | [RemoteFetchDetectionCoordinator](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/RemoteFetchDetectionCoordinator.java), [DaemonPublishScheduler](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DaemonPublishScheduler.java) | [RemoteFetchDetectionCoordinatorTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/RemoteFetchDetectionCoordinatorTest.java), [DaemonPublishSchedulerTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DaemonPublishSchedulerTest.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-06) · [Меры, тесты и ограничения](../verification/state-06-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | Пропустить, затем продублировать событие завершения. После сверки и перезапуска проверить один устойчивый итог доставки. Включить отказ при заполненной очереди и сопоставить вызовы транспорта с журналом. |
| B-02 | .2 | Задержать обход, повторить сигналы и отпустить. Проверить один отложенный обход, продвижение другого ключа при наличии ресурсов и отсутствие запуска после закрытия. Задержать начатый обход до возврата из close и отдельно зафиксировать поздние события. |
| C-01 | Все | Эксплуатация проверяет устранение отставания и завершение процессов при перезапуске с уведомлениями и без них. Проверить порядок остановки и судьбу поздних событий у слушателя и транспорта. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/state-06-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.

2026-12-14 · [Заполнение очереди и позднее завершение](../verification/state-06-review.md#shutdown).
