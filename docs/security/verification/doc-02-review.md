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

<a id="residual"></a>
### D2 · One release of a hold

2026-12-14 · `440b1d51` · SI-2 · B-01 and B-02. Two local JVMs ran [IngestCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/IngestCommand.java#L58) through picocli. A barrier stopped both after reading held version 10 and before [conditional replacement](../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/admission/DocumentAdmissionOperations.java#L28). The [file lock](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/FileDocumentAdmissionJournal.java#L154) and [JDBC update](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentAdmissionJournal.java#L94) gave the same results.

- With normal access, an empty queue returned 0. An unknown ID and a stale version returned 1. Named status matched the head and showed the rejection code and budget without the injected free text.
- In the race one command succeeded and one reported conflict. On reopen version 11 retained rank 1, registration, claim evidence, rejection intent and the reserved parser retry with its timestamp. Generic execution attempts reset. The private file identity, bytes and dataframe database digest were unchanged.
- When the admission service advanced the hold first, the command lost and the newer reason survived. Both stores refused an already rejected or finalized record. A successful command only releases a hold. [D3](doc-03-review.md#disposition) determines whether work can finish.

<a id="access"></a>
### FIND-DOC-22 · Unavailable status and error output

Medium · High confidence · Blocks proposed .2 · CLI and intake owners. With a held record and local access denied, the packaged CLI reported an empty queue and exit 0 for unnamed file status. Named status and resume failed on both profiles. JDBC head status also failed. The failures printed stack traces on stderr, including the journal path for the file profile. No synthetic document marker was observed. After restoring permissions, both heads showed the original hold. This can hide blocked work and disclose implementation details.

The [file scan](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/FileDocumentAdmissionJournal.java#L168) treats an indeterminate existence check as absence. [Java 21](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/nio/file/Files.html#exists(java.nio.file.Path,java.nio.file.LinkOption...)) permits both results to return false. Distinguish missing, empty and unreadable state. Return a bounded error and nonzero exit through the [CLI boundary](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/CliRunner.java#L30). Use [attributable audit records](https://cheatsheetseries.owasp.org/cheatsheets/Logging_Cheat_Sheet.html) for the actor, requested version and outcome. C-01 and FIND-DOC-21 remain open. Local mode changes under one account do not qualify installed roles or audit retention.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · FIND-DOC-22**. Resolve the mismatch with proposed .2 and reassess the open risks before approval.

Project owner retains risk decisions. No merge or release decision.
