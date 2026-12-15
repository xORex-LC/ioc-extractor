# SD-OUT-03 · SMB publication and receiver trust

[Русская версия](../ru/verification/out-03-review.md) · [SD-OUT-03](../requirements/SD-OUT-03.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#out-03)

1 · Retrospective review of existing controls · SI-2 · 2026-12-14 · `440b1d51` · Publication, transport and receiver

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

<a id="g05"></a>
### G05 · What can the receiver infer?

2026-12-13 · `440b1d51` · SI-2 · Local review and synthetic files. [O3](ops-03-review.md#g05) covers the peer. Neither the network session nor the sender's clock records which generation the receiver last used.

| Decision | Evidence | Limit |
| --- | --- | --- |
| Discover E2 | Two single-artifact slices had identical CSV bytes, revisions 1 and 2, different run IDs and manifest digests. Both passed strict lookup. | Discovery is a worklist. Directory order, slot and CSV hash cannot substitute for revision history. |
| Check E2 | With a same-length value change and unchanged manifest, name discovery still returned both. Full listing omitted the inconsistent slice. Strict `find` rejected it and succeeded after restoration. | [SliceTreeVerifier](../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/out/sink/csv/SliceTreeVerifier.java) checks membership and hashes. `verifyAvailable` has no independent run reference. |
| Record E3 | `ArtifactPublishService` 312–354 can finalize an existing matching marker. `SmbFileTransport` 120–170 checks staged sizes and the final marker on fresh upload. Local doubles covered matching and conflicting markers. | Recovery can succeed without rereading remote payloads. A successful ledger entry does not prove receiver acceptance. |
| Decide whether to use | A separate parser compared membership, SHA-256, profile, run IDs and revision. After saving revision 2, a second process identified the intact first generation as older. | The fixture supplied the expected history. It had no authenticated producer, protected history, deployed receiver or approved rollback. |

**Proposed B-03 and C-01.** Bind the independent reference to producer, target, profile, plan, generation and covered artifacts. Persist accepted history across restarts. A newer generation can legitimately repeat the data. Treat a conflicting or older generation as a stop for adoption until explicitly resolved. A rollback needs separate authorization and an audit record. Test with one artifact lagging even when another advances.

[P4](../requirements/SD-STATE-04.md#acceptance) governs canonical deadlines. The template disables Trusted Time. Local tests of evidence age and unclean restart do not set a receiver lifetime. For a missed update, propose allowing prior use only while the whole trusted time interval precedes the independently approved expiry. At equality, overlap or lost time evidence, suspend use and alert. Verify later recovery on the receiver. Keep [ING-16](../../../docs/known-issues/ING-16.md) open. No deployed expiry, revocation or alert latency was measured.

<a id="binding"></a>
### B-02 · Changed destination after restart

**FIND-OUT-32 · High · RISK-OUT-32 · SD-OUT-03.2 · FAIL** · Publication and storage · High confidence for the local service path.

2026-12-14 · `440b1d51` · Keep the target name, endpoint and profile. Change only the remote directory between JVMs. The original ledger held one successful and one pending slice. The new directory received neither slice.

| Path | Observed outcome |
| --- | --- |
| Completed-slice event command | Both existing pairs failed the full binding comparison before transport. |
| Dry run and reconciliation | Both counted the prior success and pending work without reporting the changed path. |
| Retry | The transport received the old path. The ledger recorded success. A separate target received both slices normally. |
| Age cleanup | The guard accepted the successful pairs and both local slices were removed. |

[SyncPublishCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/SyncPublishCommand.java#L71) · [SyncAllCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/SyncAllCommand.java#L90) · [DaemonPublishScheduler](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DaemonPublishScheduler.java#L78) · [SliceCompletedPublishListener](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/SliceCompletedPublishListener.java#L67)

The event path calls `ensurePending`. Discovery and retry match only target ID, endpoint name and profile. The retry uses the stored path. The guard checks terminal state by slice and target ID. If the former location remains writable, the old audience could receive data and the intended one could miss it. Real access by another party was not established.

[ArtifactPublishService](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/ArtifactPublishService.java#L160) · [JdbcPublishLedger](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcPublishLedger.java#L313) · [PublishLedgerSliceRetentionGuard](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/PublishLedgerSliceRetentionGuard.java#L24) · [SyncConfig](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/SyncConfig.java#L459)

Prefer a single destination check before counting success, writing or releasing a slice. Compare the effective destination with the durable binding, including a stable identity for the share behind an endpoint alias. Preserve the pair and hold the slice on uncertainty. Report the conflict without credentials and continue unrelated work. Until qualified, preserve local copies and resolve pending deliveries before moving a target. A fresh target ID requires an explicit decision about old obligations and historical delivery.

<a id="receipt"></a>
### B-01 · Lost response after marker placement

A filesystem double copied three slices, wrote each marker last and reported a lost response. All three pairs initially failed. After restart the publisher made no further uploads. The intact slice and a same-length changed CSV with its original marker both reached `SUCCEEDED`. A conflicting marker stayed unchanged, the pair failed and cleanup retained that slice alone. An independent reader checked exact membership, manifest digest, marker, file length and SHA-256. Only the intact slice passed.

[ArtifactPublishService](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/ArtifactPublishService.java#L331) recovers a matching marker. [SmbFileTransport](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbFileTransport.java#L120) also recognizes committed output. This supports recovery of sender state. The receiver must validate content independently before adoption. The probe did not exercise a live share or recipient.

<a id="history-check"></a>
### B-03 · Two artifacts

A separate reference model used an allowlist of manifest digests and persisted accepted revisions across processes. Identical bytes advanced from (1,1) to (2,2). An intact older pair, (3,1) and a replacement of both content and manifest outside the allowlist left (2,2) unchanged. The approved (3,3) then advanced. This illustrates the proposed rule only. Trusted distribution, protected history, expiry, authorization of rollback and target ACLs remain open under C-01 and [G05](#g05). [Shared test scope](out-01-review.md#dialect).

2026-12-14 · [P3 · restore inventory](state-03-review.md#restore-set) compared held bytes, saved target and next publication after a process stop. Its offline checks do not resolve FIND-OUT-32.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · FIND-OUT-32**. Resolve the binding mismatch and qualify the receiver before approval.

Project owner retains risk decisions. No merge or release decision.
