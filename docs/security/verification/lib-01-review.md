# SD-LIB-01 · Keyed execution and event callbacks

[Русская версия](../ru/verification/lib-01-review.md) · [SD-LIB-01](../requirements/SD-LIB-01.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-01)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Concurrency, events and Spring adapter maintainers

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#lib-01) · [THREAT-REGISTER](../THREAT-REGISTER.md#lib-01) · [RISK-REGISTER](../RISK-REGISTER.md#lib-01)

4–6 · [Design options](../requirements/SD-LIB-01.md#owners) · [Recovery](../requirements/SD-LIB-01.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

submit checks queue size under lock against maxQueuedPerKey excluding running work. SyncConfig and import use execution infrastructure. SpringControlEventPublisher delegates once, reporting runtime failures to the observer. The client owns durability. Dispatched work is outside that bound even before execution starts.

[BoundedKeyedSerialExecutor](../../../platform/platform-concurrency/src/main/java/com/iocextractor/platform/concurrent/BoundedKeyedSerialExecutor.java), [SyncConfig](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/SyncConfig.java), [DataframeImportRuntimeConfiguration](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportRuntimeConfiguration.java), [SpringControlEventPublisher](../../../adapters/adapter-events-spring/src/main/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisher.java), [EventCoordinationConfig](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/EventCoordinationConfig.java)

Executor tests cover FIFO, saturation and drain. Publisher tests distinguish observer and delivery failure. Service owners must qualify a real consumer under load.

[BoundedKeyedSerialExecutorTest](../../../platform/platform-concurrency/src/test/java/com/iocextractor/platform/concurrent/BoundedKeyedSerialExecutorTest.java), [SpringControlEventPublisherTest](../../../adapters/adapter-events-spring/src/test/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisherTest.java), [SpringControlEventPublisherIT](../../../adapters/adapter-events-spring/src/test/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisherIT.java)

**FIND-LIB-11** · Medium · Concurrency, events and Spring adapter maintainers · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#lib-01) · [Return criteria](../requirements/SD-LIB-01.md#acceptance)

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
