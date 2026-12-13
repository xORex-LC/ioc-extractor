# SD-SMB-01 · Bounded document fetch over SMB

[Русская версия](../ru/requirements/SD-SMB-01.md) · [Standard](../../conventions/security-engineering-convention.md) · [Register](README.md)

| Field | Value |
|---|---|
| Design | Accepted · revision 3 · 2026-12-13 |
| Owner | Document intake in `ioc-application` |
| Basis | Existing [fetch flow](../../dev/sync.md) at `b98072e21c5c2200b6b5d1bf5df7367623f5340f`, fetch enabled with the [installation defaults](../../../packaging/templates/application.yml) |
| Delivery | Partial component coverage. Open gaps include OPS-12 (.8) and [FIND-SMB-11](../verification/smb-fetch-review.md#fixed-name) (.9). Intake owner retains integrated verification for implementation planning. Transport owner qualifies cancellation before claiming a target-specific bound. |
| Requirement sources | [Objectives](../SECURITY-OBJECTIVES.md) · [risks](../RISK-REGISTER.md#smb-fetch) · [design alternatives](../verification/smb-fetch-review.md#design) |
| Exceptions | None recorded for this revision |

<a id="scope"></a>
## 1. Scope and trust boundaries

The CLI (`sync fetch`, fetch in `sync all`) and daemon accept remote metadata
and bytes from a producer-controlled share. Follow [boundary B2](../THREAT-MODEL.md#fetch-flow)
through private staging and atomic publication to the local inbox (B1).
Only [ingestion](../../dev/ingestion.md) may admit that delivery for canonical writes.
Protect local capacity, other work and existing IOC data.

The producer hands off closed files. The operator coordinates all inbox
writers. Competition for the final name remains [OPS-12](../../KNOWN-ISSUES.md#ops-12).
Separate contracts cover managed CSV import, author authenticity, session
encryption, parser limits and recovery after publication. Matching size alone
does not authenticate content.

Immutable deliveries keep their existing identity rules. For sources that
update one document in place, .9 covers the latest observable version.
Versions replaced between checks may be missed. Delivering every revision
would require a separate source contract. This scope excludes managed CSV
import and leaves IOC expiry and withdrawal rules unchanged.

<a id="requirements"></a>
## 2. Security guarantee

A rejected transfer must remain invisible to ingestion and leave subsequent
eligible work able to proceed after resources recover.

All nine clauses are mandatory (MUST). Prohibitions use MUST NOT.
The grouping below explains the existing clauses and review priority.
The [risk review](../verification/smb-fetch-review.md#decision) remains provisional.

| Clauses | Category | Priority | Rationale |
|---|---|---|---|
| .1–.3 | RES | High | RISK-SMB-01 · bound aggregate work and storage |
| .4–.5 | DATA | Critical | RISK-SMB-02 · prevent admission of rejected data |
| .6–.7 | REC | High | RISK-SMB-01, RISK-SMB-02 · recover intake without admitting abandoned bytes |
| .8 | DATA | High | RISK-SMB-03 · preserve existing inbox entries during concurrent publication |
| .9 | DATA | High | RISK-SMB-07 · detect changed content at a fixed path without replaying unchanged input |

| Clause | Required observable behavior | Owner |
|---|---|---|
| SD-SMB-01.1 | Count actual bytes before each write. Allow exactly B. Do not write a chunk crossing the per-attempt or cumulative B limit. Require the final length to match the listing. | Intake and SMB |
| SD-SMB-01.2 | Share elapsed and no-progress deadlines across connection, transfer and retry waits. At expiry initiate cancellation and reject the transfer. Only positive reads count as progress. | Intake and SMB |
| SD-SMB-01.3 | Reserve B before copying. Account for concurrent reservations, workspace use on the same volume, scratch and free-space headroom. Check the landing volume separately when volumes differ. | Workspace owner |
| SD-SMB-01.4 | Keep partial bytes in private staging. Publish a complete, checked, flushed file by atomic move. | Intake |
| SD-SMB-01.5 | A pre-publication rejection must cause no ingestion admission, canonical mutation, validity renewal or artifact revision change. | Intake and storage |
| SD-SMB-01.6 | Release owned transfer resources and remove partials on exit. Recover abandoned reservations and files without touching active owners. | SMB and workspace owners |
| SD-SMB-01.7 | After recovery a later eligible document can land and reach SQLite through the daemon. | Intake |
| SD-SMB-01.8 | Publish only with atomic, exclusive ownership of the final inbox name. Never replace an existing entry, regardless of source or concurrency. If ownership cannot be guaranteed, refuse publication and preserve the existing entry. Distinct names may proceed in parallel. | Intake and local filesystem adapter |
| SD-SMB-01.9 | For an updating document, detect the latest complete version available throughout a successful bounded check, even with unchanged path, size and modification time. Compare with the last confirmed delivery for that source and path across restarts. Reobserving identical bytes must cause no new delivery, processing or IOC renewal. | Intake, SMB and fetch ledger |

B is the lesser of `max-source-bytes` and one quarter of `workspace-bytes`
(512 MiB by default). A new detection cycle can start a new budget for
unsettled work. Defaults are three attempts including the first, 120 s
elapsed and 30 s without progress. Listing, reservation, flush, move and
parsing fall outside the transfer timer. The 4,096-entry listing limit
applies before filename filters. Workspace accounting defaults to 8 GiB
with 64 MiB free-space headroom. The inbox backlog and archives need host
capacity planning. Effective validated overrides govern each deployment.

<a id="owners"></a>
## 3. Responsibilities

- Application owns admission, retry classification and the fetch ledger.
  Bootstrap must wire budgets and reservations for both entry points.
  The SMB adapter owns streaming, interruption and handle cleanup.
  The JDBC workspace adapter owns reservations and reconciliation.
- [Operators and producers](../../guides/remote-storage-sync.md) restrict network
  destinations, grant read/list access, protect staging, verify atomic moves
  on the local filesystem and monitor capacity. Keep immutable deliveries available
  for reconciliation. CLI fetch alone ends at delivery.
- Existing keyed execution in `ioc-platform-concurrency` serializes work
  within a process. It cannot coordinate a separate CLI. The service owns version tracking.
- For .8 the application coordinates deliveries and records conflicts. The local
  filesystem adapter must enforce exclusive publication. Until OPS-12 closes,
  operations must restrict write access and coordinate all writers, including
  the daemon, separate CLI processes and local producers.

- For .9 intake distinguishes content changes from retries. The SMB adapter
  and producer must support a consistent read within .1–.3. The ledger
  preserves confirmation across restarts. Reconcile uncertain publications
  before advancing the comparison baseline. Apply .8 to each handoff.

<a id="failure"></a>
## 4. Failure and recovery

The current fetch key uses source ID, remote path, listed size and modification
time. For .9 this key alone cannot establish that content is unchanged.
The following outcomes assume a writable service ledger. It may record
attempts and sanitized reasons. Before publication, clauses .4–.6 and .8 apply
even when recording a failure also fails.

| Condition and phase | Allowed outcome | Recovery |
|---|---|---|
| Parser unavailable or no reservation available | Defer without a terminal record or download | Reconsider when capacity returns |
| Reservation I/O failure before admission | FAILED / LANDING_CAPACITY_IO | Correct storage conditions and retry |
| Declared or actual single-attempt size exceeds B | SKIPPED / SOURCE_BYTES | Settled for this key. A changed key is a new candidate. |
| Cumulative retry bytes exceed B | FAILED / RETRY_BYTES | Eligible in a later cycle |
| Deadline expires | FAILED / NO_PROGRESS or ELAPSED | Cancel and release resources, then allow a later cycle |
| Final size differs within budget or transport fails | FAILED after applicable retries | Reconcile unresolved work. Preserve the remote file. |
| Name occupied or exclusive publication unavailable | Refuse before publication. Record the conflict without claiming FETCHED for this attempt. | Preserve the destination and remote source. Clean up only owned staging. Reconcile ownership and ledger state before retry. |
| Inconsistent or interrupted version check | No partial or mixed delivery. Preserve the last confirmed version. | Retry within the existing budgets or defer to the next check. Reconcile any pending handoff first. |
| Crash before move | Only private partial and reservation may remain on disk for this transfer | Recover abandoned ownership, then retry |
| Move completed before FETCHED was durable | A complete file may already have been consumed | Reconcile using the [fetch protocol](../../dev/sync.md). Duplicate observation is possible. Never infer rollback from a missing record. |

FETCHED records delivery. The daemon's journal and dataframe commit evidence
determine subsequent processing. A cleanup failure after a settled delivery
must not reopen that key.

<a id="trace"></a>
## 5. Implementation and test mapping

Related controls in [Security Engineering](../../SECURITY-ENGINEERING.md)
include SEC-CFG-1 for configuration, SEC-DATA-1 for durable protocols
and SEC-OPS-1 for host limits. SEC-DATA-4 governs the separate channel policy.
The following references describe the reviewed implementation and test scope.

| Clause | Implementation | Existing check | Remaining verification |
|---|---|---|---|
| .1 | [DownloadBudget.copy](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/DownloadBudget.java), [SMB download](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbjShareClient.java) | [Byte and retry limits](../../../core/ioc-application/src/test/java/com/iocextractor/application/sync/DownloadBudgetTest.java), [session handling](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbFileTransportIT.java) | A-01–06 and B-01 through both entry points |
| .2 | [Budget supervision](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/DownloadBudget.java), [wiring](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/SyncConfig.java) | [Controlled interruption](../../../core/ioc-application/src/test/java/com/iocextractor/application/sync/DownloadBudgetTest.java) | A-06–08, C-01–02 with real I/O |
| .3 | [reserveLanding](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentPreparationWorkspaceFactory.java) | [Shared quota and usable space](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentPreparationWorkspaceIT.java) | A-09, B-03 and B-06 across volumes |
| .4 | [fetchAdmitted](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/RemoteFetchService.java) | [Staging and length checks](../../../core/ioc-application/src/test/java/com/iocextractor/application/sync/RemoteFetchServiceTest.java) | A-10 and B-04 around restart |
| .5 | [Fetch ledger](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/RemoteFetchRecord.java), [promotion](../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/DocumentPromotionCoordinator.java) | [Durable fetch state](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcRemoteFetchLedgerIT.java) covers coordination only | B-01 and B-05 through SQLite |
| .6 | [Transfer reservations](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentPreparationWorkspaceFactory.java) | [Orphan and active leases](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentPreparationWorkspaceIT.java) | B-02–04, C-01–02 for handles |
| .7 | [Fetch](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/RemoteFetchService.java) and [ingestion](../../dev/ingestion.md) | [Source isolation and restart](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/RemoteFetchSourceIsolationIT.java) ends at inbox | B-01–07 through commit, C-02 after reconnect |
| .8 | [RemoteFetchService](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/RemoteFetchService.java) checks absence before download and moves later. OPS-12 remains open. | [Source isolation and restart](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/RemoteFetchSourceIsolationIT.java) covers distinct names only. | B-08, B-09, C-03 |
| .9 | [RemoteSourceMonitor](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/RemoteSourceMonitor.java), [RemoteFetchService](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/RemoteFetchService.java), [RemoteObject](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/RemoteObject.java) | [RemoteFetchServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/sync/RemoteFetchServiceTest.java) covers the current metadata skip. Fixed-path detection is unimplemented. | B-10, B-11, B-12, C-04 |

<a id="acceptance"></a>
## 6. Acceptance cases

Case IDs describe required observations. A linked test may cover only part
of a case. Use bounded synthetic inputs, isolated directories and databases,
controlled waits and a containing test timeout. Inspect the fetch ledger,
staging, reservations, admission and dataframe effects independently.

| Case | Clauses | Setup and action | Expected observations |
|---|---|---|---|
| A-01 | .1, .4 | List and receive 1,023 bytes with B = 1,024 | Complete file delivered |
| A-02 | .1, .4 | List and receive exactly B | Complete file delivered |
| A-03 | .1, .4 | List B+1 | SKIPPED / SOURCE_BYTES without downloading |
| A-04 | .1, .4 | List at most B, receive more than B | Excess chunk not written, SKIPPED / SOURCE_BYTES, no landing |
| A-05 | .1, .4 | Change length within B | FAILED, no landing |
| A-06 | .1, .2 | Receive 5 bytes then retry with 4 under B = 8 | RETRY_BYTES, no second-chunk write or publication |
| A-07 | .2 | Stop progress, including zero reads | NO_PROGRESS, cancellation and no landing |
| A-08 | .2 | Maintain progress until total expiry | ELAPSED, cancellation and no landing |
| A-09 | .3 | Deny a reservation due to capacity | Deferred without copying |
| A-10 | .4, .6 | Fail after staging before move | No visible input, resources released or accounted for recovery |
| B-01 | .4–.7 | Reject an oversized transfer, then send a distinct valid document | No admission or business effect for the first. Expected IOC and revision for the second. |
| B-02 | .1, .2, .4–.7 | Exhaust eligible transport retries, restore connectivity, submit a valid document | Retry waits count against the original budget. No effects on canonical data from the failure. Later commit succeeds. |
| B-03 | .3, .6, .7 | Restore capacity after deferral | No stale reservation. Deferred work completes. |
| B-04 | .3, .4, .6, .7 | Restart with an abandoned partial and a separate active owner | Reclaim only abandoned state. Later work completes. |
| B-05 | .5 | Seed an active IOC, advance controlled time within validity and reject a document containing that IOC | Original ID, deadline and revision remain unchanged |
| B-06 | .3, .6, .7 | Run parallel endpoints on shared and separate volumes | Reservations stay within scope. Other eligible work completes. |
| B-07 | .1–.7 | Repeat rejection and recovery via CLI and daemon with lower limits | Both apply the overrides. The daemon commits the valid delivery. |
| B-08 | .4, .8 | Test an occupied name, then synchronize two publishers on one free name. Include CLI, daemon and a local writer. Hold consumption until inspection. | Existing bytes survive. Only one publisher can create the free name. A losing fetch reports conflict without FETCHED or damage to the winner. Different names still succeed. |
| B-09 | .5–.6, .8 | Interrupt before publication and after publication before FETCHED. Restart with the file still present, already consumed or replaced by another producer. | Reconcile ownership, ledger, intake and receipts before retry. Never overwrite or delete another delivery or infer successful publication from the name alone. |
| B-10 | .7–.9 | Via CLI and daemon, observe A, A, B, A at one path with equal size and timestamps. Restart before the second A. Repeat with a second source. | Three deliveries per source. Repeated A creates no new admission or TTL change. Returning to A after confirmed B is a new transition. |
| B-11 | .7, .9 | Observe A. Replace it with B and C between checks. Hold D stable through the next successful check. | Deliver A and D. No requirement to recover unseen B or C. If the file returns to A before any change was observed, omit the duplicate. |
| B-12 | .1–.6, .8–.9 | Change content mid-read, exhaust a transfer budget and interrupt publication in separate runs. Restart and reconcile as in B-09. | No mixed file, overwrite or premature confirmation. Preserve the last confirmed state on refusal. Resume with a complete version without duplicating a confirmed delivery. |
| C-01 | .2, .6 | On a disposable supported share measure stall cancellation with the packaged client | Record cancellation, return time, handle release and cleanup |
| C-02 | .2, .6, .7 | Disconnect and reconnect the packaged client on the same test target | Endpoint available for reuse. Next transfer and cleanup succeed. |
| C-03 | .8 | Operations repeats B-08 on each supported landing filesystem with separate processes. Check refusal when exclusive publication is unavailable. | Record the filesystem, permissions and observed results. No fallback may replace an existing file. |
| C-04 | .9 | Repeat B-10 and B-11 on a supported SMB target. Suppress change notifications, replace the file during a read and compare against known bytes. | Polling detects the stable replacement. Each publication matches one complete version. Defer if consistency cannot be established. Record the producer update protocol and transfer cost. |

For C record archive digest, JDK, SMBJ, server family/version, profile and
filesystem. The deadlines trigger cancellation. Measure actual return times
before the transport owner proposes a maximum cancellation latency.

<a id="release"></a>
## 7. Release and CI decisions

For a candidate claiming this scope, treat a confirmed violation of .4 or
.5 affecting integrity as critical. Treat loss of resource bounds, recovery
or subsequent intake (.1–.3, .6–.7) and violations of .8 or .9 as high impact. Hold release for review
under the [release policy](../../RELEASE-PROCESS.md). These are engineering
priorities. Missing target evidence leaves that target claim unqualified.
Record missing or failed cases explicitly and apply the [standard](../../conventions/security-engineering-convention.md#evidence).

Review is manual. For future CI, the build owner should pilot A and B on
the PR and release candidate commit via `make verify`. Require all mapped
cases to execute and pass in matching Surefire/Failsafe XML before reporting
success. Missing, stale, skipped or cancelled results remain unverified.
Qualify C separately on the exact archive. No dedicated CI rule is active.

<a id="history"></a>
## 8. Review triggers and decisions

Reopen on changes to SMBJ or JDK behavior, effective limits, retry logic,
entry points, storage topology, ownership, publication or recovery.
The intake owner schedules missing A/B coverage when implementation work
is selected. The transport owner schedules C before extending target support.

| Revision | Date | Decision and responsible role | Reason and impact |
|---|---|---|---|
| 1 | 2026-12-12 | Design accepted by maintainer | Establish the document fetch contract. Remediation, additional checks and gate activation are separate work. |
| 1 | 2026-12-13 | Project owner retained revision 1 and chose mitigation for [RISK-SMB-02](../RISK-REGISTER.md#smb-fetch) | Intake and storage will verify rejection and recovery through SQLite in B-01 and B-05 during later SSDLC work. Residual High remains unaccepted. |
| 2 | 2026-12-13 | Project owner accepted .8 (MUST · High). Clauses .1–.7 unchanged. | A competing writer can occupy the name during download. Keep OPS-12 open pending remediation, B-08, B-09 and C-03. |
| 3 | 2026-12-13 | Project owner selected the latest complete version for .9. Clauses .1–.8 remain in force. | A fixed path may carry changing bytes. Intermediate versions are outside this guarantee. Implementation and verification remain open. |
