# SMB intake · joint design review

[Русская версия](../ru/verification/smb-pilot-review.md) · [Matrix](../TRACEABILITY-MATRIX.md) · [Decision rules](../../conventions/security-engineering-convention.md#gates)

2026-12-12 · Automated review at `6899d35d123e82f0070a4fb87016cdf3dd77afcb`. The pilot remains open. This record proposes joint behavior and orders future work. It grants no risk acceptance or permission to implement.

## Scope and evidence

| Record | Authority and boundary | Current status |
|---|---|---|
| [SD-SMB-01](../requirements/SD-SMB-01.md) · [review](smb-fetch-review.md#decision) | CLI and daemon document fetch end at inbox publication. The daemon controls later admission. | Revision 3 accepted. Coordinate writers until OPS-12 closes. Reassess any change to writer authority. |
| [SD-SMB-02](../requirements/SD-SMB-02.md) · [review](smb-import-queue-review.md#decision) | Current global FIFO will give way to per-source order under [ADR 0052](../../ADR/0052-source-scoped-import-queues.md). | Draft. SI-3 for ordering, recovery and early rejection. The owner agreed to [.2](smb-import-queue-review.md#ownership), [.4](smb-import-queue-review.md#rejection) and [.5](smb-import-queue-review.md#receipt) on 2026-12-13. |
| [SD-SMB-03](../requirements/SD-SMB-03.md) · [review](smb-import-copy-review.md#decision) | The copy owner supplies resource and identity evidence. Only admission can pin a snapshot. | Draft. SI-2 for limits alone. Apply SI-3 to the combined change. |

The three cards contain 24 clauses and 51 case definitions as of 2026-12-13. Case identifiers are local to each card. The [joint case](smb-import-copy-review.md#joint) covers two definitions with one scenario. The [previous run](smb-import-queue-review.md#local) at `6c6906d8` covers unchanged product code. Only documentation changed through the reviewed revision. No fresh candidate, independent SI-3 review or deployed target evidence was obtained here.

<a id="handoff"></a>
## Proposed handoff between copy and queue

A delivery ID and sequence survive loss of a disk lease. The application must reconcile ownership and policy before issuing another copy. Use the same ID across report, disposition and terminal transition. A delayed or cancelled writer cannot publish a result for a later attempt.

| Evidence | Permitted action | Required observation |
|---|---|---|
| Valid candidate, insufficient copy capacity | Keep the reservation in FIFO. Defer ordinary rename and copy. | A deferral starts the unresolved interval for T even without an exception. Retry and restart preserve its start. |
| Confirmed permanent excess at the head | Permit a quarantine-only move without the M-byte copy reservation only if ownership, no replacement, private destination capacity and durable report space are proven. Otherwise hold and alert. | Keep the original in protected quarantine. The report explicitly records absent snapshot. Release this source head only after both effects and the terminal transition are durable. No replay from absent bytes. |
| Different length, unknown ownership, uncertain move or policy change | Hold and reconcile both locations, policy and any pinned evidence. A lower M alone cannot revoke a previously pinned snapshot. | No automatic rejection of in-flight work on upgrade without an explicit migration rule. No duplicate claim or canonical mutation. |
| Timeout, disconnect or failed cleanup | Keep retry eligibility. Hold the slot until the writer exits. Account for surviving bytes until removal. | No partial pin. Observe actual exit separately from cancellation. Never let a later delivery consume the last capacity needed for head recovery. |

<a id="shared"></a>
## Shared endpoint and volume · 01 B-06 and 03 B-05

1. Use distinct fixtures and isolated databases. Start document fetch and CSV import on one endpoint with shared storage. Repeat with separate volumes and an independent CLI. Keep writer coordination in force. Record effective B, M, C, H, K and outstanding reservations.
2. With room for either copy alone, require the second to defer before writing. Protect the same free-space margin once per volume and include both paths’ unwritten commitments. Require shared accounting or disjoint enforced quotas. Process-local keys cannot coordinate the CLI.
3. Cancel CSV during transfer and delay cleanup. Observe slot release, endpoint reuse and charge for the remaining file. Restart and recover. Repeat with document cancellation. Confirm that rejected bytes never reach the respective admission path. Verify a later eligible commit on each path independently, including IOC deadline and revision.

<a id="g06"></a>
### G06 · Session contention and storage accounting

2026-12-13 · `440b1d51` · SI-2 for existing resource controls. The combined change to ordering and ownership still requires SI-3 review. B-06 and B-05 remain open.

**Session wait.** [SmbSessionPool](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbSessionPool.java) serializes each operation by configured endpoint name. The document path starts `DownloadBudget` before transport and counts positive reads across retries. The managed SMB path checks declared size and evidence around a download without that budget (`SmbManagedImportSourceLifecycle` 287–325, `SmbjShareClient` 112–131).

A local harness used three workers, two logical keys, simulated share clients, real transport orchestration and the local snapshot store. The CSV client paused after writing 65,536 bytes while holding the primary session. A document get on the second key completed with 65,536 bytes. The two files held 131,072 bytes together. This observation excludes metadata and other workloads.

| Primary document get | Observed in one run |
| --- | --- |
| Elapsed limit 200 ms, no-progress limit 2 s | At 215 ms the waiting thread was interrupted and still blocked on monitor entry. |
| Fixture released CSV after 1 s | The document call returned `ELAPSED` at 1,002 ms. Its destination was empty. The harness removed it. |
| Next operation | The snapshot matched, its partial was gone and a new get on the primary key succeeded. Two clients opened in total. |

The deadline initiated cancellation. The holder controlled when the waiter could return. These timings describe controlled contention. Network return time remains unverified. Measure queue wait, cancellation signal, writer exit, handle release, cleanup and next admission separately. Keep FIND-SMB-01 and FIND-SMB-08 open.

**Volume.** Two JVMs shared the document workspace root. One held the full synthetic document allocation of 262,144 bytes through `reserveLanding`. The other could not reserve one more document byte, yet `LocalFilesystemImportSnapshotStore` materialized 65,536 bytes on the landing volume. The document reservation became available again after close. This held with workspace and landing on ext4 and with landing on separate tmpfs. The test exercised independent accounting, with ample physical space. It did not exhaust a disk or establish a common quota. FIND-SMB-09 remains open.

**Scope of limits.** `SyncConfig` 207–215, 334–353 wires document reservation and sizes the pool by the larger distinct endpoint count for fetch or publish, minimum one, with 64 queued per key. `DataframeImportRuntimeConfiguration` 149–176, 501–506 uses a separate snapshot store and executor with at least two workers, otherwise source count plus one, and one queued per key. These are local settings. The current global FIFO can still hold later deliveries. Proposed source queues cannot by themselves release a shared session or reserve disk across processes.

**Deployment boundary.** The [template](../../../packaging/templates/application.yml) gives the document path a 512 MiB source limit, 8 GiB total workspace disk limit and 64 MiB storage headroom. The optional import profile limits a snapshot to 256 MiB. The [systemd template](../../../packaging/templates/ioc-extractor.service) specifies `MemoryMax=1G` and `TasksMax=512`. Verify effective settings, child processes and the separate CLI on the target. Local executor, signal coalescing, diagnostic sampling and masking tests establish component behavior. They do not measure combined memory or prove alert delivery.

**Recommendation.** Keep document and import admission in the application and transport cancellation in the adapter. Require shared accounting per volume or enforce disjoint quotas. Count surviving partials and retained files until cleanup. This review requires no changes to shared library APIs. Still missing are combined parser, staging, SQLite, log and retention peaks, real CLI and daemon overlap, CSV cancellation, restart, protected headroom, alarm delivery and subsequent commits. No remote share or installed service was used.

<a id="residual"></a>
### S2 and S3 · Residual High risks

2026-12-14 · `440b1d51` · Recommendation for the project owner. The [project scale](../../conventions/security-engineering-convention.md#risk) rates Low likelihood with Critical impact as High. Low assumes restricted access to private paths and consistent recovery evidence. It does not describe the frequency of ordinary retries. Verify those assumptions before rating an installation. The three estimates concern different failures.

| Risk | Failure and consequence | Recommended decision and cost |
|---|---|---|
| [09](smb-import-queue-review.md#finding-13) | After conflicting ownership, recovery might attribute an object to the wrong source. Automatic retry cannot resolve the dispute. | Persist a source hold until recorded operator reconciliation. Keep automatic recovery for transient loss without conflict. A hold delays the source and can delay others under the current global FIFO. |
| [19](smb-import-copy-review.md#residual) | An unaccounted writer or insufficient isolation could invalidate the link between claimed object and published copy. | Allow verified reuse under exclusive ownership. Otherwise retain the evidence and defer pinning. This consumes capacity. Recopy only from a proven original after writer exit. |
| [11](smb-import-queue-review.md#residual) | Reapplication after a lost acknowledgement could renew stale data or repeat business changes. | Retain the receipt as recovery authority for a registered ID. Wait for unavailable evidence and stop on contradiction. This may delay completion during database outages. |

Keep both drafts at **FAIL**. The first priority is the confirmed ownership mismatch. Then verify copy isolation and receipt recovery together across restart. The application owns admission and reconciliation, adapters own transfer and storage. Process-local scheduling in `ioc-platform-concurrency` cannot grant cross-process ownership. No shared API or version change is proposed.

The original service review does not cover this SI-3 transition. No independent qualified assessment of these additions is recorded. The maintainer must obtain one or document its absence and the compensating review before approval. Suggested focus for a second reviewer is source release authority, late writers, conflicting receipts and rollback with two stores. No risk has been accepted.

<a id="decision"></a>
## Decisions required before pilot closure

- 2026-12-13 · The owner chose [mitigation for RISK-SMB-02](smb-fetch-review.md#decision). Residual High remains open. The owner accepted .8 for RISK-SMB-03. For RISK-SMB-07 the owner selected [the latest complete version](smb-fetch-review.md#fixed-name) under .9. Verify writer coordination and version detection.
- Under the [agreed early rejection rule](smb-import-queue-review.md#rejection), the maintainer must specify the report format, local quarantine recovery, replay and upgrade semantics. Record independent SI-3 review or its absence and how the limitation was addressed. Review [ADR 0025](../../ADR/0025-managed-import-smb-service-namespace-and-terminal-retention.md) for a successor before changing evidence contracts.
- Operations and import must set T and the monitoring interval against the tolerated delay. Include detection and alarm delivery within T. Agree [sizing inputs](../requirements/SD-SMB-03.md#requirements), cancellation latency and the supported storage layout. Document pressure and notification loss independently of OPS-10.
- The project owner must review residual High estimates [09 and 11](../RISK-REGISTER.md#queue) and [19](../RISK-REGISTER.md#copy) alongside 02. Reassess immediate risks 01, 08, 10, 14, 17, 18 and 20 after mitigation. Their projected reductions require evidence. No [exception](../SECURITY-EXCEPTIONS.md) is inferred.

**Design Gate · FAIL for new approval under the present assumptions.** Keep the accepted history of 01 and both drafts. Record maintainer decisions in card histories and risk decisions in the register. No merge or release evaluated.

<a id="plan"></a>
## Proposed implementation order after approval

| Order and owner | Work and references | Evidence required to finish |
|---|---|---|
| 0 · import and storage | Define first-insert candidate grouping, comparison defaults and cutover for [per-field precedence](../../ADR/0052-source-scoped-import-queues.md#merge). Replace global head selection, recovery and health with per-source selection and reconciliation. | 02 B-02–03, B-06–08 including lost events and conflicting IOC updates. |
| 1 · intake and storage | FIND-SMB-02, OPS-12, FIND-SMB-11. Establish writer coordination and independent admission and database observations. | 01 B-01, B-04–12, C-03–04. |
| 2 · SMB and detection | FIND-SMB-06, 07. Bound enumeration and isolate source histories. | 03 A-01–02, B-01 under concurrent complete and interrupted scans. |
| 3 · import, JDBC and operations | FIND-SMB-03, 05, OPS-10. Classify outcomes, preserve age and expose safe alarms before enabling early rejection. | 02 A-01–03, B-02–03, B-05 with both deadline states and no FIFO bypass. |
| 4 · transport and storage | FIND-SMB-01, 08, 09. Enforce streaming limits, cancellation and volume reservations. | 03 A-03–05, B-03–05 and 01 B-03, B-06. Verify safe recovery across both paths. |
| 5 · import and source adapters | FIND-SMB-04, 10, 12. Integrate steps 3–4 with quarantine, evidence, replay and retention. | 02 B-01, B-04–05 and 03 B-02, B-04 across restart and upgrade. |
| 6 · maintainers and operations | Review all applicable clauses, including checks outside the focused subsets above. Qualify supported targets under OPS-8. | Fresh candidate reports for A/B, separate C evidence per profile, risk reassessment and explicit release decision. |

Keep orchestration in `ioc-application` and transport behavior in adapters. No shared library API change proposed. Reassess compatibility if a reusable contract changes. The next service-wide review starts with remaining CLI and daemon intake, parser IPC and CSV admission beyond this pilot.
