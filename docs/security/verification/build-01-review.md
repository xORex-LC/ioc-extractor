# SD-BUILD-01 · Build inputs and executable dependencies

[Русская версия](../ru/verification/build-01-review.md) · [SD-BUILD-01](../requirements/SD-BUILD-01.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#build-01)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Build maintainers

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#build-01) · [THREAT-REGISTER](../THREAT-REGISTER.md#build-01) · [RISK-REGISTER](../RISK-REGISTER.md#build-01)

4–6 · [Design options](../requirements/SD-BUILD-01.md#owners) · [Recovery](../requirements/SD-BUILD-01.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Wrapper selects Maven 3.9.9. Parent targets Java 21. build.sh runs parallel verify and records tree identity. BLD4 consumes packaged libraries. Reactor dependency trees exclude plugin execution and do not establish shipped bytes.

[pom.xml](../../../pom.xml), [maven-wrapper.properties](../../../.mvn/wrapper/maven-wrapper.properties), [build.sh](../../../tools/ci/build.sh), [release-licenses.py](../../../tools/ci/release-licenses.py)

ArchitectureTest covers module boundaries and license tests exercise inventory checks. Build owners need independent provenance for resolved plugins and each shipped archive.

[ArchitectureTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/ArchitectureTest.java), [release-licenses-test.py](../../../tools/tests/release-licenses-test.py)

**FIND-BUILD-11** · Medium · Build maintainers · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#build-01) · [Return criteria](../requirements/SD-BUILD-01.md#acceptance)

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · RISK-BUILD-11**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
