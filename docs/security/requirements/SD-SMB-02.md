# SD-SMB-02 · Ordered recovery before CSV snapshot pinning

[Русская версия](../ru/requirements/SD-SMB-02.md) · [Standard](../../conventions/security-engineering-convention.md) · [Register](README.md)

| Field | Value |
|---|---|
| Design | Draft · proposed revision 1 · 2026-12-12 |
| Owner | Managed import in `ioc-application` |
| Basis | `6c6906d85c1e2112a37db2cd86b654fe3b042a5c` · [installation template](../../../packaging/templates/application.yml) |
| Delivery | Partial. Return to implementation after design approval and joint SD-SMB-03 review. |
| Sources | [Review](../verification/smb-import-queue-review.md) · [objectives](../SECURITY-OBJECTIVES.md#queue) · [risks](../RISK-REGISTER.md#queue) |
| Constraints | [ADR 0024](../../ADR/0024-managed-dataframe-import.md) · [ADR 0025](../../ADR/0025-managed-import-smb-service-namespace-and-terminal-retention.md). No exceptions. |

<a id="scope"></a>
## 1. Scope and trust boundaries

[Managed import](../../dev/dataframe-import.md) · [DFD](../THREAT-MODEL.md#queue)

Import is off by default. Review a daemon with both JDBC stores, fixed lifecycle, validated catalogs, one SMB and one local source. Follow registration through ownership transfer to a pinned snapshot or recorded failure. Include CLI replay and recovery. Follow later promotion only to check order and side effects. Document fetch is separate. SD-SMB-03 owns copy budgets and cancellation.

Under `ioc.dataframe-import.runtime` the template sets `limits.maximum-snapshot-bytes` (M) to 268435456 bytes, `retry.delay` to 2 s, `detect.reconcile-interval` to 2 s and `limits.recovery-batch-size` to 100. Use validated overrides. Retry delay alone gives no completion deadline.

<a id="requirements"></a>
## 2. Security guarantee

Every registered delivery must reach a pinned snapshot, a proven terminal rejection or an observable hold without losing ownership, changing FIFO order or causing an unauthorized mutation. All clauses below are proposed MUST obligations. Numbers in the risk column refer to RISK-SMB IDs.

| Clause | Category · priority | Risk | Observable obligation | Owner |
|---|---|---|---|---|
| SD-SMB-02.1 | DATA · High | 08, 10 | Reuse the active reservation and rank across retries. Only the earliest unfinished sequence can advance to business processing, even while deferred. | Import and JDBC |
| SD-SMB-02.2 | TRUST · Critical | 09 | Reconcile source, delivery, candidate and private object before adoption. On conflicting evidence preserve both objects and stop. Never overwrite another owner. | Source adapters |
| SD-SMB-02.3 | REC · High | 08, 10 | Distinguish proven permanent failure, temporary outage and uncertain ownership. Retry transient work only when due. Attempt count alone cannot justify rejection. | Import |
| SD-SMB-02.4 | REC · High | 08, 11 | At the head, finish a proven permanent failure with a durable report and confirmed disposition before TERMINAL / REJECTED. Prevent fresh registration of the unchanged rejected occurrence. | Import and adapters |
| SD-SMB-02.5 | DATA · Critical | 10, 11 | Before pinning allow only coordination, registration and evidence effects. No staging of rows, commit, renewal or revision change. Reconcile a later commit by receipt without reapplication. | Storage |
| SD-SMB-02.6 | REC · High | 08, 12 | Expose a safe reason and age by the escalation deadline. After terminal resolution consider the next eligible head on the first successful processing pass. | Bootstrap and operations |
| SD-SMB-02.7 | TRUST · High | 09, 12, 13 | Restrict evidence access. Reject replay without retained verified bytes before reserving new work. Protect bytes during replay and purge only proven terminal remnants. | Replay and retention |

<a id="owners"></a>
## 3. Responsibilities

The application owns classification and order. Adapters return typed evidence, protect private roots and enforce versioned transitions. Operators provision ACLs, verify server semantics, monitor head age and coordinate corrected submissions. Producers close files and use distinct names for corrections. No shared library API change proposed. Review compatibility of stored reports, old in-flight deliveries and replay before migration.

<a id="failure"></a>
## 4. Failure and recovery

| Phase | Proposed outcome and authority |
|---|---|
| Before rename | Compare declared size with M. At equality proceed with checks. Above M avoid copying. For a registered, proven candidate use ownership transfer solely for quarantine. If transfer is unsafe hold the original reservation. |
| After rename | Adopt only the matching private object. A stable confirmed excess goes to quarantine. A mismatch or uncertain move requires reconciliation. Never publish a partial. |
| Disconnect or unavailable storage | Preserve ID, sequence and retry deadline. Recheck durable facts before resuming. Missing evidence cannot justify deletion or advancement. |
| Report or quarantine interrupted | Resume the missing step under the same ID. Record source ID, sequence, reason, policy limit, observed size if known, disposition and absent snapshot explicitly. Release FIFO only after durable terminal transition. |

Proposed time rule for .6. Measure T seconds from the first unresolved failure of the occurrence, preserving its timestamp through retries and restart. At age ≥ T require an alarm unless resolved. Escalate contradictory ownership immediately. Operations must monitor loss of the daemon or status channel separately. The service owner and operations must set T and the monitoring interval before approval. An alarm grants no right to skip.

<a id="trace"></a>
## 5. Implementation and test mapping

| Clauses | Control | Evidence to inspect | Gap before approval of delivery |
|---|---|---|---|
| .1, .3 | [DataframeImportAdmissionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java) · [JdbcImportDeliveryLedger](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportDeliveryLedger.java) | [DataframeImportAdmissionServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionServiceTest.java) · [ImportDeliveryLedgerContractTest](../../../core/ioc-application-tck/src/main/java/com/iocextractor/application/tck/dataframeimport/ImportDeliveryLedgerContractTest.java) | Import · permanent classification and two-source recovery |
| .2, .4 | [SmbManagedImportSourceLifecycle](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportSourceLifecycle.java) · [LocalManagedImportSourceLifecycle](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalManagedImportSourceLifecycle.java) | [SmbManagedImportSourceLifecycleIT](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportSourceLifecycleIT.java) · [LocalManagedImportSourceLifecycleIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalManagedImportSourceLifecycleIT.java) · [LocalFilesystemImportSnapshotStoreIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalFilesystemImportSnapshotStoreIT.java) | Adapters · early disposition and [OPS-8](../../KNOWN-ISSUES.md#ops-8) |
| .4, .5 | [DataframeImportProcessingService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportProcessingService.java) · [JdbcCanonicalImportWriter](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriter.java) | [DataframeImportProcessingServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportProcessingServiceTest.java) · [JdbcCanonicalImportWriterContractIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriterContractIT.java) | Storage · report without snapshot and no canonical effect |
| .6 | [DataframeImportRuntimeConfiguration](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportRuntimeConfiguration.java) · [JdbcImportStatusReader](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java) | [DataframeImportHealthIndicatorTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DataframeImportHealthIndicatorTest.java) · [OPS-10](../../KNOWN-ISSUES.md#ops-10) | Operations · age and alarm under restart |
| .7 | [DataframeImportReplayService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportReplayService.java) · [DataframeImportRetentionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportRetentionService.java) | [SmbManagedImportHardeningContractIT](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportHardeningContractIT.java) | Import · replay eligibility and cleanup race |

<a id="acceptance"></a>
## 6. Acceptance cases

Use bounded synthetic fixtures, controlled time and isolated stores. Record ledger, both file locations, snapshots, reports, observation rank, receipts and canonical rows independently. For B cases queue a valid local delivery behind SMB, then reverse sources where applicable. Compare conflicting values against an independent expected order. Check cleanup after each run.

| Case | Clauses | Action and required observation |
|---|---|---|
| A-01 | .1, .3 | Repeat detection and race two versions. One reservation and rank survive. Stale transition has no effect. |
| A-02 | .2–.4 | At M−1 and M permit valid snapshots. At stable M+1 require rejection without materialization. A changed identity triggers a hold. Repeat with overrides. |
| A-03 | .3, .6 | Observe before and at retry eligibility and T. Never retry early. Restart preserves age. Alarm by T with safe identifiers and no input or secrets. |
| B-01 | .1–.6 | [SD-SMB-03 B-02](../verification/smb-import-copy-review.md#joint) · SD-SMB-03 joint case. Stop after claim on confirmed excess (for example after lowering M on restart with an already owned file), restart and rescan. One rejection, one quarantine object, no partial pin, orphan reservation, renewed IOC or revision change from the first. Second commits once. |
| B-02 | .1–.3, .5, .6 | Disconnect before and after rename. Restore connectivity. Same ID resumes, second waits, both commit in order. Lost notification has no effect on order. |
| B-03 | .2–.6 | Both paths present, both absent or conflicting evidence. Preserve evidence, alert immediately, no mutation or bypass. Resume only after verified reconciliation. |
| B-04 | .1, .4, .5 | Restart after copy before pin, after report, after quarantine and after a valid commit before acknowledgement. Recover each step once. Allow a distinct corrected delivery. |
| B-05 | .6, .7 | Race replay and retention. Missing bytes yield no new reservation. Valid replay has a new linked ID and leaves the original intact during copying. Check status with and without a retry deadline. |
| C-01 | .2, .4, .7 | On each supported disposable server verify service rename without replacement, producer denial in private roots and exact cleanup. |
| C-02 | .1, .3, .5, .6 | Repeat B-01–03 on the packaged daemon. Measure head age, alarm delivery and progress after recovery. Record archive digest, JDK, SMBJ, server, profile and cleanup. |

<a id="release"></a>
## 7. Release and CI decisions

Proposed after adoption. For affected PRs and candidates the import owner checks fresh `make verify` reports including Surefire, Failsafe and SpotBugs. Require passing applicable A/B assertions and separate C evidence for target claims. Missing, stale, skipped or cancelled mandatory proof stops the claim. Confirmed MUST violations block approval. Apply the [gate rules](../../conventions/security-engineering-convention.md#gates). SEC-GOV-3 remains manual. No queue-specific CI enforcement is claimed.

<a id="history"></a>
## 8. Review triggers and decisions

2026-12-12 · Draft 1 for maintainer review. Reopen for changes to ordering, timing, evidence, replay, retention or source privileges. [Open decisions](../verification/smb-import-queue-review.md#decision).
