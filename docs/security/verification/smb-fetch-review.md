# Security review · SMB document intake

[Русская версия](../ru/verification/smb-fetch-review.md) · [Procedure](../../conventions/security-engineering-convention.md) · [SD-SMB-01, revision 1](../requirements/SD-SMB-01.md)

## 1. Impact and scope

Retrospective on 2026-12-12 by the automated reviewer for the document
intake owner. Use the [card's baseline and profile](../requirements/SD-SMB-01.md#scope)
at `9ad34e580b199a54dd3ed4e3b7212421e366dd6f`. Fetch is enabled with installation defaults. **SI-2** for evaluating
resource limits and rejection on an existing path with unchanged trust.
Reopen as SI-3 if the authority to publish or commit changes. This review
covers steps 1–9 for that guarantee only. No product change is proposed.

Follow the producer's share (B2) through CLI and daemon fetch, private
staging and the inbox (B1). Trace a canonical renewal back through daemon
admission to the complete file. Fetch alone has no authority to renew.
Configuration (B5) sets limits. Host storage and permissions (B6) determine
whether isolation and atomic publication hold. An operator must check
these on the actual volumes. Managed CSV uses a different admission path.
[Channel protection and other B2 scenarios](../THREAT-REGISTER.md#b2)
remain relevant outside this review.

<a id="risks"></a>
## 2–3. Objectives and risks

Follow the [intake objectives](../SECURITY-OBJECTIVES.md) to the [B2 scenarios](../THREAT-REGISTER.md#b2)
and [provisional risk estimates](../RISK-REGISTER.md). The single-writer
assumption requires a separate [OPS-12](../../KNOWN-ISSUES.md#ops-12) decision.

[Traceability matrix](../TRACEABILITY-MATRIX.md)

<a id="design"></a>
## 4–6. Design review

| Source | [Clauses](../requirements/SD-SMB-01.md#requirements) | Design choice and limitation | [Cases](../requirements/SD-SMB-01.md#acceptance) |
|---|---|---|---|
| RISK-SMB-01 | .1–.3, .6, .7 | A listing cannot bound actual bytes. One application budget across SMB retries may reject a legitimate repeat but limits work. Per-request timeouts alone cannot bound a series of requests. Reserve capacity across endpoints. | A-01–09, B-01–04, B-06–07, C-01–02 |
| RISK-SMB-02 | .1, .4–.7 | A visible destination plus cleanup permits observation before deletion. Private staging and atomic move require compatible storage. After the move, reconcile from durable state. | A-01–06, A-10, B-01–02, B-04–05, B-07 |

Use the [ownership split](../requirements/SD-SMB-01.md#owners) and [failure table](../requirements/SD-SMB-01.md#failure).
Network filtering and share permissions restrict access. Neither bounds bytes
from an allowed producer. Process-local serialization cannot protect against
another process. No new library API, dependency or ADR is needed to describe
the current decision.

The maintainer [accepted revision 1](../requirements/SD-SMB-01.md#history) under the original
procedure. These risk estimates are new. No new design approval is recorded.

<a id="decision"></a>
## 7–9. Evidence and recommendation

[Flow and authority](../THREAT-MODEL.md#fetch-flow) · [STRIDE](../THREAT-REGISTER.md#fetch-stride) · [Code and test links](../requirements/SD-SMB-01.md#trace)

Local `make verify` on 2026-12-12 at the stated revision passed on JDK 21.0.11,
including SpotBugs. Surefire and Failsafe XML recorded 2,978 executions without
failures and eight skips. Seven SMB skips covered encryption (1), notifications
(2) and managed import (4). One JDBC load case was skipped. C-01 and C-02
remain planned target exercises. SEC-GOV-3 review is manual. Actual permissions,
quotas and server behavior require deployment evidence.

### Decision points

1. Before move, compare coordination state with inbox visibility, admission
   and SQLite. Follow with another eligible key after resources recover.
2. After move, identify possible readers. For missing status, check both a
   file still in the inbox and one already consumed.
3. Operations records writers (including independent CLI processes), volume
   topology, quotas and permissions without secrets. The data owner establishes
   downstream renewal effects. Unknown deployment properties remain open.

### Evidence by clause

In this revision `SyncConfig.java` lines 193–215 supplies the readiness check,
limits and reservation. `SmbjShareClientFactory.java` lines 29 and 63–89
authenticate and check required encryption before share access.
`RemoteFetchService.java` lines 108–192 order admission, copy, move and status.
`DownloadBudget.java` lines 74–86 account before writing. Workspace reservation
starts at `JdbcDocumentPreparationWorkspaceFactory.java` line 358.
`DocumentPromotionCoordinator.java` lines 255–280 consult commit evidence
and promote prepared or reopened work. Use these locations with the pinned revision.

| Clauses and cases | Evidence from the reviewed assertions | What remains to establish |
|---|---|---|
| .1, .4 · A-01–05 | DownloadBudgetTest checks exact allowance and refusal before writing excess. RemoteFetchServiceTest checks listed oversize, length mismatch, status and empty directories. | Compare B−1, B and B+1 under the same profile through both entry points. Observe lease release. |
| .1, .2 · A-06 | RemoteFetchServiceTest lines 202–211 uses exactly 5 + 4 under 8 and asserts RETRY_BYTES with five bytes retained. Lines 161–183 cover two attempts, empty inbox, cleanup and later success with a fake ledger. | Combine the exact fixture and publication assertions. Exercise actual retry waits in B-02. |
| .2 · A-07–08 | Controlled interruption and elapsed-time checks cover both deadlines. A zero read leaves the byte allowance intact. | Check repeated zero reads through cancellation and absence of publication. Measure return on the target. |
| .3, .4, .6 · A-09–10 | Service tests cover capacity deferral and pre-move failure. Workspace tests check shared accounting, usable space, lease release and orphan cleanup. | Correlate ledger, private files and reservations for the same failed operation. |
| .1–.7 · B-01–02, B-05, B-07 | [NativeDeliveryLifecycleIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/NativeDeliveryLifecycleIT.java) lines 96–149 uses a mock copy and explicit extraction into real storage. | Intake and storage owners must follow a rejection through daemon admission and SQLite, then a valid input. Compare ID, deadline and revision with time controlled. Repeat with overrides and distinguish CLI delivery from daemon processing. |
| .3, .4, .6, .7 · B-03–04, B-06 | RemoteFetchSourceIsolationIT covers distinct source names and restart. Workspace tests preserve active leases during orphan recovery. | Combine pressure, recovery and parallel owners across both volume layouts. |
| .2, .6, .7 · C-01–02 | Local doubles exercise interruption and session handling. | Transport owner measures cancellation, return, handle release, reuse and cleanup on a supported share with the identified archive. |

### Findings and disposition

- **OPS-12 · High impact, confirmed design limitation.** `RemoteFetchService.java` lines 152–159 and 214 onward. A competing writer can invalidate the ownership assumption. Require coordinated writers for this profile. [Closure criteria](../../../docs/KNOWN-ISSUES.md#ops-12) include exclusive publication and recovery tests. Distinct names and atomic visibility alone cannot establish exclusivity.
- **FIND-SMB-01 · Confirmed evidence gap, implementation severity undetermined.** C-01–02 block a target cancellation claim. The transport owner must record actual cleanup before promising a maximum delay.
- **FIND-SMB-02 · Confirmed evidence gap for .5 and .7.** An empty inbox can also mean consumption. Intake and storage owners must establish B-01 and B-05 via independent admission and database observations. This blocks an end-to-end claim.
- **Recovery review.** After a successful move and before durable FETCHED, reconcile the original key, landed file, run and receipts. Check both file present and already consumed. Record repeat observation and any deadline change separately from rejection. This belongs to the [delivery protocol](../../dev/sync.md).

**Recommendation.** Keep revision 1. Its rejection guarantee ends at publication.
Exclusive naming, post-publication replay and provenance require distinct decisions.
Reopen the card if the supported profile permits independent writers or changes
the publication boundary. For a new design decision under the convention,
resolve the High residual estimate with the project owner. An outstanding
unapproved High residual blocks approval. Full verification is **NOT VERIFIED**.
No new exception, merge or release decision is recorded.
