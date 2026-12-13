# SD-STATE-06 · Управляющие события и сверка

[English](../../verification/state-06-review.md) · [SD-STATE-06](../requirements/SD-STATE-06.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-06)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Bootstrap и приложение

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#state-06) · [THREAT-REGISTER](../THREAT-REGISTER.md#state-06) · [RISK-REGISTER](../RISK-REGISTER.md#state-06)

4–6 · [Варианты решения](../requirements/SD-STATE-06.md#owners) · [Восстановление](../requirements/SD-STATE-06.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Обнаружение объединяет сигналы источника. Публикация последовательна по точке подключения. В шаблоне синхронизация отключена, интервалы получения и выдачи 10 с. Резервная проверка срока каждые 5 с.

[EventCoordinationConfig](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/EventCoordinationConfig.java), [RemoteFetchDetectionCoordinator](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/RemoteFetchDetectionCoordinator.java), [DaemonPublishScheduler](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DaemonPublishScheduler.java), [LifecycleDeadlineScheduler](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/LifecycleDeadlineScheduler.java), [DaemonExportScheduler](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DaemonExportScheduler.java)

Проверены объединение сигналов, медленная публикация и потеря уведомления о сроке. Bootstrap отвечает за совместную проверку перегрузки и остановки.

[RemoteFetchDetectionCoordinatorTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/RemoteFetchDetectionCoordinatorTest.java), [DaemonPublishSchedulerTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DaemonPublishSchedulerTest.java), [LifecycleDeadlineSchedulerTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/LifecycleDeadlineSchedulerTest.java)

**FIND-STATE-61** · Medium · Bootstrap и приложение · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#state-06) · [Условия возврата](../requirements/SD-STATE-06.md#acceptance)

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
