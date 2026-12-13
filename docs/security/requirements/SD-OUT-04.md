# SD-OUT-04 · IOC eligibility by purpose

[Русская версия](../ru/requirements/SD-OUT-04.md) · [Review](../verification/out-04-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#out-04)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-13 · SI-3 · 6899d35d |
| Owner for all clauses | Data owner and receiving integration |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#out-04) · [RISK-REGISTER](../RISK-REGISTER.md#out-04) |
| Delivery | Proposed boundary. No agent or API change implemented. |

<a id="scope"></a>
## 1. Scope

B1 B2 B5 B6 · Authorized document (D4/D5) or managed import (C2/C3) → canonical record and provenance (P1/P4) → projection or slice (E1/E2) → local or SMB receiver (E3) → enrichment or automatic blocking.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-OUT-04.1 | TRUST · MUST · Critical | RISK-OUT-41 | Require an explicit decision per source, purpose, field set and recipient. Require separate authorization for automatic blocking. Headings, slots, merges or successful delivery cannot elevate trust. |
| SD-OUT-04.2 | REC · MUST · High | RISK-OUT-42 | Bind permitted use to provenance, revision and a finite deadline. Track correction, publication and receiver acknowledgement separately. Keep unknown application status explicit. |

<a id="owners"></a>
## 3. Responsibilities and options

The data owner defines eligible sources and independent corroboration or human approval for blocking. The application preserves lineage and limits routing. Adapters preserve machine values. The receiver enforces purpose and age. Separate profiles simplify isolation but require additional distribution. Shared feeds require a qualified per-record decision at every consumer.

<a id="failure"></a>
## 4. Failure and recovery

Withhold new blocking on missing, conflicting or expired authority. Permit enrichment only under a separate grant. Flag disputed records, assign correction to the data owner and alert the receiver. Reconcile unresolved effects with the target owner. Agent-specific withdrawal remains deferred.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [D4](SD-DOC-04.md), [C3](SD-CSV-03.md) | Attribution and merge only. No eligibility result. | B-01, C-01 |
| .2 | [P4](SD-STATE-04.md), [E2](SD-OUT-02.md), [E3](SD-OUT-03.md) | Delivery tests stop before receiver confirmation. | B-02, C-01 |

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Send valid and known false synthetic IOC via document and managed CSV. Vary heading, slot and merged source. Show allowed enrichment, denial of unapproved blocking and recorded basis for a separately approved control case. |
| B-02 | .2 | Apply a correction as a new delivery. Include identical bytes at a newer revision, missing acknowledgement and expiry without a new slice. At equality deny further use and keep unresolved status until confirmed. |
| C-01 | All | In an isolated receiver profile compare permitted and denied decisions, evidence of origin, deadline, correction and acknowledgement after restart. No live blocking. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/out-04-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen for any new source, purpose, consumer or agent.
