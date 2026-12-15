# Security review · managed CSV import queue

[Русская версия](../ru/verification/smb-import-queue-review.md) · [SD-SMB-02](../requirements/SD-SMB-02.md#scope) · [Convention](../../conventions/security-engineering-convention.md)

## 1. Impact

2026-12-12 · Automated retrospective for the managed import owner at `6c6906d85c1e2112a37db2cd86b654fe3b042a5c`. SI-2 for reviewing existing controls. Treat the proposed terminal outcome without snapshot as SI-3 because it changes the evidence required to release the queue. No independent review yet. Scope covers both configured adapters, daemon recovery and operator replay. Build, parser internals and deployment changes are outside this proposal.

<a id="risks"></a>
## 2–3. Assets and risks

[Objectives](../SECURITY-OBJECTIVES.md#queue) → [flow](../THREAT-MODEL.md#queue) → [STRIDE](../THREAT-REGISTER.md#queue) → [risk estimates](../RISK-REGISTER.md#queue) → [traceability](../TRACEABILITY-MATRIX.md#queue)

A queue-wide delay requires an unresolved minimum sequence and later work. Either a permanent input failure treated as temporary or uncertain ownership without resolution can sustain that delay. A source closed before registration cannot occupy this position. Starting from a changed IOC, verify the receipt, occurrence and rank independently. A registered observation alone permits no canonical mutation.

<a id="current-merge"></a>
### Current managed import · field updates under .8

2026-12-13 · SI-2 · `440b1d51` · Repository configuration and local JDBC tests. Managed import is disabled in both the application defaults and the installation template. The following applies when an operator enables it with a validated catalog.

- The global FIFO orders CSV deliveries. For fields marked `latest-registered`, documents and imports share an admission order. The template permits replacement of a nonempty `ioc_aggregate.name` under `replace-non-null`. [Source authority and merge rules](../requirements/SD-CSV-03.md#requirements) still limit the update.
- JdbcCanonicalImportWriter (668–710) evaluates the merge rule. JdbcOrderedFieldStore (114–131) applies LatestRegisteredValuePolicy. FieldValueOrigin compares admission order, then position within the observation. A late completion cannot displace a higher-ranked value. A later registration can carry older content. The rank establishes processing precedence only.
- Ran `make test-one MODULE=adapters/adapter-store-jdbc TEST=JdbcCanonicalImportWriterContractIT`. All 39 cases passed, none skipped. The reverse-completion case checks the winning value and stored rank on `masks.source`. Other cases cover empty values, rejection across branches and recovery from a commit receipt. This run did not exercise the installed catalog, live SMB or operator replay through delivery.

The priority and supplier time comparisons in B-07 belong to the proposed [ADR 0052](../../ADR/0052-source-scoped-import-queues.md) transition. Choosing defaults is deferred to that work. The current review covers authority, data integrity, recovery and availability under the global queue.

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

<a id="classification"></a>
### Agreed failure classification under .3 · MUST · High

2026-12-13 · The owner agreed to [four outcomes](../requirements/SD-SMB-02.md#classification). A temporary transport failure can leave ownership uncertain. Reconcile first. If ownership or commit evidence conflicts, retain the hold for operator review under [.2](#ownership) or [.5](#receipt). A retry deadline or alarm cannot release it. If quarantine or reporting lacks confirmation, [.4](#rejection) still applies even when the immediate cause is lack of space.

Before closing FIND-SMB-03, verify A-02, A-03 and B-02 on both source types. Compare repeated failures with identical attempt counts and different evidence. Record the classification, next permitted action and unchanged delivery identity. The current global queue tests provide only partial evidence.

<a id="rejection"></a>
### Agreed early rejection rule for .4 · MUST · High

2026-12-13 · The project owner [agreed to .4](../requirements/SD-SMB-02.md#history) for managed CSV import from both local and SMB sources. This rule covers a permanent rejection before pinning. Rejections after pinning retain their existing evidence requirements.

For a registered head A1, confirm ownership, a stable file and permanent rejection under the applicable policy, for example size M+1. Follow the [handoff conditions](smb-pilot-review.md#handoff). Preserve the original in protected quarantine without overwriting another file. Store a separate durable report under the same delivery ID with source, position, reason, limit, observed size, quarantine reference and explicit absence of a snapshot. Omit the snapshot digest. Do not copy oversized input to compute it.

Verify both effects before recording TERMINAL / REJECTED. Only that durable transition releases A2. After interruption reconcile by ID and finish only missing steps. If space or confirmation is missing, retain A1 and alert operations. Apply .2 on conflicting ownership. A transient outage alone cannot justify rejection. No canonical effects are allowed. B1 may proceed independently under the target design.

Verify A-02, B-01 and B-04 across local and SMB sources, including a restart after each effect and after the terminal transition. Check one original, one report, no new registration of A1 and separate admission of a corrected delivery. FIND-SMB-03 and FIND-SMB-04 remain open.

<a id="replay"></a>
### Agreed replay and cleanup conditions under .7 · MUST · High

2026-12-13 · The owner agreed to [replay under the current policy](../requirements/SD-SMB-02.md#replay). A replay request cannot rely on the original authorization or a terminal report alone. If the required bytes cannot be verified, refuse before registration. A corrected file enters as a new delivery. See [historical replay under .8](#historical-replay).

At `e50850e8`, DataframeImportReplayService checks terminal state. DataframeImportAdmissionService reserves the claim before materializing the retained bytes. FIND-SMB-04 remains open. Verify both orders of replay and cleanup in B-05, including restart. Existing tests for source isolation and cleanup order do not establish this guarantee.

<a id="supplier-time"></a>
### Supplier observation time · .8

2026-12-13 · The owner agreed to the [time selection rules](../requirements/SD-SMB-02.md#supplier-time). An erroneous or fabricated future timestamp could prevent later observations from replacing a field that favors freshness. The registration fallback limits this effect but cannot prove when the supplier actually observed the IOC.

**B-07 · proposed local and SMB checks.** Use equal source priorities and a field that favors freshness. Separate detection, durable registration and completion in time.

| Input | Expected comparison time and evidence |
| --- | --- |
| Authorized source, valid historical timestamp | Preserve the original instant. Equivalent offsets yield the same instant. Age alone causes no rejection. |
| Missing timestamp, unauthorized source, malformed timestamp or invalid time zone | Use the original registration time in each case. Record the reason for the choice. |
| Future timestamp just below, at and just above the tolerance | Verify the configured boundary. Above the limit use the original registration time. A later valid observation newer than that registration wins. Verify the diagnostic and an operations notification for a significant anomaly. |
| Retry or restart after the clock catches up | Keep the original choice and origin even if the rejected timestamp would now pass. |

Keep service time and the accepted mutation fixed while varying the supplier timestamp. Verify the same lifecycle deadline and no bypass of a service clock refusal. At `e50850e8`, JdbcCanonicalImportWriter (188, 223–225) checks clock availability and obtains the validity decision from the service time window. Supplier validation and alerts remain unverified. See the [registration time gap](#historical-replay).

<a id="historical-replay"></a>
### Observation time on historical replay · .8

2026-12-13 · The owner supported preserving the original observation under the [time selection rule in ADR 0052](../../ADR/0052-source-scoped-import-queues.md#observation-time). Apply the current policy under .7. Use the validated observation time from a trusted source or the first durable registration of the original delivery. Preserve the time origin across successive replays. The new delivery ID and replay time identify the operator action for audit. A fresh confirmation from the producer enters as a new delivery.

**B-07 · proposed check for local and SMB import.** At equal source priority, compare a field that favors the latest observation. The original observation at 09:00 was registered at 09:05. A newer observation at 10:00 set the current value. Replay the first input at 11:00 while the IOC is active. Verify comparison at 09:00 with a valid trusted timestamp and at 09:05 without one. In both runs the 10:00 value, its origin and the existing deadline survive. Verify the replay link and audit time after restart. A technical retry of that replay uses the same receipt under .5.

**Implementation gap at `e50850e8`.** DataframeImportReplayService (41–44) supplies a new ID and current time. JdbcImportDeliveryLedger (135–146) takes `created_at_ms` from detection. This does not establish the original registration time. JdbcCanonicalImportWriter (730–732) can request renewal on public changes or ordered values even with `renew-unchanged: false`. B-07 remains unverified.

<a id="expired-replay"></a>
### Expired IOCs and downstream delivery · .8

2026-12-13 · The owner agreed to the [delivery boundary after expiry](../requirements/SD-SMB-02.md#expired-replay). SI-3 covers the path from managed import to recipients. [ADR 0024](../../ADR/0024-managed-dataframe-import.md) gives operator replay a linked delivery ID. At `440b1d51`, DataframeImportReplayService (34–46) creates that link. JdbcCanonicalImportWriter matches active rows (501–550) and can insert a new lifecycle when no active row matches (978–993). A new ID or an absent active match alone cannot establish fresh confirmation. Import and storage must preserve that distinction through recovery. Export and publication must enforce eligibility at the recipient boundary.

**B-07 · proposed local and SMB checks.** Use a controlled clock, a retained file with reliable original times and an authorized test destination.

1. Replay at the exact deadline and again after expiry. Include a second eligible row. Verify the exclusion report, processing of the other row and no new active lifecycle for the expired observation. Trigger an export with unrelated eligible data and inspect its contents and publication to both enrichment and blocking destinations. Absence of an export alone is insufficient.
2. Restart and reconcile. Verify the archive still causes no delivery. Then admit identical bytes as a fresh source confirmation. Check the new lifecycle and revision, including [byte-identical export under ADR 0022](../../ADR/0022-revision-significant-identical-export.md). Repeat the archive replay and verify it neither suppresses the new lifecycle nor extends its deadline.
3. Recover a committed operation from its receipt. Check for duplicate effects. Keep earlier slices and recipient withdrawal outside the claim about new deliveries.

The [local post-expiry comparison](csv-04-review.md#expiry) failed the operator exclusion. The exact boundary, mixed input, downstream checks, independent review and risk disposition remain open.

<a id="missing-time"></a>
### Missing original timestamps · .8

2026-12-13 · The owner agreed to [refuse canonical replay](../requirements/SD-SMB-02.md#missing-time) when neither original timestamp is reliable. A verified file establishes the input bytes. Its integrity alone cannot establish when the IOC was observed.

**B-07 · proposed local and SMB checks, including migration.**

1. Request authorized replay of an intact retained file from source A. Omit the supplier timestamp or supply an invalid one. Leave only a detection time in `created_at_ms`. Verify that neither the initial request nor a restart creates a canonical row, changes a value, origin or deadline, or issues a new commit receipt.
2. Check the audit reason and operator notification without input contents. Verify authorized analysis during retention, normal cleanup under B-05 and independent progress of a ready delivery from source B.
3. In separate runs restore verifiable evidence of either original timestamp and repeat admission under .7 and .8. Verify that recovery of time evidence cannot override revoked permission or missing bytes. Separately admit a fresh delivery from the supplier under its own ID.

The current replay path checks terminal state and reserves a claim (DataframeImportReplayService 34–46, DataframeImportAdmissionService 109–116 at `e50850e8`). Those checks do not establish original time evidence. Qualification remains open.

<a id="first-insert"></a>
### First-insert conflicts · .8

2026-12-13 · The owner agreed to reproducible candidate membership and results for each IOC field. Apply the [update rule in ADR 0052](../../ADR/0052-source-scoped-import-queues.md#exact-ties) only if the field had an established value before these observations. Treating the first worker's write as such a value would let worker speed decide the conflict.

**B-07 · proposed local and SMB checks.** Start with no record for `192.0.2.10`. Admit `feed-a` and `feed-b` to the same comparison under a fixed policy. Both may set `description` at priority 10 and observation time 10:00. Their values differ. Keep a third configured source silent.

1. Complete `feed-b` first, then reverse the order in a fresh run. Repeat with a technical retry and a restart between completions. Verify that both delivery IDs participate exactly once in each comparison and that processing completes while the third source remains silent.
2. Expect the value and origin from `feed-a` in every run. Report the conflict without field contents. As a control, repeat with an equally ranked value established before both observations. The default update rule preserves that value and origin.
3. Before enabling overlapping sources, specify how membership is determined, how long processing may wait and how late arrivals are treated. Test observations on both sides of that boundary across restart. The current global FIFO tests do not qualify this behavior.

<a id="scheduling"></a>
### Agreed source progress rules for .1 and .6 · MUST · High

2026-12-13 · The owner agreed to FIFO within each logical source and independent progress across ready sources. When A is held, A2 waits behind A1. B1 can complete if its dependencies remain available. A shared database outage can affect both sources. Separate queues do not remove that dependency.

Under sustained load a higher priority may grant more capacity, but a continuously ready source must still make progress. Scheduling priority cannot change field merge precedence or bypass admission checks. Decide the algorithm, priority settings, resource allocation and measurable progress bounds during architecture design. T governs notification only.

The current global queue cannot demonstrate this guarantee. For [B-02, B-03, B-06 and C-02](../requirements/SD-SMB-02.md#acceptance) compare actual completions and waiting times against the agreed load profile. A scheduling attempt alone is insufficient. Reassess RISK-SMB-08 and RISK-SMB-20 after verification.

<a id="escalation"></a>
### Agreed notification rule for .6 · MUST · High

2026-12-13 · The project owner agreed to [prompt notification](../requirements/SD-SMB-02.md#failure) with a shared default T and per-source overrides. T is an upper bound on receipt. Earlier delivery is preferred. The mechanism remains open until implementation.

Track the oldest unresolved failure or capacity deferral for each source head, including deferrals without an exception. Preserve that start across retries and restart. Reset only on confirmed resolution. The retry delay controls the next attempt. T bounds the time until operations receives an alarm for a continuing delay, including detection, monitoring and delivery. A restart at or past T requires immediate escalation. Neither deadline authorizes skipping, rejection or loss of the original.

Signal ownership conflicts (.2), incomplete quarantine or reporting (.4) and contradictory commit evidence (.5) immediately. Other eligible sources must still get a turn when resources permit. Expose safe source and delivery IDs, reason and age. Operations independently monitors daemon and status-channel loss. During implementation the service owner and operations set the default T, any overrides and the monitoring interval based on tolerated delay.

For A-03 and C-02, measure receipt of the alarm across a restart and an unavailable status channel. Check resolution before T, a persistent delay at T and immediate cases separately. B-05 covers status with and without a retry deadline. FIND-SMB-05 remains open.

<a id="current-findings"></a>
## 7–8. Code, evidence and open findings

[Implementation links](../requirements/SD-SMB-02.md#trace) · [Required observations](../requirements/SD-SMB-02.md#acceptance)

### Current implementation · 2026-12-13

SI-2 · `440b1d51` · Global managed CSV queue, local adapters and temporary service databases. Managed import is disabled by default. These results apply when it is enabled. The checks cover existing behavior. The proposed SI-3 transition, independent review and risk decisions remain open.

| Finding | Current evidence and scope | Acceptance decision |
| --- | --- | --- |
| [03](#finding-03) | Local admission and JDBC recovery preserved the deferred head while a second source had a pinned snapshot. Subsequent canonical processing still depends on the first delivery. | .3 and .4 cover classification and safe disposition. A-02 and B-01 remain open. No live SMB outage or impact on document ingestion was established. |
| [04](#finding-04) | Missing retained input prevented snapshot creation. The linked replay already occupied a queue position. The current report also requires a pinned snapshot. | .7 requires refusal before reservation. B-05 fails this condition. Verify B-04 separately for evidence preservation. No concurrent cleanup or file loss was observed. |
| [05](#finding-05) | Both status consumers share the reader affected by OPS-10. | [SD-CSV-04.3](../requirements/SD-CSV-04.md#requirements) owns correct reads. .6 covers timely notification. A failed query alone establishes neither a missed alert nor a failed commit. |
| [12](#finding-12) | The count limit is an independent selection rule. The template disables it. | A positive count can conflict with the minimum protection under .7. Separate candidate selection from actual purge in B-05. |

<a id="finding-03"></a>
**FIND-SMB-03 · High · THR-SMB-08 · .1, .3, .4, .6**

Confirmed control flow, conditional operational impact. `SmbManagedImportSourceLifecycle` 152–175, 182–217 and 297–305 admit a stable candidate, rename and then check maximum size. `LocalManagedImportSourceLifecycle` 248–254 also checks the claimed file. `DataframeImportAdmissionService` 106–116, 148–173 and 200–212 defer claim exceptions with CLAIM_FAILED. `JdbcImportDeliveryLedger` 71–79 applies due time after selecting the minimum. `DataframeImportProcessingService` 132–144 waits in CLAIMING. Under unchanged evidence and limits a persistent failure can therefore delay unrelated CSV indefinitely. No live outage was reproduced. Import owner to define typed failure outcomes and verify A-02, B-01–03 before claiming progress.

<a id="finding-04"></a>
**FIND-SMB-04 · High · THR-SMB-11, THR-SMB-13 · .4, .5, .7**

Confirmed design dependency. `JdbcImportDeliveryLedger` 446–470 allows a pre-commit REJECTED outcome, but `DataframeImportProcessingService` 265–278 and 353–357 require a snapshot for the report. [LocalImportTerminalStore](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalImportTerminalStore.java) 88–107 and 121–128 retains and reads `source.csv`. `DataframeImportReplayService` 34–46 creates a linked reservation before materialization. A report-only outcome would break these assumptions. Local disposition in LocalManagedImportSourceLifecycle currently deletes the claimed file (228–234), unlike SMB quarantine. Import and storage owners must design recoverable local preservation, exact cleanup and replay eligibility together before introducing this outcome. Check B-04–05. The replay race remains hypothetical.

<a id="finding-12"></a>
**FIND-SMB-12 · High · THR-SMB-13 · .7**

2026-12-13 · Conditional design gap at `e50850e8`. [JdbcImportDeliveryLedger](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportDeliveryLedger.java) selects terminal cleanup candidates by age **or** count. A positive `max-count` can therefore select unexpired evidence. The [installation template](../../../packaging/templates/application.yml) sets zero for both managed import outcomes.

Isolated SQLite 3.45.1 check using the repository query and two synthetic SUCCEEDED records updated at 8000 and 9000 ms. With a cutoff of 5000 ms, count zero selected neither and count one selected the older record. Only candidate selection was exercised. No files were removed. Import and storage owners must reconcile the count policy with .7 and verify B-05 and C-01 before qualifying the profile.

<a id="finding-05"></a>
**FIND-SMB-05 · Medium · THR-SMB-12 · .6**

[OPS-10](../../KNOWN-ISSUES.md#ops-10) documents a status reader failure for a NULL deadline. This limits reliance on CLI and health. An actual missed alarm is unconfirmed. JDBC and operations owners must verify both deadline states and independent delivery of the alarm before relying on T.

<a id="current-evidence"></a>
### Component checks · 2026-12-13

At `440b1d51`, 98 selected tests passed with no skips on JDK 21.0.11. Surefire ran admission (9), processing (25), retention (3) and health (4). Failsafe ran JDBC delivery ledger (21), local lifecycle (11), terminal store (11) and simulated SMB lifecycle (14). The following additional checks used fixed clocks and fresh SQLite JDBC 3.54.1.0 databases migrated by the service. They are separate from the 98 tests.

- **Queue and replay.** Reopening the ledger and running admission recovery at the retry deadline preserved the original head and the second snapshot. An independent replay check used a synthetic terminal entry without a retained unit. It left a child in CLAIMING. Neither check ran a canonical writer or simulated concurrent cleanup.
- **Status.** ImportStatusCommand and DataframeImportHealthIndicator called the same DataframeImportStatusService in process. An empty queue returned success and UP. With a deferred head, the command showed 2 s and then 0 s at the deadline. Health was DEGRADED in both cases. With SNAPSHOT_PINNED and no deadline, both calls failed with `Bad value for type Long`. The ledger entry stayed unchanged. The packaged CLI, HTTP endpoint and alarm delivery remain unverified.
- **Retention.** With five rejected deliveries aged 6, 5, 4, 3 and 2 days and a 5-day age limit, count 0 selected only the 6-day entry. Count 2 selected the 6-, 5- and 4-day entries. The JDBC contract test `retentionSelectionUnionsMaximumAgeAndMaximumCountWithinOutcomeTarget` also expects this union. [Configuration](../../guides/configuration.md) defines maximum age and count. A configured maximum age alone cannot promise a minimum retention period when count selection is enabled. DataframeImportRetentionService processes the selected entries. The check stopped before cleanup.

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

<a id="residual"></a>
### S2 · Ownership and commit recovery

2026-12-14 · `440b1d51` · SI-2 · Optional managed import, current global FIFO. The packaged and classpath configurations disable it by default. Local checks used the actual admission service, JDBC ledger and filesystem store with local files or a simulated SMB share. Each pass reopened the service database and recreated admission and source components. These were controlled interruptions within one JVM.

<a id="finding-13"></a>
**FIND-SMB-13 · High · THR-SMB-09 · SD-SMB-02.2 · B-03 partially failed.** Both adapters stopped on conflicting ownership. While both objects remained, three due attempts left `CLAIMED`, no pin and no pin event. When the conflict ceased to be visible, recovery kept the delivery pending immediately before the retry deadline and pinned it at the deadline without the required operator decision. Both profiles retained the original bytes, ID and sequence. No substitution or canonical change was demonstrated.

`LocalManagedImportSourceLifecycle.claim` (192–210) and `SmbManagedImportSourceLifecycle.claim` (182–217) check current ownership. `DataframeImportAdmissionService` (125–172, 200–212) schedules claim failures for retry. The [agreed hold](#ownership) must survive changes in what a later check can see. Import owns the durable stop and authorized release. Adapters must distinguish conflict from unavailable evidence. Operations must demonstrate alarm receipt and reconciliation. Retest both source types under [B-03 and C-01–02](../requirements/SD-SMB-02.md#acceptance), including continued progress of an independent source.

**RISK-SMB-11 · B-04 partial evidence.** A separate two-database check compared an uninterrupted staged delivery with interruptions before and after canonical commit. Reopening both databases and retrying the same ID produced one `import_commit`, matching rows, provenance, validity deadlines, revisions and slot assignment for masks and hashes. Recovery after commit succeeded without the stage. An unavailable receipt store left `PROMOTING` pending. `JdbcCanonicalImportWriterContractIT` (782–817) also checked nine receipt mismatches. This supports the [commit rule](#receipt) for the tested cases. Reporting, quarantine, independent queues and migration still need joint evidence.

The 13 selected suites passed on JDK 21.0.11 with 50 Surefire and 102 Failsafe tests, none skipped. The [snapshot cases](smb-import-copy-review.md#residual) and the separate commit comparison were additional local exercises. See the [joint decision](smb-pilot-review.md#residual).

2026-12-14 · C1 confirms [the same conflict in CLAIMING](csv-01-review.md#local) and [blocking between two local sources](csv-01-review.md#queue). Both belong to the shared admission and processing path.

2026-12-14 · [C4](csv-04-review.md#replay) confirms registration before evidence availability under .7 and a deadline extension on active replay under .8. The local comparison covers part of B-07. The SMB path remains open.

2026-12-14 · [FIND-STATE-52](state-05-review.md#replay) confirms loss of retained input after replay registration at the ordinary age cutoff. Include concurrent cleanup and restart in [SD-SMB-02.7](../requirements/SD-SMB-02.md#replay).

<a id="decision"></a>
## 6 and 9. Decision

**Draft · hold implementation.** Agreement on .1–.7 leaves the independent SI-3 review and risk decisions open. A design approval today would fail under the [convention](../../conventions/security-engineering-convention.md#gates). The project owner must address residual High estimates 09 and 11. The maintainer must specify the report format and recoverable local quarantine procedure, obtain independent review or document its absence and mitigation, and agree T with operations. Resolve the [joint B-01 case](smb-import-copy-review.md#joint). No exceptions, merge or release authorization. No new runtime or CI control was deployed.
