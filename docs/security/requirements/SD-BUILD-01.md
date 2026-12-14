# SD-BUILD-01 · Build inputs and executable dependencies

[Русская версия](../ru/requirements/SD-BUILD-01.md) · [Review](../verification/build-01-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#build-01)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-14 · SI-2 · 440b1d51 |
| Owner for all clauses | Build maintainers |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#build-01) · [RISK-REGISTER](../RISK-REGISTER.md#build-01) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B3 B4 · Contributors and repositories → Maven wrapper and plugins → reactor, TCK and test fixtures → paired archives and reports. Trust includes the build JDK and cache.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-BUILD-01.1 | TRUST · MUST · Critical | RISK-BUILD-11 | Builder records origin and verifies approved tool and component identities before privileged use. Withhold promotion on mismatch. |
| SD-BUILD-01.2 | DATA · MUST · High | RISK-BUILD-12 | Record runtime, test and build inventories separately. Explain differences against packaged bytes before publication. |

<a id="owners"></a>
## 3. Responsibilities and options

Maintainers must choose independent digest evidence under planned SEC-SCA-5 or retain repository trust with explicit risk. Digest updates add review cost.

<a id="failure"></a>
## 4. Failure and recovery

Preserve failed reports. Rebuild after input changes. Do not mix outputs from concurrent runs or include fixtures in production bundles.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [pom.xml](../../../pom.xml), [maven-wrapper.properties](../../../.mvn/wrapper/maven-wrapper.properties), [build.sh](../../../tools/ci/build.sh) | [ArchitectureTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/ArchitectureTest.java) | B-01, C-01 |
| .2 | [pom.xml](../../../pom.xml), [release-licenses.py](../../../tools/ci/release-licenses.py) | [release-licenses-test.py](../../../tools/tests/release-licenses-test.py) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#build-01) · [Controls, tests and limits](../verification/build-01-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Compare clean and prefilled caches against independent expected digests. Mismatched fixtures must stop before promotion. Change the expected digest after a successful install. Compare installed files and verify cache ownership before reuse. |
| B-02 | .2 | Compare both JAR inventories against runtime scopes and remove one fixture entry. Require an unexplained difference to block admission. Compare each claimed published library inside the final application with the signed file by digest. Record entry-level comparisons separately. |
| C-01 | All | Build owner compares candidate checksums, resolved coordinates and actual nested libraries in an isolated builder. For the shaded worker compare staged dependencies, metadata and classes. Only the Boot archive uses nested libraries here. Include wrapper, JDK and plugin origins and shaded parser classes. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/build-01-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-14 · Refined B-01 and B-02 after the [review](../verification/build-01-review.md#residual).
