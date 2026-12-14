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

<a id="g09"></a>
### G09 · From Maven scopes to packaged bytes

2026-12-14 · `440b1d51` · SI-2 · Clean checkout with a populated local cache, Maven 3.9.9 and Temurin 21.0.11+10. The wrapper properties select a distribution URL without an expected distribution SHA-256. Build owners still need approved digests, plugin and tool origins, and a cold-cache comparison.

| Executable | Comparison with Maven dependency trees |
| --- | --- |
| Boot | 130 compile or runtime entries, 110 test entries. Of 120 nested JARs, 119 matched resolved files by SHA-256. The remaining jarmode tools matched the loader tools resource. Ten classless starters and the optional configuration processor were outside the archive. |
| Parser | 96 compile or runtime entries, 17 test entries. All 88 staged external JARs matched resolved bytes. The other eight inputs came from the reactor. Across these inputs and the worker itself all 31,801 distinct class paths and hashes matched the shaded archive after excluding module descriptors. The sibling copy matched the executable. |

The license inventory recorded 170 dependencies. Removing Tika core from a separate staging copy caused rejection. The class comparison excludes service descriptors and other resources. Inspect merge rules and native inputs separately. The [scan](build-03-review.md#g09) has its own scope.

<a id="residual"></a>
### BLD1 · What is verified on reuse?

2026-12-14 · `440b1d51` · SI-2 · B-01 and C-01, partial. The [wrapper](../../../mvnw#L153) starts an installed Maven before the [download check](../../../mvnw#L226). The [Windows script](../../../mvnw.cmd#L102) has the same order by inspection. The project still specifies a [URL only](../../../.mvn/wrapper/maven-wrapper.properties). The following pins existed only in a temporary Linux copy.

| Isolated invocation of `mvnw -v` | Result |
| --- | --- |
| Empty cache, wrong expected digest | Rejected before installation |
| Empty cache, matching digest | Installed Maven 3.9.9 |
| Same installation, changed expectation | Started without downloading or comparing the archive again |

A local download substitute returned the unchanged Central ZIP. Its SHA-512 matched the [Apache archive](https://archive.apache.org/dist/maven/maven-3/3.9.9/binaries/apache-maven-3.9.9-bin.zip.sha512). All 90 distribution files matched both installations by SHA-256, excluding the wrapper URL marker. Of 20 distinct build plugin coordinates in 35 effective POMs, 14 matched goal prefixes and versions in the [G09](#g09) verify log. Their local descriptors matched the coordinates and their current JAR hashes matched fresh reads from Central. This comparison cannot establish which bytes ran earlier or cover plugin dependencies.

**RISK-BUILD-11 stays High.** A changed tool runs before project checks. Build owners should pin reviewed downloads and either provision an isolated installation or verify its contents before reuse. Recheck on cache writer, mirror or tool changes. FIND-BUILD-11 remains open for independently authorized inputs, JDK and plugin dependency provenance. No Windows execution or clean reactor rebuild here.

**FIND-BUILD-11 · B-02 and C-01 · Final application archive.** The [application build](../../../.github/workflows/release.yml#L100) uses the complete reactor. In the [0.3.0 archive](build-04-review.md#residual) the nested Trusted Time JAR differed in SHA-256 from the [signed Central JAR](build-05-review.md#residual). All 25 files, including 21 classes, matched by path and content. Entry order and timestamps differed. The Central signature failed against the nested JAR. The isolated Central consumer proves a separate build.

For [final integration](../../../docs/RELEASE-PROCESS.md#library-changes-required-by-a-service-feature), compare the actual nested JAR with the authorized release before promotion. Preserve its own digest and origin. A matching inventory does not transfer a signature. The release owner must resolve differences before claiming use of the signed binary. No code change was observed in this comparison.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · RISK-BUILD-11**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
