# SD-STATE-01 · Canonical writes

[Русская версия](../ru/requirements/SD-STATE-01.md) · [Review](../verification/state-01-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-01)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-14 · SI-2 · 440b1d51 |
| Owner for all clauses | Storage and processing |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#state-01) · [RISK-REGISTER](../RISK-REGISTER.md#state-01) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B1 B5 B6 · CLI extract or daemon → document commits per artifact. Daemon import including admitted replay → cross-artifact transaction. Both reach SQLite and E1/E2. CLI validate and status cannot promote.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-STATE-01.1 | DATA · MUST · High | RISK-STATE-11 | JDBC binds values, validates identifiers and refuses ambiguous identity before mutation. |
| SD-STATE-01.2 | REC · MUST · Critical | RISK-STATE-12 | Writer publishes only committed effects and never reports incomplete plans as complete. After a storage failure, resume from durable evidence using a connection with known transaction state. |

<a id="owners"></a>
## 3. Responsibilities and options

Keep the current atomic unit per flow under [G01](SD-STATE-02.md#g01). Recover document commits per artifact against the registered plan. Managed CSV import commits all authorized changes and the receipt in one transaction under [SD-SMB-02.5](SD-SMB-02.md#requirements) and [SD-CSV-03.2](SD-CSV-03.md#requirements). A different boundary requires a separate decision.

<a id="failure"></a>
## 4. Failure and recovery

Roll back failed transactions. Lifecycle ID reservations may leave gaps. Recover prior document commits through P2.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [JdbcCanonicalArtifactRepository](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalArtifactRepository.java), [JdbcSql](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcSql.java), [JdbcCanonicalMatchPlanner](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalMatchPlanner.java) | [SqlTrustBoundaryTest](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/SqlTrustBoundaryTest.java) | B-01, C-01 |
| .2 | [JdbcCanonicalLifecycleWriter](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalLifecycleWriter.java), [JdbcCanonicalImportWriter](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriter.java) | [JdbcCanonicalLifecycleWriterIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalLifecycleWriterIT.java), [JdbcCanonicalImportWriterContractIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriterContractIT.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-01) · [Controls, tests and limits](../verification/state-01-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Round-trip quoted text. Reject invalid column or ambiguous match. Compare schema and unrelated keys before and after. Inventory both stores by statement family including schema, migrations, ledgers, health and diagnostics. Trace each identifier and SQL type to a closed declaration and each external value to binding. Check unauthorized structure is refused before execution. Record the writer mode and repeat for independent service keys. [G07](../verification/state-01-review.md#g07) |
| B-02 | .2 | Interrupt the last artifact. Expect earlier document commits recoverable, no imported rows or import receipt before commit. Retry once and compare IDs. Compare lineage and receipts for uniqueness. Reserved IDs may leave gaps. Compare row provenance, TTL, revisions and one logical effect per accepted operation after recovery. Restore capacity after a write failure. Compare a retry through the running pool with a fresh pool. Require both to recover without a manual restart of the service. |
| C-01 | All | Operations checks concurrent writers on an isolated target volume. Verify durable rows against receipts after disk recovery. Distinguish a database size limit from exhaustion of the filesystem hosting the database and WAL. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/state-01-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-13 · The project owner retained the [commit boundaries](#owners) under G01. Qualification remains open.

2026-12-14 · Proposed .2 and B-02 recovery clarification. G01 commit boundaries stand. [Local review](../verification/state-01-review.md#local)
