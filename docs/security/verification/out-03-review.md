# SD-OUT-03 · SMB publication and receiver trust

[Русская версия](../ru/verification/out-03-review.md) · [SD-OUT-03](../requirements/SD-OUT-03.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#out-03)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Publication, transport and receiver

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#out-03) · [THREAT-REGISTER](../THREAT-REGISTER.md#out-03) · [RISK-REGISTER](../RISK-REGISTER.md#out-03)

4–6 · [Design options](../requirements/SD-OUT-03.md#owners) · [Recovery](../requirements/SD-OUT-03.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Sync defaults off. Template retry uses three attempts. publishAtomically uploads marker last, checks staged sizes, renames and verifies marker. A matching existing marker can recover success without checking all remote bytes.

[ArtifactPublishService](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/ArtifactPublishService.java), [JdbcPublishLedger](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcPublishLedger.java), [SmbFileTransport](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbFileTransport.java), [PublishLedgerSliceRetentionGuard](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/PublishLedgerSliceRetentionGuard.java), [sync.md](../../../docs/dev/sync.md)

Tests cover dry run, crash after remote commit, stale transitions and size or marker mismatch using local doubles. Operations owes real share and receiver checks.

[ArtifactPublishServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/sync/ArtifactPublishServiceTest.java), [JdbcPublishLedgerIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcPublishLedgerIT.java), [SmbFileTransportIT](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbFileTransportIT.java)

**FIND-OUT-31** · Medium · Publication, transport and receiver · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#out-03) · [Return criteria](../requirements/SD-OUT-03.md#acceptance)

**FIND-OUT-33** · Medium · Publication, transport and receiver · A matching marker proves neither independent origin nor the last version used by the receiver. [G05](coverage-review.md#g05) · [B-03, C-01](../requirements/SD-OUT-03.md#acceptance)

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
