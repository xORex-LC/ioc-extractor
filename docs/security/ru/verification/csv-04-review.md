# SD-CSV-04 · Статус импорта и повтор по команде оператора

[English](../../verification/csv-04-review.md) · [SD-CSV-04](../requirements/SD-CSV-04.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-04)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-14 · 440b1d51 · CLI, импорт и эксплуатация

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#csv-04) · [THREAT-REGISTER](../THREAT-REGISTER.md#csv-04) · [RISK-REGISTER](../RISK-REGISTER.md#csv-04)

4–6 · [Варианты решения](../requirements/SD-CSV-04.md#owners) · [Восстановление](../requirements/SD-CSV-04.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Статус выдаёт счётчики и сведения о начале очереди. replay требует TERMINAL, сохраняет источник и replayOf, берёт --new-delivery или новый UUID. Допуск создаёт отдельный локальный снимок и для SMB. В шаблоне хранение 30/90 суток для успеха/отказа.

[ImportStatusCommand](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ImportStatusCommand.java), [ImportReplayCommand](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ImportReplayCommand.java), [DataframeImportStatusService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportStatusService.java), [JdbcImportStatusReader](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java), [DataframeImportReplayService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportReplayService.java), [DataframeImportAdmissionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java), [LocalImportTerminalStore](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalImportTerminalStore.java), [application.yml](../../../../packaging/templates/application.yml), [DataframeImportHealthIndicator](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportHealthIndicator.java)

materializesReplayWithoutTouchingTheForwardSource проверяет изоляцию повтора. Тесты хранилища отклоняют отсутствующие и спорные свидетельства. Владельцу CLI проверить доступ и вывод при конкуренции. Открытая OPS-10 затрагивает статус CLI и здоровье импорта. Чтение NULL next_attempt_at_ms как Long может завершиться ошибкой. Проверить на SQLite пустую очередь, NULL и заданный срок. Сбой чтения не доказывает исход записи. Для сопоставления двух запросов по счётчикам и первой записи нужен стабильный набор данных.

[DataframeImportAdmissionServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionServiceTest.java), [LocalImportTerminalStoreIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalImportTerminalStoreIT.java), [DataframeImportHealthIndicatorTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DataframeImportHealthIndicatorTest.java)

[Проверка чтения](service-review.md#probe) · [Проверки компонентов 13.12.2026](smb-import-queue-review.md#current-evidence) подтвердили сбой по B-03 в команде CLI и индикаторе состояния. См. [проверки собранного приложения](#status).

**FIND-CSV-41** · High · CLI, импорт и эксплуатация · Подтверждённый известный пробел по .3 [OPS-10](../../../KNOWN-ISSUES.md#ops-10). JDBC и bootstrap отвечают за срок с NULL и оба клиента. Прежнее решение об отсрочке сохраняется. До подтверждения наблюдаемости нужна B-03. [Результаты проверки](service-review.md#csv-04) · [Условия возврата](../requirements/SD-CSV-04.md#acceptance)

<a id="g08"></a>
### G08 · Состояние очереди и журнал

14.12.2026 · `440b1d51` · SI-2. `ImportStatusCommand.call` и `DataframeImportHealthIndicator.health` использовали один `JdbcImportStatusReader` и фиксированные часы без параллельной обработки. При отсутствии таблицы оба вызова получили ошибку чтения. Пустая выборка и выборка только с конечной поставкой дали ноль ожидающих. В синтетической выборке с десятью названиями незавершённых состояний и одной конечной записью оба канала показали десять ожидающих. Для прошедшего срока, равенства и срока через 2,9 секунды получены задержки 0, 0 и 2 секунды. Закрытая метка кандидата не попала в вывод. В случаях со сроком счётчик изменений SQLite сохранился. Эта выборка проверяет только представление данных.

Отдельно штатное резервирование в новой служебной БД после миграций дало первую поставку `DETECTED` без срока повтора. Оба вызова получили исключение SQL при чтении необязательного времени (`JdbcImportStatusReader` 55–63). CLI не вывел успешный статус. После вызовов журнал вернул неизменённую поставку. OPS-10 воспроизведён на уровне компонентов. Для B-03 остаются все допустимые сочетания переходов и сроков. См. [повтор и аудит](ops-05-review.md#g08).

<a id="status"></a>
### B-01 и B-03 · Собранная CLI и Actuator · 14.12.2026

Обёртка [ioc](../../../../packaging/templates/ioc#L14) требует прав root и запускает обе команды от имени службы. Эксплуатации нужно подтвердить, что наблюдатель не может запросить повтор и что инициатора операции можно установить. Запускали JAR напрямую на синтетических локальных данных. Полномочия узла, сбор аудита и установленные службы остаются вне проверки.

| Состояние журнала без параллельных изменений | `import status` | Локальный `/actuator/health/dataframeImport` |
| --- | --- | --- |
| Только завершённая поставка | Код 0, очередь пуста | HTTP 200, ожидающих нет |
| Один повтор в `SNAPSHOT_PINNED` без срока следующей попытки | Код 1, успешного статуса нет | HTTP 500 |
| После перезапуска обе поставки завершены | Код 0, очередь пуста | HTTP 200, ожидающих нет |

Оба сбоя произошли в [JdbcImportStatusReader](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java#L61) на одной и той же первой поставке. **FIND-CSV-41 остаётся открытым.** При чтении срока сохранять отсутствие значения. Отдельно сообщать об ошибке запроса. При парной проверке записи поставок, регистрации, маски и квитанции остались прежними. Контрольная метка не попала в вывод статуса и ответ компонента. Отдельно для `CLAIMING` с назначенным повтором CLI вернула 0 и одну ожидающую поставку. Признак завершения восстановления в CLI относится к её процессу. Остаются конкурентные переходы и права на стенде.

<a id="replay"></a>
### B-02 · Регистрация и подтверждение

[DataframeImportReplayService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportReplayService.java#L36) проверяет завершение исходной поставки. Повтор с тем же явным ID в новых процессах CLI до и после завершения оставил одну дочернюю поставку и неизменную исходную. Для незавершённой исходной поставки получен отказ. Когда архив временно отсутствовал, [DataframeImportAdmissionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java#L109) зарегистрировал дочернюю поставку до создания снимка. При коде 0 осталось состояние `CLAIMING` без новой квитанции. После возврата архива повтор с тем же ID закрепил снимок той же поставки. Это подтверждает [FIND-SMB-04](smb-import-queue-review.md#finding-04). По [S2.7](../requirements/SD-SMB-02.md#replay) проверять полномочия и доказательства до регистрации, сохранять их защиту до конца операции.

**FIND-CSV-42 · High · Импорт и хранение · Частичное расхождение с [S2.8](smb-import-queue-review.md#historical-replay).** Повторили действующий локальный IOC с тем же источником и байтами. При включённом `renew-unchanged` срок действия сдвинулся на 98 670 мс. На копии при отключении только этого параметра активная строка осталась прежней. Обе дочерние поставки зафиксированы с нулём публичных изменений. В обоих опытах сохранились канонический ID, ID жизненного цикла и ревизия. В контрольном опыте изменился отпечаток контракта, что подтверждает применение действующей политики.

[DataframeImportPromotionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportPromotionService.java#L100) создаёт команду записи без ссылки на исходную поставку. [JdbcCanonicalImportWriter](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriter.java#L730) решает вопрос продления по политике и результату слияния. Сохранять исходное наблюдение до фиксации и при восстановлении. Новый ID заявки использовать для аудита. Подтвердить, что продление возможно только по новому допустимому подтверждению. Переключение одного параметра не доказывает эту гарантию при других слияниях, истечении срока и SMB. Для перехода SI-3 остаётся независимая проверка согласованных [правил времени](../requirements/SD-SMB-02.md#supplier-time).

<a id="expiry"></a>
### B-02 · После истечения срока

При отключённом `renew-unchanged` дождались окончания 15-секундного срока действия. На отдельных копиях одних и тех же баз сравнили повтор оператором и новую поставку от источника. Источник, отпечаток контракта и хеш снимка совпали. Связь с исходной поставкой была только у повтора. В обоих случаях возник новый активный жизненный цикл, выросла ревизия и IOC вернулся в изменяемый CSV. По [S2.8](../requirements/SD-SMB-02.md#expired-replay) такой результат допустим только для новой поставки от источника. Это дополнительное подтверждение FIND-CSV-42. Неизменяемый срез и доставку получателю не проверяли.

2026-12-14 · [FIND-STATE-52](state-05-review.md#replay) подтверждает потерю исходных данных после регистрации повтора при обычной очистке по возрасту. Учитывать одновременную очистку и перезапуск в [SD-SMB-02.7](../requirements/SD-SMB-02.md#replay).

14.12.2026 · [O4](ops-04-review.md#aggregate) подтвердил HTTP 500 для общего состояния при OPS-10. Ping сохранил UP.

<a id="decision"></a>
## 6 и 9. Частичное согласование требований

2026-12-13 · Владелец проекта [согласовал пункт .3](../requirements/SD-CSV-04.md#history) (MUST · High). Пункты .1 и .2 открыты.

Design Gate · **FAIL · SD-CSV-04.3 и FIND-CSV-42**. Устранить расхождения по повтору совместно с S2.7–.8. FIND-CSV-41 и OPS-10 открыты до исправления на этапе устранения несоответствий SSDLC и совместной проверки CLI и Actuator по [B-03](../requirements/SD-CSV-04.md#acceptance). Владелец не принимал [RISK-CSV-43](../RISK-REGISTER.md#csv-04). Исключение, слияние и выпуск не согласованы.
