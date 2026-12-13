# SD-CSV-01 · Local CSV ownership and snapshot

[Русская версия](../ru/verification/csv-01-review.md) · [SD-CSV-01](../requirements/SD-CSV-01.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-01)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Import admission and filesystem adapter

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#csv-01) · [THREAT-REGISTER](../THREAT-REGISTER.md#csv-01) · [RISK-REGISTER](../RISK-REGISTER.md#csv-01)

4–6 · [Design options](../requirements/SD-CSV-01.md#owners) · [Recovery](../requirements/SD-CSV-01.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

The template disables import and sets 256 MiB per snapshot. claim rechecks regular file identity before atomic transfer. copyBounded counts bytes. materialize checks size, mtime and file key around copying. Publication uses atomic move and SHA-256 evidence.

[DataframeImportAdmissionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java), [LocalManagedImportSourceLifecycle](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalManagedImportSourceLifecycle.java), [StrictAtomicFileOwnership](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/StrictAtomicFileOwnership.java), [LocalFilesystemImportSnapshotStore](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalFilesystemImportSnapshotStore.java), [application.yml](../../../packaging/templates/application.yml)

unsupportedAtomicOwnershipHasNoCopyFallback and producerMutationAndDiskFullLeaveNoPublishedSnapshot exercise failure. Operations must check real volume guarantees.

[LocalManagedImportSourceLifecycleIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalManagedImportSourceLifecycleIT.java), [LocalFilesystemImportSnapshotStoreIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalFilesystemImportSnapshotStoreIT.java)

**FIND-CSV-11** · Medium · Import admission and filesystem adapter · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#csv-01) · [Return criteria](../requirements/SD-CSV-01.md#acceptance)

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
