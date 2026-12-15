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

Every registered delivery must reach a pinned snapshot, a proven terminal rejection or an observable hold without losing ownership, changing FIFO order within a source or causing an unauthorized mutation. The owner agreed to .1–.7 as MUST. For .8 the owner agreed to the first-insert guarantees, supplier time checks and refusal of replay without reliable time evidence. The owner supported preserving the original observation time and agreed to the delivery restrictions on replay after expiry. The clause as a whole remains a draft. Numbers in the risk column refer to RISK-SMB IDs.

| Clause | Category · priority | Risk | Observable obligation | Owner |
|---|---|---|---|---|
| SD-SMB-02.1 | DATA · High | 08, 10, 20 | Preserve ID, rank and FIFO position across retries and restarts. Process only the earliest unfinished delivery per source. A delay or failure confined to one source must allow other ready sources to progress while their dependencies are available. | Import and JDBC |
| SD-SMB-02.2 | TRUST · Critical | 09 | Bind each claim and recovery to the configured source, reserved delivery, candidate and private object. On conflicting evidence preserve all objects, alert immediately and hold the affected source across restarts until an operator verifies ownership. Never overwrite another delivery. | Import and source adapters |
| SD-SMB-02.3 | REC · High | 08, 10, 20 | Distinguish [temporary failure, resource shortage, proven permanent failure and uncertain outcome](#classification). Preserve the delivery when classification is uncertain. Attempt count alone never authorizes rejection, deletion or skipping. | Import |
| SD-SMB-02.4 | REC · High | 08, 11 | For a proven permanent rejection before pinning, confirm the owned original in protected quarantine and a separate durable report under the same delivery ID. Only then record TERMINAL / REJECTED and release the source queue. Prevent registration of the same rejected occurrence again. | Import and adapters |
| SD-SMB-02.5 | DATA · Critical | 10, 11 | Before pinning allow only coordination, registration and evidence effects. No staging of rows, commit, renewal or revision change. Apply canonical changes at most once per registered delivery. Commit them and the `import_commit` receipt in the same transaction. Recover from the matching receipt without reapplying changes. | Storage |
| SD-SMB-02.6 | REC · High | 08, 12, 20 | Track each source head and [notify operations](#failure). Prevent any one source from monopolizing shared resources. Support [source priorities](../verification/smb-import-queue-review.md#scheduling) without indefinitely delaying any eligible source. | Bootstrap and import |
| SD-SMB-02.7 | TRUST · High | 09, 12, 13 | Restrict access to evidence. Before registration authorize the replay and verify retained input. Protect it throughout replay, apply current rules and audit replay and cleanup under the [retention conditions](#replay). | Replay and retention |
| SD-SMB-02.8 | DATA · Critical | 10, 20 | Reconcile events with durable source, delivery and version. Prevent duplicate effects. For the planned transition under ADR 0052, compare eligible values in the trusted order configured per field (priority first or observation time first) independently of worker completion order. Apply the [observation time rules](#supplier-time) and preserve the selected time and its origin across retries and restarts. For [operator replay](../verification/smb-import-queue-review.md#historical-replay), use the original observation or its original registration fallback. Record replay time separately for audit. Replay alone cannot renew IOC validity or [return expired IOCs to delivery](#expired-replay). [Refuse canonical writes](#missing-time) if neither original time can be verified. At equal priority and time, diagnose differing values without exposing them. Define [candidate membership](../verification/smb-import-queue-review.md#first-insert) unambiguously and reproducibly without requiring all sources to report. With a fixed policy and the same candidates, completion order, retries and restarts must yield the same value and origin. Preserve a value and origin established before this set unless an authorized field rule resolves the tie differently. For a first-insert conflict at equal priority and time, select the smallest stable source ID in lexicographic order and report the conflict. Hold unresolved deliveries in full. | Import and storage |

<a id="supplier-time"></a>
### Supplier observation time under .8

1. Use a supplier timestamp to compare field values only when trusted configuration explicitly permits it for that source. Validate the format and time zone against the source contract. Check how far the timestamp is ahead of service time against the permitted tolerance. A valid historical observation remains eligible regardless of age.
2. If the timestamp is missing, unauthorized or invalid, use the first durable registration time of the original delivery. Record deviations and notify operations of significant anomalies.
3. The supplier timestamp alone cannot set or extend IOC validity. The [lifecycle time policy](SD-STATE-04.md#requirements) governs admission and expiry.

<a id="missing-time"></a>
### Operator replay without reliable time evidence under .8

If neither the supplier observation time nor the first durable registration time of the original delivery can be verified, refuse replay into canonical storage. Never substitute detection, replay or processing time. Record the reason, notify the operator and let other sources proceed. Keep the retained input available for authorized analysis within its [retention period](#replay).

Once reliable time evidence is restored, repeat the time check and all [replay checks under .7](#replay). A new delivery from the supplier follows normal admission. Technical recovery of an existing commit still follows .5.

<a id="expired-replay"></a>
### Replay after IOC expiry under .8

| Event | Required outcome |
| --- | --- |
| Operator replays retained input | The replay ID and verified timestamps alone cannot start a new lifecycle for an expired IOC. Exclude that observation from delivery to security devices and systems for both enrichment and automatic blocking. Report the exclusion. Its expiry alone must not prevent processing other eligible rows under the current contract. |
| A source submits a new delivery after expiry | An accepted new confirmation starts a new lifecycle automatically, even with identical bytes. Apply the usual export and [recipient authorization rules](SD-OUT-04.md#requirements). An older replay cannot suppress this independent confirmation. |
| Technical retry of a committed operation | Recover the result under .5 without another confirmation, deadline or delivery effect. |

Authorized inspection of retained evidence remains available under .7. A separate analytics import and explicit operator reactivation are deferred design questions. This decision covers new delivery eligibility. It does not establish withdrawal of rules already applied by a recipient.

<a id="owners"></a>
## 3. Responsibilities

The application owns classification and order. Adapters return typed evidence, protect private roots and enforce versioned transitions. Operators provision ACLs, verify server semantics, monitor head age and coordinate corrected submissions. Producers close files and use distinct names for corrections. No shared library API change proposed. Review compatibility of stored reports, old in-flight deliveries and replay before migration.

[Agreed ownership and recovery rules for .2](../verification/smb-import-queue-review.md#ownership)

<a id="failure"></a>
## 4. Failure and recovery

<a id="classification"></a>
### Failure classification under .3

| Class | Evidence and response |
|---|---|
| Temporary | If a connection or service is temporarily unavailable, reconcile any uncertain effects first. Retry safe work automatically when due, with configurable delay and controlled frequency. |
| Resource shortage | If capacity is insufficient, defer the affected step even without an exception. Preserve the position and recheck capacity before resuming. |
| Permanent | Require evidence of a stable policy violation for the identified delivery. Before snapshot pinning, follow .4 for quarantine and reporting. |
| Uncertain | If cause, ownership or commit outcome is unclear, hold the delivery and preserve evidence. Reconcile under .2 and .5 before any further mutation. |

A timeout after a move or write cannot establish that the operation failed. Apply the notification rules in .6 throughout the hold.

### Recovery by phase

| Phase | Outcome and authority |
|---|---|
| Before rename | Compare declared size with M. At equality proceed with checks. Above M avoid copying. For a registered, proven candidate use ownership transfer solely for quarantine. If transfer is unsafe hold the original reservation. |
| After rename | Adopt only the matching private object. A stable confirmed excess goes to quarantine. A mismatch or uncertain move requires reconciliation. Never publish a partial. |
| Ownership conflict at claim or recovery (.2) | Preserve the reservation and evidence. Alert immediately. Prohibit automatic quarantine, deletion, terminal rejection and canonical writes. Resume only after recorded operator reconciliation establishes ownership. Independent sources may progress if isolated and resourced. |
| [Commit recovery (.5)](../verification/smb-import-queue-review.md#receipt) | With a matching receipt finish only pending steps. If the receipt store is unavailable, wait. Retry the same delivery only after confirming that no commit occurred. On contradictory evidence preserve the position, alert operations and require recorded operator reconciliation before resuming. |
| Disconnect or unavailable storage | Preserve ID, sequence and retry deadline. Recheck durable facts before resuming. Missing evidence cannot justify deletion or advancement. |
| [Early rejection on local or SMB input (.4)](../verification/smb-import-queue-review.md#rejection) | On interruption reconcile both locations and the report by delivery ID. Complete only missing steps. If capacity or confirmation is missing, hold the position and alert operations. Never create a snapshot digest or mutate IOC data on this path. |

[Agreed notification rule for .6](../verification/smb-import-queue-review.md#escalation) · MUST · High

- Notify operations immediately on an ownership conflict (.2), inability to confirm quarantine or the rejection report (.4), or contradictory commit evidence (.5). Do not wait for T or the next retry.
- For temporary SMB or database outages and resource deferrals, notify as soon as practicable. If the delay persists, operations must receive the alert by T, including detection, monitoring and delivery. A common default applies unless the source has an override.
- Count from the earliest unresolved failure or resource deferral, including one without an exception. Preserve the start across retries and restarts. Reset only after confirmed resolution. If recovery finds the deadline reached, alert immediately.
- Expiry of T never authorizes skipping, rejecting or deleting a delivery. Independent ready sources can proceed when resources permit.

<a id="replay"></a>
### Replay and cleanup under .7

- Before registering a replay, verify the caller’s authority, the original terminal delivery, the availability and integrity of the retained input and its binding to that delivery and source. If any check fails, refuse without reserving a queue position. A report alone is insufficient.
- Give an authorized replay a new ID linked to the original. Apply the current source, contract and processing policy. Retain the original outcome and provenance under their retention policy. A technical retry keeps its existing ID under .5.
- Protect the verified input against replacement and deletion from validation through replay, including recovery. Delete only the exact objects of a terminal delivery after its retention period has elapsed and all active dependencies have ended. If cleanup wins before protection, repeat the eligibility check before admission.
- Record replay and deletion decisions and outcomes with time, authorized actor or service, linked IDs and a safe reason. Exclude input contents and secrets. See [operator replay](SD-CSV-04.md#requirements), [retention](SD-STATE-05.md#requirements) and [audit](SD-OPS-05.md#requirements).

<a id="trace"></a>
## 5. Implementation and test mapping

| Clauses | Control | Evidence to inspect | Gap before approval of delivery |
|---|---|---|---|
| .1, .3 | [DataframeImportAdmissionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java) · [JdbcImportDeliveryLedger](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportDeliveryLedger.java) | [DataframeImportAdmissionServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionServiceTest.java) · [ImportDeliveryLedgerContractTest](../../../core/ioc-application-tck/src/main/java/com/iocextractor/application/tck/dataframeimport/ImportDeliveryLedgerContractTest.java) | Import · permanent classification and two-source recovery |
| .2, .4 | [SmbManagedImportSourceLifecycle](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportSourceLifecycle.java) · [LocalManagedImportSourceLifecycle](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalManagedImportSourceLifecycle.java) | [SmbManagedImportSourceLifecycleIT](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportSourceLifecycleIT.java) · [LocalManagedImportSourceLifecycleIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalManagedImportSourceLifecycleIT.java) · [LocalFilesystemImportSnapshotStoreIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalFilesystemImportSnapshotStoreIT.java) | Adapters · early disposition and [OPS-8](../../KNOWN-ISSUES.md#ops-8) |
| .4, .5 | [DataframeImportProcessingService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportProcessingService.java) · [JdbcCanonicalImportWriter](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriter.java) | [DataframeImportProcessingServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportProcessingServiceTest.java) · [JdbcCanonicalImportWriterContractIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriterContractIT.java) | Storage · report without snapshot and no canonical effect |
| .6 | [DataframeImportRuntimeConfiguration](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportRuntimeConfiguration.java) · [JdbcImportStatusReader](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java) | [DataframeImportHealthIndicatorTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DataframeImportHealthIndicatorTest.java) · [OPS-10](../../KNOWN-ISSUES.md#ops-10) | Operations · age and alarm under restart |
| .7 | [DataframeImportReplayService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportReplayService.java) · [DataframeImportRetentionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportRetentionService.java) | [DataframeImportAdmissionServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionServiceTest.java) · [DataframeImportRetentionServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportRetentionServiceTest.java) · [SmbManagedImportHardeningContractIT](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportHardeningContractIT.java) | Import · replay eligibility and cleanup race |
| .8 | Global FIFO and shared registration order for `latest-registered` fields | [Current behavior and JDBC evidence](../verification/smb-import-queue-review.md#current-merge) | Import and storage · B-06–08 before the ADR 0052 transition |

<a id="acceptance"></a>
## 6. Acceptance cases

Use isolated stores, synthetic inputs and controlled time. Register A1 and A2 on SMB source A and B1 on independent local source B. Provide sufficient resources. Observe both databases, ranks, receipts, files and cleanup. Reverse transports and repeat with separate IDs on one endpoint.

| Case | Clauses | Action and required observation |
|---|---|---|
| A-01 | .1, .3 | Repeat detection and race two versions. One reservation and rank survive. Stale transition has no effect. |
| A-02 | .2–.4 | At M−1 and M permit valid snapshots. At stable M+1 require rejection without materialization. A changed identity triggers a hold. Repeat with overrides. For the same attempt count, compare a proven violation with a changing or unverified object. Only the proven violation permits permanent rejection. |
| A-03 | .3, .6 | Include capacity deferral with no thrown exception. Observe before and at retry eligibility and T. Never retry early. Restart preserves age. Alarm by T with safe identifiers and no input or secrets. Check a default and a source override concurrently. Resolving one delay must not reset the other. Keep capacity unavailable past several retry deadlines. Verify no premature work or rejection. Restore capacity and verify automatic progress under the same ID. |
| B-01 | .1–.6 | [SD-SMB-03 B-02](../verification/smb-import-copy-review.md#joint) · SD-SMB-03 joint case. Stop after claim on confirmed excess (for example after lowering M under an explicit migration rule for an owned file without a snapshot), restart and rescan. For each adapter verify one quarantined original and one separate report with the same ID, an explicit absent snapshot and no snapshot digest. Confirm one terminal rejection and no duplicate registration. Never pin a partial, lose track of storage, renew an IOC or change a revision for the first. Verify eventual cleanup after recovery. B1 commits once independently. A2 waits for A1 rejection. |
| B-02 | .1–.3, .5, .6 | Disconnect A1 before and after rename. B1 commits once during the outage. A2 waits. Restore A and commit A1 then A2 once each. Verify retry timing and frequency against the configured policy. For an unknown rename outcome, reconcile both paths before retrying. No skip, deletion or rejection due to repeated timeouts. |
| B-03 | .1–.6 | Restart after moving A1 with a new file under the old name. Also test conflicting private evidence. Preserve both locations, alert immediately and hold A1 and A2 across retries and restart. No pin, quarantine, deletion or IOC change for A1. B1 commits once. Withdraw the new file after the first conflict. Reopen the ledger before, at and after the retry deadline. Neither a clean observation nor expiry may release the hold. Resume with the original ID and rank only after the operator verifies ownership and records the result. |
| B-04 | .1, .4, .5 | Restart after copy before pin, after quarantine, after report, after TERMINAL / REJECTED and after a valid commit before acknowledgement. Recover each step once. Allow a distinct corrected delivery. For .5 compare the [receipt recovery cases](../verification/smb-import-queue-review.md#receipt). Assert one receipt per committed delivery and no repeated observation, provenance update, TTL renewal or revision change. |
| B-05 | .5–.7 | Race replay and retention. With retained input missing, verify no child reservation, retry or delay to the next eligible delivery. Valid replay has a new linked ID and leaves the original intact during copying. Check both status consumers under [SD-CSV-04 B-03](SD-CSV-04.md#acceptance). Reject unauthorized replay, altered bytes or a source mismatch before registration. Change the contract and check current rules, original provenance and recovery after restart. Race cleanup before and after admission. Compare zero and positive count limits for both outcome groups. Check selection and actual disposition separately. Verify no early deletion under count pressure or while replay depends on the input. After expiry and release verify exact cleanup and both audit outcomes. |
| B-06 | .1, .6, .8 | Lose, reorder, duplicate and misroute events. Periodic recovery selects the right source. Wrong bindings have no effect. A busy source cannot starve B. Continuously replenish a higher-priority A while B has ready work. Observe completed deliveries from B before A drains. Reverse priorities and repeat. Check FIFO in each source, including recovery after a source-local failure. |
| B-07 | .5, .8 | For first insert and update, reverse completion with fixed inputs. Set opposite precedence on two replaceable fields. An older high-priority source wins the priority-first field and a newer lower-priority source wins the time-first field. Swap the settings and verify the winners swap. Test both secondary criteria and prohibited replacement. At equal priority and time verify no conflict for identical values. Run the [first-insert case](../verification/smb-import-queue-review.md#first-insert) in both orders, with retry, restart and a silent third source. Verify identical membership, the value and origin from `feed-a` and a conflict diagnostic. For updates verify the stored value and origin survive by default, a field override affects only its field and diagnostics omit both values. Separate detection, registration and completion in time. Run the [supplier time cases](../verification/smb-import-queue-review.md#supplier-time). Verify the chosen time and origin across retry and restart, diagnostics and notification of significant anomalies. Check value, origin, validity and receipts against the approved policy. Hold the whole delivery if no rule resolves a conflict. Run the [historical replay case](../verification/smb-import-queue-review.md#historical-replay) with both time sources and verify the deadline stays unchanged. Verify [refusal and recovery without original timestamps](../verification/smb-import-queue-review.md#missing-time). Compare [replay and a new source delivery after expiry](../verification/smb-import-queue-review.md#expired-replay). |
| B-08 | .1, .5, .8 | Cut over a mixed backlog with retries and committed receipts. Restart and exercise rollback. Preserve source order and rank, exclude old writers and prevent reapplication. |
| C-01 | .2, .4, .7 | On each supported test server use distinct producer and service accounts. Verify producer handoff and service claim without replacement, exact cleanup and denial of producer listing, reads, creation, rename and deletion in the private namespace. Record both results separately. Verify allowed and denied replay by role and correlate cleanup with audit records without disclosing input. |
| C-02 | .1–.6 | Repeat B-01–03 on the packaged daemon. Measure head age, alarm delivery and progress after recovery. Record archive digest, JDK, SMBJ, server, profile and cleanup. Measure time to receipt by operations. Test restart at and beyond T, loss of the status channel and all three immediate cases without waiting for T. Repeat B-06 under contention. Record per-source waiting time, completed deliveries and shared resource use. Distinguish a source-local failure from a shared outage. |

<a id="release"></a>
## 7. Release and CI decisions

Proposed after adoption. For affected PRs and candidates the import owner checks fresh `make verify` reports including Surefire, Failsafe and SpotBugs. Require passing applicable A/B assertions and separate C evidence for target claims. Missing, stale, skipped or cancelled mandatory proof stops the claim. Confirmed MUST violations block approval. Apply the [gate rules](../../conventions/security-engineering-convention.md#gates). SEC-GOV-3 remains manual. No queue-specific CI enforcement is claimed.

<a id="history"></a>
## 8. Review triggers and decisions

2026-12-12 · Draft 1 updated for [ADR 0052](../../ADR/0052-source-scoped-import-queues.md). Per-field precedence selected. First-insert and update tie rules agreed. Candidate grouping, migration and SI-3 approval remain open.

2026-12-13 · The project owner agreed to [SD-SMB-02.2](../verification/smb-import-queue-review.md#ownership) (MUST · Critical). A conflicting claim could apply another delivery under the wrong authority. Operator reconciliation is mandatory. The card remains a draft. Implementation and verification are deferred. Residual RISK-SMB-09 remains High and unaccepted.

2026-12-13 · The project owner agreed to [SD-SMB-02.5](../verification/smb-import-queue-review.md#receipt) (MUST · Critical). Recovery preserves the delivery ID. An authorized replay creates a new linked delivery. The card remains a draft. Implementation changes and end-to-end verification are deferred. Residual RISK-SMB-11 remains High and unaccepted.

2026-12-13 · The project owner agreed to [SD-SMB-02.4](../verification/smb-import-queue-review.md#rejection) (MUST · High) for local and SMB managed CSV import. A proven refusal before pinning requires both the original and the report to survive a restart before the queue can advance. The card remains a draft. Implementation, verification and risk decisions remain open.

2026-12-13 · The project owner agreed to [SD-SMB-02.6 notifications](../verification/smb-import-queue-review.md#escalation) as MUST · High. Select the mechanism, timing values and monitoring interval during implementation. The card remains a draft. Verification and risk decisions remain open.

2026-12-13 · The owner agreed to [SD-SMB-02.1 and scheduling under SD-SMB-02.6](../verification/smb-import-queue-review.md#scheduling) as MUST · High. The card remains a draft. Architecture, implementation, verification and risk decisions remain open.

2026-12-13 · The owner agreed to [SD-SMB-02.3](../verification/smb-import-queue-review.md#classification) as MUST · High. Retry strategy and limits remain for implementation. Verification and risk decisions remain open.

2026-12-13 · The owner agreed to [SD-SMB-02.7](../verification/smb-import-queue-review.md#replay) as MUST · High. Retention periods, access controls and protection mechanisms remain for implementation. Risk decisions and qualification remain open.

2026-12-13 · The owner supported [preserving observation time on replay](../verification/smb-import-queue-review.md#historical-replay) under SD-SMB-02.8. The first-insert candidate set and time validation rules remain open.

2026-12-13 · The owner agreed to [reproducible first-insert results without waiting for all sources](../verification/smb-import-queue-review.md#first-insert) under .8. Architecture will define membership rules, latency limits and late arrivals.

2026-12-13 · The owner agreed to the [supplier time rules](#supplier-time) under .8. Configure trust, tolerances, severity criteria and notification delivery during implementation.

2026-12-13 · The owner agreed to [refusal of canonical replay without reliable time evidence](#missing-time) under .8.

2026-12-13 · The owner agreed to [separate archive replay from fresh confirmation after expiry](#expired-replay). Qualification remains open.

2026-12-13 · [Current review](../verification/smb-import-queue-review.md#current-merge) covers the existing registration order. Source priority settings and defaults belong to future design. No default was selected.

2026-12-14 · [B-03](../verification/smb-import-queue-review.md#finding-13) refined after the local recovery check. The agreed .2 and .5 and pending risk decisions are unchanged.
