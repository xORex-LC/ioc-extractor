# SD-BUILD-04 · Application release identity

[Русская версия](../ru/verification/build-04-review.md) · [SD-BUILD-04](../requirements/SD-BUILD-04.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#build-04)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Release owner

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#build-04) · [THREAT-REGISTER](../THREAT-REGISTER.md#build-04) · [RISK-REGISTER](../RISK-REGISTER.md#build-04)

4–6 · [Design options](../requirements/SD-BUILD-04.md#owners) · [Recovery](../requirements/SD-BUILD-04.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

release.yml selects v* pushes or manual input. Draft job requires build, doc-links and packaging-contracts and grants contents write. Script verifies archive sidecar and checks existing draft identity. BLD3 evidence is a separate obligation.

[release.yml](../../../.github/workflows/release.yml), [prepare-release-artifacts.sh](../../../packaging/prepare-release-artifacts.sh), [publish-release-draft.sh](../../../packaging/publish-release-draft.sh), [RELEASE-PROCESS.md](../../../docs/RELEASE-PROCESS.md)

Shell fixtures check annotated-tag refetch and recovery checkout. Release owner must verify actual release bytes and permissions separately.

[tools-contract-test.sh](../../../tools/tests/tools-contract-test.sh), [packaging-contract-test.sh](../../../packaging/tests/packaging-contract-test.sh)

**FIND-BUILD-41** · Medium · Release owner · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#build-04) · [Return criteria](../requirements/SD-BUILD-04.md#acceptance)

**FIND-BUILD-43** · Medium · Release owner · Local release simulations cannot demonstrate notification receipt or removal of trust at installed clients. [G09](coverage-review.md#g09) · [B-03, C-01](../requirements/SD-BUILD-04.md#acceptance)

<a id="g09"></a>
### G09 · What survives a failed repair?

2026-12-14 · `440b1d51` · SI-2 · Read-only verification of the [recorded release](../../../.github/release-evidence/0.3.0.md#published-release-2026-12-05) found the same annotated `v0.3.0` object locally and remotely (`cc2ad083`, commit `b98072e2`). Release text matched after normalizing line endings and trailing whitespace. The downloaded archive matched the recorded SHA-256 and sidecar. All four payload hashes matched its manifest. This checks one historical release. The record and distribution share repository authority. [O6](ops-06-review.md#g09) sampled a different installation.

**FIND-BUILD-41 · B-02 partially failed.** Eight offline cases used the real draft helper and a local substitute for GitHub. It rejected a wrong version or checksum, repaired a missing draft checksum, left matching public files unchanged and refused incomplete public assets. A conflicting file survived. In two mixed cases the helper first edited draft metadata or added a missing archive, then stopped on a conflicting checksum. The failed operation can leave a changed draft. No publication occurred.

The build checks the annotated tag and commit. The writer checks out the tag again and checks the archive digest. Require the same tag object, commit and notes at write time. The release owner should compare the whole destination before any edit and reread it after interruption or concurrent change. [B-02](../requirements/SD-BUILD-04.md#acceptance) remains open.

**FIND-BUILD-43 · B-03 and C-01.** In a withdrawal exercise on paper, a disputed digest puts even matching cached copies on hold. Record affected installations and [library destinations](build-05-review.md#g09), escalate missing acknowledgements and require a newly authorized independent reference before reuse. No notification, key rotation or client withdrawal was exercised.

<a id="residual"></a>
### BLD4 · From tag admission to the draft writer

2026-12-14 · `440b1d51` · SI-2 · B-01 and C-01, partial. Seven isolated cases ran the [identity step](../../../.github/workflows/release.yml#L53) with local Git repositories, a fixed Maven version response and the real [version check](../../../packaging/prepare-release-artifacts.sh#L32). Push and manual draft admission accepted the matching annotated tag. The step rejected a missing tag, a lightweight tag, a version mismatch and a different commit with the same tree. A build-only dispatch accepted a version match without requiring the tagged commit. The [writer condition](../../../.github/workflows/release.yml#L174) excludes this mode. No draft operation ran in these cases.

For [release run 47515572361](https://github.com/xORex-LC/ioc-extractor/actions/runs/47515572361) the draft job checked out `b98072e2` and reported contents write access. Artifact 15931590685 matched its GitHub ZIP digest. Both files inside matched the retained application archive and checksum file, and the published asset digests matched both files. The [0.3.0 record](../../../.github/release-evidence/0.3.0.md#published-release-2026-12-05) agrees. This is one historical chain under shared repository authority.

**RISK-BUILD-41 stays High.** The [build outputs](../../../.github/workflows/release.yml#L29) pass the tag name and archive digest. At the second checkout the writer needs the approved tag object, commit and notes digest as well. Recommend checking all identities and the entire destination before the first write. This costs a second read and still requires reconciliation if state changes during repair. [FIND-BUILD-41 and the B-02 deviation](#g09) remain open. Recheck after workflow, ref protection or publication changes.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · RISK-BUILD-41**. The SD-BUILD-04.2 mismatch under RISK-BUILD-42 also remains open. Resolve the failed case, findings and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
