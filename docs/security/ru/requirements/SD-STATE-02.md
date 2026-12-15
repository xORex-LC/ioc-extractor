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

B1 B2 B6 · Демон сверяет план запуска из служебной БД с журналами допуска документа и обработки источника. В шаблоне установки они файловые, по настройке доступен JDBC. Управляемый CSV использует журнал поставок в служебной БД. Оба пути используют БД данных для регистрации и подтверждений записи. Сохранять согласованный [комплект восстановления](../verification/state-02-review.md#g01).

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-STATE-02.1 | REC · MUST · Critical | RISK-STATE-21 | Применять каждое логическое изменение не более одного раза на зарегистрированную операцию. Перед повтором сверять результат. При неопределённости приостанавливать операцию. Условия приведены в [G01](#g01). |
| SD-STATE-02.2 | REC · MUST · High | RISK-STATE-22 | Для изменения журнала проверять владение и ожидаемое состояние. Отклонять устаревший переход. |

<a id="g01"></a>
### G01 · Условия восстановления по SD-STATE-02.1

**MUST · Critical** для зарегистрированных операций независимо от источника и реализации хранилища.

1. Сохранять устойчивый идентификатор операции при повторах и перезапусках.
2. При техническом повторе исключить повторное применение подтверждённого бизнес-изменения.
3. Сохранять достаточно свидетельств, чтобы после сбоя достоверно определить, какие изменения зафиксированы.
4. При восстановлении сохранять целостность данных, их происхождение, сроки действия и ревизии.
5. При неопределённости результата приостанавливать затронутую операцию до устранения неопределённости.
6. Сообщать об успехе только после выполнения всего обязательного плана.
7. При изменении технологии хранения, структуры данных или способа приёма повторно проверять применимые гарантии.

Одного имени источника или хеша содержимого недостаточно для идентификации
поставки. Отдельно разрешённый повторный импорт получает новый связанный ID.
Граница атомарности определяется для каждого потока в [P1](SD-STATE-01.md#owners).
Допустимость внешнего применения рассматривается отдельно в [E4](SD-OUT-04.md#requirements).

<a id="owners"></a>
## 3. Ответственность и выбор

Приложение связывает ID с планом и решает, можно ли продолжить. Хранилище предоставляет устойчивые подтверждения записи независимо от служебного журнала. Эксплуатация сохраняет комплект восстановления и выясняет причины противоречий. Повторить проверку при смене порядка S2.

<a id="failure"></a>
## 4. Отказ и восстановление

Выполнять только заведомо пропущенные шаги. При недоступности подтверждений ждать. При противоречии сохранить владение и свидетельства до сверки. После конкурентного перехода перечитать состояние.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [DocumentPromotionCoordinator](../../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/DocumentPromotionCoordinator.java), [DataframeImportRecoveryService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportRecoveryService.java), [JdbcImportCommitEvidenceStore](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportCommitEvidenceStore.java) | [DocumentPromotionRecoveryIT](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DocumentPromotionRecoveryIT.java), [DataframeImportRecoveryServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportRecoveryServiceTest.java), [JdbcObservationRegistrationStoreIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcObservationRegistrationStoreIT.java) | B-01, C-01 |
| .2 | [FileDocumentAdmissionJournal](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/FileDocumentAdmissionJournal.java), [JdbcDocumentAdmissionJournal](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentAdmissionJournal.java), [JdbcImportDeliveryLedger](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportDeliveryLedger.java) | [DocumentPromotionRecoveryIT](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DocumentPromotionRecoveryIT.java), [DataframeImportRecoveryServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportRecoveryServiceTest.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-02) · [Меры, тесты и ограничения](../verification/state-02-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | Перезапустить до и после подтверждения. Сверить квитанцию, ID и ревизии. При несовпадающем тестовом плане исключить новую запись. Различить подтверждённое отсутствие, недоступность и противоречие. При недоступности ждать, при конфликте сохранить владение. Исключить повторное применение. Сохранить ID операции при повторах. Сверить данные, происхождение и ревизии с непрерывным прогоном. Сроки сохранённых частей должны остаться прежними. Сроки недостающих частей сверить с первым успешным подтверждением каждой части. Исключить успех при пропущенном обязательном шаге. После ещё одного перезапуска сверить обе записи регистрации, пространство имён, отчёт и конечный оригинал. |
| B-02 | .2 | Запустить два перехода одной версии. После открытия сверить один успех и сохранённый порядок регистрации. Совместить назначение повтора с продвижением и проверить отсутствие эффекта отклонённого запроса. |
| C-01 | Все | Эксплуатация перезапускает стенд с ожидающими локальными и SMB-поставками. Сверяет завершение по обеим БД, настроенным журналам допуска и обработки источника и сохранённым файлам. Для каждого изменённого профиля указать границу атомарности и повторить B-01 по обе стороны фиксации. Отличить новую разрешённую поставку от технического повтора. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/state-02-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.

2026-12-13 · Владелец проекта согласовал [G01](#g01) в рамках .1 и действующие границы фиксации по потокам. Карточка остаётся черновиком. Проверки, .2 и решения о рисках открыты.

14.12.2026 · Уточнены предложенные проверки по итогам [локального сравнения](../verification/state-02-review.md#residual).
