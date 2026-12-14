# SD-CSV-03 · Import authority and canonical commit

[Русская версия](../ru/requirements/SD-CSV-03.md) · [Review](../verification/csv-03-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-03)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-13 · SI-2 · 6899d35d |
| Owner for all clauses | Import application and JDBC storage |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#csv-03) · [RISK-REGISTER](../RISK-REGISTER.md#csv-03) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B1 B5 B6 · Configured supplier via C2 → sealed stage → due head → active lifecycle matches → P1 transaction → P2 acknowledgement. Trust catalog owners only for approved scopes.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-CSV-03.1 | TRUST · MUST · Critical | RISK-CSV-31 | Enforce source ceilings on each branch and distinguish missing cells, null instructions and values. Never adopt imported canonical IDs. |
| SD-CSV-03.2 | REC · MUST · Critical | RISK-CSV-32 | Commit all allowed changes and receipt atomically. Reject mismatched evidence on recovery. |

<a id="owners"></a>
## 3. Responsibilities and options

Keep shared admission rank until data owners resolve S2 ordering and migration. Completion order alone would make concurrent document conflicts timing-dependent.

<a id="failure"></a>
## 4. Failure and recovery

Roll back precommit failures as a unit. After commit advance the ledger from matching receipt even without stage. Halt on contradiction.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [DataframeImportCatalogCompiler](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/contract/DataframeImportCatalogCompiler.java), [ImportMergeResolver](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/mapping/ImportMergeResolver.java), [JdbcCanonicalImportWriter](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriter.java) | [DataframeImportCatalogCompilerTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/contract/DataframeImportCatalogCompilerTest.java), [JdbcCanonicalImportWriterContractIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriterContractIT.java) | B-01, C-01 |
| .2 | [DataframeImportPromotionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportPromotionService.java), [JdbcCanonicalImportWriter](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriter.java) | [JdbcCanonicalImportWriterContractIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriterContractIT.java), [DataframeImportPromotionServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportPromotionServiceTest.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-03) · [Controls, tests and limits](../verification/csv-03-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Compare permitted fill with excessive replacement, omitted field and conflicting slot. Verify unchanged protected fields, canonical ID and independent slot mapping. Compare absent, NULL and replacement values on both filled and empty fields. Check renewal rights even when public mutations are zero. |
| B-02 | .2 | Interrupt before and after commit. Compare both databases, lifecycle deadlines and slot assignments across two restarts. At most one mutation. Compare provenance, TTL, covered revisions and exactly one receipt. Include missing, NULL and explicit values. Reorder completions separately under the proposed queue design. Include registration finalization, source disposition and the report. |
| C-01 | All | Operations verifies production-equivalent catalog fingerprints and recovery with isolated database copies under competing writers. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/csv-03-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-14 · Refined proposed cases after the [local comparison](../verification/csv-03-review.md#residual).
