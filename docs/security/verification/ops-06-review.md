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

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · RISK-OPS-61**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
