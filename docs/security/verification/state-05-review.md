# SD-STATE-05 · Evidence retention and cleanup

[Русская версия](../ru/verification/state-05-review.md) · [SD-STATE-05](../requirements/SD-STATE-05.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-05)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Maintenance and storage

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#state-05) · [THREAT-REGISTER](../THREAT-REGISTER.md#state-05) · [RISK-REGISTER](../RISK-REGISTER.md#state-05)

4–6 · [Design options](../requirements/SD-STATE-05.md#owners) · [Recovery](../requirements/SD-STATE-05.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Template retains history and receipts 30 days, hourly cleanup. Registration scheduler purges terminal batches of 1000 per store. SliceRetentionService uses per-profile age above 7 days or outside newest three, subject to delivery guard only for enabled daemon publication with JDBC service storage. Leaf cleanup defaults off. For SMB import purge the exact remote terminal file before removing local and receipt evidence. This does not authorise recursive deletion.

[LifecycleHistoryRetentionScheduler](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/LifecycleHistoryRetentionScheduler.java), [ObservationRegistrationRetentionScheduler](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/ObservationRegistrationRetentionScheduler.java), [SliceRetentionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/export/SliceRetentionService.java), [RetentionPolicy](../../../core/ioc-application/src/main/java/com/iocextractor/application/maintenance/RetentionPolicy.java), [PublishLedgerSliceRetentionGuard](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/PublishLedgerSliceRetentionGuard.java), [sync.md](../../../docs/dev/sync.md), [JdbcLifecycleHistoryStore](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleHistoryStore.java), [JdbcDocumentPreparationWorkspaceFactory](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentPreparationWorkspaceFactory.java), [DataframeImportRetentionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportRetentionService.java), [SmbManagedImportSourceLifecycle](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportSourceLifecycle.java)

Tests cover backlog drain, bounded history purge and pinned slices. Maintenance owes cross-store pressure tests.

[LifecycleHistoryRetentionSchedulerTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/LifecycleHistoryRetentionSchedulerTest.java), [SliceRetentionServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/export/SliceRetentionServiceTest.java), [JdbcLifecycleRuntimeIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleRuntimeIT.java), [DataframeImportRetentionServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportRetentionServiceTest.java), [SmbManagedImportSourceLifecycleIT](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportSourceLifecycleIT.java)

**FIND-STATE-51** · Medium · Maintenance and storage · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#state-05) · [Return criteria](../requirements/SD-STATE-05.md#acceptance)

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
