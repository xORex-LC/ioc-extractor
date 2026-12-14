# SD-OUT-02 · Immutable export and identity

[Русская версия](../ru/verification/out-02-review.md) · [SD-OUT-02](../requirements/SD-OUT-02.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#out-02)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Export, JDBC and CSV

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#out-02) · [THREAT-REGISTER](../THREAT-REGISTER.md#out-02) · [RISK-REGISTER](../RISK-REGISTER.md#out-02)

4–6 · [Design options](../requirements/SD-OUT-02.md#owners) · [Recovery](../requirements/SD-OUT-02.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Template uses var/export and complete profiles. change detection checks plan, revisions and content. SliceTreeVerifier checks exact membership and SHA-256. Catalog discovery by name alone does not validate payload.

[ExportService](../../../core/ioc-application/src/main/java/com/iocextractor/application/export/ExportService.java), [ExportChangeDetector](../../../core/ioc-application/src/main/java/com/iocextractor/application/export/ExportChangeDetector.java), [JdbcExportSlotRegistry](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcExportSlotRegistry.java), [CsvArtifactSliceWriter](../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/out/sink/csv/CsvArtifactSliceWriter.java), [SliceTreeVerifier](../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/out/sink/csv/SliceTreeVerifier.java), [JacksonSliceManifestCodec](../../../adapters/adapter-manifest-json-jackson/src/main/java/com/iocextractor/adapter/out/manifest/json/JacksonSliceManifestCodec.java), [FileSystemCompletedSliceCatalog](../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/out/sink/csv/FileSystemCompletedSliceCatalog.java), [ExportRunRecoveryService](../../../core/ioc-application/src/main/java/com/iocextractor/application/export/ExportRunRecoveryService.java)

Tests reject duplicate JSON properties, missing atomic moves and partial trees, and retain prior bytes through slot reuse. Export owner owes target filesystem evidence.

[CsvArtifactSliceWriterIT](../../../adapters/adapter-csv/src/test/java/com/iocextractor/adapter/out/sink/csv/CsvArtifactSliceWriterIT.java), [JacksonSliceManifestCodecIT](../../../adapters/adapter-manifest-json-jackson/src/test/java/com/iocextractor/adapter/out/manifest/json/JacksonSliceManifestCodecIT.java), [ReusableExportSlotIntegrationIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/ReusableExportSlotIntegrationIT.java), [ExportRunRecoveryServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/export/ExportRunRecoveryServiceTest.java)

**FIND-OUT-21** · Medium · Export, JDBC and CSV · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#out-02) · [Return criteria](../requirements/SD-OUT-02.md#acceptance)

[G05](out-03-review.md#g05) compares discovery and strict lookup for two revisions with identical CSV. Verify the selected tree before use. The receiver needs a separate history.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
