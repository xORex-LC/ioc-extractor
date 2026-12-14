# SD-STATE-05 · Evidence retention and cleanup

[Русская версия](../ru/requirements/SD-STATE-05.md) · [Review](../verification/state-05-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-05)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-14 · SI-2 · `440b1d51` |
| Owner for all clauses | Maintenance and storage |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#state-05) · [RISK-REGISTER](../RISK-REGISTER.md#state-05) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B1 B2 B6 · Daemon timers → terminal registrations, history, receipts and completed slices → deletion under application authority. Assume private roots.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-STATE-05.1 | REC · MUST · Critical | RISK-STATE-51 | Retention skips live leases, pending delivery dependencies and evidence required by unfinished runs. |
| SD-STATE-05.2 | RES · MUST · High | RISK-STATE-52 | Maintenance bounds purge batches and surfaces failures. Operations escalates before reserves are exhausted. |

<a id="owners"></a>
## 3. Responsibilities and options

Operations to fund reserve capacity rather than force deletion when P2 recovery or E3 delivery pins outlive retention. Preserve unresolved slices before disabling sync or removing a target.

Import and storage should arbitrate replay and deletion in the shared ledger. A longer age limit still leaves an unprotected interval. Maintenance should compare a persistent rotating cursor with bounded scans that exclude protected rows before selection. Both must revisit newly eligible entries.

<a id="failure"></a>
## 4. Failure and recovery

Retain pinned work despite pressure. After failure retry from durable eligibility and respect active workspace leases. Before purging an import ledger entry reconcile external cleanup, receipt and snapshot with C4. ABANDONED can release retention without delivery.

Check for dependent replays before removing any evidence. If the check fails, defer cleanup. Restore outstanding holds before resuming after restart.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [SliceRetentionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/export/SliceRetentionService.java), [PublishLedgerSliceRetentionGuard](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/PublishLedgerSliceRetentionGuard.java), [JdbcDocumentPreparationWorkspaceFactory](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentPreparationWorkspaceFactory.java), [DataframeImportRetentionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportRetentionService.java), [SmbManagedImportSourceLifecycle](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportSourceLifecycle.java), [JdbcImportDeliveryLedger](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportDeliveryLedger.java#L84), [DataframeImportAdmissionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java#L183) | [SliceRetentionServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/export/SliceRetentionServiceTest.java), [DataframeImportRetentionServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportRetentionServiceTest.java), [SmbManagedImportSourceLifecycleIT](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportSourceLifecycleIT.java) | B-01, B-03, C-01 |
| .2 | [LifecycleHistoryRetentionScheduler](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/LifecycleHistoryRetentionScheduler.java), [ObservationRegistrationRetentionScheduler](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/ObservationRegistrationRetentionScheduler.java), [JdbcLifecycleHistoryStore](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleHistoryStore.java), [JdbcObservationRegistrationStore](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcObservationRegistrationStore.java#L142) | [LifecycleHistoryRetentionSchedulerTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/LifecycleHistoryRetentionSchedulerTest.java), [JdbcLifecycleRuntimeIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleRuntimeIT.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-05) · [Controls, tests and limits](../verification/state-05-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Age matching pinned and free slices beyond cutoff. Verify only the free one disappears and restart can deliver the other. Include missing delivery entries and reconcile before releasing a slice. |
| B-02 | .2 | For 1001 eligible registrations per kind, remove at most 1000 per kind per sweep and resume after interruption. Protect the first 1000 and require eventual removal of the free tail without dropping references. |
| B-03 | .1 | Race replay registration with age and count cleanup in both orders. Restart before snapshot pinning. Require refusal before registration or recovery of the verified bytes. Preserve evidence until the final dependency ends. |
| C-01 | All | Operations measures peak usage and retained evidence through a staged delivery outage. Require headroom and successful catch-up. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/state-05-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-14 · [Replay protection and progress past referenced registrations](../verification/state-05-review.md#replay).
