# SD-OUT-03 · SMB publication and receiver trust

[Русская версия](../ru/requirements/SD-OUT-03.md) · [Review](../verification/out-03-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#out-03)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-14 · SI-2 · `440b1d51` |
| Owner for all clauses | Publication, transport and receiver |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#out-03) · [RISK-REGISTER](../RISK-REGISTER.md#out-03) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B2 B5 B6 · CLI sync publish or all, daemon polling or event → E2 catalog → ledger pair → O3 share → consumer. Require exclusive target namespace.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-OUT-03.1 | TRUST · MUST · High | RISK-OUT-31 | Receiver ignores staging and rejects missing or inconsistent markers, manifest membership, sizes or hashes before use. |
| SD-OUT-03.2 | REC · MUST · Critical | RISK-OUT-32 | Operations isolates targets. Publisher preserves committed conflicts and refuses changed bindings for existing pairs. |
| SD-OUT-03.3 | TRUST · MUST · High | RISK-OUT-33 | Bind producer, profile, destination, revision and expiry to an independently trusted reference. Preserve the last accepted version across restart. Require explicit authorization and audit for rollback. |

<a id="owners"></a>
## 3. Responsibilities and options

Receiver to verify files independently or require a costlier sender readback. Neither substitutes for exclusive writers and trusted manifest origin.

The sender identifies the generation. The receiver chooses an independent protected catalog or authenticated publication evidence and retains acceptance history. Define maximum age in seconds with the data owner before qualification. Consult [E4](SD-OUT-04.md) for permissible use.

Publication and storage should use one binding check for discovery, retry, event handling and retention. Bind the effective recipient and directory as well as the target ID. Reusing an alias for a different share requires an explicit migration. A new ID may backfill all retained slices. Review that disclosure with operations before a cutover.

<a id="failure"></a>
## 4. Failure and recovery

Reject marker mismatch. A final directory without a marker can be removed on retry. Reconcile stale work. ABANDONED releases P5 retention without proving delivery.

E2 slice → E3 marker → receiver history. Reject untrusted or regressive output. Retain prior use only inside its approved validity window, then suspend and alert.

On a binding conflict preserve the original pair and local bytes, report the discrepancy and withhold further transfer and cleanup for that pair. An operator must resolve the previous obligation explicitly.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [ArtifactPublishService](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/ArtifactPublishService.java), [SmbFileTransport](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbFileTransport.java) | [ArtifactPublishServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/sync/ArtifactPublishServiceTest.java), [SmbFileTransportIT](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbFileTransportIT.java) | B-01, C-01 |
| .2 | [ArtifactPublishService](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/ArtifactPublishService.java), [JdbcPublishLedger](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcPublishLedger.java), [SmbFileTransport](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbFileTransport.java), [PublishLedgerSliceRetentionGuard](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/PublishLedgerSliceRetentionGuard.java), [PublishLedgerSliceRetentionGuard](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/PublishLedgerSliceRetentionGuard.java#L24) | [ArtifactPublishServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/sync/ArtifactPublishServiceTest.java), [JdbcPublishLedgerIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcPublishLedgerIT.java), [SmbFileTransportIT](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbFileTransportIT.java) | B-02, C-01 |
| .3 | [G05](../verification/coverage-review.md#g05) · Proposed control | A matching marker proves neither independent origin nor the last version used by the receiver. | B-03, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#out-03) · [Controls, tests and limits](../verification/out-03-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Accept intact final output. In an isolated fixture change equal-length bytes with unchanged marker. Confirm rejection even if ledger reports success. Lose the response after marker placement, restart and compare recovery, retention and receiver decisions. |
| B-02 | .2 | Repeat matching commit then change binding or marker. Require no overwrite, stable original pair and continued progress on unrelated targets. After restart change only the directory, then separately remap an endpoint alias. For pending and successful pairs require conflict reporting on dry run, reconciliation and events, no transfer and no release by P5. |
| B-03 | .3 | Accept a newer authorized revision with identical bytes. After restart reject an intact older version and an untrusted replacement of both manifest and files. Distinguish an authorized rollback. Include a lagging artifact in a multi-artifact profile. Compare with an independent history. [G05](../verification/out-03-review.md#g05) |
| C-01 | All | Operations and receiver verify denied third-party writes, interrupted rename recovery and independent payload validation on a dedicated test share. Disconnect updates through the validity deadline. At equality observe refusal, alert and later recovery at the receiver even when publication succeeded. Include clock uncertainty overlapping expiry and missing time evidence. Record the last use and the alert time. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/out-03-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-13 · Proposed .3 and B-03. Extend C-01. Approval pending.

2026-12-14 · [Binding and retention after restart](../verification/out-03-review.md#binding).
