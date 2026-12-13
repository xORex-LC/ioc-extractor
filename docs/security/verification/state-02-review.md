# SD-STATE-02 · Recovering durable admissions

[Русская версия](../ru/verification/state-02-review.md) · [SD-STATE-02](../requirements/SD-STATE-02.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-02)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Application and JDBC

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#state-02) · [THREAT-REGISTER](../THREAT-REGISTER.md#state-02) · [RISK-REGISTER](../RISK-REGISTER.md#state-02)

4–6 · [Design options](../requirements/SD-STATE-02.md#owners) · [Recovery](../requirements/SD-STATE-02.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Journal replace matches occurrence, version and phase. Import recovery reconciles claims before processing the global head, with separate bounds per stage (template batch 100). Document promotion compares actual commits to the plan.

[DocumentPromotionCoordinator](../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/DocumentPromotionCoordinator.java), [DataframeImportRecoveryService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportRecoveryService.java), [JdbcDocumentAdmissionJournal](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentAdmissionJournal.java), [JdbcImportDeliveryLedger](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportDeliveryLedger.java), [JdbcImportCommitEvidenceStore](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportCommitEvidenceStore.java)

Tests cover durable document boundaries, bounded import drain and stale registration finalization. JDBC owner to verify mixed recovery under contention.

[DocumentPromotionRecoveryIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DocumentPromotionRecoveryIT.java), [DataframeImportRecoveryServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportRecoveryServiceTest.java), [JdbcObservationRegistrationStoreIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcObservationRegistrationStoreIT.java)

**FIND-STATE-21** · Medium · Application and JDBC · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#state-02) · [Return criteria](../requirements/SD-STATE-02.md#acceptance)

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · RISK-STATE-21**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
