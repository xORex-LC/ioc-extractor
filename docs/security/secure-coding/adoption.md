# Secure coding · Edition 1 adoption record

[Русская версия](../ru/secure-coding/adoption.md) · [Standard](../../conventions/secure-coding-convention.md) · [Rule cards](README.md)

**Decision owner** — IOC Extractor project owner. **Status on 2026-12-17** — contents and staged approach agreed. No activation of new obligations is recorded here. This record supplies neither implementation evidence nor release authorization.

<a id="scope"></a>
## Which obligations apply?

On 2026-12-16 the owner selected the [eight criteria](../../conventions/secure-coding-convention.md#criteria) and the edition 1 set of 53 general and 30 technology-specific rules. Two IDs remain [reserved](../../conventions/secure-coding-convention.md#reserved). On 2026-12-17 the owner agreed on the affected operation, version and profile boundaries, decision point and three groups below.

| Question | Decision |
|---|---|
| What applies today? | The nine existing rules (Д) in their stated scopes, the original obligations behind the 29 extensions (Ш), and all independently binding policies, contracts and accepted SD clauses. Check individual decisions even in draft cards. Existing [P0 restrictions](../verification/remediation-queue.md#p0) retain their specific scopes. |
| What awaits activation? | The additional scope of the 29 extensions and 45 proposed obligations (П). Use the entire edition to assess the system, distinguishing a prospective gap from a breach of a current duty. |
| What is covered? | Current development and future candidates for the application, CLI, daemon, parser process, seven reusable libraries and their automation. Include every supported profile, including opt-in modes and public APIs with external consumers. |
| What about prior releases? | Assess risk, affected versions and compatibility against the exact supported delivery. Preserve the historical acceptance. Decide backports individually, assess the change on the target revision and check the new candidate under obligations applicable at decision time. |

The [reporting scope](../../../.github/SECURITY.md#scope-and-response) and [publication records](../../../.github/release-notes/README.md) help identify versions. A tag, release note or matching version string alone cannot establish support or equivalent behavior. Follow the [library version and compatibility rules](../../RELEASE-PROCESS.md#reusable-library-versions) for each artifact and coupled family.

<a id="change"></a>
## Changes once the transition starts

At each design or acceptance decision use the requirements then in force. Apply all mandatory rules relevant to a new operation or an affected operation or standalone API contract in each affected profile. A change affects an operation when it touches a security property or a mechanism on which that property depends.

- Include unchanged contributors, callers, recipients, failure paths and recovery, including external consumers. A shared implementation can affect more than one profile. Establish the impact of material uncertainty before acceptance.
- A demonstrably independent operation keeps its schedule. A behavior-preserving rename alone does not bring a whole module into scope. Obligations already introduced for an operation persist after the PR.
- Design new work accordingly. For work in progress, keep previous decisions and reassess added requirements and evidence before the next decision. Opening a branch or PR earlier gives no exemption at merge. Reopen affected design steps if material assumptions change.
- Preserve acceptance for changes merged before the transition. Assess each release candidate separately against all applicable obligations then in force for its scope. Release alone does not advance the other groups.

<a id="groups"></a>
## Existing operations

Apply all relevant general and technology-specific obligations in each group. The links identify scenarios for scope. They do not approve draft requirements or rank the order of reviews.

| Stage | Scenario references | Coverage added |
|---|---|---|
| 1 | [S1](../requirements/SD-SMB-01.md), [S2](../requirements/SD-SMB-02.md), [C4](../requirements/SD-CSV-04.md), [P3](../requirements/SD-STATE-03.md), [P5](../requirements/SD-STATE-05.md), [E3](../requirements/SD-OUT-03.md), [E4](../requirements/SD-OUT-04.md), [O6](../requirements/SD-OPS-06.md), [O7](../requirements/SD-OPS-07.md), [BLD3](../requirements/SD-BUILD-03.md) | 10 scenarios with existing restrictions on specific actions. Preserve each restriction and its return conditions. |
| 2 | [D1](../requirements/SD-DOC-01.md), [D2](../requirements/SD-DOC-02.md), [D3](../requirements/SD-DOC-03.md), [P1](../requirements/SD-STATE-01.md), [P2](../requirements/SD-STATE-02.md), [S3](../requirements/SD-SMB-03.md), [C1](../requirements/SD-CSV-01.md), [C2](../requirements/SD-CSV-02.md), [C3](../requirements/SD-CSV-03.md), [O1](../requirements/SD-OPS-01.md), [O2](../requirements/SD-OPS-02.md), [O3](../requirements/SD-OPS-03.md), [BLD1](../requirements/SD-BUILD-01.md), [BLD2](../requirements/SD-BUILD-02.md), [BLD4](../requirements/SD-BUILD-04.md), [BLD5](../requirements/SD-BUILD-05.md) | 16 scenarios covering external input, canonical writes, configuration, sessions, builds and delivery. |
| 3 | [D4](../requirements/SD-DOC-04.md), [D5](../requirements/SD-DOC-05.md), [P4](../requirements/SD-STATE-04.md), [P6](../requirements/SD-STATE-06.md), [E1](../requirements/SD-OUT-01.md), [E2](../requirements/SD-OUT-02.md), [O4](../requirements/SD-OPS-04.md), [O5](../requirements/SD-OPS-05.md), [L1](../requirements/SD-LIB-01.md), [L2](../requirements/SD-LIB-02.md), [L3](../requirements/SD-LIB-03.md), [L4](../requirements/SD-LIB-04.md) | 12 scenarios plus all remaining operations and contracts, including paths outside the initial model. |

Use the earliest applicable group for an overlapping operation in a profile. For example, a library function contributing to rollback in O7 participates in that guarantee in stage 1. Its independent API contracts keep their own scopes. A relevant change can bring an operation into scope sooner. For a newly discovered path, identify its owner, profile and group and check when the obligation applied there. Keep unknown coverage visible, including automation and [G01–G09](../verification/coverage-review.md).

**Timing remains open.** No calendar limits were set on preparing the documents. Neither their commit nor completion of a review activates an obligation. An effective decision needs the owner, edition, affected lines, profiles, responsible parties, effective times and scope through the final group. Keep previous decisions when the schedule changes. Full introduction means no scope remains deferred. It does not demonstrate completed review, remediation or compliance.

<a id="decisions"></a>
## Evidence and decisions

Apply the existing [gates and exception procedure](../../conventions/security-engineering-convention.md#gates). A maintainer decides on merge and the release owner assesses the exact candidate and targets. Project owner approval is required for significant residual risks and individual exceptions. A debt record or risk acceptance does not waive an obligation.

In the [review](../verification/review-template.md), distinguish an existing defect, a newly introduced or worsened defect and a partially corrected one. An uncovered violation of a binding MUST or MUST NOT still blocks the dependent action after a partial fix. Assess confirmed harm even without a dedicated rule. Keep hypotheses, optional improvements, unexamined paths, unresolved applicability and missing proof distinct. Follow [private reporting](../../../.github/SECURITY.md) for sensitive details.

A known blocker takes precedence (FAIL). Without one, missing mandatory proof yields NOT VERIFIED. Both stop the action in question. To resume, verify a correction, obtain missing proof or establish that a permitted, approved exception still covers the deviation. Reassess the remaining criteria. Track retest ownership and the search for analogous cases in the existing finding and remediation records.
