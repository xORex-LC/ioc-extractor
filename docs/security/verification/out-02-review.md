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

<a id="residual"></a>
### E2 · Recovery at publication under Trusted Time

2026-12-14 · `440b1d51` · SI-2 · Partial B-01. Three local cases each used two JVMs, a synthetic document, fixed 12-hour validity, test host evidence, JDBC and the CSV writer. The first JVM interrupted the export at the writer boundary after staging. Each process closed normally. The second started daemon recovery on the same files.

| Boundary | Durable result and next export |
|---|---|
| Before publication | The service ledger said STAGED. Even with a manifest and `_SUCCESS` the private tree was discarded. Recovery marked the run FAILED. A new run completed with a new ID and identical CSV bytes. |
| After publication, before ledger acknowledgement | The ledger also said STAGED. Recovery completed the original visible slice. All file hashes stayed unchanged. The next export returned SKIPPED. |
| Time revoked after staging | A material correction invalidated the proof. Publication deferred, staging was discarded and the run failed without a visible slice. After [time recovery](state-04-review.md#residual) a new run completed. |

[Snapshot admission](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcSnapshotSliceReader.java#L174) supplies a check to the [writer](../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/out/sink/csv/CsvArtifactSliceWriter.java#L214). [Recovery](../../../core/ioc-application/src/main/java/com/iocextractor/application/export/ExportRunRecoveryService.java#L177) distinguishes staging from visible output. The first two restarts used bounded HOLDOVER without a new host file.

Independent reads of six database pairs confirmed unchanged canonical row, provenance, slot and revisions within each case. Each final tree matched its marker, manifest, three CSV hashes and three progress entries. Verify the final location as well as the marker. Keep FIND-OUT-21 open for installed storage, abrupt interruption and downstream checks. No external delivery or receiver acceptance exercised.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
