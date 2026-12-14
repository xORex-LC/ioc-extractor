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

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · RISK-OPS-61**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
