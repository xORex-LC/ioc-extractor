# Security review · SMB document intake

[Русская версия](../ru/verification/smb-fetch-review.md) · [Procedure](../../conventions/security-engineering-convention.md) · [SD-SMB-01, revision 1](../requirements/SD-SMB-01.md)

## 1. Impact and scope

Retrospective on 2026-12-12 by the automated reviewer for the document
intake owner. Use the [card's baseline and profile](../requirements/SD-SMB-01.md#scope)
at `b98072e21c5c2200b6b5d1bf5df7367623f5340f`. Fetch is enabled with installation defaults. **SI-2** for evaluating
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

[Implementation and assertions](../requirements/SD-SMB-01.md#trace) show where to check the
design. Historical local `make verify` on 2026-12-12 used JDK 21 at the
baseline with unrelated working-tree edits. The suite reports showed 12
DownloadBudgetTest and 30 RemoteFetchServiceTest cases passing. These counts
describe the suites. No fresh candidate or live fetch qualification is included.

| Claim | What the review supports | Open evidence |
|---|---|---|
| A-06 · retry accounting | The component rejects a retry byte after consuming four of four. The service test uses a fake transport and ledger, observes RETRY_BYTES, empty staging and inbox, then delivery on a later cycle. | Neither result alone demonstrates the specified 5 + 4 under 8 case through publication. Intake owner checks the exact boundary and B-02 during implementation. |
| B-05 · no renewal | The service test observes the inbox. | Intake and storage owners must compare ID, deadline and revision in SQLite before and after rejection with controlled time. |
| C-01 and C-02 · cancellation | Controlled interruption exercises the deadline trigger. | Transport owner measures actual return, handle release and reuse on the packaged target before a latency claim. |

**FIND-SMB-01** · Confirmed evidence gap for .2 and .6 at the SMB adapter.
Blocking for a target cancellation claim. Informational about implementation
severity because no defect was demonstrated. Close with the target results
above. No exception or owner acceptance is recorded here.

**Recommendation for a future decision.** Retain revision 1 as the scope for
verification. Resolve the residual-risk assessment with the owner before
implementation approval under the revised process. If the projected High
residual risk is confirmed and remains unapproved, the gate result is FAIL.
Even after disposition, the full delivery claim remains NOT VERIFIED until
the missing mandatory evidence is supplied. No merge or release candidate
was evaluated. Reopen steps 3–6 before giving each retry a fresh allowance.
