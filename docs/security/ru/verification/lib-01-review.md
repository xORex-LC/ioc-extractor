# SD-LIB-01 · Исполнение по ключам и обратные вызовы событий

[English](../../verification/lib-01-review.md) · [SD-LIB-01](../requirements/SD-LIB-01.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-01)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-14 · 398bdba1 · Сопровождающие concurrency, events и адаптера Spring

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#lib-01) · [THREAT-REGISTER](../THREAT-REGISTER.md#lib-01) · [RISK-REGISTER](../RISK-REGISTER.md#lib-01)

4–6 · [Варианты решения](../requirements/SD-LIB-01.md#owners) · [Восстановление](../requirements/SD-LIB-01.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

submit под блокировкой сравнивает длину очереди с maxQueuedPerKey без текущей задачи. Механизм используют SyncConfig и импорт. SpringControlEventPublisher делегирует один раз и сообщает наблюдателю об ошибках исполнения. Сохранность обеспечивает клиент. Переданная задача исключена из этого предела ещё до начала исполнения.

[BoundedKeyedSerialExecutor](../../../../platform/platform-concurrency/src/main/java/com/iocextractor/platform/concurrent/BoundedKeyedSerialExecutor.java), [SyncConfig](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/SyncConfig.java), [DataframeImportRuntimeConfiguration](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportRuntimeConfiguration.java), [SpringControlEventPublisher](../../../../adapters/adapter-events-spring/src/main/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisher.java), [EventCoordinationConfig](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/EventCoordinationConfig.java)

Проверены FIFO, насыщение, завершение очереди, различение ошибок доставки и наблюдателя. Владельцам сервиса проверить потребителя под нагрузкой.

[BoundedKeyedSerialExecutorTest](../../../../platform/platform-concurrency/src/test/java/com/iocextractor/platform/concurrent/BoundedKeyedSerialExecutorTest.java), [SpringControlEventPublisherTest](../../../../adapters/adapter-events-spring/src/test/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisherTest.java), [SpringControlEventPublisherIT](../../../../adapters/adapter-events-spring/src/test/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisherIT.java)

**FIND-LIB-11** · Medium · Сопровождающие concurrency, events и адаптера Spring · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#lib-01) · [Условия возврата](../requirements/SD-LIB-01.md#acceptance)

<a id="admission"></a>
### B-01 · Когда принятая работа может остаться невыполненной?

14.12.2026 · `398bdba1` · Java 21.0.11+10 · Внешний тестовый клиент с локальными JAR 0.3.0. В одной JVM код разделяет полномочия. Клиент задаёт ключи, обработчики и выделенный асинхронный пул с исключением при отказе.

| Профиль | Наблюдение |
| --- | --- |
| Два потока, N = 0 и 3 | Удержали A, приняли N ожидающих задач, отклонили N+1. B выполнился до освобождения A. При N = 3 первая ожидающая задача выбросила исключение, остальные две выполнились по порядку. Исключения наблюдателей не изменили допуск. |
| Закрытие во время работы A | Новую задачу отклонили. При нулевом времени ожидания завершение не подтвердилось. После освобождения A оба пула завершили работу, ключей не осталось. |
| Один поток, одно место в очереди пула, AbortPolicy | B занял очередь пула. C сразу получил отказ. При завершении A пул отклонил передачу следующей задачи. Три уже принятые задачи A остались без исполнения. B завершился. |

[BoundedKeyedSerialExecutor](../../../../platform/platform-concurrency/src/main/java/com/iocextractor/platform/concurrent/BoundedKeyedSerialExecutor.java#L73) ограничивает ожидание по ключу. [Передача пулу](../../../../platform/platform-concurrency/src/main/java/com/iocextractor/platform/concurrent/BoundedKeyedSerialExecutor.java#L151) может завершиться отказом позже. Наблюдатель учёл четыре невыполненные задачи при двух отказах. Это соответствует контракту очереди в памяти. [SyncConfig](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/SyncConfig.java#L346) и [DataframeImportRuntimeConfiguration](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportRuntimeConfiguration.java#L502) используют фиксированные пулы с лимитами 64 и 1 по ключу соответственно. Малую очередь пула задал отдельный тестовый клиент. Ограничивать общее число ключей и восстанавливать работу независимо от доставки уведомлений.

<a id="restart"></a>
### B-02 · Публикация в двух последовательных JVM

[EventCoordinationConfig](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/EventCoordinationConfig.java#L22) связал реальный контекст Spring с [SpringControlEventPublisher](../../../../adapters/adapter-events-spring/src/main/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisher.java#L64). Слушатель передал один срез. Перед другой передачей тестовый слушатель выбросил исключение. При полной очереди точки назначения [SliceCompletedPublishListener](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/SliceCompletedPublishListener.java#L52) сообщил об отказе диспетчеризации, хотя Spring вернул управление штатно. Наблюдатель публикации выбрасывал исключение и при успехе, и при отказе. На два штатных возврата публикации, один сбой публикации и один отказ диспетчеризации пришлась одна исходная запись в транспорт.

До перезапуска очистка сохранила остальные четыре среза. Один уже ожидал отправки по журналу. Три среза без записи соответствовали сбою слушателя, отсутствию события и переполнению очереди. В новой JVM [DaemonPublishScheduler](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DaemonPublishScheduler.java#L88) восстановил все четыре. Два дополнительных вызова слушателя на каждый восстановленный срез и повторная сверка не вызвали лишних записей. В SQLite пять строк SUCCEEDED с одной попыткой у каждой. Два прогона использовали отдельные базы и транспорт в памяти.

**FIND-LIB-11 · C-01 открыт.** Опираться на [журнал и сверку P6](state-06-review.md#delivery). Проверить опубликованный комплект с лимитом ключей клиента, порядком остановки и реальным получателем при прерывании. Опыт не доказывает однократность удалённой доставки.

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
