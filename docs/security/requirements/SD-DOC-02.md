# SD-DOC-02 · Inspect and resume document admissions

[Русская версия](../ru/requirements/SD-DOC-02.md) · [Review](../verification/doc-02-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-02)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-14 · SI-2 · 440b1d51 |
| Owner for all clauses | CLI and intake owners |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#doc-02) · [RISK-REGISTER](../RISK-REGISTER.md#doc-02) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B1 B5 B6 · Local operator → picocli ingest status or resume → admission journal → daemon. The OS grants journal access. Only the daemon acts on the file.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-DOC-02.1 | REC · MUST · High | RISK-DOC-21 | Release only the exact held revision once, advancing version by one while preserving identity, order, intent, evidence and parser budget. On conflict leave the newer state intact. |
| SD-DOC-02.2 | TRUST · MUST · Medium | RISK-DOC-22 | Restrict journal and output to authorised callers. Emit typed status without raw source or exception text. Attribute resume outcome to principal, observation and requested version at the host boundary. Report unavailable state separately from an empty queue. |

<a id="owners"></a>
## 3. Responsibilities and options

Operations must choose restricted journal access with host audit or a separate mediated command requiring new deployment work. Shared OS identities limit attribution. Carry SD-DOC-01.5 into D3 and P2.

<a id="failure"></a>
## 4. Failure and recovery

Missing explicit ID or resume conflict returns 1. Empty default status returns 0. Resume resets ordinary execution state but retains parser attempt and time. A held success may still need registration acknowledgement. Exclude finalized registrations and terminal rejection.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [DocumentAdmissionOperations](../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/admission/DocumentAdmissionOperations.java), [FileDocumentAdmissionJournal](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/FileDocumentAdmissionJournal.java), [JdbcDocumentAdmissionJournal](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentAdmissionJournal.java) | [DocumentAdmissionCompletionTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/ingest/admission/DocumentAdmissionCompletionTest.java), [FileSourceMessageHandlerIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/FileSourceMessageHandlerIT.java) | B-01, C-01 |
| .2 | [IngestCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/IngestCommand.java), [CliRunner](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/CliRunner.java#L30), [FileDocumentAdmissionJournal](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/FileDocumentAdmissionJournal.java#L168), [AppConfig](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/AppConfig.java) | [EarlyCliLauncherTest](../../../adapters/adapter-cli-picocli/src/test/java/com/iocextractor/adapter/in/cli/EarlyCliLauncherTest.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-02) · [Controls, tests and limits](../verification/doc-02-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Race two resumes at the same version then restart. Observe one journal advance, preserved parser attempt and no CLI file move or canonical write. Verify rejected and finalized cases stay closed. Also let a daemon update win between read and replacement. Preserve the newer reason. |
| B-02 | .2 | Compare empty, named and missing status responses and journal versions. Verify known codes and budget fields only for diagnostics, with unchanged admission and no source marker in stdout or stderr. Deny access to a populated journal. Head, named status and resume must fail without a stack trace or path. Restore access and compare the original hold. |
| C-01 | All | Operations verifies a denied account cannot access the journal and correlates authorised and conflicting resumes to retained audit records on each profile. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/doc-02-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-14 · Refined .2 and both B cases after the [local review](../verification/doc-02-review.md#access). Approval pending.
