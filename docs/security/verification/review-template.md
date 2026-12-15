# Security review · [change or existing scenario]

[Русская версия](../ru/verification/review-template.md) · [Procedure](../../conventions/security-engineering-convention.md#workflow) · [Example](smb-fetch-review.md)

Use applicable sections in the proposal, then continue the same record in
review. For SI-0/1 use the [short form](../../conventions/security-engineering-convention.md#impact).
Link authoritative records. Explain material exclusions. Mark a future step
pending with an owner and trigger. Keep confidential details out of the PR.

## 1. Impact

- Change, actor, owner, reviewer, date, base and proposed revision or artifact, effective profile and target.
- SI and rationale, applicable steps, exclusions, open assumptions, prior exceptions.
- Entry → data and authority changes → persistent or external effect. Trace back to other callers, modes, overrides and consumers.

## 2–3. Assets, objectives and model changes

| Asset and owner | Objective and observable harm | Boundary and scenario | Risk and treatment |
|---|---|---|---|
| ASSET-AREA-01 | OBJ-AREA-01 | THR-AREA-01 · new, changed, reused or retired · actor, preconditions, STRIDE or other category, event and effect | RISK-AREA-01 · likelihood × impact with reasons, uncertainty, response, owner, projected residual and review trigger |

Check the reverse direction. Which objectives lack protection? Which risks
lack treatment? Identify assumptions that would invalidate the design.

For SI-2/3 attach or fill the [coverage check](../../conventions/security-engineering-convention.md#coverage). Separate a planned case from a run with evidence.

| Flow and effect | Class and applicability | Coverage and rationale | Clause, case and evidence | Owner, decision and revisit trigger |
|---|---|---|---|---|
| … | … | … | … | … |

## 4–6. Requirements and design

| Source or risk | Applicable [card](../requirements/TEMPLATE.md), revision and clause | Options and decision | Verification plan |
|---|---|---|---|
| Risk ID or policy | Reuse, add, revise or exclude with reason | Placement, owner, control ID or planned measure, ADR, trade-offs | Cases, independent observations and target prerequisites |

Describe defaults, privilege and dependency changes, deployment checks,
failure before and after each durable effect, recovery authority, consumer
compatibility and new exposure. Record the design decision below.

## 7–8. Implementation, verification and findings

- Compare all entry points and wiring to the design. Check untrusted input, validation before effects, authorization, identity, secrets, isolation and diagnostics.
- Inspect buffers, queues, deadlines, retries, cancellation, cleanup and concurrent ownership. Exercise invalid inputs and recovery beyond the listed cases.
- For dependencies inspect direct and transitive paths, provenance, scope, maintenance, advisories and shipped versions. Assess deployed JDKs separately from Maven scans.
- Link changed contracts, tests, configuration and guides. Record design deviations and steps reopened.

| Clause and case | Date, revision, profile, target | Method, command or report | Expected vs observed, cleanup | Result, gap owner and return condition |
|---|---|---|---|---|
| ID | Include artifact digest where applicable | Point to the assertion or manual observation | Include forbidden effects | State skips and limits |

For each FIND-AREA-01 record location, observation, evidence, impact,
related threat and clause, severity (Critical/High/Medium/Low or informational),
confidence (confirmed/probable/hypothetical), blocking decision with reason,
action, owner and status. Distinguish recommendations from defects. Update
residual risk and identify who may approve it. Record each EXC-AREA-01 with
the [required fields](../../conventions/security-engineering-convention.md#gates) or state none.

## 6 and 9. Decisions

| Action | Revision, target and date | Evidence and unresolved items | Recommendation | Decision and authority |
|---|---|---|---|---|
| Implement | Proposal | Steps 1–5 and independent review where applicable | Result and rationale | Pending |
| Merge | Reviewed commit | Applicable checks, risk and exception decisions | Result and rationale | Pending |
| Release | Candidate and target | Fresh reports, deployment checks and dispositions | Result and rationale | Pending |

Use one row per requested action. Keep earlier decisions when the scope changes.
