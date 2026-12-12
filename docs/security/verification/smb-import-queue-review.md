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

| Risk | Proposed choice and cost |
|---|---|
| 08, 10 | Keep global FIFO. Per-source bypass changes merge semantics. Rejecting after N attempts would discard legitimate work during outages. Classify by evidence and escalate unresolved holds. |
| 09, 11 | Prefer a single owned quarantine object plus a report without a fabricated digest. Filtering only at listing can hide an unchanged input indefinitely. Quarantine requires capacity and proof of ownership. |
| 12, 13 | Restrict detailed evidence, expose aggregate alarms and require corrected resubmission when replay bytes are absent. Review retention and report compatibility against ADR 0025 before implementation. |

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

<a id="decision"></a>
## 6 and 9. Decision

**Draft · hold implementation.** A design approval today would fail under the [convention](../../conventions/security-engineering-convention.md#gates). The project owner must address residual High estimates 09 and 11. The maintainer must resolve early evidence and local quarantine semantics, obtain independent review or document its absence and mitigation, and agree T with operations. Resolve the [joint B-01 case](smb-import-copy-review.md#joint). No exceptions, merge or release authorization. No new runtime or CI control was deployed.
