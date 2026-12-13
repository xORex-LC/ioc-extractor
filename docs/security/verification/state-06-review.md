# SD-STATE-06 · Control events and reconciliation

[Русская версия](../ru/verification/state-06-review.md) · [SD-STATE-06](../requirements/SD-STATE-06.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-06)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Bootstrap and application

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#state-06) · [THREAT-REGISTER](../THREAT-REGISTER.md#state-06) · [RISK-REGISTER](../RISK-REGISTER.md#state-06)

4–6 · [Design options](../requirements/SD-STATE-06.md#owners) · [Recovery](../requirements/SD-STATE-06.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Detection coalesces by source. Publication serializes by endpoint. Template sync defaults off with 10s fetch and publish intervals. Lifecycle deadline backstop is 5s.

[EventCoordinationConfig](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/EventCoordinationConfig.java), [RemoteFetchDetectionCoordinator](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/RemoteFetchDetectionCoordinator.java), [DaemonPublishScheduler](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DaemonPublishScheduler.java), [LifecycleDeadlineScheduler](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/LifecycleDeadlineScheduler.java), [DaemonExportScheduler](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DaemonExportScheduler.java)

Tests cover push coalescing, slow publish cycles and missed deadline hints. Bootstrap owes combined saturation and shutdown evidence.

[RemoteFetchDetectionCoordinatorTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/RemoteFetchDetectionCoordinatorTest.java), [DaemonPublishSchedulerTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DaemonPublishSchedulerTest.java), [LifecycleDeadlineSchedulerTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/LifecycleDeadlineSchedulerTest.java)

**FIND-STATE-61** · Medium · Bootstrap and application · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#state-06) · [Return criteria](../requirements/SD-STATE-06.md#acceptance)

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
