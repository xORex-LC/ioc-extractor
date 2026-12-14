# SD-CSV-04 · Статус импорта и повтор по команде оператора

[English](../../verification/csv-04-review.md) · [SD-CSV-04](../requirements/SD-CSV-04.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-04)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · CLI, импорт и эксплуатация

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#csv-04) · [THREAT-REGISTER](../THREAT-REGISTER.md#csv-04) · [RISK-REGISTER](../RISK-REGISTER.md#csv-04)

4–6 · [Варианты решения](../requirements/SD-CSV-04.md#owners) · [Восстановление](../requirements/SD-CSV-04.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Статус выдаёт счётчики и сведения о начале очереди. replay требует TERMINAL, сохраняет источник и replayOf, берёт --new-delivery или новый UUID. Допуск создаёт отдельный локальный снимок и для SMB. В шаблоне хранение 30/90 суток для успеха/отказа.

[ImportStatusCommand](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ImportStatusCommand.java), [ImportReplayCommand](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ImportReplayCommand.java), [DataframeImportStatusService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportStatusService.java), [JdbcImportStatusReader](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java), [DataframeImportReplayService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportReplayService.java), [DataframeImportAdmissionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java), [LocalImportTerminalStore](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalImportTerminalStore.java), [application.yml](../../../../packaging/templates/application.yml), [DataframeImportHealthIndicator](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportHealthIndicator.java)

materializesReplayWithoutTouchingTheForwardSource проверяет изоляцию повтора. Тесты хранилища отклоняют отсутствующие и спорные свидетельства. Владельцу CLI проверить доступ и вывод при конкуренции. Открытая OPS-10 затрагивает статус CLI и здоровье импорта. Чтение NULL next_attempt_at_ms как Long может завершиться ошибкой. Проверить на SQLite пустую очередь, NULL и заданный срок. Сбой чтения не доказывает исход записи. Для сопоставления двух запросов по счётчикам и первой записи нужен стабильный набор данных.

[DataframeImportAdmissionServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionServiceTest.java), [LocalImportTerminalStoreIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalImportTerminalStoreIT.java), [DataframeImportHealthIndicatorTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DataframeImportHealthIndicatorTest.java)

[Проверка чтения](service-review.md#probe) · [Проверки компонентов 13.12.2026](smb-import-queue-review.md#current-evidence) подтвердили сбой по B-03 в команде CLI и индикаторе состояния. Сквозные проверки поставляемой CLI и HTTP открыты.

**FIND-CSV-41** · High · CLI, импорт и эксплуатация · Подтверждённый известный пробел по .3 [OPS-10](../../../KNOWN-ISSUES.md#ops-10). JDBC и bootstrap отвечают за срок с NULL и оба клиента. Прежнее решение об отсрочке сохраняется. До подтверждения наблюдаемости нужна B-03. [Результаты проверки](service-review.md#csv-04) · [Условия возврата](../requirements/SD-CSV-04.md#acceptance)

<a id="g08"></a>
### G08 · Состояние очереди и журнал

14.12.2026 · `440b1d51` · SI-2. `ImportStatusCommand.call` и `DataframeImportHealthIndicator.health` использовали один `JdbcImportStatusReader` и фиксированные часы без параллельной обработки. При отсутствии таблицы оба вызова получили ошибку чтения. Пустая выборка и выборка только с конечной поставкой дали ноль ожидающих. В синтетической выборке с десятью названиями незавершённых состояний и одной конечной записью оба канала показали десять ожидающих. Для прошедшего срока, равенства и срока через 2,9 секунды получены задержки 0, 0 и 2 секунды. Закрытая метка кандидата не попала в вывод. В случаях со сроком счётчик изменений SQLite сохранился. Эта выборка проверяет только представление данных.

Отдельно штатное резервирование в новой служебной БД после миграций дало первую поставку `DETECTED` без срока повтора. Оба вызова получили исключение SQL при чтении необязательного времени (`JdbcImportStatusReader` 55–63). CLI не вывел успешный статус. После вызовов журнал вернул неизменённую поставку. OPS-10 воспроизведён на уровне компонентов. Для B-03 проверить реальные ответы HTTP, коды завершения CLI и допустимые сочетания переходов. См. [повтор и аудит](ops-05-review.md#g08).

<a id="decision"></a>
## 6 и 9. Частичное согласование требований

2026-12-13 · Владелец проекта [согласовал пункт .3](../requirements/SD-CSV-04.md#history) (MUST · High). Пункты .1 и .2 открыты.

Design Gate · **FAIL · SD-CSV-04.3**. FIND-CSV-41 и OPS-10 открыты до исправления на этапе устранения несоответствий SSDLC и совместной проверки CLI и Actuator по [B-03](../requirements/SD-CSV-04.md#acceptance). Владелец не принимал [RISK-CSV-43](../RISK-REGISTER.md#csv-04). Исключение, слияние и выпуск не согласованы.
