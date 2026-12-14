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

<a id="residual"></a>
### C3 · Who can change a field or renew a row?

2026-12-14 · `440b1d51` · SI-2 · Partial B-01 and B-02. The [local test catalog](../../../bootstrap/ioc-app/src/test/resources/application-selected-import-production.yml#L67) restricts `local-hosts` to masks and `fill-missing`. Compiler tests rejected excess authority. The [merge policy](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/mapping/ImportMergeResolver.java#L26) evaluates each allowed cell.

Four distinct deliveries through configured daemon services kept the same two IDs. The first supplied A for one source field and `NULL` for the other. Omitting the column and then sending explicit `NULL` left both fields unchanged. Supplying B for both filled only the empty field. The reports counted 2, 0, 0 and 1 public mutations. Both last confirmations advanced on every delivery under `renew-unchanged: true`. A zero count cannot establish absence of a lifecycle change. [Recovery of one delivery](state-02-review.md#residual) kept committed deadlines fixed.

**RISK-CSV-31.** Low likelihood assumes a protected catalog with approved routes and renewal rights. A mistaken grant can still change trusted attribution across a list. Retain High now and after verification. Import and storage should keep shared admission order and require explicit review of renewal separately from field replacement. Check the effective catalog, conflicting slots and competing document writes together before closing FIND-CSV-31. Reverse completion and slot rollback have separate JDBC coverage. No installed catalog, independent source queues or SMB exercised here.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · RISK-CSV-31**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
