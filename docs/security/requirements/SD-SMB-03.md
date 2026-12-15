# SD-SMB-03 · Bounded managed CSV snapshots

[Русская версия](../ru/requirements/SD-SMB-03.md) · [Standard](../../conventions/security-engineering-convention.md) · [Register](README.md)

| Field | Value |
|---|---|
| Design | Draft 1 · 2026-12-12 |
| Owner | Managed import in `ioc-application` |
| Basis | `6c6906d85c1e2112a37db2cd86b654fe3b042a5c` · [template](../../../packaging/templates/application.yml) |
| Delivery | Partial. Return after sizing and design approval. No exceptions. |
| Sources | [Review](../verification/smb-import-copy-review.md) · [objectives](../SECURITY-OBJECTIVES.md#copy) · [risks](../RISK-REGISTER.md#copy) |

<a id="scope"></a>
## 1. Scope and trust boundaries

[DFD](../THREAT-MODEL.md#copy) · [ADR 0025](../../ADR/0025-managed-import-smb-service-namespace-and-terminal-retention.md)

Use the [queue profile](SD-SMB-02.md#scope) with an additional SMB source for concurrency. Follow SMB detection, claim, private copy and recovery through pinning. Include local import and CLI replay as shared storage users. SD-SMB-02 owns FIFO, escalation and disposition. Document fetch, parser limits and export have separate policies.

<a id="requirements"></a>
## 2. Security guarantee

Bound discovery and materialization even when metadata, timing or cleanup differ from expectations. Only complete verified bytes may reach the queue as a pinned snapshot. All clauses are proposed MUST obligations. Risk numbers refer to RISK-SMB.

| Clause | Category · priority | Risk | Observable obligation | Owner |
|---|---|---|---|---|
| SD-SMB-03.1 | RES · High | 14 | Enumerate incrementally up to L entries per source excluding dot entries, before filtering. Stop at L+1 or scan deadline S. Admit nothing from a partial scan. | SMB |
| SD-SMB-03.2 | DATA · High | 15 | Isolate observations per source. Only a complete scan can replace its history. Require fresh stability after an interrupted scan. | Detection |
| SD-SMB-03.3 | RES · High | 16 | Check declared size D against M before download. Count actual bytes before every write across internal retries. Refuse an entire chunk exceeding remaining M or the current attempt’s remaining D. Require exactly D at EOF. | SMB |
| SD-SMB-03.4 | RES · High | 17 | At total deadline E or inactivity deadline I initiate cancellation and prevent pinning. Fence late completions and retain the slot until actual exit. | Transport |
| SD-SMB-03.5 | RES · High | 18 | Before claiming for copy reserve one of K slots and M bytes on the target volume. Enforce shared capacity across processes. On recovery reconcile ownership before allocating again. | Import and storage |
| SD-SMB-03.6 | TRUST · Critical | 16, 19 | Keep partials private. Verify source evidence before and after transfer, force and atomically publish, check size and digest before pinning. Adopt only proven delivery bytes. | Source and snapshot adapters |
| SD-SMB-03.7 | REC · High | 16–19 | Close handles, account for remnants and release only owned capacity. Report phase, safe reason and resource state to admission. Allow later eligible work after recovery. | Import and operations |

### Sizing proposal

- M is the validated `ioc.dataframe-import.runtime.limits.maximum-snapshot-bytes`, default 268435456 bytes inclusive. A later ledger retry starts a new budget after reconciliation. No lifetime byte cap is claimed. A recovery batch of 100 cannot bound enumeration.
- L is at most the scan heap allowance divided by the product of configured SMB source count and measured worst-case bytes per entry, rounded down. Include two generations, names, sort buffers and concurrent SMB pages in sizing. Reserve fixed overhead separately. Validate maximum name lengths and simultaneous scans.
- For each volume let C be the copy allocation in bytes after protecting other workloads and free headroom H. Require retained usage U plus active reservations R plus M ≤ C, and actual free bytes ≥ H + unwritten reservations + M. Charge partials only once. Convert reservations to actual usage on publication or failed cleanup. K cannot exceed either qualified worker capacity or floor(C/M). Allocate recovery capacity fairly among source heads. Prevent one stalled source from consuming all available copy slots through prefetch.
- Proposed S, E and I use monotonic seconds. S starts before waiting for the listing session. E and I start before waiting for the copy session after claim. Include reconnects and internal waits. Only positive reads reset I. Stop I at verified EOF. E ≥ I remains active through publication and final inspection. A timeout after move requires reconciliation before any later adoption. Size E from M divided by minimum supported throughput plus measured wait and verification allowances. Size S and I from maximum supported scan and read gaps with margin. Measure cancellation latency separately. Operations and import must approve positive values and margins before implementation. These symbols introduce no new configuration keys.

<a id="owners"></a>
## 3. Responsibilities

The application coordinates admission, classification and recovery. SMB owns enumeration, streaming and cancellation. The snapshot store owns private publication. Operators qualify ACLs, filesystem behavior, quotas, competing clients and alarms. Reuse keyed scheduling in `ioc-platform-concurrency` within its process scope. No library API change proposed. Reconcile existing files and reservations before enforcing new limits on upgrade.

<a id="failure"></a>
## 4. Failure and recovery

| Phase | Required response |
|---|---|
| Scan or admission | On overflow report the source and retry a complete scan. Without copy capacity defer a rename for copying. A [quarantine-only move](../verification/smb-pilot-review.md#handoff) has separate prerequisites. Preserve an existing claim. |
| Copy | Stable excess under confirmed policy goes to [SD-SMB-02](SD-SMB-02.md#failure). Changing evidence requires a hold. Disconnect, timeout or cumulative retry exhaustion alone permits only recovery. |
| Restart | Reclaim only abandoned partials after proving owner exit. Preserve uncertain or published material for reconciliation. Never pin on name alone. Keep failed cleanup charged and visible. |

<a id="trace"></a>
## 5. Implementation and test mapping

| Clauses | Code | Existing tests | Missing evidence before qualification |
|---|---|---|---|
| .1–.2 | [DataframeImportDetectionCoordinator](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportDetectionCoordinator.java) · [SmbManagedImportSourceLifecycle](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportSourceLifecycle.java) | [SmbManagedImportSourceLifecycleIT](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportSourceLifecycleIT.java) | Detection · bounded concurrent scans |
| .3–.4 | [SmbjShareClient](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbjShareClient.java) · [SmbSessionPool](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbSessionPool.java) | [SmbFileTransportIT](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbFileTransportIT.java) · [SmbjShareClientFactoryTest](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbjShareClientFactoryTest.java) | SMB · real CSV byte and time limits |
| .5 | [DataframeImportRuntimeConfiguration](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportRuntimeConfiguration.java) · [LocalImportTerminalStore](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalImportTerminalStore.java) | [DataframeImportSmbRuntimeConfigurationIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DataframeImportSmbRuntimeConfigurationIT.java) | Storage · shared quota and replay |
| .6–.7 | [LocalFilesystemImportSnapshotStore](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalFilesystemImportSnapshotStore.java) · [DataframeImportAdmissionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java) | [LocalFilesystemImportSnapshotStoreIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalFilesystemImportSnapshotStoreIT.java) · [DataframeImportAdmissionServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionServiceTest.java) | Import · adoption, cleanup and FIFO |

<a id="acceptance"></a>
## 6. Acceptance cases

Use small synthetic limits, controlled time, bounded waits and isolated stores. Observe peak output and resource ownership during failure as well as final files. Repeat with validated overrides.

| Case | Clauses | Action and expected observations |
|---|---|---|
| A-01 | .1 | L−1 and L complete. At L+1 including filtered entries or at S return no candidates. |
| A-02 | .2 | Interleave two scans, remove names in one. The other retains independent stability evidence. |
| A-03 | .3 | Accept matching M−1 and M. Reject declared M+1 before transfer. Exercise short EOF, excess over D and retry reads of 5 then 4 with M=8. No crossing chunk written or snapshot pinned. |
| A-04 | .4 | At I with zero reads and E with progress cancel once. Returning late cannot pin. |
| A-05 | .5 | For an ordinary copy at the head, test both limits. At exact capacity allow one eligible owner. One byte short or slot K+1 defers without rename. |
| B-01 | .1–.2 | Recover after overflow with missed notification. Full polling and a fresh quiet period restore detection. |
| B-02 | .3, .5–.7 | Run [joint case](../verification/smb-import-copy-review.md#joint). Check both databases and disk independently. |
| B-03 | .4, .5, .7 | Combine SMB, local and replay on shared and separate volumes. Delay a session and deny cleanup. Respect C, H and K through restart. Recover unrelated work. |
| B-04 | .3, .5–.7 | Restart before move and before pin. Preserve active writers, reject changed evidence, adopt only a verified complete copy once. Repeat with a complete file in CLAIMING and CLAIMED. Compare against independent source evidence. Exercise the ownership hold in SD-SMB-02 B-03 even with matching bytes. |
| B-05 | .4, .5, .7 | [Shared endpoint and volume](../verification/smb-pilot-review.md#shared). Compete with document fetch, cancel one copy and restart. Verify both budgets, retained charges, endpoint reuse and independent delivery. Include CLI, daemon, replay, parser, SQLite and log rotation. Measure peak usage and keep the reservation through cancellation until writer exit and cleanup. Verify the next admission. [G06](../verification/smb-pilot-review.md#g06) separates a waiter blocked before I/O from a writer already transferring data. Measure both. |
| C-01 | .1, .4, .7 | Measure heap, session waits, cancellation to handle release and next operation on each supported server. Compare with approved limits. |
| C-02 | .4–.7 | Repeat B-05 on the target. Prove producer denial, private permissions, atomic publication, pressure alarms and exact cleanup on target volumes. |

<a id="release"></a>
## 7. Release and CI decisions

After adoption the import owner checks affected PRs and candidates against fresh `make verify` XML and SpotBugs reports, applicable A/B assertions and separate C records with archive digest, JDK, SMBJ, server, volumes, settings and cleanup. Missing, stale, skipped or cancelled mandatory evidence blocks the claim. Confirmed violations or unapproved High residuals block approval under the [convention](../../conventions/security-engineering-convention.md#gates). SEC-GOV-3 is manual. No dedicated CI gate exists for this draft.

<a id="history"></a>
## 8. Review triggers and decisions

2026-12-12 · Draft pending [maintainer review](../verification/smb-import-copy-review.md#decision). Reopen for transport, concurrency, quotas, source count, retry or publication changes.

2026-12-13 · Extended the proposed B-05 workload under [G06](../verification/coverage-review.md#g06). Limits remain pending.

2026-12-14 · [B-04](../verification/smb-import-copy-review.md#residual) refined to separate snapshot integrity from authority to resume. Approval pending.
