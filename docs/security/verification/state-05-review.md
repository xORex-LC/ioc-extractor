# SD-STATE-05 · Evidence retention and cleanup

[Русская версия](../ru/verification/state-05-review.md) · [SD-STATE-05](../requirements/SD-STATE-05.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-05)

1 · Retrospective review of existing controls · SI-2 · 2026-12-14 · `440b1d51` · Maintenance and storage

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#state-05) · [THREAT-REGISTER](../THREAT-REGISTER.md#state-05) · [RISK-REGISTER](../RISK-REGISTER.md#state-05)

4–6 · [Design options](../requirements/SD-STATE-05.md#owners) · [Recovery](../requirements/SD-STATE-05.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Template retains history and receipts 30 days, hourly cleanup. Registration scheduler purges terminal batches of up to 1000 per registration kind. SliceRetentionService uses per-profile age above 7 days or outside newest three, subject to delivery guard only for enabled daemon publication with JDBC service storage. Leaf cleanup defaults off. For SMB import purge the exact remote terminal file before removing local and receipt evidence. This does not authorise recursive deletion.

[LifecycleHistoryRetentionScheduler](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/LifecycleHistoryRetentionScheduler.java), [ObservationRegistrationRetentionScheduler](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/ObservationRegistrationRetentionScheduler.java), [SliceRetentionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/export/SliceRetentionService.java), [RetentionPolicy](../../../core/ioc-application/src/main/java/com/iocextractor/application/maintenance/RetentionPolicy.java), [PublishLedgerSliceRetentionGuard](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/PublishLedgerSliceRetentionGuard.java), [sync.md](../../../docs/dev/sync.md), [JdbcLifecycleHistoryStore](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleHistoryStore.java), [JdbcDocumentPreparationWorkspaceFactory](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentPreparationWorkspaceFactory.java), [DataframeImportRetentionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportRetentionService.java), [SmbManagedImportSourceLifecycle](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportSourceLifecycle.java)

Tests cover backlog drain, bounded history purge and pinned slices. Maintenance owes cross-store pressure tests.

[LifecycleHistoryRetentionSchedulerTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/LifecycleHistoryRetentionSchedulerTest.java), [SliceRetentionServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/export/SliceRetentionServiceTest.java), [JdbcLifecycleRuntimeIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleRuntimeIT.java), [DataframeImportRetentionServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportRetentionServiceTest.java), [SmbManagedImportSourceLifecycleIT](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportSourceLifecycleIT.java)

**FIND-STATE-51** · Medium · Maintenance and storage · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#state-05) · [Return criteria](../requirements/SD-STATE-05.md#acceptance)

<a id="replay"></a>
### B-03 · Active replay and terminal cleanup

**FIND-STATE-52 · High · RISK-STATE-51 · SD-STATE-05.1 · FAIL** · Import and storage

A registered replay can lose the only retained input it still needs. [JdbcImportDeliveryLedger](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportDeliveryLedger.java#L84) selects terminal parents by age or count without checking dependent work. [DataframeImportRetentionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportRetentionService.java#L73) removes external evidence before the conditional ledger purge. Recovery still needs the parent in [LocalImportTerminalStore](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalImportTerminalStore.java#L121). [ManagedDataframeImportRuntime](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/ManagedDataframeImportRuntime.java#L119) schedules recovery and retention independently.

On two isolated copies, pause after registration but before the replay snapshot. Use a successful local parent, a 30-day window and no count limit. At the exact cutoff cleanup kept the parent and recovery in a fresh JVM pinned the original bytes. One millisecond later on the other copy, cleanup removed the archive, report, snapshot, receipt and parent entry. Two recovery attempts left the child in `CLAIMING` without a snapshot. The canonical row survived. These controlled calls establish the ordering hazard. Production frequency, process death and SMB behavior remain unmeasured.

Apply [SD-SMB-02.7](../requirements/SD-SMB-02.md#replay). Serialize registration and cleanup claims in durable storage. If cleanup wins, refuse replay before registration. Otherwise keep a durable hold across restart until the dependent work no longer needs the evidence. Recheck ownership before the first deletion and stop on uncertainty. A longer retention period alone moves the boundary. This case is independent of count pressure (FIND-SMB-12) and IOC expiry (FIND-CSV-42).

<a id="batches"></a>
### B-02 · Registration cleanup

With 1001 finalized and one unfinished registration per kind, equality removed none. The next sweep removed 1000 per kind (3000 total). Restart cleared the three remaining eligible entries. A separate interruption between dataframe and document journal cleanup also converged after restart. Import delivery records have a separate lifetime.

**FIND-STATE-53 · Medium · RISK-STATE-52 · SD-STATE-05.2** · Maintenance and storage

With the oldest 1000 per kind protected by synthetic field origins, three sweeps across two JVMs skipped the free 1001st document and managed import. [JdbcDocumentAdmissionJournal](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentAdmissionJournal.java#L46) and [JdbcObservationAdmissionReferenceStore](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcObservationAdmissionReferenceStore.java#L159) limit candidates before [JdbcObservationRegistrationStore](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcObservationRegistrationStore.java#L142) checks references. Oneshot filters first and advanced immediately. Releasing one reference per kind let two more sweeps clear both tails. This shows stalled cleanup under a stable set of references. Disk exhaustion was not tested.

Keep bounded work and all live references. Consider a durable cursor that wraps to revisit deferred entries. Track scanned, protected and deleted counts separately. Qualify headroom and catch-up under sustained writes in C-01.

<a id="slices"></a>
### B-01 · Completed slices

Of four aged slices for one configured target, the delivery guard released only the successful one. It preserved pending work and both slices without ledger entries. [Restart and reconciliation](state-06-review.md#delivery) made the other three eligible. This check covers enabled publication with JDBC, a fixed target and a transport double. Disabled sync, changed targets and abandonment require separate decisions.

**2026-12-14 · P5 and P6** · JDK 21.0.11, offline selection of 45 classes, 242 Surefire and 281 Failsafe tests passed without skips. Additional temporary local probes used synthetic data, SQLite and separate JVMs. Full reactor, external services and target capacity remain outside this run.

2026-12-14 · The fixed-target result above does not cover destination changes. [E3 · FIND-OUT-32](out-03-review.md#binding) shows why retry and retention must verify the same binding.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · FIND-STATE-52**. Require protected replay, bounded progress and C-01 evidence before approval.

Project owner retains risk decisions. No merge or release decision.
