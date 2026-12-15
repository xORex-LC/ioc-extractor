# SD-STATE-06 · Управляющие события и сверка

[English](../../verification/state-06-review.md) · [SD-STATE-06](../requirements/SD-STATE-06.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-06)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-14 · `440b1d51` · Bootstrap и приложение

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#state-06) · [THREAT-REGISTER](../THREAT-REGISTER.md#state-06) · [RISK-REGISTER](../RISK-REGISTER.md#state-06)

4–6 · [Варианты решения](../requirements/SD-STATE-06.md#owners) · [Восстановление](../requirements/SD-STATE-06.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Обнаружение объединяет сигналы источника. Публикация последовательна по точке подключения. В шаблоне синхронизация отключена, интервалы получения и выдачи 10 с. Резервная проверка срока каждые 5 с.

[EventCoordinationConfig](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/EventCoordinationConfig.java), [RemoteFetchDetectionCoordinator](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/RemoteFetchDetectionCoordinator.java), [DaemonPublishScheduler](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DaemonPublishScheduler.java), [LifecycleDeadlineScheduler](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/LifecycleDeadlineScheduler.java), [DaemonExportScheduler](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DaemonExportScheduler.java)

Проверены объединение сигналов, медленная публикация и потеря уведомления о сроке. Bootstrap отвечает за совместную проверку перегрузки и остановки.

[RemoteFetchDetectionCoordinatorTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/RemoteFetchDetectionCoordinatorTest.java), [DaemonPublishSchedulerTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DaemonPublishSchedulerTest.java), [LifecycleDeadlineSchedulerTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/LifecycleDeadlineSchedulerTest.java)

**FIND-STATE-61** · Medium · Bootstrap и приложение · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#state-06) · [Условия возврата](../requirements/SD-STATE-06.md#acceptance)

<a id="delivery"></a>
### B-01 · Потеря, отказ при постановке и повтор событий

Для одного получателя оставили срез в ожидании, пропустили одно событие и получили отказ для другого при заполнении очереди на два места. [Защита от очистки](state-05-review.md#slices) сохранила все три среза. В новой JVM [DaemonPublishScheduler](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DaemonPublishScheduler.java#L88) сверил файловый каталог с журналом SQLite. После двух дополнительных сигналов на срез и ещё одного прохода суммарно было три обращения к транспорту после перезапуска, четыре успешные записи с учётом прежней доставки и ни одного заблокированного среза.

Слушатели вызваны напрямую с настоящими манифестами, файлами, исполнителем по ключам и имитацией транспорта. Проверен итог в журнале. Диспетчеризация Spring, потеря ответа после удалённой записи, смена получателей и результат на SMB остаются для E3 и C-01.

<a id="shutdown"></a>
### B-02 · Обнаружение при остановке

При двух исполнителях задержали один обход и подали 200 чередующихся сигналов уведомления и опроса для этого источника. Второй источник продвинулся до снятия задержки. Для первого прошёл один дополнительный обход. В отдельной проверке имитатор транспорта задержал завершение после запроса прерывания до снятия ограниченной по времени блокировки. В [RemoteFetchDetectionCoordinator](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/RemoteFetchDetectionCoordinator.java#L130) вызов `close()` вернул управление примерно через пять секунд при работающем потоке. Новые сигналы и отложенный обход не запустили работу. После снятия блокировки начатый обход передал ещё одно событие тестовому получателю и завершился.

Пункт .2 ограничивает новые запуски. Уже начатый обход может завершиться позже. [ExecutorService](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/ExecutorService.html#shutdownNow()) запрашивает прерывание без гарантии завершения. В Bootstrap нужно выбрать между отказом в приёме поздних событий и ожиданием потоков с сохранением доступности зависимостей. Предпочтительно закрывать приём и восстанавливать работу по сохранённому состоянию. В C-01 проследить за слушателем, очередью, транспортом и завершением потоков при остановке и перезапуске демона. Последующая запись не установлена. [Объём общих проверок](state-05-review.md#slices).

2026-12-14 · Результат выше ограничен неизменным получателем. [E3 · FIND-OUT-32](out-03-review.md#binding) показывает, почему для повтора и очистки нужна единая проверка привязки.

14.12.2026 · [L1 B-02](lib-01-review.md#restart) дополнительно сопоставил публикацию Spring, отказ диспетчеризации и итоговые записи при сбое наблюдателя.

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
