# SD-STATE-06 · Control events and reconciliation

[Русская версия](../ru/requirements/SD-STATE-06.md) · [Review](../verification/state-06-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-06)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-14 · SI-2 · `440b1d51` |
| Owner for all clauses | Bootstrap and application |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#state-06) · [RISK-REGISTER](../RISK-REGISTER.md#state-06) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B1 B2 B5 · Daemon signals from ingestion, lifecycle and SMB → Spring listeners and timers → authorised application work. Events only prompt checks.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-STATE-06.1 | REC · MUST · High | RISK-STATE-61 | Listeners and timers consult the same authority before effects and recover lost hints by reconciliation. |
| SD-STATE-06.2 | RES · MUST · High | RISK-STATE-62 | Coordinator prevents concurrent detection per source and rejects new triggers after closure. |

<a id="owners"></a>
## 3. Responsibilities and options

Application to retain periodic reconciliation despite polling cost. Event-only dispatch needs durable delivery beyond L1 and changes S1 and E3.

<a id="failure"></a>
## 4. Failure and recovery

Reconcile from persisted work on restart. Detection close cancels schedules, waits up to 5s then requests interruption. Confirm actual worker exit separately.

Proposed shutdown policy for C-01. Close admission to new work before stopping dependencies. Treat any late completion as a hint and reconcile on restart. If draining is required, keep dependencies available until workers exit and report a timeout explicitly.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [EventCoordinationConfig](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/EventCoordinationConfig.java), [LifecycleDeadlineScheduler](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/LifecycleDeadlineScheduler.java), [DaemonExportScheduler](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DaemonExportScheduler.java) | [RemoteFetchDetectionCoordinatorTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/RemoteFetchDetectionCoordinatorTest.java), [DaemonPublishSchedulerTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DaemonPublishSchedulerTest.java), [LifecycleDeadlineSchedulerTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/LifecycleDeadlineSchedulerTest.java) | B-01, C-01 |
| .2 | [RemoteFetchDetectionCoordinator](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/RemoteFetchDetectionCoordinator.java), [DaemonPublishScheduler](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DaemonPublishScheduler.java) | [RemoteFetchDetectionCoordinatorTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/RemoteFetchDetectionCoordinatorTest.java), [DaemonPublishSchedulerTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DaemonPublishSchedulerTest.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-06) · [Controls, tests and limits](../verification/state-06-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Drop then duplicate a completion event. Observe one durable delivery outcome after reconciliation and restart. Include rejected dispatch at capacity and compare transport calls with ledger outcomes. |
| B-02 | .2 | Hold one scan, repeat signals and release. Verify one trailing scan, progress on another key with capacity, no relaunch after close. Delay a running listing past close and record any late event separately. |
| C-01 | All | Operations measures backlog recovery and worker termination through daemon restart with notifications disabled and enabled. Verify shutdown order and disposition of late work at the listener and transport. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/state-06-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-14 · [Queue saturation and late completion](../verification/state-06-review.md#shutdown).
