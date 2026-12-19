# Secure coding · Edition 1 adoption record

[Русская версия](../ru/secure-coding/adoption.md) · [Standard](../../conventions/secure-coding-convention.md) · [Rule cards](README.md)

[Changes](#change) · [Priorities](#groups) · [Debt and decisions](#decisions) · [Automation](#automation)

<a id="scope"></a>
## Which obligations apply?

**All 83 rules of edition 1 took effect when the IOC Extractor project owner approved them on 2026-12-19.** For each operation or standalone API contract in each profile, apply all general and technology-specific rules whose conditions hold. This includes the nine prior rules (Д), all 29 extensions in full (Ш) and all 45 new rules (П). The codes record their origin only.

On 2026-12-16 the owner selected the [eight criteria](../../conventions/secure-coding-convention.md#criteria), 53 general and 30 technology-specific rules. Two IDs remain [reserved](../../conventions/secure-coding-convention.md#reserved). On 2026-12-17 the owner agreed on affected operations, versions, profiles, decision points and a staged approach. The decision of 2026-12-19 replaced phased adoption and ruled out case-by-case fixes to older lines. It preserves prior acceptance decisions. Check [SD decisions by clause](../requirements/README.md), even in draft cards. Adoption grants no approval to drafts.

- **One [development and support line](../../RELEASE-PROCESS.md#support-line)** runs from the latest stable release. Include existing implementations, new and ongoing work, topic branches intended for this line and urgent fixes. Ship fixes only in new versions of this line and retain them in later versions. Historical releases and branches stay outside adoption. Assess [affected deliveries](../../../.github/SECURITY.md#scope-and-response), consequences, upgrade paths and compatibility. Preserve qualification history and verify supported migration, rollback and data recovery.
- **Operations and tooling** include all [38 scenarios](#groups), paths beyond the [threat model](../THREAT-MODEL.md), shared helpers, dependencies, configuration, development tools, builds, checks, CI/CD, publication, installation, upgrades and recovery. The same rules apply to a CI/CD-only change and survive replacement of the tools.
- **All supported profiles** fall within scope, including optional features and those disabled by default. Cover CLI, daemon, parser and helper processes, local and remote inputs, import, export, regex engines, storage, record validity, trusted time and operating procedures. Separate profiles and setting combinations that change trust, privileges, safeguards, resources, failures, recovery, external effects or data integrity and retention. Revisit coverage for new technologies, platforms and operating modes.
- **Each of the [seven libraries](../../guides/libraries/README.md)** has its own security guarantees. Assess its implementation, full supported public API and external consumers separately from IOC integration. Assess exposure and upgrade impact for the latest [published artifacts](../../../.github/release-notes/README.md), including RCs. Follow the [compatibility and version rules](../../RELEASE-PROCESS.md#reusable-library-versions).

<a id="changes-once-the-transition-starts"></a>
<a id="change"></a>
## Changes to the current line

Use [Secure Design](../../conventions/security-engineering-convention.md#workflow) and [Secure Coding](../../conventions/secure-coding-convention.md#application) from design through implementation. For work in progress, reassess requirements and evidence at the next decision, regardless of when the branch or PR opened. Check reused historical changes on the target revision under the rules in force at decision time.

Start with the purpose and actual effect of the change. If it touches a security property or any mechanism the property depends on, review the entire affected operation or API contract in each affected profile. For a new path, identify its owner and profile, apply all relevant rules immediately and reopen the first affected design step.

Independent work may proceed once the [review](../verification/review-template.md) shows no effect on the property involved in known debt. Trace shared mechanisms, unchanged callers, internal and external consumers, modes, privileges, failures and recovery. Resolve material uncertainty before acceptance. The independent change leaves the debt open.

<a id="groups"></a>
## Existing operations

The former groups of 10 / 16 / 12 now serve only to prioritize investigation and repairs. All groups share one effective date. Keep the scope, responsible owners and verification methods current for every operation and profile, including paths outside this table. Track gaps across automation and [G01–G09](../verification/coverage-review.md).

| Group | Scenario references | Scope |
|---|---|---|
| 1 | [S1](../requirements/SD-SMB-01.md), [S2](../requirements/SD-SMB-02.md), [C4](../requirements/SD-CSV-04.md), [P3](../requirements/SD-STATE-03.md), [P5](../requirements/SD-STATE-05.md), [E3](../requirements/SD-OUT-03.md), [E4](../requirements/SD-OUT-04.md), [O6](../requirements/SD-OPS-06.md), [O7](../requirements/SD-OPS-07.md), [BLD3](../requirements/SD-BUILD-03.md) | 10 scenarios with existing restrictions on specific actions. Preserve each restriction and its return conditions. |
| 2 | [D1](../requirements/SD-DOC-01.md), [D2](../requirements/SD-DOC-02.md), [D3](../requirements/SD-DOC-03.md), [P1](../requirements/SD-STATE-01.md), [P2](../requirements/SD-STATE-02.md), [S3](../requirements/SD-SMB-03.md), [C1](../requirements/SD-CSV-01.md), [C2](../requirements/SD-CSV-02.md), [C3](../requirements/SD-CSV-03.md), [O1](../requirements/SD-OPS-01.md), [O2](../requirements/SD-OPS-02.md), [O3](../requirements/SD-OPS-03.md), [BLD1](../requirements/SD-BUILD-01.md), [BLD2](../requirements/SD-BUILD-02.md), [BLD4](../requirements/SD-BUILD-04.md), [BLD5](../requirements/SD-BUILD-05.md) | 16 scenarios covering external input, canonical writes, configuration, sessions, builds and delivery. |
| 3 | [D4](../requirements/SD-DOC-04.md), [D5](../requirements/SD-DOC-05.md), [P4](../requirements/SD-STATE-04.md), [P6](../requirements/SD-STATE-06.md), [E1](../requirements/SD-OUT-01.md), [E2](../requirements/SD-OUT-02.md), [O4](../requirements/SD-OPS-04.md), [O5](../requirements/SD-OPS-05.md), [L1](../requirements/SD-LIB-01.md), [L2](../requirements/SD-LIB-02.md), [L3](../requirements/SD-LIB-03.md), [L4](../requirements/SD-LIB-04.md) | 12 scenarios plus all remaining operations and contracts, including paths outside the initial model. |

For overlapping guarantees, give the shared operation the earliest applicable priority in that profile. A library function needed for rollback in O7 contributes to that guarantee in group 1. Assess its standalone contracts and other consumers on their own terms.

<a id="decisions"></a>
## Evidence and decisions

**At adoption the assessment was partial.** Full adoption, coverage of the review, verified repairs and implementation compliance are separate conclusions. System-wide compliance remains unverified. Keep the limits of prior assessments visible. Recheck the facts behind historical labels against the current operation, profile and revision.

Track confirmed violations in the existing implementation as security debt until a fix is verified. Record the ID, operation, scope, profile, consequences, owner, priority, return trigger, retest method and criteria for confirming the fix. Search for similar cases and record the results. Use the existing finding and remediation records and keep sensitive details [private](../../../.github/SECURITY.md). Assess confirmed harm even without a dedicated rule. Distinguish hypotheses, unexamined paths, unresolved applicability, missing evidence, approved exceptions and accepted residual risks.

Prioritize repairs by risk as development proceeds. The owner has set no deadlines or target releases for clearing the debt. Obligations, existing exception expiries and [P0 holds with their return conditions](../verification/remediation-queue.md#p0) remain in force. Recording debt or accepting risk grants no exception.

Distinguish existing, new, worsened and partially corrected defects. Never introduce or worsen a violation without an expressly permitted, approved exception. In an affected operation any remaining MUST or MUST NOT violation without such an exception gives **FAIL**, even after a partial fix. A known blocker takes precedence. Without one, missing mandatory evidence gives **NOT VERIFIED**. Both stop the dependent action.

To resume, verify the fix, supply missing evidence or confirm valid exception coverage. Reassess the [criteria for PASS or PASS WITH EXCEPTIONS](../../conventions/security-engineering-convention.md#gates) for that action.

Keep design, implementation, merge, release and target qualification decisions separate. The maintainer decides on design and merge. The release owner assesses the exact candidate, artifacts and target profiles. The project owner decides on residual risk and separately approves each [exception](../SECURITY-EXCEPTIONS.md). AI agents may recommend a result.

<a id="automation"></a>
## Qualifying new automated checks

For every applicable rule, choose a [verification method](../../conventions/security-engineering-convention.md#evidence) that can observe the property in that profile. Combine manual review, tests and direct observations as needed. Assess which parts can be automated and progressively map rules to methods, scope and check maturity in existing records. Obligations apply throughout qualification.

The project owner approved these stages on 2026-12-18 for new Secure Coding checks in development, merge and release. Select pilots, observation periods, report formats, numerical thresholds and required statuses by separate decisions. Existing [control states](../../SECURITY-ENGINEERING.md), required checks, thresholds and CI settings remain unchanged.

| Stage | Work and condition for progression |
|---|---|
| Experimental | Assign an owner. Define the property, triggering events, applicability, expected objects and testable correctness criteria. Before CI, demonstrate locally a valid case, detection of a known violation and recognition of incomplete execution. Exercise errors, cancellation, timeout and partial runs. |
| Advisory | Start in CI in observation mode. Collect results automatically for actual revisions and attempts. The owner manually investigates discrepancies, false positives, missed cases, environment errors, duration and operating costs. Demonstrate reproducibility and expected coverage. The status alone cannot block a merge or release. |
| Qualified | Document demonstrated scope and limits. The CI owner and maintainer submit results for a separate decision on mandatory use, actions to block, thresholds and exceptions. Qualification confers no blocking authority. |
| Enforced | After separate approval, verify the actual status producer and enforcement on the intended branch or release step. Demonstrate admission on success and prevention of the action on a violation or missing mandatory proof. Both FAIL and NOT VERIFIED stop the dependent action. |

**Who can make a check mandatory?** Obtain a separate decision from the person authorized to change the relevant repository or release policy. Cite the record establishing that authority and the exact scope of the decision. Merge or release authority and the check's status alone cannot establish that mandate. If the authority is unclear, refer it to the project owner for clarification. Keep the new check nonblocking meanwhile.

**For each attempt**, evaluate three questions independently.

1. Did the tool complete? Bind the report to the revision, event, run, attempt, effective configuration and versions of tools, rules, thresholds and exceptions. Verify the producer, provenance and freshness. A missing, corrupt, incomplete or stale report cannot establish success. An earlier success cannot cover a cancelled or incomplete attempt.
2. Did it check the expected objects? Compare actual identities against the trusted expected set. Equal counts can conceal a substitution. Justify any NOT APPLICABLE conclusion for this change.
3. What did it establish? At any stage, refer confirmed violations to the owner under the [ordinary criteria](#decisions). Check privileges, artifact identity across handoffs and observed effects independently. Retain the evidence and protect its integrity and confidentiality.

<a id="independent-review"></a>

Require independent review of changes to the check or its scope. This duty comes from this decision. [К14.6](../../conventions/secure-coding-convention.md#reserved) remains reserved and [SD-BUILD-02.3](../requirements/SD-BUILD-02.md#requirements) remains a draft.

Reassess affected checks when the project, tools or processes change. Record the owner, rationale, precise scope, expiry and exit conditions of any permitted exception under the existing procedure.
