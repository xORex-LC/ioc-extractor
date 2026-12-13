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

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
