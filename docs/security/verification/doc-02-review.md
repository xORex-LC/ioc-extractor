# SD-DOC-02 · Inspect and resume document admissions

[Русская версия](../ru/verification/doc-02-review.md) · [SD-DOC-02](../requirements/SD-DOC-02.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-02)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · CLI and intake owners

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#doc-02) · [THREAT-REGISTER](../THREAT-REGISTER.md#doc-02) · [RISK-REGISTER](../RISK-REGISTER.md#doc-02)

4–6 · [Design options](../requirements/SD-DOC-02.md#owners) · [Recovery](../requirements/SD-DOC-02.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

AppConfig selects the file ledger under ./var/ledger/document-admission in the installation template or JDBC by override. Status selects an explicit observation or the first recoverable one. Replacement uses the file lock or a conditional SQL update on occurrence, version and phase. The daemon also updates that record. The command supplies status fields, not host audit attribution. That obligation is proposed.

[IngestCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/IngestCommand.java), [AppConfig](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/AppConfig.java), [DocumentAdmissionOperations](../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/admission/DocumentAdmissionOperations.java), [FileDocumentAdmissionJournal](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/FileDocumentAdmissionJournal.java), [JdbcDocumentAdmissionJournal](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentAdmissionJournal.java), [application.yml](../../../packaging/templates/application.yml)

EarlyCliLauncherTest covers required arguments. DocumentAdmissionCompletionTest covers held success and concurrent changes. FileSourceMessageHandlerIT checks stale then current version. Intake must verify both real stores across processes.

[EarlyCliLauncherTest](../../../adapters/adapter-cli-picocli/src/test/java/com/iocextractor/adapter/in/cli/EarlyCliLauncherTest.java), [DocumentAdmissionCompletionTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/ingest/admission/DocumentAdmissionCompletionTest.java), [FileSourceMessageHandlerIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/FileSourceMessageHandlerIT.java)

**FIND-DOC-21** · Medium · CLI and intake owners · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#doc-02) · [Return criteria](../requirements/SD-DOC-02.md#acceptance)

[G08](ops-05-review.md#g08) exercised status, stale and repeated resume on file and JDBC journals across successive JVMs. Concurrent host roles and audit are open.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
