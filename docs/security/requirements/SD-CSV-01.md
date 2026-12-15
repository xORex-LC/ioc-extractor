# SD-CSV-01 · Local CSV ownership and snapshot

[Русская версия](../ru/requirements/SD-CSV-01.md) · [Review](../verification/csv-01-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-01)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-14 · SI-2 · 440b1d51 |
| Owner for all clauses | Import admission and filesystem adapter |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#csv-01) · [RISK-REGISTER](../RISK-REGISTER.md#csv-01) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B1 B6 · With import enabled, daemon listing → ordered reservation → private claim → C2 snapshot. Producers close files before transfer.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-CSV-01.1 | TRUST · MUST · High | RISK-CSV-11 | Reject conflicting claims without overwrite or copy fallback. Only process private regular files. |
| SD-CSV-01.2 | RES · MUST · High | RISK-CSV-12 | Bound streamed bytes and prohibit publication on excess or changed evidence. |

<a id="owners"></a>
## 3. Responsibilities and options

Operations must verify atomic transfer between the configured directories on the target volume. Stop the claim if that guarantee is unavailable. The application owns per-source ordering under S2. Check aggregate capacity under S3 separately from transport timers.

<a id="failure"></a>
## 4. Failure and recovery

Keep durable delivery on retry. Both original and claimed present means conflict. Existing snapshot reuse requires protected storage. Current global head may delay other sources.

Apply [SD-SMB-02.1–.6](SD-SMB-02.md#requirements) to local sources as well. A file limit cannot classify a conflicting claim or authorize disposal. Keep the delivery pending while ownership is uncertain.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [DataframeImportAdmissionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java), [LocalManagedImportSourceLifecycle](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalManagedImportSourceLifecycle.java), [StrictAtomicFileOwnership](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/StrictAtomicFileOwnership.java) | [LocalManagedImportSourceLifecycleIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalManagedImportSourceLifecycleIT.java) | B-01, C-01 |
| .2 | [DataframeImportAdmissionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java), [LocalFilesystemImportSnapshotStore](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalFilesystemImportSnapshotStore.java) | [LocalFilesystemImportSnapshotStoreIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalFilesystemImportSnapshotStoreIT.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-01) · [Controls, tests and limits](../verification/csv-01-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Restart after transfer and after copy. Reuse the same ID and order on clean recovery. On conflict preserve both files and alert. After the conflict disappears and retries fall due, require operator resolution before any pin or disposal. |
| B-02 | .2 | Compare length and digest just below and at the cap. On excess, changed evidence or disk failure verify no published snapshot or C3 receipt. A second source must progress independently across restart. |
| C-01 | All | Operations verifies disjoint roots, atomic claim and denial of writer access to snapshots after restart. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/csv-01-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-14 · Refined B-01 and B-02 after the [local review](../verification/csv-01-review.md#local). Approval pending.
