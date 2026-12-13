# SD-STATE-02 · Recovering durable admissions

[Русская версия](../ru/requirements/SD-STATE-02.md) · [Review](../verification/state-02-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-02)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-13 · SI-2 · 6899d35d |
| Owner for all clauses | Application and JDBC |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#state-02) · [RISK-REGISTER](../RISK-REGISTER.md#state-02) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B1 B2 B6 · Daemon restart → service DB claim → dataframe registration and commit proof → finish source handling. Both databases must belong to the same installation.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-STATE-02.1 | REC · MUST · Critical | RISK-STATE-21 | Recovery reconciles existing effects before retry and holds contradictory evidence. |
| SD-STATE-02.2 | REC · MUST · High | RISK-STATE-22 | Journal changes require current ownership and expected state. Reject stale advancement. |

<a id="owners"></a>
## 3. Responsibilities and options

Storage to retain independent proof across P1 and P3. Using ledger status alone costs fewer reads but loses crash discrimination. Recheck for S2 partitioning.

<a id="failure"></a>
## 4. Failure and recovery

Resume missing steps. Preserve disputed ownership for investigation. Concurrent losers reload durable state.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [DocumentPromotionCoordinator](../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/DocumentPromotionCoordinator.java), [DataframeImportRecoveryService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportRecoveryService.java), [JdbcImportCommitEvidenceStore](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportCommitEvidenceStore.java) | [DocumentPromotionRecoveryIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DocumentPromotionRecoveryIT.java), [DataframeImportRecoveryServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportRecoveryServiceTest.java), [JdbcObservationRegistrationStoreIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcObservationRegistrationStoreIT.java) | B-01, C-01 |
| .2 | [JdbcDocumentAdmissionJournal](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentAdmissionJournal.java), [JdbcImportDeliveryLedger](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportDeliveryLedger.java) | [DocumentPromotionRecoveryIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DocumentPromotionRecoveryIT.java), [DataframeImportRecoveryServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportRecoveryServiceTest.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-02) · [Controls, tests and limits](../verification/state-02-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Restart before and after acknowledgment. Compare receipt, row IDs and revisions. Substitute a mismatched plan in a fixture and observe no additional write. Distinguish authoritative absence from unavailable evidence and contradiction. Wait on outage, preserve ownership on conflict and verify no duplicate effect. |
| B-02 | .2 | Race two transitions on one version. Verify one winner and preserved registration order after reopening. |
| C-01 | All | Operations restarts a test installation with pending local and SMB work. Verify terminal evidence against both databases and retained files. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/state-02-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.
