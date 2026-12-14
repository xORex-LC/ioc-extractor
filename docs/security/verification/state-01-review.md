# SD-STATE-01 · Canonical writes

[Русская версия](../ru/verification/state-01-review.md) · [SD-STATE-01](../requirements/SD-STATE-01.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-01)

1 · Retrospective review of existing controls · SI-2 · 2026-12-14 · 440b1d51 · Storage and processing

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#state-01) · [THREAT-REGISTER](../THREAT-REGISTER.md#state-01) · [RISK-REGISTER](../RISK-REGISTER.md#state-01)

4–6 · [Design options](../requirements/SD-STATE-01.md#owners) · [Recovery](../requirements/SD-STATE-01.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Repository write delegates compatibility mode. Lifecycle confirm commits per artifact, import promote across artifacts. JdbcSql checks identifiers and clears bindings. The dataframe template sets `write-max` to 1 and `read-max` to 2. [SqliteDataSourceFactory](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/SqliteDataSourceFactory.java#L44) sums them for a single pool.

[JdbcCanonicalArtifactRepository](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalArtifactRepository.java), [JdbcCanonicalLifecycleWriter](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalLifecycleWriter.java), [JdbcCanonicalImportWriter](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriter.java), [JdbcSql](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcSql.java), [JdbcCanonicalMatchPlanner](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalMatchPlanner.java)

SQL tests reject invalid names and types. Lifecycle tests roll back the last artifact on contradictory receipts. Import tests roll back all branches before commit. Storage owes concurrent file-backed checks.

[SqlTrustBoundaryTest](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/SqlTrustBoundaryTest.java), [JdbcCanonicalLifecycleWriterIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalLifecycleWriterIT.java), [JdbcCanonicalImportWriterContractIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriterContractIT.java)

**FIND-STATE-11** · Medium · Storage and processing · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#state-01) · [Return criteria](../requirements/SD-STATE-01.md#acceptance)

[SqlTrustBoundaryTest](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/SqlTrustBoundaryTest.java) · [JdbcArtifactRepositoriesIT#repository_binds_sql_shaped_runtime_values_as_data](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcArtifactRepositoriesIT.java) · [SqlitePragmaPolicyTest](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/SqlitePragmaPolicyTest.java)

The [G07 comparison](#g07) adds both databases and a statement family inventory. Complete the remaining B-01 cases.

2026-12-13 · [G01 evidence and limits](state-02-review.md#g01) cover part of B-02 on `440b1d51`. The finding remains open.

<a id="g07"></a>
### G07 · SQL structure and values

2026-12-14 · `440b1d51` · SI-2 · Review of selected [JDBC adapter](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/README.md) paths. The table distinguishes ownership of SQL structure from runtime data. It samples each family. It does not certify every statement.

| Family and implementation | Structure and values | Checks and remaining work |
| --- | --- | --- |
| Both schemas · `SqliteUserVersionSchemaMigrator` 131–149, `DataframeSchemaReconciler` 115–116, 220–260 | Application migration resources and integer versions. Artifact and column names pass identifier checks. `DataframeColumn` permits TEXT, INTEGER, REAL, BLOB or NUMERIC. Internal identifiers may start with an underscore. | Name and type rejection, migration refusal and schema reconciliation tested. Check every allowed declaration against the intended catalog, including derived names. |
| Canonical data · `JdbcSql` 22–39, `JdbcCanonicalMatchSession`, `JdbcCanonicalMutationSession` | Validated quoted identifiers and generated placeholders. Bind keys, cells, nullable values and epoch milliseconds. Shared binder clears parameters before reuse. | Matching, mutation and rollback tests ran. The additional round trip below used the compatibility writer. Repeat the unrelated-row check for each lifecycle and import branch. |
| Workspaces · `JdbcDocumentPreparationWorkspace` 100–104, `JdbcImportWorkspaceWriter` 74–94 | Fixed scratch tables and PRAGMA choices, numeric cache settings. Prepared inserts separate row positions, cell text, match keys and issue codes. | Both workspace suites ran. Check retained files and unrelated rows after each failed stage. |
| Receipts, expiry and export · `JdbcLifecycleHistoryStore`, `JdbcSnapshotSliceReader`, `JdbcExportSlotRegistry` | Quoted artifact tables, bound profile and artifact names, numeric IDs and time cutoffs. | Receipt, snapshot and slot tests ran. Compare another profile and retained history through cleanup and restart. |
| Service coordination · `JdbcDocumentAdmissionJournal` 94–138, `JdbcImportDeliveryLedger` 131–147, `JdbcRemoteFetchLedger` | Fixed tables, named or positional parameters for paths, IDs, states, versions, tokens and times. Retention uses a fixed column list. | Fetch control row checked independently. [G08](ops-05-review.md#g08) checks status and transitions. Extend comparisons to other ingestion, run, export and publication records. |
| Health and diagnostics · `JdbcStorageHealthProbe` 55–68, `JdbcImportStatusReader` 35–78 | Fixed PRAGMA queries and status projections. State, codes and nullable times are query results. | Probe suite passed. [OPS-10](csv-04-review.md#g08) concerns conversion of an absent time. Check downstream rendering separately. |

**Local comparison.** On fresh file-backed databases we stored synthetic text containing an apostrophe, quotes, Unicode and punctuation as canonical source, remote path, failure reason and local path. Reads preserved the values. A malformed column name and unsupported type failed at declaration. Both ordered `sqlite_schema` comparisons, an unrelated canonical row and an unrelated fetch record were unchanged. No SQL injection was established. B-01 stays open for the remaining statement comparisons. [P3](state-03-review.md#g07) covers copies and permissions.

<a id="residual"></a>
### P1 · Allocated and committed IDs

2026-12-14 · `440b1d51` · SI-2 · Partial B-02. After rollback the [CSV delivery](state-02-review.md#residual) received IDs 3 and 4 instead of 1 and 2 in a fresh control. The new [CLI run](document-intake-review.md#residual) inserted hash ID 2 after an earlier reservation. Compare business keys across independent runs. Within a recovery set require unchanged committed IDs and verify provenance, deadlines and revisions separately. A gap alone gives no evidence of duplicate rows. Competing writers and disk recovery remain open.

<a id="local"></a>
### B-01 and B-02 · Local SQLite recovery · 2026-12-14

We used file-backed WAL databases, the JDBC test schemas for masks and hashes, fixed clocks and the template pool limits. Quoted multilingual text and line breaks survived document and import writes. We compared schema, business keys, values, provenance, validity, revisions and receipts against uninterrupted runs. The unrelated row retained its values. A separate write lock prevented CSV promotion. An independent reader saw the prior rows and receipts just before a successful commit.

| SQLite capacity failure | Durable state before recovery | After reopening the pool |
| --- | --- | --- |
| Document, second artifact in [JdbcCanonicalLifecycleWriter](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalLifecycleWriter.java#L248) | First artifact committed, receipt `STAGING`, second artifact absent | Only the missing artifact was added. One `COMPLETE` receipt covered both. |
| CSV in [JdbcCanonicalImportWriter](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriter.java#L267) | Neither branch nor a new commit receipt was visible | Both branches committed together. After stage removal, retry returned `ALREADY_COMMITTED`. |

**FIND-STATE-12 · High · JDBC storage · B-02 recovery failed with the existing pool.** After removing the database page limit, two consecutive retries on each path failed during transaction completion. A fresh pool recovered each operation on its first attempt. The result also held when reopening immediately. The checks found no false success, incomplete CSV commit or duplicate business row. Additional ID gaps are compatible with separate reservations. We did not establish the behavior of every connection or physical volume.

Keep the G01 commit boundaries. If [JdbcLifecycleTransactions](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleTransactions.java#L75) cannot confirm transaction cleanup, retire the affected connection and reconcile durable evidence before retry. Require a regression on both paths with capacity restored while the service stays running. FIND-STATE-11 remains open for other SQL families, target concurrency, physical storage faults and restart qualification.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · FIND-STATE-12**. Demonstrate recovery after capacity returns and reassess the open risks.

Project owner retains risk decisions. No merge or release decision.
