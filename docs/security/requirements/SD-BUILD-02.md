# SD-BUILD-02 · CI authority and report handoff

[Русская версия](../ru/requirements/SD-BUILD-02.md) · [Review](../verification/build-02-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#build-02)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-14 · SI-3 · 440b1d51 |
| Owner for all clauses | Repository and CI owners |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#build-02) · [RISK-REGISTER](../RISK-REGISTER.md#build-02) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B3 B4 · PR or push → checkout and jobs → reports → branch decision. Scheduled or manual test pilots have separate runs. Treat contributor code as untrusted.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-BUILD-02.1 | TRUST · MUST · Critical | RISK-BUILD-21 | Keep untrusted execution outside publishing identities. Limit reporting permissions to the intended job. |
| SD-BUILD-02.2 | DATA · MUST · High | RISK-BUILD-22 | Require current mandatory job results before merge. Keep skipped, cancelled and advisory outcomes distinct. |
| SD-BUILD-02.3 | TRUST · MUST · High | RISK-BUILD-23 | Require independent authorization of changes to mandatory checks against the previously trusted policy before relying on their results. |

<a id="owners"></a>
## 3. Responsibilities and options

Prefer protected owner review where independent reviewers are available. Otherwise hold affected claims for a separate, attributable comparison against the trusted revision. A check running from the changed checkout cannot grant this approval.

Owners to keep advisory reporting separate or require an external check after proving availability. The latter adds an external outage dependency.

<a id="failure"></a>
## 4. Failure and recovery

Discard stale results after cancellation. Recheck exact head on retry. External reporting failure cannot override local coverage failure.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [ci.yml](../../../.github/workflows/ci.yml), [test-pilots.yml](../../../.github/workflows/test-pilots.yml) | [tools-contract-test.sh](../../../tools/tests/tools-contract-test.sh) | B-01, C-01 |
| .2 | [ci.yml](../../../.github/workflows/ci.yml), [codecov.sh](../../../tools/ci/codecov.sh), [branch-ruleset.json](../../../.github/repository-controls/branch-ruleset.json), [tag-ruleset.json](../../../.github/repository-controls/tag-ruleset.json) | [tools-contract-test.sh](../../../tools/tests/tools-contract-test.sh) | B-02, C-01 |
| .3 | PR and status rules identify checks. Independent approval of the policy delta remains unproved. | tools-contract-test.sh checks selected workflow properties. | B-03, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#build-02) · [Controls, tests and limits](../verification/build-02-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Compare PR and reporting job permission manifests. Reject a fixture granting publishing authority to test jobs. |
| B-02 | .2 | Replay synthetic run records with one cancelled consumer check and an older success. Accept only the complete current set. Bind the PR head, merge parents, workflow, attempt and check provider. Reject missing, duplicate, neutral or unrelated records for required work. |
| B-03 | .3 | Compare unchanged policy, reviewed change, missing approval and a further change after approval. Include leaf scripts, rules and baselines. Only unchanged or exactly reviewed criteria qualify. C-01 confirms effective protections and evidence on the protected ref. |
| C-01 | All | Repository owner checks effective rules and signed-in run metadata for protected refs without revealing tokens. Bind required results and report origin to the exact SHA and job identity. Verify token scope separately from telemetry. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/build-02-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-14 · Refined B-02 after the [review](../verification/build-02-review.md#residual).

2026-12-14 · SI-3 baseline review. Proposed .3 and [B-03](../verification/build-02-review.md#policy-change). Owner approval and execution pending.
