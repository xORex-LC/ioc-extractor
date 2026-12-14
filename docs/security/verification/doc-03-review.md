# SD-DOC-03 · Inbox ownership and disposition

[Русская версия](../ru/verification/doc-03-review.md) · [SD-DOC-03](../requirements/SD-DOC-03.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-03)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Daemon intake and operations

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#doc-03) · [THREAT-REGISTER](../THREAT-REGISTER.md#doc-03) · [RISK-REGISTER](../RISK-REGISTER.md#doc-03)

4–6 · [Design options](../requirements/SD-DOC-03.md#owners) · [Recovery](../requirements/SD-DOC-03.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Spring Integration scans up to max(256, maxMessagesPerPoll) entries per scanner call. Optional watch hints use at most half. Both modes advance the cursor. The template tests mtime age ≥ 2 s. sealClaim publishes private bytes for hashing.

[IngestFlowConfiguration](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/IngestFlowConfiguration.java), [BoundedInboxScanner](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/BoundedInboxScanner.java), [IngestFileListFilter](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/IngestFileListFilter.java), [FileSystemSourceLifecycle](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/FileSystemSourceLifecycle.java), [OrderedDocumentAdmissionHandler](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/OrderedDocumentAdmissionHandler.java), [DocumentAdmissionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/admission/DocumentAdmissionService.java), [application.yml](../../../packaging/templates/application.yml)

boundedScannerContinuesFromItsLastDirectoryPosition checks both modes. restartDoesNotClaimReplacementAtReservedInboxPath checks restart. Operations still owes target evidence.

[IngestFileListFilterIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/IngestFileListFilterIT.java), [FileSystemSourceLifecycleIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/FileSystemSourceLifecycleIT.java), [FileSourceMessageHandlerIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/FileSourceMessageHandlerIT.java)

**FIND-DOC-31** · Medium · Daemon intake and operations · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#doc-03) · [Return criteria](../requirements/SD-DOC-03.md#acceptance)

<a id="residual"></a>
### D3 · Ownership across restarts

2026-12-14 · `440b1d51` · SI-2 · B-01 and B-02, local Linux filesystem. Both scanner modes excluded staging and hidden names. A matching CSV was deferred with a future timestamp and at 1999 ms, then eligible at 2000 and 2001 ms. The [filter](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/IngestFileListFilter.java#L67) cannot prove that the writer closed the file. Publish closed files from excluded staging and restrict private directories. [S1](smb-fetch-review.md#decision) retains its own collision and version obligations.

Each of eight cases used three JVMs with file or JDBC journals and SQLite registration. After a private move but before recording the claim, a replacement appeared under the original name. [Recovery](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/OrderedDocumentAdmissionHandler.java#L250) kept rank 1 and left the replacement untouched. In unambiguous cases after a second interruption, [archive](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/FileSystemSourceLifecycle.java#L174) or [rejection](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/DocumentRejectionFiles.java#L47) finished from the moved file. With both private and destination files present, both survived and registration remained open. These cases exercised physical disposition without canonical promotion. C-01 and FIND-DOC-31 still require installed volume, writer and reader checks.

<a id="disposition"></a>
### FIND-DOC-33 · Rejection cannot complete on the JDBC profile

High · High confidence for the local behavior · Blocks proposed .3 · Intake and JDBC owners. Eight [parser outcomes](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/FileSourceMessageHandlerIT.java#L437) were supplied at the preparation boundary. All eight reached finalized rejection with a file journal. With JDBC one finished and seven remained held. The [installation template](../../../packaging/templates/application.yml#L514) selects a file journal independently of service database storage.

The [dispatcher](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/DurableDocumentDispatcher.java#L446) and [persisted rejection vocabulary](../../../adapters/adapter-store-jdbc/src/main/resources/com/iocextractor/adapter/out/store/jdbc/service/v16__document_rejection.sql#L23) disagree. The [failed transition](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/DurableDocumentDispatcher.java#L494) leaves private input intact. A later admission reached preparation but could not advance past the held head. A separate restart and [resume](doc-02-review.md#residual) check with attempt reservation preserved the retry limit. The preparation stub ran twice after reserving parser attempts. A third launch was refused. The hold persisted.

Recommend a forward migration and explicit recovery of existing holds. Preserve order and evidence. Verify fresh and upgraded schemas with both ledgers before accepting the JDBC profile. Changing the ledger setting alone does not migrate pending work. Recheck after changes to parser outcomes, schema or queue order. No real parser, SMB service or host outage was involved in this comparison.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · FIND-DOC-33**. Resolve the mismatch with proposed .3 and reassess the open risks before approval.

Project owner retains risk decisions. No merge or release decision.
