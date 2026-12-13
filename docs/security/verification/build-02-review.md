# SD-BUILD-02 · CI authority and report handoff

[Русская версия](../ru/verification/build-02-review.md) · [SD-BUILD-02](../requirements/SD-BUILD-02.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#build-02)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Repository and CI owners

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#build-02) · [THREAT-REGISTER](../THREAT-REGISTER.md#build-02) · [RISK-REGISTER](../RISK-REGISTER.md#build-02)

4–6 · [Design options](../requirements/SD-BUILD-02.md#owners) · [Recovery](../requirements/SD-BUILD-02.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

ci.yml defaults to contents read. Separate coverage-reporting has id-token write for Codecov. Local verification and combined library consumer checks supply distinct evidence. Repository files describe intended rules only.

[ci.yml](../../../.github/workflows/ci.yml), [test-pilots.yml](../../../.github/workflows/test-pilots.yml), [codecov.sh](../../../tools/ci/codecov.sh), [branch-ruleset.json](../../../.github/repository-controls/branch-ruleset.json), [tag-ruleset.json](../../../.github/repository-controls/tag-ruleset.json)

Shell fixtures check coverage commands and informational settings. CI owner must compare actual PR permissions, repository rules and run identities.

[tools-contract-test.sh](../../../tools/tests/tools-contract-test.sh)

**FIND-BUILD-21** · Medium · Repository and CI owners · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#build-02) · [Return criteria](../requirements/SD-BUILD-02.md#acceptance)

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · RISK-BUILD-21**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
