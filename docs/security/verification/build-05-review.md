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

<a id="g09"></a>
### G09 · Signing, resumption and consumers

2026-12-14 · `440b1d51` · SI-2 · All 247 offline publication tests passed. They include disposable GPG signing, rejection of foreign or changed inputs, conflict before upload, partial Central visibility, resumption without re-upload and an exact events core receipt for the Spring adapter. No library API or version change.

Read-only comparison matched all seven annotated library tag objects. Six selected 0.3.0-rc.1 and Trusted Time selected 0.3.0. Both events tags selected `46c91441`. LIBRARY PUBLISHING required review and allowed `release-*` branches. Only the publish job requests package writes. These settings cannot attest approval of a particular run.

For each of GitHub Packages and Maven Central, retain the original signed bundle and prove digest, signing authority and clean consumer resolution separately. The [local consumer scan](build-03-review.md#g09) uses temporary inputs. Publication owners must rehearse rotation and [withdrawal](build-04-review.md#g09) including downstream caches. No remote signing, upload or consumer qualification in G09.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · RISK-BUILD-51**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
