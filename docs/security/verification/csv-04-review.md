# SD-CSV-04 · Import status and operator replay

[Русская версия](../ru/verification/csv-04-review.md) · [SD-CSV-04](../requirements/SD-CSV-04.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-04)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · CLI, import and operations

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#csv-04) · [THREAT-REGISTER](../THREAT-REGISTER.md#csv-04) · [RISK-REGISTER](../RISK-REGISTER.md#csv-04)

4–6 · [Design options](../requirements/SD-CSV-04.md#owners) · [Recovery](../requirements/SD-CSV-04.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Status prints counts and head metadata. replay requires TERMINAL, retains source and replayOf, and uses --new-delivery or a fresh UUID. Admission materializes a separate local snapshot even for SMB origin. Template retention is 30/90 days for success/failure.

[ImportStatusCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ImportStatusCommand.java), [ImportReplayCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ImportReplayCommand.java), [DataframeImportStatusService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportStatusService.java), [JdbcImportStatusReader](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java), [DataframeImportReplayService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportReplayService.java), [DataframeImportAdmissionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java), [LocalImportTerminalStore](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalImportTerminalStore.java), [application.yml](../../../packaging/templates/application.yml), [DataframeImportHealthIndicator](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportHealthIndicator.java)

materializesReplayWithoutTouchingTheForwardSource isolates replay. Terminal tests reject absent or ambiguous evidence. CLI owner must verify access and concurrent command output. Open OPS-10 affects both CLI status and import health. The typed Long read of a NULL next_attempt_at_ms can fail. Compare empty, NULL and populated cases on SQLite before relying on either signal. A failed read cannot establish commit outcome. The two queries for counts and head need a stable comparison fixture.

[DataframeImportAdmissionServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionServiceTest.java), [LocalImportTerminalStoreIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalImportTerminalStoreIT.java), [DataframeImportHealthIndicatorTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DataframeImportHealthIndicatorTest.java)

[Reader probe](service-review.md#probe) · [Component checks on 2026-12-13](smb-import-queue-review.md#current-evidence) reproduced the B-03 failure in both the CLI command and health indicator. Packaged CLI and HTTP checks remain open.

**FIND-CSV-41** · High · CLI, import and operations · Confirmed known gap for .3 [OPS-10](../../KNOWN-ISSUES.md#ops-10). JDBC and bootstrap own the nullable deadline and both consumers. The earlier deferral remains in force. Require B-03 before relying on recovery visibility. [Execution record](service-review.md#csv-04) · [Return criteria](../requirements/SD-CSV-04.md#acceptance)

<a id="decision"></a>
## 6 and 9. Partial design agreement

2026-12-13 · The project owner [agreed to .3](../requirements/SD-CSV-04.md#history) (MUST · High). Clauses .1 and .2 remain open.

Design Gate · **FAIL · SD-CSV-04.3**. FIND-CSV-41 and OPS-10 remain open for SSDLC remediation and joint CLI and Actuator verification under [B-03](../requirements/SD-CSV-04.md#acceptance). The owner has not accepted [RISK-CSV-43](../RISK-REGISTER.md#csv-04). No exception, merge or release approval.
