# Security review · managed CSV import queue

[Русская версия](../ru/verification/smb-import-queue-review.md) · [SD-SMB-02](../requirements/SD-SMB-02.md#scope) · [Convention](../../conventions/security-engineering-convention.md)

## 1. Impact

2026-12-12 · Automated retrospective for the managed import owner at `6c6906d85c1e2112a37db2cd86b654fe3b042a5c`. SI-2 for reviewing existing controls. Treat the proposed terminal outcome without snapshot as SI-3 because it changes the evidence required to release the queue. No independent review yet. Scope covers both configured adapters, daemon recovery and operator replay. Build, parser internals and deployment changes are outside this proposal.

<a id="risks"></a>
## 2–3. Assets and risks

[Objectives](../SECURITY-OBJECTIVES.md#queue) → [flow](../THREAT-MODEL.md#queue) → [STRIDE](../THREAT-REGISTER.md#queue) → [risk estimates](../RISK-REGISTER.md#queue) → [traceability](../TRACEABILITY-MATRIX.md#queue)

A queue-wide delay requires an unresolved minimum sequence and later work. Either a permanent input failure treated as temporary or uncertain ownership without resolution can sustain that delay. A source closed before registration cannot occupy this position. Starting from a changed IOC, verify the receipt, occurrence and rank independently. A registered observation alone permits no canonical mutation.

<a id="design"></a>
## 4–6. Design alternatives

Current code and test evidence below cover the global queue only. Before enabling independent sources, storage and import owners must pass B-06–08 and revise the global selection contract. Keep its regression against overtaking within each source.

| Risk | Proposed choice and cost |
|---|---|
| 08, 10, 20 | [ADR 0052](../../ADR/0052-source-scoped-import-queues.md) replaces the original global FIFO proposal. Retry holds one source only. Cross-source merge rules and event reconciliation require SI-3 review. |
| 09, 11 | Under [.4](#rejection) retain one owned original in quarantine and a separate report without a snapshot digest. Filtering only at listing can hide an unchanged input indefinitely. Quarantine requires capacity and proof of ownership. |
| 12, 13 | Restrict detailed evidence, expose aggregate alarms and require corrected resubmission when replay bytes are absent. Review retention and report compatibility against ADR 0025 before implementation. |

<a id="ownership"></a>
### RISK-SMB-09 · agreed ownership rules for .2

2026-12-13 · Static review at `6899d35d` of [SD-SMB-02.2](../requirements/SD-SMB-02.md#requirements).
The project owner [agreed to .2](../requirements/SD-SMB-02.md#history) (MUST · Critical). The full design remains under review.
The configured source determines authority. CSV fields and filenames cannot
select another source. The fixed-path document rule in SD-SMB-01.9 does not
apply to managed CSV deliveries.

| Evidence after interruption | Required response on initial reconciliation |
|---|---|
| Only the original candidate remains and matches the reservation | Retry the same claim without replacement. |
| Only the expected private object remains and its identity matches | Resume under the same source, delivery ID and rank. Verify the snapshot before processing. |
| The server is unavailable or the rename result is unknown | Preserve the reservation. Retry observation with backoff and reconcile both locations before acting. |
| Both objects exist, an identity conflicts or a completed check accounts for neither object | Preserve all available evidence. Alert immediately, hold this source across restart and require operator reconciliation before resuming. No automatic quarantine, deletion, terminal rejection or promotion. |

Once a conflict is recorded, neither a later clean scan nor a retry timeout can release the hold. Only an operator may confirm ownership. Record the source and delivery
IDs, reason and reconciliation outcome without raw data or credentials. Allow an
independent source to progress under [ADR 0052](../../ADR/0052-source-scoped-import-queues.md)
when resources and its own isolation are confirmed.

**Current limits.** In `SmbManagedImportSourceLifecycle.claim` (182–217) a
collision stops the claim. The adapter compares size, modification time and
server file ID after rename. The local adapter checks an existing claimed
file for stability during copying. Its recovery branch skips the candidate
comparison performed before the initial move. Verify that link separately
in B-03. No substitution was demonstrated.

`DataframeImportAdmissionService` (145–173, 200–212) schedules CLAIM_FAILED
for claim exceptions. A distinct persistent hold, an immediate conflict alert
and independent progress are unverified. The current global FIFO can delay B1.
The service probe cannot prove producer denial. Operations must check both
identities separately under [ADR 0025](../../ADR/0025-managed-import-smb-service-namespace-and-terminal-retention.md).
[Checks B-02, B-03 and C-01](../requirements/SD-SMB-02.md#acceptance)
remain open. No target test or risk acceptance is recorded here.

<a id="receipt"></a>
### RISK-SMB-11 · agreed recovery rule for .5

2026-12-13 · [Implementation and tests](../requirements/SD-SMB-02.md#trace)
at `6899d35d`. The service ledger may still show PROMOTING when the
dataframe transaction has committed. `JdbcCanonicalImportWriter` (180–262,
1286–1328) stores mutations and `import_commit` in one transaction. It checks
for an existing receipt before loading the stage and again under writer
ownership. `DataframeImportPromotionService` (64–96) advances the service
ledger afterwards. The two databases can therefore temporarily disagree.

The project owner [agreed to .5](../requirements/SD-SMB-02.md#history) on 2026-12-13 (MUST · Critical). The unit of recovery is the registered delivery ID.

| Observation | Required response |
|---|---|
| PROMOTING, matching receipt | Recover the recorded result. Advance coordination and finish pending reporting and disposition. Never reapply mutations, renew validity again or increment the revision twice. |
| PROMOTING, consistent databases confirm no commit and no receipt | Retry the same delivery only with verified stage and contract evidence. Recheck the receipt under writer ownership. |
| Receipt store unavailable | Keep the delivery pending. Repeat the read after recovery. No new mutation or terminal outcome on uncertainty. |
| Conflicting identity or a committed state without its required receipt | Stop the affected delivery, preserve evidence and alert operations. Keep the source position. Prohibit reapplication. Require recorded operator reconciliation before continuing. Never infer success or reconstruct a new delivery automatically. |

Check the delivery ID, sequence, observation, source, snapshot digest and size,
contract identity, version and fingerprint, and sealed stage digest. A matching receipt allows recovery even if the stage is gone.
Only an explicitly authorized replay creates a new linked delivery ID. The early rejection path
under .4 has separate evidence requirements.

For B-04 inject failures before and after commit, interrupt finalization and
advance controlled time before retry. Compare receipt, rows, provenance,
deadlines, revisions and report with an uninterrupted run. Test unavailable,
missing and contradictory evidence separately. Verify the same invariants during cutover (B-08) and distinguish authorized replay (B-05). Residual High remains unaccepted.

<a id="rejection"></a>
### Agreed early rejection rule for .4 · MUST · High

2026-12-13 · The project owner [agreed to .4](../requirements/SD-SMB-02.md#history) for managed CSV import from both local and SMB sources. This rule covers a permanent rejection before pinning. Rejections after pinning retain their existing evidence requirements.

For a registered head A1, confirm ownership, a stable file and permanent rejection under the applicable policy, for example size M+1. Follow the [handoff conditions](smb-pilot-review.md#handoff). Preserve the original in protected quarantine without overwriting another file. Store a separate durable report under the same delivery ID with source, position, reason, limit, observed size, quarantine reference and explicit absence of a snapshot. Omit the snapshot digest. Do not copy oversized input to compute it.

Verify both effects before recording TERMINAL / REJECTED. Only that durable transition releases A2. After interruption reconcile by ID and finish only missing steps. If space or confirmation is missing, retain A1 and alert operations. Apply .2 on conflicting ownership. A transient outage alone cannot justify rejection. No canonical effects are allowed. B1 may proceed independently under the target design.

Verify A-02, B-01 and B-04 across local and SMB sources, including a restart after each effect and after the terminal transition. Check one original, one report, no new registration of A1 and separate admission of a corrected delivery. FIND-SMB-03 and FIND-SMB-04 remain open.

<a id="escalation"></a>
### Proposed escalation rule for .6 · MUST · High

Track the oldest unresolved failure or capacity deferral for each source head, including deferrals without an exception. Preserve that start across retries and restart. Reset only on confirmed resolution. The retry delay controls the next attempt. T bounds the time until operations receives an alarm for a continuing delay, including detection, monitoring and delivery. A restart past T requires immediate escalation. Neither deadline authorizes skipping, rejection or loss of the original.

Signal ownership conflicts (.2), incomplete quarantine or reporting (.4) and contradictory commit evidence (.5) immediately. Other eligible sources must still get a turn when resources permit. Expose safe source and delivery IDs, reason and age. Operations independently monitors daemon and status-channel loss. The service owner and operations must set T and the monitoring interval against tolerated delay before approval.

For A-03 and C-02, measure receipt of the alarm across a restart and an unavailable status channel. Check resolution before T, a persistent delay at T and immediate cases separately. B-05 covers status with and without a retry deadline. FIND-SMB-05 remains open.

## 7–8. Code, evidence and open findings

[Implementation links](../requirements/SD-SMB-02.md#trace) · [Required observations](../requirements/SD-SMB-02.md#acceptance)

**FIND-SMB-03 · High · THR-SMB-08 · .1, .3, .4, .6**

Confirmed control flow, conditional operational impact. `SmbManagedImportSourceLifecycle` 152–175, 182–217 and 297–305 admit a stable candidate, rename and then check maximum size. `LocalManagedImportSourceLifecycle` 248–254 also checks the claimed file. `DataframeImportAdmissionService` 106–116, 148–173 and 200–212 defer claim exceptions with CLAIM_FAILED. `JdbcImportDeliveryLedger` 71–79 applies due time after selecting the minimum. `DataframeImportProcessingService` 132–144 waits in CLAIMING. Under unchanged evidence and limits a persistent failure can therefore delay unrelated CSV indefinitely. No live outage was reproduced. Import owner to define typed failure outcomes and verify A-02, B-01–03 before claiming progress.

**FIND-SMB-04 · High · THR-SMB-11, THR-SMB-13 · .4, .5, .7**

Confirmed design dependency. `JdbcImportDeliveryLedger` 446–470 allows a pre-commit REJECTED outcome, but `DataframeImportProcessingService` 265–278 and 353–357 require a snapshot for the report. [LocalImportTerminalStore](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalImportTerminalStore.java) 88–107 and 121–128 retains and reads `source.csv`. `DataframeImportReplayService` 34–46 creates a linked reservation before materialization. A report-only outcome would break these assumptions. Local disposition in LocalManagedImportSourceLifecycle currently deletes the claimed file (228–234), unlike SMB quarantine. Import and storage owners must design recoverable local preservation, exact cleanup and replay eligibility together before introducing this outcome. Check B-04–05. The replay race remains hypothetical.

**FIND-SMB-05 · Medium · THR-SMB-12 · .6**

[OPS-10](../../KNOWN-ISSUES.md#ops-10) documents a status reader failure for a NULL deadline. This limits reliance on CLI and health. An actual missed alarm is unconfirmed. JDBC and operations owners must verify both deadline states and independent delivery of the alarm before relying on T.

<a id="local"></a>
### Local evidence

2026-12-12 · `make verify` passed on JDK 21.0.11 with SpotBugs 4.10.3.0. Surefire and Failsafe XML recorded 2,978 executions without failures and eight skips. The working tree contained documentation edits. This run covers unchanged product code. It does not qualify a release candidate.

| Cases | Observed coverage and limit |
|---|---|
| A-01–03, B-02 | Admission (9) and JDBC ledger (21) cover active reuse, deferred minimum, due recovery and stale transitions. Health (4) checks bounded retry facts. No evidence of T across restart. |
| B-01–04 | SMB lifecycle (14), local lifecycle (11) and snapshot store (3) cover ownership, interrupted copy and cleanup in isolation. Processing (25) and JDBC writer (39) include commit recovery. No combined two-source proof of early rejection. |
| B-05, C-01–02 | Retention (3) alone cannot establish replay safety. External SMB import (3) and hardening (1) skipped. OPS-8 remains open. Target permissions, cleanup and elapsed times unverified. |

### Targeted verification · 2026-12-13

Isolated checkout of `6899d35d123e82f0070a4fb87016cdf3dd77afcb`, Maven offline,
`make test-one` per class, JDK 21.0.11 in the Failsafe reports. All 64 tests
passed with no skips. This run covers the existing implementation only.

| Class | Passed | Evidence and limits |
|---|---|---|
| SmbManagedImportSourceLifecycleIT | 14 | A collision stops the claim before download. The SMB test double cannot verify deployed permissions. |
| LocalManagedImportSourceLifecycleIT | 11 | A claimed destination survives a conflict. Operator release of a persistent hold remains unverified. |
| JdbcCanonicalImportWriterContractIT | 39 | An injected failure after commit leaves PROMOTING. Recovery advances the ledger with one IOC row and one receipt. Other cases check identity mismatches and replay without the stage. |

The combined B-03 and B-04 scenarios for independent queues, C-01 and C-02
remain open. No live server or release candidate was qualified.

<a id="decision"></a>
## 6 and 9. Decision

**Draft · hold implementation.** Agreement on .2, .4 and .5 leaves the independent SI-3 review and risk decisions open. A design approval today would fail under the [convention](../../conventions/security-engineering-convention.md#gates). The project owner must address residual High estimates 09 and 11. The maintainer must specify the report format and recoverable local quarantine procedure, obtain independent review or document its absence and mitigation, and agree T with operations. Resolve the [joint B-01 case](smb-import-copy-review.md#joint). No exceptions, merge or release authorization. No new runtime or CI control was deployed.
