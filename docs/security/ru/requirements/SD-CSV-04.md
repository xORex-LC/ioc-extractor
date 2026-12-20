# SD-CSV-04 · Статус импорта и повтор по команде оператора

[English](../../requirements/SD-CSV-04.md) · [Ревью](../verification/csv-04-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-04)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-14 · SI-2 · 440b1d51 |
| Владелец всех пунктов | CLI, импорт и эксплуатация |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#csv-04) · [RISK-REGISTER](../RISK-REGISTER.md#csv-04) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B1 B2 B5 B6 · Локальный оператор → сводка служебного журнала или новая связанная поставка → сохранённые итоговые свидетельства → C2 и C3. Доступ к CLI регулирует хост.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-CSV-04.1 | TRUST · MUST · High | RISK-CSV-41 | Ограничить повторы уполномоченными операторами. Выводить сводку без входных данных и путей. |
| SD-CSV-04.2 | REC · MUST · High | RISK-CSV-42 | Связать повтор с терминальной поставкой, источником и отдельным дочерним ID. Без свидетельств запретить продвижение к записи. До регистрации применять [S2.7](SD-SMB-02.md#replay). Сохранить время исходного наблюдения и условия допуска по [S2.8](SD-SMB-02.md#expired-replay). |
| SD-CSV-04.3 | REC · MUST · High | RISK-CSV-43 | CLI и Actuator должны корректно отражать все допустимые состояния поставки, в том числе без назначенного повтора. Оба должны отличать ошибку чтения от пустой очереди, успеха и отказа обработки. Запрос статуса не должен изменять поставку или запускать её повторную обработку. |

<a id="owners"></a>
## 3. Ответственность и выбор

Эксплуатации закрепить ID для повторных попыток. Новые ID позволяют отдельные поставки и требуют аудита и согласования хранения с P5 и S2.

По пункту .3 приложение определяет допустимые состояния и условия назначения повтора. JDBC сохраняет отсутствие срока. CLI явно сообщает об ошибке запроса. Индикатор Actuator показывает недоступность данных о состоянии. При сбое любого из этих каналов эксплуатация сверяется с журналом до выбора способа восстановления.

<a id="failure"></a>
## 4. Отказ и восстановление

Без свидетельств возможна зарезервированная повторная попытка. После прерывания сначала проверить журнал. Не открывать исходную поставку заново и не считать успех CLI подтверждением обработки.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [ImportStatusCommand](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ImportStatusCommand.java), [ImportReplayCommand](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ImportReplayCommand.java) | [DataframeImportAdmissionServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionServiceTest.java) | B-01, C-01 |
| .2 | [ImportReplayCommand](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ImportReplayCommand.java), [DataframeImportReplayService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportReplayService.java), [DataframeImportAdmissionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java), [LocalImportTerminalStore](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalImportTerminalStore.java) | [DataframeImportAdmissionServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionServiceTest.java), [LocalImportTerminalStoreIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalImportTerminalStoreIT.java) | B-02, C-01 |
| .3 | [ImportStatusCommand](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ImportStatusCommand.java), [DataframeImportStatusService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportStatusService.java), [JdbcImportStatusReader](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java), [DataframeImportHealthIndicator](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportHealthIndicator.java) | [DataframeImportHealthIndicatorTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DataframeImportHealthIndicatorTest.java), [JdbcImportStatusReaderIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReaderIT.java), [DataframeImportStatusIT](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DataframeImportStatusIT.java) | B-03, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-04) · [Меры, тесты и ограничения](../verification/csv-04-review.md#evidence)

<a id="acceptance"></a>
## 6. Приёмочные проверки

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | Сверить сводку со счётчиками и частными тестовыми метками. Статус не раскрывает метки и не создаёт поставку. Для одной первой поставки сверить код CLI, ответ компонента HTTP, журнал и квитанции. |
| B-02 | .2 | Повторить один ID при очистке и перезапуске. Ожидать не более одного потомка и неизменного родителя. Отклонить незавершённого родителя. При отсутствии доказательств отказать до регистрации. Сравнить оба режима продления. Сверить исходное время, срок, ревизию, квитанцию и активное членство после перезапуска. Раздельно проверить истёкшие и действующие строки и новую поставку от источника. |
| B-03 | .3 | На неизменной SQLite с фиксированным временем проверить CLI и индикатор Actuator для пустой очереди, только завершённых поставок и всех допустимых состояний. Завершённые поставки не входят в счётчики и не занимают место в очереди. Сверить сумму счётчиков CLI с числом незавершённых поставок и данные первой поставки с журналом. Где допустимо, проверить отсутствие срока (нет задержки в выводе), наступивший или прошедший срок (0 с) и будущий срок (остаток в целых секундах). Смоделировать ошибку чтения и проверить её явное отображение в обоих каналах. Во всех случаях поставки неизменны, повтор не запущен. |
| C-01 | Все | Эксплуатация проверяет разделение ролей хоста и прослеживаемость по журналу на тестовом комплекте и учётной записи чтения. Подтвердить, что оператор с правом просмотра статуса не может запросить повтор через установленную обёртку. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/csv-04-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

Для выпуска, затрагивающего управляемый импорт, нарушение .3 или отсутствие подтверждения блокирует выпуск с учётом правил исключений проекта. Закрыть OPS-10 можно после исправления и успешной интеграционной проверки B-03 на SQLite.

[Локальная проверка исправления](../verification/csv-04-review.md#ops-10-verification) не подтверждает установку или допуск выпуска.

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.

2026-12-13 · Владелец проекта согласовал только пункт .3 (MUST · High), поскольку отсутствие срока повтора допустимо. Пункты .1 и .2 остаются на рассмотрении. Карточка остаётся черновиком.

2026-12-14 · Предложены уточнения .2 и B-01/B-02. Согласование .3 сохраняется. [Локальная проверка](../verification/csv-04-review.md#replay)
