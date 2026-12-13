# SD-BUILD-03 · Dependency assessment

[Русская версия](../ru/verification/build-03-review.md) · [SD-BUILD-03](../requirements/SD-BUILD-03.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#build-03)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · CI and security maintainers

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#build-03) · [THREAT-REGISTER](../THREAT-REGISTER.md#build-03) · [RISK-REGISTER](../RISK-REGISTER.md#build-03)

4–6 · [Design options](../requirements/SD-BUILD-03.md#owners) · [Recovery](../requirements/SD-BUILD-03.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Workflow restricts manual candidates to main and release-* branches. Update uses SECURITY CHECKS. Offline scan disables autoUpdate, Assembly and OSS Index analyzers and requests HTML/JSON with CVSS threshold 7.0. O6 owns the JDK separately. Maven may still resolve build dependencies.

[dependabot.yml](../../../.github/dependabot.yml), [dependency-security.yml](../../../.github/workflows/dependency-security.yml), [dependency-security.sh](../../../tools/ci/dependency-security.sh), [consumer-security.py](../../../tools/ci/consumer-security.py), [pom.xml](../../../pom.xml)

Shell contracts check missing database and missing key handling. CI owner must attest feed currency, coverage and suppression decisions separately.

[tools-contract-test.sh](../../../tools/tests/tools-contract-test.sh)

**FIND-BUILD-31** · Medium · CI and security maintainers · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#build-03) · [Return criteria](../requirements/SD-BUILD-03.md#acceptance)

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
