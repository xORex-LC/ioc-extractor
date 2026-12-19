# Secure Design and security review

[Русская версия](ru/security-engineering-convention.md) · [Register](../security/requirements/README.md) · [Review template](../security/verification/review-template.md) · [Requirement template](../security/requirements/TEMPLATE.md) · [SMB review](../security/verification/smb-fetch-review.md)

Start with the change. Which asset could suffer harm, under what conditions,
and what must the system still guarantee? Record the reasoning in the review.
Keep the answer that future changes must preserve in a requirement card.
Decide separately whether a particular build meets it.

This manual procedure applies to contributors and automated agents working on
the application, libraries, integrations, dependencies, packaging, operations
and CI. Include fixes, refactoring and reviews of existing behavior.
[Security Engineering](../SECURITY-ENGINEERING.md) owns controls and risk policy.
[Release rules](../RELEASE-PROCESS.md#3-run-the-quality-gate) continue to apply.

[Security records](../security/README.md) connect [objectives](../security/SECURITY-OBJECTIVES.md),
[threats](../security/THREAT-REGISTER.md) and [risks](../security/RISK-REGISTER.md)
to requirements and checks in the [matrix](../security/TRACEABILITY-MATRIX.md).
Record approved deviations in the [exception register](../security/SECURITY-EXCEPTIONS.md).

<a id="impact"></a>
## How much review does this change need?

Before implementation or retrospective review, record a security impact
level (SI), the reason, affected paths and unresolved assumptions.
Use the highest plausible level while material uncertainty remains.
Reclassify if the scope grows. Existing obligations apply at every level.

| Impact | Decision rule and example | Minimum record |
|---|---|---|
| SI-0 | No effect on guarantees, checks or operational instructions. A typo in narrative text. | Steps 1, 7–9 in the change description. Explain why, check the edit and record the decision. |
| SI-1 | Local effect with unchanged trust, assumptions and controls. Internal refactoring of a bounded reader. | Also check steps 2 and 4. Cite clauses and regression results in the PR. Use 3, 5 and 6 if needed. |
| SI-2 | Affects an existing threat, requirement or control. Changing retry accounting on a known route. | All nine steps. Review the affected flows and the change to the threat model. |
| SI-3 | Changes the trust model, a critical boundary or a fundamental guarantee. Giving a parser worker access to host credentials. | All nine steps in depth across the affected subsystem, consumers and recovery paths. Seek independent qualified review. |

Use the [short form](../security/verification/review-template.md#short) for SI-0/1.
For SI-0 a note such as “Corrected spelling in an introduction. No commands,
defaults or obligations changed. Compared the rendered text” supplies the
author's assessment. The maintainer records acceptance in the PR.
For SI-1, identify what establishes unchanged behavior. A small diff or
a patch version alone cannot establish that. If an instruction changes what
an operator does, assess the resulting operation and its effects.

<a id="workflow"></a>
## One workflow for new and existing features

Keep one [review record](../security/verification/review-template.md) from proposal
through acceptance. Use the [practical guide](../security/secure-coding/guidance/examples.md#practice)
to follow the steps for your SI. Check open work against current obligations at
the next decision. Preserve earlier approvals with their scope and date.

- **New feature.** Start with intended behavior and the decision it enables.
- **Initial review.** Pin the revision, effective profile and target. Reconstruct
  the whole operation or independently usable API contract, including failure
  and recovery. A retrospective review cannot grant approval retroactively.
- **Change.** Compare the base and proposed revisions. Reconstruct any missing
  baseline guarantee first. Follow the affected property through shared
  mechanisms, unchanged callers and consumers. Check changes of purpose, as in
  the [readiness example](../security/secure-coding/guidance/examples.md#readiness).

| Step | Who does what | Output |
|---|---|---|
| 1. Impact | Owner compares entry points, data, privileges, defaults, dependencies, resources, consumers, external and durable effects and prior exceptions. | Operation or API, profiles, exclusions, assumptions, SI with reasons and applicable steps. |
| 2. Objectives | Owner identifies the asset, its owner, stakeholders and recipient. Consider confidentiality, integrity, availability, authenticity, isolation, accountability and traceability. | Asset IDs, permitted effect, forbidden outcome and harm. |
| 3. Threats and risk | Owner and reviewer follow data across trust boundaries through transformations and decisions to effects and back to each initiator. Check authority, overrides, alternate paths, retries, concurrency, cancellation, failure, recovery and restart. | [Threat model](../security/THREAT-MODEL.md) changes, treatments and uncertainty. |
| 4. Requirements | Owner checks SD clauses, contracts and policies. Independently select general and technology-specific Secure Coding rules using the [ten questions](secure-coding-convention.md#application), even outside the threat model. Derive missing requirements from objectives, risks and commitments. | Clause revisions and status, rule IDs and edition, reasons for applicability or exclusion, gaps and proposals. |
| 5. Design | Owner compares options with application, port, adapter, library and operations owners. Identify where each control acts and which effect it must precede. Define safe failure and recovery. | Guarantee owner, trade-offs, compatibility, residual risk, decision records and verification plan with independently defined expected results. |
| 6. Design review | Reviewer challenges steps 1–5. Maintainer checks that blockers are resolved and decides before production implementation. | [Design decision](#gates), review limits and return conditions. |
| 7. Implementation | Developers apply the design in each affected implementation and update tests, contracts, settings, documentation and operator guidance together. | Diff and deviations, or observed locations for a retrospective. Reopen affected steps. |
| 8. Verification | Reviewer checks actual paths against clauses and rules, revisits applicability and tests effects at the consumer, including missed failure modes. | [Evidence](#evidence) with scope and limits, findings, remaining risks and gaps. |
| 9. Acceptance | Reviewer recommends a result per action. Maintainer decides on merge. Release owner reassesses the exact candidate, artifacts and supported targets. | Recommendation, blockers, decision owner and return conditions. Record each human decision once received. |

At step 4, check the exact SD clause, including partial agreements in draft
cards. [Adoption of Secure Coding](../security/secure-coding/adoption.md#scope)
leaves those decisions intact. Apply all obligations together. A general rule
cannot relax a stricter one. If obligations conflict, stop the dependent action.
Resolve the conflict with the maintainer and contract owners and obtain the
authorized decision before proceeding.

Use the [review index](../security/verification/README.md) for reusable scenarios.
Link earlier evidence only after showing why the same conditions, observation
point and validity still support this claim. Preserve facts before and after.
Following the [review procedure](secure-coding-convention.md#review), reopen
the earliest affected step when code, dependencies, JVM, platform, effective
settings, roles, trust, consumers, purpose, CI, requirements or paths change,
an assumption fails, evidence expires or an incident occurs. Assign each gap
an owner and a return trigger even if implementation is deferred.

<a id="risk"></a>
## From threats to decisions

Use stable `ASSET-`, `OBJ-`, `THR-` and `RISK-` IDs with an area and number.
Reuse IDs across reviews and link back to the owning record. The threat model
indexes durable scenarios by boundary. A linked review may hold their detail.
Record introduced, changed and retired scenarios. Use STRIDE as prompts,
then check business rules, suppliers and operational mistakes. Draw a flow
when ownership changes would otherwise be unclear.

Estimate likelihood from access, capability, prerequisites and demonstrated
protections. Low needs unusual conditions, Medium needs a plausible combination,
High needs little beyond routine access. Rate impact from bounded local harm
(Low), through recoverable disruption (Medium) and serious outage or data loss
(High), to loss of a fundamental trust or integrity guarantee (Critical).

| Likelihood / Impact | Low | Medium | High | Critical |
|---|---|---|---|---|
| High | Medium | High | Critical | Critical |
| Medium | Low | Medium | High | Critical |
| Low | Low | Low | Medium | High |

Explain both axes, assumptions and uncertainty for each material risk.
Distinguish current exposure, projected residual risk after treatment and
what verification supports. Record unknowns explicitly. Avoid, mitigate,
transfer with retained accountability or seek explicit acceptance. Assign
an owner, next check and review trigger. Apply this matrix to new or revisited
records. Keep earlier ratings with their original scale until reassessed.

<a id="coverage"></a>
## Check coverage before a decision

For SI-2 and SI-3 the reviewer must check each affected flow in both directions. Start at the entry point, then work back from a sensitive effect to every caller, privilege and recovery path. Include the installed profile, optional modes, shared resources and consumers. Use the [service example](../security/verification/coverage-review.md) to check relevant failure and abuse classes. Add new classes when the change introduces a different effect.

Group supported profiles only when their behavior is demonstrably equivalent
for this property. Check each independent implementation. For a library,
review the entire supported public API from an external caller's perspective,
including overloads without internal callers. Assess implementation, IOC integration and
the [exact published artifact](../RELEASE-PROCESS.md#reusable-library-versions)
separately. Check source, binary and behavioral compatibility.

Record coverage as planned, partial, missing, unreviewed or inapplicable. For exclusions give the reason and reopening trigger. For gaps assign an owner, evidence and decision affected. Verify risk arithmetic, identifiers and links through the expected result and back. Keep conditional estimates separate from observed outcomes. Apply the existing gates. This is a manual review step.

<a id="requirements"></a>
## Requirements and architecture

Use uppercase **MUST** and **MUST NOT** for obligations and prohibitions,
**SHOULD** and **SHOULD NOT** for defaults with justified deviations and
**MAY** for permission under [RFC 2119](https://www.rfc-editor.org/rfc/rfc2119)
and [RFC 8174](https://www.rfc-editor.org/rfc/rfc8174). A table can assign
a keyword to a whole row. Record priority (Critical, High, Medium, Low)
separately. Scheduling priority cannot relax an obligation.

Specify the property the service must preserve and how a reviewer can observe it.
Record the mechanism and deployment assumptions separately. Bind a requirement
to a technology only when that technology creates the obligation. When storage
technology, data layout or intake changes, reassess the affected threats and
repeat the applicable checks. See [recovery across retries](../security/requirements/SD-STATE-02.md#g01).

Keep a trace in both directions. From a risk, find the obligation, control,
case and result. From a result, find the clause and the harm it addresses.
For example, [RISK-SMB-02](../security/RISK-REGISTER.md#smb-fetch) leads
to [SD-SMB-01.5](../security/requirements/SD-SMB-01.md#requirements). Its
[case B-05](../security/requirements/SD-SMB-01.md#acceptance) requires observing
SQLite. An empty inbox alone leaves that claim open.

- Give each independently testable obligation a stable clause ID, source,
  scope, owner, rationale, observable outcome and verification method.
  Include units, equality, cumulative accounting, defaults and overrides.
  Use categories such as RES, DATA, TRUST or REC for discovery. Reserve
  `SEC-*` for measures in the control register.
- Prefer secure defaults, minimal privileges and interfaces, explicit trust
  checks at each decision and simple proven mechanisms. Assume one layer
  fails. Explain the independent protection, isolation, resource bounds,
  safe degradation, observable signals and recovery. Keep secrets out of
  diagnostics. Do not rely on secrecy of design or invent cryptography.
- Compare options for effectiveness, operational cost, performance, testability
  and compatibility. Check existing platform and library contracts, consumers,
  API, migration and publication effects. Assign product, adapter and operator
  duties with a check for each deployment assumption. Record consequential
  decisions in the existing [ADR series](../ADR/README.md).

### Maintaining cards

Use the next free `SD-AREA-NN` in the register, `.1` for a clause and `A-01`
for a local case. Keep one card per independently owned guarantee in
`docs/security/requirements/<ID>.md`. Maintain its
[translation](../CONVENTIONS.md#languages-and-translations) and index together.
Keep obligations, controls, proof and exceptions separate.

| Record | How it changes |
|---|---|
| Card | Draft → Accepted by maintainer at revision 1 → Retired with reason and successor. Review material changes against the last accepted text. Require explicit approval for weakening or removal. Increment on acceptance, retain IDs and history. Editorial and evidence updates keep the revision. |
| Implementation | Link planned and actual locations by clause. Use existing `SEC-*` states for control operation. |
| Verification | Determine applicability, then assess each case at a specific revision and target. Reassess affected results after a change. |
| Exception | Track scope and validity independently. Leave the underlying failure or gap visible. |

<a id="gates"></a>
## What permits the next action?

**Design Gate (6).** For SI-2 and SI-3, require a recorded decision before
production implementation. Require the same when step 6 applies to SI-1.
Address each material scenario. For each applicable clause and rule, name an
accountable owner, enforcement point, failure outcome and feasible verification plan. Check
alternatives, deployment assumptions, dependencies, trade-offs and ADRs.
Resolve blocking questions. For SI-3 record the independent review or explain
its absence and how the maintainer addressed the limitation. A repeat run
alone cannot establish independence. A prototype can inform this decision.
Tests may still be planned.

**Acceptance Gate (9).** Check the scope of the actual diff or candidate,
completion of applicable steps, current documentation, proof for every
applicable mandatory clause and rule and all required automated and manual checks.
Resolve blocking findings, justify SHOULD deviations and confirm risk decisions.
A target check deferred to release cannot support a target claim at merge.
For a text change, [check the impact on operator actions](#impact). If the
instructions change what the operator does, also assess the affected
operation. For an independent editorial correction verify the text itself.
Keep outstanding product claims open. The maintainer decides on merge. The release owner
reassesses the exact candidate, artifacts and target profiles for release.

**Existing [security debt](../security/secure-coding/adoption.md#decisions).**
Preserve [P0 holds](../security/verification/remediation-queue.md#p0) on the
specified actions. Independent work may proceed once the review shows no
effect on the property, including through shared mechanisms, callers,
consumers, privileges, modes, failures and recovery. Keep the debt open.
Do not introduce or worsen a violation without an expressly permitted and
approved exception. In an affected operation, apply the criteria below to
any remaining violation of a mandatory requirement even after a partial fix.

| Result | Decision |
|---|---|
| PASS | All applicable criteria met for this action. |
| PASS WITH EXCEPTIONS | Only expressly permitted deviations remain, each approved and valid for this exact scope. All other criteria are met. |
| FAIL | Confirmed blocker, including any MUST or MUST NOT violation without a valid exception regardless of severity, or unapproved High or Critical residual risk. |
| NOT VERIFIED | Insufficient evidence to decide and no known blocker. |

SI sets review depth. Rate a finding by demonstrated consequences and
exposure. Record confidence and blocking status separately. For example,
a missing test can block a claim while the behavior remains unknown.
An approved risk decision does not waive a violated clause.

FAIL takes precedence over missing proof. Both FAIL and NOT VERIFIED stop
the action when that decision is required. Record stage, action, revision,
target, date, evidence and authorized decision maker. Preserve unresolved
items across decisions. Separate design approval, verification of the
implementation, merge, release and target qualification. A merge decision
applies only to its reviewed scope. Never infer release approval from it.
For target qualification, identify who supplies the observations and who
can accept them for that target. Cite the applicable authority, such as the
agreed operating contract. If unclear, ask the project owner to establish
that authority before relying on the qualification.

For an unavailable mandatory check, use an equivalent method only if the
owning policy permits it and the decision maker records why it suffices.

**Exceptions.** Accepting residual risk requires the project owner's decision.
The owner must separately approve each `EXC-` record before use. A debt
record or absence of a repair deadline grants no exception. Record clause or
rule, deviation, scope, reason, risk, compensation, owner, approver, approval
and expiry dates, early review triggers and exit conditions. Reopen on
expiry or scope change. External
obligations require the competent authority's permission. No record here
can bypass a required check, authorize scanner suppression or override release
policy. Keep sensitive findings in the [private process](../../.github/SECURITY.md).

**Agents** follow the same workflow, report assumptions and limitations and
recommend a result. They cannot approve their own work, accept risk, grant
exceptions, weaken requirements, disable checks or adjust expected results
to fit observed behavior.

<a id="evidence"></a>
## Verification and automation

Choose a suitable method for each mandatory rule and profile. Use manual
review, tests or direct observations as appropriate. Follow the
[test lifecycle](../TESTING.md) conventions. A checks a component,
B follows integrated effects through recovery, C qualifies a real target.
These are scopes, with no new test tags. Explain omissions. In the PR or
[release record](../../.github/release-evidence/README.md) connect each clause
or rule and case to date, revision, profile, method, expected and actual
outcome, report and cleanup. Identify the data, substitutes and observation
point. Check success, boundaries, refusal without forbidden effects, retry
and recovery. Distinguish inspecting a test from executing it. For C include
the artifact digest and actual target, including the deployed JVM where
relevant. Branch and version alone cannot identify the bytes. Distinguish
failed, missing, stale, skipped, cancelled and inapplicable results.
Only executed matching checks count as passed.

The review is manual. For a pilot on Secure Design records, consider
checking IDs and links, required fields, expiry dates and case results. Specify trigger, candidate, command, report,
threshold, freshness, missing-result behavior and owner. Apply the
[qualification stages](../security/secure-coding/adoption.md#automation)
to new Secure Coding checks. Verify report origin and authority for this
revision, event, run, attempt and configuration. Assess execution, actual
versus expected objects and substantive results separately. Prior success
cannot cover an incomplete or cancelled attempt. Blocking requires separate
authorization and demonstrated behavior on success, violation and missing
evidence on the intended branch or release step. Assess confirmed violations
under the [decision criteria](#gates) at any stage.

The procedure adapts [NIST SSDF 1.1 PW.1, PW.2, PW.7 and PW.8](https://nvlpubs.nist.gov/nistpubs/SpecialPublications/NIST.SP.800-218.pdf#page=20),
OWASP SAMM [Threat Assessment](https://owaspsamm.org/model/design/threat-assessment/),
[Security Requirements](https://owaspsamm.org/model/design/security-requirements/)
and [Architecture Assessment](https://owaspsamm.org/model/verification/architecture-assessment/).
Use the [OWASP threat modeling questions](https://cheatsheetseries.owasp.org/cheatsheets/Threat_Modeling_Cheat_Sheet.html)
to challenge coverage. SI, ratings, IDs, gates and evidence levels are local
decisions. This mapping makes no conformance claim.
