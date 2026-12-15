# SD-DOC-03 · Inbox ownership and disposition

[Русская версия](../ru/requirements/SD-DOC-03.md) · [Review](../verification/doc-03-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-03)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-14 · SI-2 · 440b1d51 |
| Owner for all clauses | Daemon intake, JDBC and operations |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#doc-03) · [RISK-REGISTER](../RISK-REGISTER.md#doc-03) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B1 B6 · Local writer or S1 → shared inbox → private claim → D1 → archive or rejection. Trust ends at publication.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-DOC-03.1 | DATA · MUST · High | RISK-DOC-31 | Producers publish closed files. Exclude staging names and defer mtime ages below the configured quiet period (template 2 s). At equality allow age eligibility only. |
| SD-DOC-03.2 | REC · MUST · High | RISK-DOC-32 | Reject ambiguous recovery in the handler and preserve both files until reconciliation. |
| SD-DOC-03.3 | REC · MUST · High | RISK-DOC-33 | Each supported journal must preserve every terminal parser decision and its budget evidence through restart. With consistent ownership, finalize the rejection once and let the next rank proceed. |

<a id="owners"></a>
## 3. Responsibilities and options

Producers should commit by atomic rename from excluded staging. Longer quiet periods increase delay without proving completion. Agree with S1 writers.

<a id="failure"></a>
## 4. Failure and recovery

Leave saturation backlog discoverable. Restart from durable ownership, preserve contradictions and avoid double archival.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [IngestFlowConfiguration](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/IngestFlowConfiguration.java), [BoundedInboxScanner](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/BoundedInboxScanner.java), [IngestFileListFilter](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/IngestFileListFilter.java) | [IngestFileListFilterIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/IngestFileListFilterIT.java) | B-01, C-01 |
| .2 | [FileSystemSourceLifecycle](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/FileSystemSourceLifecycle.java), [OrderedDocumentAdmissionHandler](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/OrderedDocumentAdmissionHandler.java), [DocumentAdmissionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/admission/DocumentAdmissionService.java) | [FileSystemSourceLifecycleIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/FileSystemSourceLifecycleIT.java), [FileSourceMessageHandlerIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/FileSourceMessageHandlerIT.java) | B-02, C-01 |
| .3 | [DurableDocumentDispatcher](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/DurableDocumentDispatcher.java#L446), [JdbcDocumentAdmissionJournal](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentAdmissionJournal.java#L94) | [FileSourceMessageHandlerIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/FileSourceMessageHandlerIT.java#L437) · file only | B-03, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-03) · [Controls, tests and limits](../verification/doc-03-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | With a fixed clock check exclusion of aged .part and acceptance of matching final names at 2000 ms only after refusal at 1999 ms. |
| B-02 | .2 | Interrupt after claim and after move. Compare journal rank, hashes and terminal evidence with and without a replacement. No foreign move. |
| B-03 | .3 | Run every terminal parser outcome on file, fresh JDBC and upgraded JDBC journals. Include a later admission and a restart. Compare rank, parser allowance, reason, budget, sidecar and terminal acknowledgement. Prove progress without reapplying earlier work. |
| C-01 | All | Operations verifies atomic transfer on the installed volumes and denial of producer access to claims, archive and rejection reports. Submit a .csv document and a managed delivery to their respective roots. Check writer permissions, close and stabilization. Exclude overlapping roots and unintended cross-admission. Rehearse recovery of a previously held head on the selected journal without changing its identity. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/doc-03-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-14 · Proposed .3 and B-03 for both journals after the [local review](../verification/doc-03-review.md#disposition). Approval pending.
