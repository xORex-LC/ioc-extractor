# SD-OPS-06 · Installed execution boundary

[Русская версия](../ru/verification/ops-06-review.md) · [SD-OPS-06](../requirements/SD-OPS-06.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-06)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Packaging and host operations

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#ops-06) · [THREAT-REGISTER](../THREAT-REGISTER.md#ops-06) · [RISK-REGISTER](../RISK-REGISTER.md#ops-06)

4–6 · [Design options](../requirements/SD-OPS-06.md#owners) · [Recovery](../requirements/SD-OPS-06.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

ioc_verify_archive checks SHA-256. Installer pins Temurin 21.0.11+10 by architecture or accepts custom digest or system Java. ExecStart pins release. ProtectSystem=strict allows var and dataframe writes, MemoryMax=1G.

[install.sh](../../../packaging/install.sh), [install-layout.sh](../../../packaging/install-layout.sh), [ioc-extractor.service](../../../packaging/templates/ioc-extractor.service)

Shell checks inspect unit and directories. ParserBundleIT checks sibling worker and sentinel. Operations must qualify installed limits and Java identity.

[packaging-contract-test.sh](../../../packaging/tests/packaging-contract-test.sh), [ParserBundleIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/ParserBundleIT.java)

**FIND-OPS-61** · Medium · Packaging and host operations · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#ops-06) · [Return criteria](../requirements/SD-OPS-06.md#acceptance)

<a id="g09"></a>
### G09 · What actually runs?

2026-12-14 · `440b1d51` · SI-2 · On a clean checkout, all 20 ParserBundleIT cases passed, including missing sibling and packaged sentinel checks. Packaging, local build and activation fixtures passed. [Archive verification](build-04-review.md#g09) covers a separate public release.

On one existing Linux host the unit pinned the same directory that the CLI resolved via `current` at inspection. Both JAR hashes matched its format 1 manifest, `0.3.0-SNAPSHOT` at `489d9457`, protocol 2. Both launchers selected system Java. The on-disk installation reported Ubuntu OpenJDK 21.0.13.1. The running JVM image and its patch history remain unconfirmed.

The active service used an unprivileged account, strict system protection and writable state and projection paths. The service group lacked write permission on the release path. A separate operator ACL allowed changes to parent directories. The parent cgroup showed 768 MiB high, 1 GiB maximum, two CPUs of quota and 512 tasks. A CLI heap limit alone cannot establish the same boundary. Operations must check approved Java origin and advisories, operator rights, actual write refusal, restart and child accounting under load. This read-only sample had no active worker.

<a id="residual"></a>
### O6 · Which executable did the readiness check identify?

2026-12-14 · `440b1d51` · SI-2 · Partial B-01. The [development packager](../../../packaging/prepare-release-artifacts.sh#L169) refused a pair reporting `development` instead of the requested commit. A separate offline build from the exported revision with the full commit embedded produced a local format 1 archive. The [unpacker](../../../packaging/release-bundle.sh#L75) rejected a wrong digest before extraction. With the matching digest the files verified. Removing the worker failed verification and restoring the original passed.

The same pair passed `--ioc.check-parser` on Temurin 21.0.11+10 and Ubuntu OpenJDK 21.0.13.1+2. The four receipt fields matched the manifest on both runs. The Java launchers and module images had different hashes. The [reader](../../../adapters/adapter-source-process/src/main/java/com/iocextractor/adapter/out/source/process/ProcessSourceReader.java#L81) resolves the child executable from the parent’s `java.home`. The receipt establishes application identity and protocol compatibility only within the tested environment.

**RISK-OPS-61.** Retain Low × Critical = High assuming protected distribution and host administration. Substituted executables inherit service authority. Compare the archive with an independently authorized release reference. For a [fresh JDK](../../../packaging/install.sh#L294) the installer compares the archive digest. Reuse checks a saved digest marker and Java major version. System Java selection checks the major version. None of these checks alone authenticates the running image. Operations should verify approved origin and patch status for both JVMs on activation and after updates. For Temurin, [publisher signatures](https://adoptium.net/installation/archives/) can support origin checks. For system Java, retain the package source and update record. Hold an unverified profile pending review.

**Scope across O1, O3 and O6.** A filtered offline Maven run on Temurin 21.0.11+10 passed 157 Surefire and 104 Failsafe tests in 27 classes without skips. The separate packaging and simulated activation/rollback suites passed. No installation, independent publisher verification, runtime advisory assessment or live check of process limits and write permissions. FIND-OPS-61 remains open. No new release or CI decision.

<a id="advisories"></a>
### B-03 · Runtime patch status

2026-12-14 · `440b1d51` · **FIND-OPS-63 · High · Confirmed** version
exposure and missing disposition. [Installer defaults](../../../packaging/install.sh#L284)
for both architectures and this assessment’s Maven JVM select Temurin
21.0.11+10. OpenJDK lists 21.0.11 in the affected range on
[July 21](https://openjdk.org/groups/vulnerability/advisories/2026-07-21).
The 21 column also calls for review of
[August 18](https://openjdk.org/groups/vulnerability/advisories/2026-08-18),
[October 20](https://openjdk.org/groups/vulnerability/advisories/2026-10-20),
[October 21](https://openjdk.org/groups/vulnerability/advisories/2026-10-21),
[October 24](https://openjdk.org/groups/vulnerability/advisories/2026-10-24)
and [November 17](https://openjdk.org/groups/vulnerability/advisories/2026-11-17).
Examples include CVE-2026-91403 in java.security and CVE-2026-114938 in the
HotSpot compiler. Parent and worker both run Java code. Parser contracts
and Maven SCA cannot establish a vendor backport or reachability of a
particular defect. No exploitability or installed-host finding is inferred.

Confirm vendor fixes for the exact build, qualify a patched replacement
where necessary and verify both running images after restart. Local shell
Java reported Ubuntu 21.0.13.1. This observation covers neither system Java
on another host nor GitHub runners. Hold clearance of the default profile
pending B-03 and C-01.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · RISK-OPS-61**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
