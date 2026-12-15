# SD-STATE-05 · Хранение и очистка свидетельств

[English](../../requirements/SD-STATE-05.md) · [Ревью](../verification/state-05-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-05)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-14 · SI-2 · `440b1d51` |
| Владелец всех пунктов | Обслуживание и хранение |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#state-05) · [RISK-REGISTER](../RISK-REGISTER.md#state-05) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B1 B2 B6 · Таймеры демона → завершённые регистрации, история, квитанции и срезы → удаление приложением. Каталоги закрыты.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-STATE-05.1 | REC · MUST · Critical | RISK-STATE-51 | Очистка сохраняет активные рабочие области, данные незавершённой доставки и нужные незавершённым запускам свидетельства. |
| SD-STATE-05.2 | RES · MUST · High | RISK-STATE-52 | Ограничить пакеты удаления, сообщать о сбоях. Эксплуатация реагирует до исчерпания резерва. |

<a id="owners"></a>
## 3. Ответственность и выбор

Эксплуатации предусмотреть запас места для восстановления P2 или доставки E3 при превышении сроков вместо принудительного удаления. Сохранить ожидающие срезы перед отключением синхронизации или удалением назначения.

Импорту и хранилищу согласовать права на повтор и удаление в общем журнале. Увеличение срока хранения сохраняет период без защиты. Для очистки сравнить циклический обход с сохранением позиции и ограниченную выборку с предварительной фильтрацией защищённых записей. Оба варианта должны возвращаться к освободившимся записям.

<a id="failure"></a>
## 4. Отказ и восстановление

Сохранять закреплённые данные при перегрузке. После сбоя заново проверить условия удаления и действующие блокировки рабочих областей. Перед удалением записи импорта сверить внешнюю очистку, квитанцию и снимок с C4. ABANDONED может снять удержание без доставки.

До удаления любых данных проверить зависимые повторы. При сбое проверки отложить очистку. После перезапуска восстановить действующие ограничения до возобновления очистки.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [SliceRetentionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/export/SliceRetentionService.java), [PublishLedgerSliceRetentionGuard](../../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/PublishLedgerSliceRetentionGuard.java), [JdbcDocumentPreparationWorkspaceFactory](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentPreparationWorkspaceFactory.java), [DataframeImportRetentionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportRetentionService.java), [SmbManagedImportSourceLifecycle](../../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportSourceLifecycle.java), [JdbcImportDeliveryLedger](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportDeliveryLedger.java#L84), [DataframeImportAdmissionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java#L183) | [SliceRetentionServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/export/SliceRetentionServiceTest.java), [DataframeImportRetentionServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportRetentionServiceTest.java), [SmbManagedImportSourceLifecycleIT](../../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportSourceLifecycleIT.java) | B-01, B-03, C-01 |
| .2 | [LifecycleHistoryRetentionScheduler](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/LifecycleHistoryRetentionScheduler.java), [ObservationRegistrationRetentionScheduler](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/ObservationRegistrationRetentionScheduler.java), [JdbcLifecycleHistoryStore](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleHistoryStore.java), [JdbcObservationRegistrationStore](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcObservationRegistrationStore.java#L142) | [LifecycleHistoryRetentionSchedulerTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/LifecycleHistoryRetentionSchedulerTest.java), [JdbcLifecycleRuntimeIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleRuntimeIT.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-05) · [Меры, тесты и ограничения](../verification/state-05-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | Проверить одинаково старые закреплённый и свободный срезы. Удаляется только свободный, второй доставляется после перезапуска. Включить срезы без записи доставки и провести сверку до снятия защиты. |
| B-02 | .2 | Для 1001 подходящей регистрации каждого вида удалить до 1000 каждого вида за проход и продолжить после прерывания. Защитить первые 1000 и проверить, что очистка достигнет свободной записи при сохранении всех ссылок. |
| B-03 | .1 | Проверить оба порядка регистрации повтора и очистки по возрасту и количеству. Перезапустить до закрепления снимка. Требуется отказ до регистрации либо восстановление проверенных данных. Сохранять свидетельства до снятия последней зависимости. |
| C-01 | Все | Эксплуатация измеряет пик и сохранность данных при пробной остановке доставки. Требуются запас и устранение отставания. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/state-05-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.

2026-12-14 · [Защита повтора и продвижение за пределы защищённых регистраций](../verification/state-05-review.md#replay).
