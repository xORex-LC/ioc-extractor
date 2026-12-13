# SD-SMB-02 · Source-scoped import queues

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

[ADR 0052](../../ADR/0052-source-scoped-import-queues.md) selects event-driven scheduling per configured source ID. The current service still processes one global head. RabbitMQ remains optional and unselected.

[Managed import](../../dev/dataframe-import.md) · [DFD](../THREAT-MODEL.md#queue)

Import is off by default. Review a daemon with both JDBC stores, fixed lifecycle, validated catalogs, one SMB and one local source. Follow registration through ownership transfer to a pinned snapshot or recorded failure. Include CLI replay and recovery. Follow later promotion only to check order and side effects. Document fetch is separate. SD-SMB-03 owns copy budgets and cancellation.

Under `ioc.dataframe-import.runtime` the template sets `limits.maximum-snapshot-bytes` (M) to 268435456 bytes, `retry.delay` to 2 s, `detect.reconcile-interval` to 2 s and `limits.recovery-batch-size` to 100. Use validated overrides. Retry delay alone gives no completion deadline.

<a id="requirements"></a>
## 2. Security guarantee

Every registered delivery must reach a pinned snapshot, a proven terminal rejection or an observable hold without losing ownership, changing FIFO order within a source or causing an unauthorized mutation. The owner agreed to .2, .4 and .5 as MUST. Other clauses remain proposed MUST obligations. Numbers in the risk column refer to RISK-SMB IDs.

| Clause | Category · priority | Risk | Observable obligation | Owner |
|---|---|---|---|---|
| SD-SMB-02.1 | DATA · High | 08, 10, 20 | Keep ID, rank and sequence on retry. Only the earliest unfinished delivery of each source may enter business processing. A deferred source cannot block an independent eligible source with available resources. | Import and JDBC |
| SD-SMB-02.2 | TRUST · Critical | 09 | Bind each claim and recovery to the configured source, reserved delivery, candidate and private object. On conflicting evidence preserve all objects, alert immediately and hold the affected source across restarts until an operator verifies ownership. Never overwrite another delivery. | Import and source adapters |
| SD-SMB-02.3 | REC · High | 08, 10, 20 | Distinguish proven permanent failure, temporary outage and uncertain ownership. Retry transient work only when due. Attempt count alone cannot justify rejection. | Import |
| SD-SMB-02.4 | REC · High | 08, 11 | For a proven permanent rejection before pinning, confirm the owned original in protected quarantine and a separate durable report under the same delivery ID. Only then record TERMINAL / REJECTED and release the source queue. Prevent registration of the same rejected occurrence again. | Import and adapters |
| SD-SMB-02.5 | DATA · Critical | 10, 11 | Before pinning allow only coordination, registration and evidence effects. No staging of rows, commit, renewal or revision change. Apply canonical changes at most once per registered delivery. Commit them and the `import_commit` receipt in the same transaction. Recover from the matching receipt without reapplying changes. | Storage |
| SD-SMB-02.6 | REC · High | 08, 12, 20 | Track each source head and alarm separately. Consider every eligible head once per scheduling round before granting a repeat turn to a busy source. | Bootstrap and import |
| SD-SMB-02.7 | TRUST · High | 09, 12, 13 | Restrict evidence access. Reject replay without retained verified bytes before reserving new work. Protect bytes during replay and purge only proven terminal remnants. | Replay and retention |
| SD-SMB-02.8 | DATA · Critical | 10, 20 | Reconcile events with durable source, delivery and version. Prevent duplicate effects and compare eligible values in the trusted order configured per field (priority first or observation time first) independently of worker completion order. Use validated observation time from a trusted source, otherwise the first durable service registration time. Preserve time and origin across retries and restarts. At equal priority and time, diagnose differing values without exposing them. Preserve the established value and origin unless an authorized field rule resolves the tie differently. For a first-insert conflict at equal priority and time, select the smallest stable source ID in lexicographic order and report the conflict. Hold unresolved deliveries in full. | Import and storage |

<a id="owners"></a>
## 3. Responsibilities

The application owns classification and order. Adapters return typed evidence, protect private roots and enforce versioned transitions. Operators provision ACLs, verify server semantics, monitor head age and coordinate corrected submissions. Producers close files and use distinct names for corrections. No shared library API change proposed. Review compatibility of stored reports, old in-flight deliveries and replay before migration.

[Agreed ownership and recovery rules for .2](../verification/smb-import-queue-review.md#ownership)

<a id="failure"></a>
## 4. Failure and recovery

| Phase | Outcome and authority |
|---|---|
| Before rename | Compare declared size with M. At equality proceed with checks. Above M avoid copying. For a registered, proven candidate use ownership transfer solely for quarantine. If transfer is unsafe hold the original reservation. |
| After rename | Adopt only the matching private object. A stable confirmed excess goes to quarantine. A mismatch or uncertain move requires reconciliation. Never publish a partial. |
| Ownership conflict at claim or recovery (.2) | Preserve the reservation and evidence. Alert immediately. Prohibit automatic quarantine, deletion, terminal rejection and canonical writes. Resume only after recorded operator reconciliation establishes ownership. Independent sources may progress if isolated and resourced. |
| [Commit recovery (.5)](../verification/smb-import-queue-review.md#receipt) | With a matching receipt finish only pending steps. If the receipt store is unavailable, wait. Retry the same delivery only after confirming that no commit occurred. On contradictory evidence preserve the position, alert operations and require recorded operator reconciliation before resuming. |
| Disconnect or unavailable storage | Preserve ID, sequence and retry deadline. Recheck durable facts before resuming. Missing evidence cannot justify deletion or advancement. |
| [Early rejection on local or SMB input (.4)](../verification/smb-import-queue-review.md#rejection) | On interruption reconcile both locations and the report by delivery ID. Complete only missing steps. If capacity or confirmation is missing, hold the position and alert operations. Never create a snapshot digest or mutate IOC data on this path. |

[Proposed time rule for .6](../verification/smb-import-queue-review.md#escalation). Measure T from the first unresolved failure or capacity deferral, whichever comes first. Include detection and alarm delivery within T. Preserve the start through retries and restarts. An alarm never authorizes skipping a delivery.

<a id="trace"></a>
## 5. Implementation and test mapping

| Clauses | Control | Evidence to inspect | Gap before approval of delivery |
|---|---|---|---|
| .1, .3 | [DataframeImportAdmissionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java) · [JdbcImportDeliveryLedger](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportDeliveryLedger.java) | [DataframeImportAdmissionServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionServiceTest.java) · [ImportDeliveryLedgerContractTest](../../../core/ioc-application-tck/src/main/java/com/iocextractor/application/tck/dataframeimport/ImportDeliveryLedgerContractTest.java) | Import · permanent classification and two-source recovery |
| .2, .4 | [SmbManagedImportSourceLifecycle](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportSourceLifecycle.java) · [LocalManagedImportSourceLifecycle](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalManagedImportSourceLifecycle.java) | [SmbManagedImportSourceLifecycleIT](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportSourceLifecycleIT.java) · [LocalManagedImportSourceLifecycleIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalManagedImportSourceLifecycleIT.java) · [LocalFilesystemImportSnapshotStoreIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalFilesystemImportSnapshotStoreIT.java) | Adapters · early disposition and [OPS-8](../../KNOWN-ISSUES.md#ops-8) |
| .4, .5 | [DataframeImportProcessingService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportProcessingService.java) · [JdbcCanonicalImportWriter](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriter.java) | [DataframeImportProcessingServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportProcessingServiceTest.java) · [JdbcCanonicalImportWriterContractIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriterContractIT.java) | Storage · report without snapshot and no canonical effect |
| .6 | [DataframeImportRuntimeConfiguration](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportRuntimeConfiguration.java) · [JdbcImportStatusReader](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java) | [DataframeImportHealthIndicatorTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DataframeImportHealthIndicatorTest.java) · [OPS-10](../../KNOWN-ISSUES.md#ops-10) | Operations · age and alarm under restart |
| .7 | [DataframeImportReplayService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportReplayService.java) · [DataframeImportRetentionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportRetentionService.java) | [SmbManagedImportHardeningContractIT](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportHardeningContractIT.java) | Import · replay eligibility and cleanup race |
| .8 | Planned per-source selection and conflict handling under [ADR 0052](../../ADR/0052-source-scoped-import-queues.md) | Current global ordering tests cover the old contract | Import and storage · B-06–08 before cutover |

<a id="acceptance"></a>
## 6. Acceptance cases

Use isolated stores, synthetic inputs and controlled time. Register A1 and A2 on SMB source A and B1 on independent local source B. Provide sufficient resources. Observe both databases, ranks, receipts, files and cleanup. Reverse transports and repeat with separate IDs on one endpoint.

| Case | Clauses | Action and required observation |
|---|---|---|
| A-01 | .1, .3 | Repeat detection and race two versions. One reservation and rank survive. Stale transition has no effect. |
| A-02 | .2–.4 | At M−1 and M permit valid snapshots. At stable M+1 require rejection without materialization. A changed identity triggers a hold. Repeat with overrides. |
| A-03 | .3, .6 | Include capacity deferral with no thrown exception. Observe before and at retry eligibility and T. Never retry early. Restart preserves age. Alarm by T with safe identifiers and no input or secrets. |
| B-01 | .1–.6 | [SD-SMB-03 B-02](../verification/smb-import-copy-review.md#joint) · SD-SMB-03 joint case. Stop after claim on confirmed excess (for example after lowering M under an explicit migration rule for an owned file without a snapshot), restart and rescan. For each adapter verify one quarantined original and one separate report with the same ID, an explicit absent snapshot and no snapshot digest. Confirm one terminal rejection and no duplicate registration. Never pin a partial, lose track of storage, renew an IOC or change a revision for the first. Verify eventual cleanup after recovery. B1 commits once independently. A2 waits for A1 rejection. |
| B-02 | .1–.3, .5, .6 | Disconnect A1 before and after rename. B1 commits once during the outage. A2 waits. Restore A and commit A1 then A2 once each. |
| B-03 | .1–.6 | Restart after moving A1 with a new file under the old name. Also test conflicting private evidence. Preserve both locations, alert immediately and hold A1 and A2 across retries and restart. No pin, quarantine, deletion or IOC change for A1. B1 commits once. Expiry of the retry delay cannot release the hold. Resume with the original ID and rank only after the operator verifies ownership and records the result. |
| B-04 | .1, .4, .5 | Restart after copy before pin, after quarantine, after report, after TERMINAL / REJECTED and after a valid commit before acknowledgement. Recover each step once. Allow a distinct corrected delivery. For .5 compare the [receipt recovery cases](../verification/smb-import-queue-review.md#receipt). Assert one receipt per committed delivery and no repeated observation, provenance update, TTL renewal or revision change. |
| B-05 | .5–.7 | Race replay and retention. Missing bytes yield no new reservation. Valid replay has a new linked ID and leaves the original intact during copying. Check status with and without a retry deadline. |
| B-06 | .1, .6, .8 | Lose, reorder, duplicate and misroute events. Periodic recovery selects the right source. Wrong bindings have no effect. A busy source cannot starve B. |
| B-07 | .5, .8 | For first insert and update, reverse completion with fixed inputs. Set opposite precedence on two replaceable fields. An older high-priority source wins the priority-first field and a newer lower-priority source wins the time-first field. Swap the settings and verify the winners swap. Test both secondary criteria and prohibited replacement. At equal priority and time verify no conflict for identical values. For a first-insert tie with different values from `feed-b` and `feed-a`, verify the value and origin of `feed-a` and a conflict diagnostic in both orders and after restart. For updates verify the stored value and origin survive by default, a field override affects only its field and diagnostics omit both values. Separate detection, registration and completion in time. Verify source time when trusted and valid, registration time when absent, untrusted or invalid, and unchanged time and origin after retry and restart. Check value, origin, validity and receipts against the approved policy. Hold the whole delivery if no rule resolves a conflict. |
| B-08 | .1, .5, .8 | Cut over a mixed backlog with retries and committed receipts. Restart and exercise rollback. Preserve source order and rank, exclude old writers and prevent reapplication. |
| C-01 | .2, .4, .7 | On each supported test server use distinct producer and service accounts. Verify producer handoff and service claim without replacement, exact cleanup and denial of producer listing, reads, creation, rename and deletion in the private namespace. Record both results separately. |
| C-02 | .1–.3, .5, .6 | Repeat B-01–03 on the packaged daemon. Measure head age, alarm delivery and progress after recovery. Record archive digest, JDK, SMBJ, server, profile and cleanup. |

<a id="release"></a>
## 7. Release and CI decisions

Proposed after adoption. For affected PRs and candidates the import owner checks fresh `make verify` reports including Surefire, Failsafe and SpotBugs. Require passing applicable A/B assertions and separate C evidence for target claims. Missing, stale, skipped or cancelled mandatory proof stops the claim. Confirmed MUST violations block approval. Apply the [gate rules](../../conventions/security-engineering-convention.md#gates). SEC-GOV-3 remains manual. No queue-specific CI enforcement is claimed.

<a id="history"></a>
## 8. Review triggers and decisions

2026-12-12 · Draft 1 updated for [ADR 0052](../../ADR/0052-source-scoped-import-queues.md). Per-field precedence selected. First-insert and update tie rules agreed. Candidate grouping, migration and SI-3 approval remain open.

2026-12-13 · The project owner agreed to [SD-SMB-02.2](../verification/smb-import-queue-review.md#ownership) (MUST · Critical). A conflicting claim could apply another delivery under the wrong authority. Operator reconciliation is mandatory. The card remains a draft. Implementation and verification are deferred. Residual RISK-SMB-09 remains High and unaccepted.

2026-12-13 · The project owner agreed to [SD-SMB-02.5](../verification/smb-import-queue-review.md#receipt) (MUST · Critical). Recovery preserves the delivery ID. An authorized replay creates a new linked delivery. The card remains a draft. Implementation changes and end-to-end verification are deferred. Residual RISK-SMB-11 remains High and unaccepted.

2026-12-13 · The project owner agreed to [SD-SMB-02.4](../verification/smb-import-queue-review.md#rejection) (MUST · High) for local and SMB managed CSV import. A proven refusal before pinning requires both the original and the report to survive a restart before the queue can advance. The card remains a draft. Implementation, verification and risk decisions remain open.
