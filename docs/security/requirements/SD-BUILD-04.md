# SD-BUILD-04 · Application release identity

[Русская версия](../ru/requirements/SD-BUILD-04.md) · [Review](../verification/build-04-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#build-04)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-14 · SI-2 · 440b1d51 |
| Owner for all clauses | Release owner |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#build-04) · [RISK-REGISTER](../RISK-REGISTER.md#build-04) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B3 B4 B6 · Tag push or manual dispatch → validated source → archive and digest → privileged draft → release owner and installer O6. Trust includes repository tag controls.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-BUILD-04.1 | TRUST · MUST · Critical | RISK-BUILD-41 | Build and recovery verify the same tag object, commit, version and release notes before writing a draft. |
| SD-BUILD-04.2 | REC · MUST · High | RISK-BUILD-42 | Verify digest and destination state before repair. Stop on contradictory or already published identity. For a draft upload only missing assets and reject same-name byte differences. An identical public release permits read-only verification. |
| SD-BUILD-04.3 | REC · MUST · High | RISK-BUILD-43 | Identify disputed releases by version, source revision and digest. Suspend promotion, notify operators through an authenticated channel and require independently re-established trust before resuming. |

<a id="owners"></a>
## 3. Responsibilities and options

Release owner to retain independent digest verification or adopt stronger signed provenance with key management cost. Sidecars alone share delivery trust.

The release owner records the disputed digest and all destinations. Operations inventories installed copies. A distribution notice is insufficient for offline installations. Assign a contact and response deadline per supported channel.

<a id="failure"></a>
## 4. Failure and recovery

On interruption recheck remote tag and existing assets before retry. Do not overwrite a public release or treat draft creation as publication.

Build evidence → distribution → operator cache. Preserve contested bytes and identity. Block reuse and same-version replacement pending disposition. Evaluate installed copies separately.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [release.yml](../../../.github/workflows/release.yml), [prepare-release-artifacts.sh](../../../packaging/prepare-release-artifacts.sh) | [tools-contract-test.sh](../../../tools/tests/tools-contract-test.sh) | B-01, C-01 |
| .2 | [publish-release-draft.sh](../../../packaging/publish-release-draft.sh) | [tools-contract-test.sh](../../../tools/tests/tools-contract-test.sh), [packaging-contract-test.sh](../../../packaging/tests/packaging-contract-test.sh) | B-02, C-01 |
| .3 | [G09](../verification/coverage-review.md#g09) · Proposed control | Local release simulations cannot demonstrate notification receipt or removal of trust at installed clients. | B-03, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#build-04) · [Controls, tests and limits](../verification/build-04-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Compare a valid annotated tag with mismatched source metadata in a local fixture. Verify no draft write on disagreement. Include two commits with the same tree. At the writer compare the approved tag object, commit and notes digest again. Distinguish build-only dispatch. |
| B-02 | .2 | Check complete and interrupted sets. Combine a missing archive or stale notes with a conflicting checksum. Require refusal before any write. For an allowed repair add only missing files, interrupt and recheck all bytes and notes on retry. |
| B-03 | .3 | In a simulation dispute a matching cached artifact, then present conflicting evidence. Require a hold and traceable notification. Resume only with a newly authorized reference. |
| C-01 | All | Release owner compares downloaded hashes to independently retained build evidence and confirms protected tag identity. Rehearse operator acknowledgement, unavailable channel escalation, key rotation and clean client resolution with BLD5 without public writes. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/build-04-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-13 · Proposed .3 and B-03. Extend C-01. Approval pending.

2026-12-14 · Refined B-02 for mixed draft state after [G09](../verification/build-04-review.md#g09). Owner decision pending.

2026-12-14 · Refined B-01 after the [review](../verification/build-04-review.md#residual).
