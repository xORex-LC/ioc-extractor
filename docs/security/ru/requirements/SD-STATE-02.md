# SD-STATE-02 · Восстановление допуска

[English](../../requirements/SD-STATE-02.md) · [Ревью](../verification/state-02-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-02)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-13 · SI-2 · 6899d35d |
| Владелец всех пунктов | Приложение и JDBC |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#state-02) · [RISK-REGISTER](../RISK-REGISTER.md#state-02) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B1 B2 B6 · Перезапуск демона → захват в служебной БД → регистрация и подтверждение в БД данных → завершение работы с источником. Обе БД одной установки.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-STATE-02.1 | REC · MUST · Critical | RISK-STATE-21 | Восстановление сверяет прежние изменения до повтора и приостанавливается при противоречии. |
| SD-STATE-02.2 | REC · MUST · High | RISK-STATE-22 | Для изменения журнала проверять владение и ожидаемое состояние. Отклонять устаревший переход. |

<a id="owners"></a>
## 3. Ответственность и выбор

Хранилищу сохранить независимое доказательство между P1 и P3. По одному статусу журнала дешевле читать, но нельзя различить исходы сбоя. Пересмотреть при разделении очередей S2.

<a id="failure"></a>
## 4. Отказ и восстановление

Продолжать с пропущенного шага. Сохранять спорный захват до выяснения. При конфликте перечитать состояние.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [DocumentPromotionCoordinator](../../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/DocumentPromotionCoordinator.java), [DataframeImportRecoveryService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportRecoveryService.java), [JdbcImportCommitEvidenceStore](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportCommitEvidenceStore.java) | [DocumentPromotionRecoveryIT](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DocumentPromotionRecoveryIT.java), [DataframeImportRecoveryServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportRecoveryServiceTest.java), [JdbcObservationRegistrationStoreIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcObservationRegistrationStoreIT.java) | B-01, C-01 |
| .2 | [JdbcDocumentAdmissionJournal](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentAdmissionJournal.java), [JdbcImportDeliveryLedger](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportDeliveryLedger.java) | [DocumentPromotionRecoveryIT](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DocumentPromotionRecoveryIT.java), [DataframeImportRecoveryServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportRecoveryServiceTest.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-02) · [Меры, тесты и ограничения](../verification/state-02-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | Перезапустить до и после подтверждения. Сверить квитанцию, ID и ревизии. При несовпадающем тестовом плане исключить новую запись. Различить подтверждённое отсутствие, недоступность и противоречие. При недоступности ждать, при конфликте сохранить владение. Исключить повторное применение. |
| B-02 | .2 | Запустить два перехода одной версии. После открытия сверить один успех и сохранённый порядок регистрации. |
| C-01 | Все | Эксплуатация перезапускает стенд с ожидающими локальными и SMB-поставками. Сверяет завершение по обеим БД и сохранённым файлам. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/state-02-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.
