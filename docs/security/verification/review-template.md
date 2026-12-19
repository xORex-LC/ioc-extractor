# Security review · [change or existing scenario]

[Русская версия](../ru/verification/review-template.md) · [Procedure](../../conventions/security-engineering-convention.md#workflow) · [Example](smb-fetch-review.md)

Start one record in the proposal and update it through acceptance. Include
the [Secure Coding review](../../conventions/secure-coding-convention.md#review) here. Follow
the [practical guide](../secure-coding/guidance/examples.md#practice) for new
work, an initial review or a change. Link authoritative records, justify
material exclusions and mark future steps pending with an owner and trigger.
Keep confidential details out of the PR.

<a id="short"></a>
## Choose the record by impact

For [SI-0/1](../../conventions/security-engineering-convention.md#impact) a short note
in the change description or PR suffices. State the level and why it fits.
Omit unused sections below.

- **SI-0 · 1, 7–9.** State what changed and why guarantees, checks and operator
  actions stay the same. Record the check, result, recommendation and the
  maintainer's decision when received.
- **SI-1 · add 2 and 4.** Identify both revisions, operation, profile and
  objective. Cite applicable clauses and rules with revisions and reasons. Show why trust,
  assumptions and controls still hold, with regression results, any reused
  evidence, gaps and owners. Add 3, 5 and 6 as needed.

Reassess SI if the scope grows. Use the highest plausible level while material
uncertainty remains. For **SI-2/3** use all nine steps, including coverage.
For **SI-3** examine the subsystem, consumers and recovery in depth and seek
qualified independent review.

## 1. Impact

- Change, actor, owner, reviewer, date, base and proposed revision or artifact, effective profile and target.
- Operation or independent API contract, material variants, prior guarantee, changed consumer or purpose. Justify any grouping of profiles or claim of independence from known debt.
- SI and rationale, applicable steps, exclusions, open assumptions, prior exceptions.
- Entry → data and authority changes → persistent or external effect. Trace back to other callers, modes, overrides and consumers.

## 2–3. Assets, objectives and model changes

| Asset and owner | Objective and observable harm | Boundary and scenario | Risk and treatment |
|---|---|---|---|
| ASSET-AREA-01 | OBJ-AREA-01 | THR-AREA-01 · new, changed, reused or retired · actor, preconditions, STRIDE or other category, event and effect | RISK-AREA-01 · likelihood × impact with reasons, uncertainty, response, owner, projected residual and review trigger |

Name stakeholders and recipients, permitted effects and forbidden outcomes.
Check the reverse direction. Which objectives lack protection? Which risks
lack treatment? Identify assumptions that would invalidate the design.

For SI-2/3 attach or fill the [coverage check](../../conventions/security-engineering-convention.md#coverage). Separate a planned case from a run with evidence.

| Flow and effect | Class and applicability | Coverage and rationale | Clause, case and evidence | Owner, decision and revisit trigger |
|---|---|---|---|---|
| … | … | … | … | … |

## 4–6. Requirements and design

For each operation or API in each profile, consider both general and
technology-specific rules, even without an SD clause. Link applicable
obligations to the cases and results below.

| Operation, profile and source | Obligation and [applicability](../../conventions/secure-coding-convention.md#application) | Options and decision | Verification plan |
|---|---|---|---|
| Action or API, variant, risk, policy or contract | [SD clause](../requirements/TEMPLATE.md) if any, revision and status. Rule ID and edition. Condition, fact and conclusion | Guarantee owner, contributing components, control ID or planned measure, timing relative to effect, alternatives, trade-offs and ADR | Method and cases, independent expected observations and target prerequisites |

- **APPLICABLE** · Give the fact or obligation that establishes the condition,
  responsible component and method. Record missing proof separately in step 8.
- **NOT APPLICABLE** · Show why the condition is absent, under which limits
  and what would reopen the question.
- **UNDETERMINED** · State what was examined, the missing fact, who will
  establish it, how and when to revisit. Keep unexamined operations queued.

Describe defaults, privilege and dependency changes, deployment checks,
failure before and after each durable effect, recovery authority, consumer
compatibility and new exposure. Justify proposed additions, revisions and
exclusions. At step 6 record the [design decision](../../conventions/security-engineering-convention.md#gates)
below before production implementation. For SI-3 include the independent
review or the reason for its absence and the maintainer's response.

## 7–8. Implementation, verification and findings

- Compare all entry points and wiring to the design. Check untrusted input, validation before effects, authorization, identity, secrets, isolation and diagnostics.
- Inspect buffers, queues, deadlines, retries, cancellation, cleanup and concurrent ownership. Exercise invalid inputs and recovery beyond the listed cases.
- For dependencies inspect direct and transitive paths, provenance, scope, maintenance, advisories and shipped versions. Assess deployed JDKs separately from Maven scans.
- Link changed contracts, tests, configuration and guides. Record design deviations, facts before and after, basis for evidence reuse and earliest step reopened. Check unchanged callers and recipients.

| Clause or rule and case | Date, revision, profile, target | Method, command or report | Expected vs observed, cleanup | Result, gap owner and return condition |
|---|---|---|---|---|
| IDs from step 4 and [scope A/B/C](../../conventions/security-engineering-convention.md#evidence) | Identify implementation and artifact digest where applicable | Data, substitutes, assertion or manual observation point | Success, boundary, refusal without forbidden effects, retry and recovery | Compliance, evidence limits, omissions, freshness and next check |

For [automated checks](../secure-coding/adoption.md#automation) link the source,
event, run, attempt and configuration. Separate execution, expected and actual
coverage and the substantive result.

State exactly what the evidence confirms. For example, a missing report
can be confirmed while the behavior remains unknown. For a probable effect
give the supporting observations and the remaining uncertainty. For a
hypothetical consequence identify the assumed condition and how to test it.
Keep confidence separate from severity and the decision about the action.

For each FIND-AREA-01 record the operation, profile, location, observation, evidence, impact,
related threats, clauses and rules, severity (Critical/High/Medium/Low or informational),
confidence (confirmed/probable/hypothetical), blocking decision with reason,
action, owner and status. Distinguish recommendations from defects. Compare
[known debt](../secure-coding/adoption.md#decisions) with the proposed change.
Identify existing, new, worsened and partially fixed violations. Record priority, similar paths
checked, return trigger, retest and criteria for confirming the fix. Update
residual risk and identify who may approve it. Record each EXC-AREA-01 with
the [required fields](../../conventions/security-engineering-convention.md#gates) or state none.

## 6 and 9. Decisions

| Action and scope | Revision, target and date | Required evidence, results and unresolved items | Recommendation | Human decision and authority |
|---|---|---|---|---|
| Implement | Proposal | Steps 1–5 and independent review where applicable | Result and rationale | Pending |
| Merge | Reviewed commit | Applicable checks, risk and exception decisions | Result and rationale | Pending |
| Release | Candidate, artifacts and target | Fresh reports, deployment checks and dispositions | Result and rationale | Pending |
| Qualify a target | Installed artifact and profile | Target observations and limitations | Result and rationale | Pending |

Use one row per requested action. Apply the [decision criteria](../../conventions/security-engineering-convention.md#gates).
Name the decision maker, blockers and return conditions. Agents recommend
only. Enter the authorized human decision once received. Preserve earlier
decisions and their scope.
