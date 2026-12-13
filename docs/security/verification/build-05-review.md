# SD-BUILD-05 · Library publication and recovery

[Русская версия](../ru/verification/build-05-review.md) · [SD-BUILD-05](../requirements/SD-BUILD-05.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#build-05)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Library release owners

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#build-05) · [THREAT-REGISTER](../THREAT-REGISTER.md#build-05) · [RISK-REGISTER](../RISK-REGISTER.md#build-05)

4–6 · [Design options](../requirements/SD-BUILD-05.md#owners) · [Recovery](../requirements/SD-BUILD-05.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Workflow uses LIBRARY PUBLISHING and retains signed-library before repository writes. Resume selects prior evidence by run ID. read_bundle checks identity.json and file inventory. Events adapter requires matching core. Qualification consumes remote artifacts separately.

[library-publication.yml](../../../.github/workflows/library-publication.yml), [library-publication.py](../../../tools/ci/library-publication.py), [library-api.py](../../../tools/ci/library-api.py), [library-api-baselines.json](../../../tools/ci/library-api-baselines.json)

Publication fixtures cover changed bytes, unexpected entries and component mismatch. API fixtures check incompatible consumers. Owners must attest environment protection, actual repository bytes and downstream consumption.

[library-publication-test.py](../../../tools/tests/library-publication-test.py), [library-api-test.py](../../../tools/tests/library-api-test.py)

**FIND-BUILD-51** · Medium · Library release owners · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#build-05) · [Return criteria](../requirements/SD-BUILD-05.md#acceptance)

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · RISK-BUILD-51**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
