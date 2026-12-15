# SD-STATE-06 · Control events and reconciliation

[Русская версия](../ru/verification/state-06-review.md) · [SD-STATE-06](../requirements/SD-STATE-06.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-06)

1 · Retrospective review of existing controls · SI-2 · 2026-12-14 · `440b1d51` · Bootstrap and application

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#state-06) · [THREAT-REGISTER](../THREAT-REGISTER.md#state-06) · [RISK-REGISTER](../RISK-REGISTER.md#state-06)

4–6 · [Design options](../requirements/SD-STATE-06.md#owners) · [Recovery](../requirements/SD-STATE-06.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Detection coalesces by source. Publication serializes by endpoint. Template sync defaults off with 10s fetch and publish intervals. Lifecycle deadline backstop is 5s.

[EventCoordinationConfig](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/EventCoordinationConfig.java), [RemoteFetchDetectionCoordinator](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/RemoteFetchDetectionCoordinator.java), [DaemonPublishScheduler](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DaemonPublishScheduler.java), [LifecycleDeadlineScheduler](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/LifecycleDeadlineScheduler.java), [DaemonExportScheduler](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DaemonExportScheduler.java)

Tests cover push coalescing, slow publish cycles and missed deadline hints. Bootstrap owes combined saturation and shutdown evidence.

[RemoteFetchDetectionCoordinatorTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/RemoteFetchDetectionCoordinatorTest.java), [DaemonPublishSchedulerTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DaemonPublishSchedulerTest.java), [LifecycleDeadlineSchedulerTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/LifecycleDeadlineSchedulerTest.java)

**FIND-STATE-61** · Medium · Bootstrap and application · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#state-06) · [Return criteria](../requirements/SD-STATE-06.md#acceptance)

<a id="delivery"></a>
### B-01 · Lost, rejected and duplicate completions

For one target, leave one slice pending, omit one completion and reject another at a full two-slot queue. The [retention guard](state-05-review.md#slices) preserved all three. In a new JVM, [DaemonPublishScheduler](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DaemonPublishScheduler.java#L88) reconciled the filesystem catalog with the SQLite ledger. Two more hints per slice and another sweep left three transport calls in total after restart, four successful ledger entries including the earlier success, and no blocked slices.

The probe called listeners directly with real manifests, files, keyed execution and a transport double. It covers the observed ledger outcome. Spring dispatch, a lost response after a remote write, active target changes and SMB effects remain open for E3 and C-01.

<a id="shutdown"></a>
### B-02 · Detection during shutdown

With two workers, one blocked listing and 200 alternating push and poll hints for that source, the other source advanced before release. Only one follow-up listing ran. In a separate trial a bounded transport double delayed completion despite interruption. [RemoteFetchDetectionCoordinator](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/RemoteFetchDetectionCoordinator.java#L130) returned from `close()` after about five seconds with a live worker. Fresh triggers and the trailing scan were suppressed. On release the in-flight listing emitted one further event to the recording publisher and terminated.

Clause .2 covers new triggers. An existing worker may still finish. [ExecutorService](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/ExecutorService.html#shutdownNow()) requests interruption without guaranteeing termination. Bootstrap should decide whether to reject late events or drain workers with dependencies available. Prefer closing admission and recovering outstanding work from durable state. In C-01 observe the real listener, downstream queue, transport and worker exit during daemon stop and restart. No downstream write was established. [Shared test scope](state-05-review.md#slices).

2026-12-14 · The fixed-target result above does not cover destination changes. [E3 · FIND-OUT-32](out-03-review.md#binding) shows why retry and retention must verify the same binding.

2026-12-14 · [L1 B-02](lib-01-review.md#restart) also compared Spring publication, dispatch refusal and durable outcomes after observer failure.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
