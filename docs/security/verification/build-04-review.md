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

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · RISK-BUILD-41**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
