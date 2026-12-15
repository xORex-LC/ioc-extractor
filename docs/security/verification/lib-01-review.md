# SD-LIB-01 · Keyed execution and event callbacks

[Русская версия](../ru/verification/lib-01-review.md) · [SD-LIB-01](../requirements/SD-LIB-01.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-01)

1 · Retrospective review of existing controls · SI-2 · 2026-12-14 · 398bdba1 · Concurrency, events and Spring adapter maintainers

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#lib-01) · [THREAT-REGISTER](../THREAT-REGISTER.md#lib-01) · [RISK-REGISTER](../RISK-REGISTER.md#lib-01)

4–6 · [Design options](../requirements/SD-LIB-01.md#owners) · [Recovery](../requirements/SD-LIB-01.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

submit checks queue size under lock against maxQueuedPerKey excluding running work. SyncConfig and import use execution infrastructure. SpringControlEventPublisher delegates once, reporting runtime failures to the observer. The client owns durability. Dispatched work is outside that bound even before execution starts.

[BoundedKeyedSerialExecutor](../../../platform/platform-concurrency/src/main/java/com/iocextractor/platform/concurrent/BoundedKeyedSerialExecutor.java), [SyncConfig](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/SyncConfig.java), [DataframeImportRuntimeConfiguration](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportRuntimeConfiguration.java), [SpringControlEventPublisher](../../../adapters/adapter-events-spring/src/main/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisher.java), [EventCoordinationConfig](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/EventCoordinationConfig.java)

Executor tests cover FIFO, saturation and drain. Publisher tests distinguish observer and delivery failure. Service owners must qualify a real consumer under load.

[BoundedKeyedSerialExecutorTest](../../../platform/platform-concurrency/src/test/java/com/iocextractor/platform/concurrent/BoundedKeyedSerialExecutorTest.java), [SpringControlEventPublisherTest](../../../adapters/adapter-events-spring/src/test/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisherTest.java), [SpringControlEventPublisherIT](../../../adapters/adapter-events-spring/src/test/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisherIT.java)

**FIND-LIB-11** · Medium · Concurrency, events and Spring adapter maintainers · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#lib-01) · [Return criteria](../requirements/SD-LIB-01.md#acceptance)

<a id="admission"></a>
### B-01 · When does acceptance still leave work pending?

2026-12-14 · `398bdba1` · Java 21.0.11+10 · External test caller using local 0.3.0 JARs. One JVM shares authority. Clients supply keys, callbacks and an exclusively owned asynchronous pool that throws on rejection.

| Profile | Observed outcome |
| --- | --- |
| Two workers, N = 0 and 3 | Held A, admitted N waiters and rejected N+1. B ran before A was released. At N = 3 the first waiter threw and the other two still ran in order. Throwing observers did not change admission. |
| Close while A was held | New work was refused. A zero wait did not report termination. After release both pools drained and no keys remained. |
| One worker, one pool queue slot, AbortPolicy | B occupied the pool queue. C was refused immediately. On A's completion the pool rejected dispatch of its next task. Three previously admitted A waiters were abandoned together. B completed. |

[BoundedKeyedSerialExecutor](../../../platform/platform-concurrency/src/main/java/com/iocextractor/platform/concurrent/BoundedKeyedSerialExecutor.java#L73) limits waiters per key. [Dispatch](../../../platform/platform-concurrency/src/main/java/com/iocextractor/platform/concurrent/BoundedKeyedSerialExecutor.java#L151) can fail later. The observer counted four abandoned items across two rejections. This behavior matches the documented in-memory contract. [SyncConfig](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/SyncConfig.java#L346) and [DataframeImportRuntimeConfiguration](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportRuntimeConfiguration.java#L502) use fixed pools with per-key limits 64 and 1 respectively. The small pool queue was a separate consumer choice. Bound total keys and recover work independently of callback delivery.

<a id="restart"></a>
### B-02 · Publication across two JVMs

[EventCoordinationConfig](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/EventCoordinationConfig.java#L22) connected a real Spring context to [SpringControlEventPublisher](../../../adapters/adapter-events-spring/src/main/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisher.java#L64). A successful listener handed off one slice. A test listener threw before another handoff. A full endpoint queue caused [SliceCompletedPublishListener](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/SliceCompletedPublishListener.java#L52) to report a dispatch failure even though Spring returned normally. The publication observer threw on both success and failure. Two publication returns, one publication failure and one dispatch failure corresponded to just one initial transport write.

Before restart the other four slices survived retention. One had a pending ledger entry. The three without an entry covered listener failure, no event and queue rejection. In a new JVM [DaemonPublishScheduler](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DaemonPublishScheduler.java#L88) reconciled all four. Two extra listener calls per recovered slice and another sweep produced no extra writes. SQLite showed five SUCCEEDED rows with one attempt each. Two runs used separate databases and an in-memory transport.

**FIND-LIB-11 · C-01 remains open.** Use the [P6 ledger and reconciliation contract](state-06-review.md#delivery). Qualify the published combination with the consumer's key budget, shutdown order and actual receiver under interruption. No guarantee of unique remote delivery follows from this fixture.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
