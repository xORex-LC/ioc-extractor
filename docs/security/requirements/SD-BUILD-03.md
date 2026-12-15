# SD-BUILD-03 · Dependency assessment

[Русская версия](../ru/requirements/SD-BUILD-03.md) · [Review](../verification/build-03-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#build-03)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-14 · SI-2 · 398bdba1 |
| Owner for all clauses | CI and security maintainers |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#build-03) · [RISK-REGISTER](../RISK-REGISTER.md#build-03) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B3 B4 · Dependabot and reviewed updates → Maven graph. Scheduled or manual workflow → NVD refresh → reactor and standalone consumer assessment → release review.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-BUILD-03.1 | DATA · MUST · High | RISK-BUILD-31 | Require both scopes and applicable feed freshness. Reject incomplete evidence and disposition threshold findings explicitly. |
| SD-BUILD-03.2 | TRUST · MUST · High | RISK-BUILD-32 | Restrict the key to authorised refresh. Keep its value out of command arguments and reports. |

<a id="owners"></a>
## 3. Responsibilities and options

Security owner to preserve candidate scans alongside scheduled checks. Reusing an older scan saves time but loses exact graph evidence.

<a id="failure"></a>
## 4. Failure and recovery

Keep refresh failures separate from scan failures. Preserve attribution across branch jobs and never substitute an older successful report for missing evidence.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [dependency-security.yml](../../../.github/workflows/dependency-security.yml), [dependency-security.sh](../../../tools/ci/dependency-security.sh), [consumer-security.py](../../../tools/ci/consumer-security.py), [pom.xml](../../../pom.xml) | [tools-contract-test.sh](../../../tools/tests/tools-contract-test.sh) | B-01, C-01 |
| .2 | [dependency-security.yml](../../../.github/workflows/dependency-security.yml), [dependency-security.sh](../../../tools/ci/dependency-security.sh) | [tools-contract-test.sh](../../../tools/tests/tools-contract-test.sh) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#build-03) · [Controls, tests and limits](../verification/build-03-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Compare complete reports with missing consumer output and an unresolved threshold case. Only the complete cleared set qualifies. Reject a skipped job, a mismatched target or runtime hash, and an unresolved score of exactly 7.0. |
| B-02 | .2 | Use synthetic job metadata to check absence in scan and reports. Missing required update credential must fail explicitly. Verify the selected branch and exercise missing data and both scanner failures independently. |
| C-01 | All | CI owner correlates each protected run with revision, database timestamps and both inventories before release. Test a complete report just beyond the approved advisory age. Withhold clearance. Require separate assessment of installed JDK, native code and plugins. Record the workflow and checkout commits separately. Reconcile the archive digest, reported hashes and distributed files. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/build-03-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-14 · Clarified acceptance after [focused verification](../verification/build-03-review.md#reports). C-01 remains open.
