# SD-CSV-01 · Local CSV ownership and snapshot

[Русская версия](../ru/verification/csv-01-review.md) · [SD-CSV-01](../requirements/SD-CSV-01.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-01)

1 · Retrospective review of existing controls · SI-2 · 2026-12-14 · 440b1d51 · Import admission and filesystem adapter

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#csv-01) · [THREAT-REGISTER](../THREAT-REGISTER.md#csv-01) · [RISK-REGISTER](../RISK-REGISTER.md#csv-01)

4–6 · [Design options](../requirements/SD-CSV-01.md#owners) · [Recovery](../requirements/SD-CSV-01.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

The template disables import and sets 256 MiB per snapshot. claim rechecks regular file identity before atomic transfer. copyBounded counts bytes. materialize checks size, mtime and file key around copying. Publication uses atomic move and SHA-256 evidence.

[DataframeImportAdmissionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java), [LocalManagedImportSourceLifecycle](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalManagedImportSourceLifecycle.java), [StrictAtomicFileOwnership](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/StrictAtomicFileOwnership.java), [LocalFilesystemImportSnapshotStore](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalFilesystemImportSnapshotStore.java), [application.yml](../../../packaging/templates/application.yml)

unsupportedAtomicOwnershipHasNoCopyFallback and producerMutationAndDiskFullLeaveNoPublishedSnapshot exercise failure. Operations must check real volume guarantees.

[LocalManagedImportSourceLifecycleIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalManagedImportSourceLifecycleIT.java), [LocalFilesystemImportSnapshotStoreIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalFilesystemImportSnapshotStoreIT.java)

**FIND-CSV-11** · Medium · Import admission and filesystem adapter · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#csv-01) · [Return criteria](../requirements/SD-CSV-01.md#acceptance)

<a id="local"></a>
### Local ownership · 2026-12-14 · 440b1d51

We reopened the service and dataframe SQLite databases in fresh JVMs. Interruptions after atomic transfer and after copying but before pinning preserved one delivery ID, sequence, registration order and original digest. With a 64-byte trial limit, 63 and 64 bytes produced complete snapshots. At 65 bytes, on a simulated write failure and on a change during copying, we saw no published snapshot or pin. No admission-only case produced a commit receipt.

**[FIND-SMB-13](smb-import-queue-review.md#finding-13) · High · Recovery in B-01 violates the shared [ownership rule](smb-import-queue-review.md#ownership).** We also observed the failure in `CLAIMING`, before a snapshot existed. [LocalManagedImportSourceLifecycle](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalManagedImportSourceLifecycle.java#L192) detected two files and preserved both. [DataframeImportAdmissionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java#L145) scheduled retries. With the replacement still present, three due retries failed to pin. In a separate run, after the replacement left the inbox, the original remained pending just before the deadline and pinned automatically at the deadline. No operator had reconciled the conflict. We observed no substitution or overwrite.

<a id="queue"></a>
### Local progress across sources

**[FIND-SMB-03](smb-import-queue-review.md#finding-03) · High · Processing in B-02 violates [S2](../requirements/SD-SMB-02.md#requirements).** A 65-byte delivery stayed in `CLAIMING`. A second local source reached `SNAPSHOT_PINNED`. [DataframeImportProcessingService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportProcessingService.java#L131) selected the global head. Repeated processing, including after reopening, left the second delivery without a receipt. In isolation it completed with one receipt and one mask. The per-file limit worked. The delay crossed the source boundary.

Keep both findings under S2. Require a durable hold until operator reconciliation and FIFO per source with independent progress. Keep aggregate capacity under S3 and commit recovery under C3. FIND-CSV-11 remains open. These controlled interruptions and injected failures do not qualify power loss, actual volume exhaustion, directory permissions or concurrent writers. Verify atomic transfer on each target volume with the real producer and service roles.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · FIND-SMB-03, FIND-SMB-13**. Resolve the shared failures and review the remaining evidence gap and residual risks before approval.

Project owner retains risk decisions. No merge or release decision.
