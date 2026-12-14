# SD-STATE-01 · Canonical writes

[Русская версия](../ru/verification/state-01-review.md) · [SD-STATE-01](../requirements/SD-STATE-01.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-01)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Storage and processing

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#state-01) · [THREAT-REGISTER](../THREAT-REGISTER.md#state-01) · [RISK-REGISTER](../RISK-REGISTER.md#state-01)

4–6 · [Design options](../requirements/SD-STATE-01.md#owners) · [Recovery](../requirements/SD-STATE-01.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Repository write delegates compatibility mode. Lifecycle confirm commits per artifact, import promote across artifacts. JdbcSql checks identifiers and clears bindings. Template write pool size 1 per DB.

[JdbcCanonicalArtifactRepository](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalArtifactRepository.java), [JdbcCanonicalLifecycleWriter](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalLifecycleWriter.java), [JdbcCanonicalImportWriter](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriter.java), [JdbcSql](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcSql.java), [JdbcCanonicalMatchPlanner](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalMatchPlanner.java)

SQL tests reject invalid names and types. Lifecycle tests roll back the last artifact on contradictory receipts. Import tests roll back all branches before commit. Storage owes concurrent file-backed checks.

[SqlTrustBoundaryTest](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/SqlTrustBoundaryTest.java), [JdbcCanonicalLifecycleWriterIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalLifecycleWriterIT.java), [JdbcCanonicalImportWriterContractIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriterContractIT.java)

**FIND-STATE-11** · Medium · Storage and processing · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#state-01) · [Return criteria](../requirements/SD-STATE-01.md#acceptance)

[SqlTrustBoundaryTest](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/SqlTrustBoundaryTest.java) · [JdbcArtifactRepositoriesIT#repository_binds_sql_shaped_runtime_values_as_data](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcArtifactRepositoriesIT.java) · [SqlitePragmaPolicyTest](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/SqlitePragmaPolicyTest.java)

These checks cover selected declarations, bindings and PRAGMA presets. Complete the [G07](coverage-review.md#g07) statement inventory before closing B-01.

2026-12-13 · [G01 evidence and limits](state-02-review.md#g01) cover part of B-02 on `440b1d51`. The finding remains open.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
