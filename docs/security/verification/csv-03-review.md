# SD-CSV-03 · Import authority and canonical commit

[Русская версия](../ru/verification/csv-03-review.md) · [SD-CSV-03](../requirements/SD-CSV-03.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-03)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Import application and JDBC storage

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#csv-03) · [THREAT-REGISTER](../THREAT-REGISTER.md#csv-03) · [RISK-REGISTER](../RISK-REGISTER.md#csv-03)

4–6 · [Design options](../requirements/SD-CSV-03.md#owners) · [Recovery](../requirements/SD-CSV-03.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Fixed lifecycle and JDBC required. Compiler checks artifact and merge ceilings. processNext transitions STAGED to PROMOTING by version. promote checks import_commit before stage reuse. Requested IDs are export slots scoped by profile and artifact. The due check applies to the global head. A later ready item cannot bypass it.

[DataframeImportCatalogCompiler](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/contract/DataframeImportCatalogCompiler.java), [DataframeImportPromotionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportPromotionService.java), [ImportMergeResolver](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/mapping/ImportMergeResolver.java), [JdbcCanonicalImportWriter](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriter.java)

Compiler tests reject excess authority. JDBC tests cover reverse completion, slot scoping, rollback and crashAfterCommitResumesFromReceiptWithoutReapplyingCanonicalEffects. Storage must qualify migration separately.

[DataframeImportCatalogCompilerTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/contract/DataframeImportCatalogCompilerTest.java), [JdbcCanonicalImportWriterContractIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriterContractIT.java), [DataframeImportPromotionServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportPromotionServiceTest.java)

**FIND-CSV-31** · Medium · Import application and JDBC storage · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#csv-03) · [Return criteria](../requirements/SD-CSV-03.md#acceptance)

2026-12-13 · [G01 evidence and limits](state-02-review.md#g01) cover part of B-02 on `440b1d51`. The finding remains open.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · RISK-CSV-31**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
