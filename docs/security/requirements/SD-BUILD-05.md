# SD-BUILD-05 · Library publication and recovery

[Русская версия](../ru/requirements/SD-BUILD-05.md) · [Review](../verification/build-05-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#build-05)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-14 · SI-2 · 440b1d51 |
| Owner for all clauses | Library release owners |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#build-05) · [RISK-REGISTER](../RISK-REGISTER.md#build-05) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B3 B4 B6 · Manual component and tag → admission → bundle → protected signing and repository operations → consumer qualification L1–L4.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-BUILD-05.1 | TRUST · MUST · Critical | RISK-BUILD-51 | Verify selected coordinates, source, allowed dependencies and exact file set before signing. Keep keys out of outputs. |
| SD-BUILD-05.2 | REC · MUST · High | RISK-BUILD-52 | Require immutable bundle identity on resume and separate consumer evidence for every supported destination. |

<a id="owners"></a>
## 3. Responsibilities and options

Maintainers should retain immutable recovery bundles or issue a new version after inconsistent publication. Rebuilding the same version sacrifices byte identity.

<a id="failure"></a>
## 4. Failure and recovery

After partial publication preserve signed bytes and reconcile each repository. Do not regenerate signatures during resume. Qualification remains open on propagation delays. Staging alone cannot trigger remote qualification. Check successful publication in publish mode.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [library-publication.yml](../../../.github/workflows/library-publication.yml), [library-publication.py](../../../tools/ci/library-publication.py) | [library-publication-test.py](../../../tools/tests/library-publication-test.py) | B-01, C-01 |
| .2 | [library-publication.yml](../../../.github/workflows/library-publication.yml), [library-publication.py](../../../tools/ci/library-publication.py), [library-api.py](../../../tools/ci/library-api.py), [library-api-baselines.json](../../../tools/ci/library-api-baselines.json) | [library-publication-test.py](../../../tools/tests/library-publication-test.py), [library-api-test.py](../../../tools/tests/library-api-test.py) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#build-05) · [Controls, tests and limits](../verification/build-05-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Compare matching and foreign component fixtures and a changed POM. Only admitted bytes reach a signing stub. Inspect synthetic logs for marker absence. |
| B-02 | .2 | Simulate one completed destination and one pending. Verify no rewrite, refuse divergent bytes and require exact events pairing on qualification. |
| C-01 | All | Publication owner verifies environment approval, signatures, repository digests and clean consumer resolution at the selected version. Simulate key rotation and notification to downstream consumers. Recheck each destination independently. Record approval for the exact run and attempt. Check each transport digest separately, then compare the manifest, paths and signed bytes across attempts. Verify signer authority independently. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/build-05-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-14 · Refined C-01 after the [review](../verification/build-05-review.md#residual).
