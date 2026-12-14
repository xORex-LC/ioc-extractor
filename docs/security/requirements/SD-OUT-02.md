# SD-OUT-02 · Immutable export and identity

[Русская версия](../ru/requirements/SD-OUT-02.md) · [Review](../verification/out-02-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#out-02)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-13 · SI-2 · 6899d35d |
| Owner for all clauses | Export, JDBC and CSV |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#out-02) · [RISK-REGISTER](../RISK-REGISTER.md#out-02) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B5 B6 · CLI export or daemon → configured profile → canonical snapshot → staging → final slice for E3. Assume exclusive control of export root.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-OUT-02.1 | DATA · MUST · High | RISK-OUT-21 | Writer publishes atomically within the profile. Catalog consumers reject inconsistent marker, manifest or file set. |
| SD-OUT-02.2 | DATA · MUST · High | RISK-OUT-22 | Export permits SKIPPED only for equal plan, covered revisions and content. Never use an external slot as canonical ID. |

<a id="owners"></a>
## 3. Responsibilities and options

Export owner to require protected roots or specify separate authentication if other writers are admitted. Hashes alone cannot identify the writer.

<a id="failure"></a>
## 4. Failure and recovery

Recover verified staging within the same profile where allowed. With Trusted Time discard unpublished staging at restart and reconcile already visible slices. Preserve old slices across slot reuse.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [CsvArtifactSliceWriter](../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/out/sink/csv/CsvArtifactSliceWriter.java), [SliceTreeVerifier](../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/out/sink/csv/SliceTreeVerifier.java), [JacksonSliceManifestCodec](../../../adapters/adapter-manifest-json-jackson/src/main/java/com/iocextractor/adapter/out/manifest/json/JacksonSliceManifestCodec.java), [FileSystemCompletedSliceCatalog](../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/out/sink/csv/FileSystemCompletedSliceCatalog.java), [ExportRunRecoveryService](../../../core/ioc-application/src/main/java/com/iocextractor/application/export/ExportRunRecoveryService.java) | [CsvArtifactSliceWriterIT](../../../adapters/adapter-csv/src/test/java/com/iocextractor/adapter/out/sink/csv/CsvArtifactSliceWriterIT.java), [JacksonSliceManifestCodecIT](../../../adapters/adapter-manifest-json-jackson/src/test/java/com/iocextractor/adapter/out/manifest/json/JacksonSliceManifestCodecIT.java), [ExportRunRecoveryServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/export/ExportRunRecoveryServiceTest.java) | B-01, C-01 |
| .2 | [ExportService](../../../core/ioc-application/src/main/java/com/iocextractor/application/export/ExportService.java), [ExportChangeDetector](../../../core/ioc-application/src/main/java/com/iocextractor/application/export/ExportChangeDetector.java), [JdbcExportSlotRegistry](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcExportSlotRegistry.java) | [ReusableExportSlotIntegrationIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/ReusableExportSlotIntegrationIT.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#out-02) · [Controls, tests and limits](../verification/out-02-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Compare a good tree against altered, extra and missing files. Verify failure of strict lookup and no new publish work for invalid trees. Repeat restart before and after publication under P4. Only visible output can complete the interrupted operation with Trusted Time. Revoke time after staging. Check progress, file hashes and run identity across recovery and a subsequent export. |
| B-02 | .2 | Repeat unchanged export then reintroduce an expired row with equal bytes and newer revision. Require a distinct slice after restart with old bytes intact. |
| C-01 | All | Operations verifies path ownership, atomic move and independent digest checks before enabling E3 on the installed volume. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/out-02-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-14 · Refined proposed checks after the [local review](../verification/out-02-review.md#residual).
