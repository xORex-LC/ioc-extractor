# SD-LIB-01 · Исполнение по ключам и обратные вызовы событий

[English](../../verification/lib-01-review.md) · [SD-LIB-01](../requirements/SD-LIB-01.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-01)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Сопровождающие concurrency, events и адаптера Spring

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#lib-01) · [THREAT-REGISTER](../THREAT-REGISTER.md#lib-01) · [RISK-REGISTER](../RISK-REGISTER.md#lib-01)

4–6 · [Варианты решения](../requirements/SD-LIB-01.md#owners) · [Восстановление](../requirements/SD-LIB-01.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

submit под блокировкой сравнивает длину очереди с maxQueuedPerKey без текущей задачи. Механизм используют SyncConfig и импорт. SpringControlEventPublisher делегирует один раз и сообщает наблюдателю об ошибках исполнения. Сохранность обеспечивает клиент. Переданная задача исключена из этого предела ещё до начала исполнения.

[BoundedKeyedSerialExecutor](../../../../platform/platform-concurrency/src/main/java/com/iocextractor/platform/concurrent/BoundedKeyedSerialExecutor.java), [SyncConfig](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/SyncConfig.java), [DataframeImportRuntimeConfiguration](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportRuntimeConfiguration.java), [SpringControlEventPublisher](../../../../adapters/adapter-events-spring/src/main/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisher.java), [EventCoordinationConfig](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/EventCoordinationConfig.java)

Проверены FIFO, насыщение, завершение очереди, различение ошибок доставки и наблюдателя. Владельцам сервиса проверить потребителя под нагрузкой.

[BoundedKeyedSerialExecutorTest](../../../../platform/platform-concurrency/src/test/java/com/iocextractor/platform/concurrent/BoundedKeyedSerialExecutorTest.java), [SpringControlEventPublisherTest](../../../../adapters/adapter-events-spring/src/test/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisherTest.java), [SpringControlEventPublisherIT](../../../../adapters/adapter-events-spring/src/test/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisherIT.java)

**FIND-LIB-11** · Medium · Сопровождающие concurrency, events и адаптера Spring · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#lib-01) · [Условия возврата](../requirements/SD-LIB-01.md#acceptance)

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
