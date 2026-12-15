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

B1 B2 B6 · The daemon reconciles the service DB run plan with the document admission and source journals (files in the installation template, JDBC by override). Managed CSV uses the service DB delivery ledger. Both paths use the dataframe DB for registration and commit evidence. Preserve one consistent [recovery set](../verification/state-02-review.md#g01).

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-STATE-02.1 | REC · MUST · Critical | RISK-STATE-21 | Apply each logical change at most once per registered operation. Reconcile before retry and suspend the operation while its outcome is uncertain. [G01](#g01) spells out the contract. |
| SD-STATE-02.2 | REC · MUST · High | RISK-STATE-22 | Journal changes require current ownership and expected state. Reject stale advancement. |

<a id="g01"></a>
### G01 · Recovery contract for SD-STATE-02.1

**MUST · Critical** for registered operations across sources and storage implementations.

1. Preserve a stable operation ID across retries and restarts.
2. Never reapply a confirmed business change on a technical retry.
3. Retain sufficient evidence to establish which changes committed after a failure.
4. Recover the intended data, provenance, validity deadlines and revisions without distortion.
5. Suspend the affected operation until uncertainty about its outcome is resolved.
6. Report success only when the entire required plan has completed.
7. Requalify these guarantees after changes to storage technology, data layout or intake.

A source name or content hash alone cannot identify a delivery. A separately
authorized re-import gets a new linked ID. The atomic unit is defined per flow
in [P1](SD-STATE-01.md#owners). Eligibility for external use remains a separate
[E4 decision](SD-OUT-04.md#requirements).

<a id="owners"></a>
## 3. Responsibilities and options

The application binds the ID to the plan and decides whether to resume. Storage supplies durable commit evidence independent of the service journal. Operations preserves the recovery set and investigates conflicts. Recheck when S2 ordering changes.

<a id="failure"></a>
## 4. Failure and recovery

Resume only steps proven missing. Wait if evidence is unavailable. On contradiction preserve ownership and evidence for reconciliation. Reload durable state after a concurrent transition.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [DocumentPromotionCoordinator](../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/DocumentPromotionCoordinator.java), [DataframeImportRecoveryService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportRecoveryService.java), [JdbcImportCommitEvidenceStore](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportCommitEvidenceStore.java) | [DocumentPromotionRecoveryIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DocumentPromotionRecoveryIT.java), [DataframeImportRecoveryServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportRecoveryServiceTest.java), [JdbcObservationRegistrationStoreIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcObservationRegistrationStoreIT.java) | B-01, C-01 |
| .2 | [FileDocumentAdmissionJournal](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/FileDocumentAdmissionJournal.java), [JdbcDocumentAdmissionJournal](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentAdmissionJournal.java), [JdbcImportDeliveryLedger](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportDeliveryLedger.java) | [DocumentPromotionRecoveryIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DocumentPromotionRecoveryIT.java), [DataframeImportRecoveryServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportRecoveryServiceTest.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-02) · [Controls, tests and limits](../verification/state-02-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Restart before and after acknowledgment. Compare receipt, row IDs and revisions. Substitute a mismatched plan in a fixture and observe no additional write. Distinguish authoritative absence from unavailable evidence and contradiction. Wait on outage, preserve ownership on conflict and verify no duplicate effect. Preserve the operation ID across retries. Compare data, provenance and revisions to an uninterrupted run. Keep deadlines of surviving commits unchanged. Check new deadlines against the first successful confirmation of each missing part. No success while a required step is missing. Compare both registration records, namespace, report and terminal source after another restart. |
| B-02 | .2 | Race two transitions on one version. Verify one winner and preserved registration order after reopening. Race retry scheduling against advancement and verify the losing request had no effect. |
| C-01 | All | Operations restarts a test installation with pending local and SMB work. Verify terminal evidence against both databases, the configured admission and source journals and retained files. For each changed profile record the atomic unit and repeat B-01 across its commit boundaries. Distinguish an authorized new delivery from a retry. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/state-02-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-13 · The project owner agreed to [G01](#g01) under .1 and the current per-flow commit boundaries. The card remains a draft. Verification, .2 and risk disposition remain open.

2026-12-14 · Refined proposed cases after the [local comparison](../verification/state-02-review.md#residual).
