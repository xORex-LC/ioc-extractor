# Security review · managed CSV copy

[Русская версия](../ru/verification/smb-import-copy-review.md) · [SD-SMB-03](../requirements/SD-SMB-03.md#scope)

## 1. Impact

2026-12-12 · Automated review for the import owner at `6c6906d85c1e2112a37db2cd86b654fe3b042a5c`. SI-2 for resource limits within existing authority. Reopen as SI-3 for a change to ownership, pinning authority or early terminal rejection under SD-SMB-02. No changes to the runtime, dependencies or permissions.

## 2–3. Assets and risks

[Objectives](../SECURITY-OBJECTIVES.md#copy) → [DFD](../THREAT-MODEL.md#copy) → [STRIDE](../THREAT-REGISTER.md#copy) → [risks](../RISK-REGISTER.md#copy) → [matrix](../TRACEABILITY-MATRIX.md#copy)

## 4–6. Design review

Prefer rejecting incomplete listings to silently taking a prefix. A large source may remain unavailable until reduced. Reserve M before ordinary claim to avoid relying on declared length. This reduces concurrency for small files. A separate quota or shared accounting must protect other workloads. Keep the queue reservation distinct from a disk lease. Shared transport primitives may be reused after reviewing cancellation semantics. Document fetch limits do not establish suitable CSV values.

<a id="joint"></a>
### SD-SMB-03 B-02 ↔ [SD-SMB-02 B-01](../requirements/SD-SMB-02.md#acceptance)

Use A1 claimed on SMB, A2 waiting on the same source, an independent local B1 already pinned and an active IOC. Restart with a partial. Check ID, rank, files, leases and both databases. In every case with available resources B1 commits once without waiting for A1. Only A2 waits for A1.

| Evidence | Copy owner · 03 | Queue owner · 02 |
|---|---|---|
| Same owned object, no pinned snapshot, stable D above M under [approved recovery policy](smb-pilot-review.md#handoff) | No new download. After writer exit remove the exact part or retain its charge. Preserve the claimed source. | Record permanent reason, report without snapshot and confirm quarantine before REJECTED. No first receipt, renewal or revision change. A2 becomes eligible after rejection. |
| D within M, disconnect | Close handles and reconcile partial and lease. Reacquire capacity before retry. | Preserve ID and rank. After recovery apply A1 then A2 once each. |
| Actual bytes exceed D or ownership conflicts | Stop before the crossing write. Preserve ambiguous evidence and count occupied space. | Hold and alert immediately. No terminal decision based on a mismatch alone. Apply the queue escalation rule to unresolved delays. |

## 7–8. Findings and evidence

[Code and tests](../requirements/SD-SMB-03.md#trace) · [Cases](../requirements/SD-SMB-03.md#acceptance)

- **FIND-SMB-06 · High · .1**. Confirmed design gap. `SmbjShareClient` 63–88 separates full listing from bounded document fetch. `SmbManagedImportSourceLifecycle` 150–178 sorts and retains observations after full listing. Recovery batch size cannot constrain this allocation. Detection owner to bound enumeration and validate A-01, B-01 and C-01.
- **FIND-SMB-08 · High · .3–.4**. Confirmed missing enforcement in the reviewed copy path. `SmbManagedImportSourceLifecycle` 287–325 checks size and remote evidence around download. `SmbjShareClient` 112–131 uses `transferTo` without the document budget. `SmbSessionPool` 63–86 serializes calls per endpoint. Per-request timeouts cannot demonstrate a whole-copy deadline. Actual excess and cancellation latency are unmeasured. Transport owner to enforce A-03–04 and qualify B-02–03, C-01.
- **FIND-SMB-09 · High · .5, .7**. No aggregate snapshot reservation found in the reviewed wiring (`DataframeImportRuntimeConfiguration` 141–176, 310–319, 496–508). `LocalFilesystemImportSnapshotStore` 205–211 defers failed partial deletion to another attempt. Multiple valid copies can compete. Storage owner to verify accounting including replay and abandoned bytes in A-05, B-03–04 and C-02. Host quotas unknown.
- **FIND-SMB-07 · Medium · .2**. Confirmed synchronization mismatch. One adapter serves multiple SMB sources (runtime configuration 167–174). Source-specific locks protect operations on one shared `HashMap` including structural updates and iteration (lifecycle 48, 88–94, 168–177). The endpoint lock ends before sample updates. Concurrent failure remains unobserved. SMB owner to isolate per-source history and verify A-02, B-01. See [Java 21 synchronization contract](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/HashMap.html).
- **FIND-SMB-10 · High impact · .6–.7**. Evidence gap. The store 64–101, 145–167 checks files and digest and can adopt existing bytes. Correct ownership across crash, late writers and target ACLs remains unverified. Import and operations own B-04 and C-02 under [OPS-8](../../KNOWN-ISSUES.md#ops-8). No substitution demonstrated.

<a id="fixture"></a>
**C-02 qualification limit · 2026-12-14 · 440b1d51.** In
[SmbManagedImportHardeningContractIT](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportHardeningContractIT.java#L53)
the fixture selects the first detected candidate without checking its identity
before claim, disposition and purge. The denial checks accept any runtime
exception. Cleanup does not include an unexpectedly created denial probe.
An unrelated failure could satisfy an assertion and unrelated input on a
shared target could be lost. No live execution. Keep FIND-SMB-10 open.
Use a dedicated empty target, require a uniquely owned candidate throughout,
check the specific permission denial with a positive control and verify exact
cleanup even on unexpected success. Treat transport failure as inconclusive.

### Verification scope

Reuse the [same revision’s local run](smb-import-queue-review.md#local) on 2026-12-12. Product and build inputs unchanged. `make verify` passed including SpotBugs. SMB lifecycle (14) covers adoption and changed evidence with doubles. Snapshot store (3) covers size rejection and reuse. Factory tests (9) cover connection policy. These results cannot establish streaming limits or combined recovery. Four external managed SMB checks skipped. No fresh candidate or live server qualification.

[G06](smb-pilot-review.md#g06) verified local contention and separate document and snapshot accounting. B-05 still needs cancellation and recovery on the target.

<a id="residual"></a>
### S3 · What does a recovered copy prove?

2026-12-14 · `440b1d51` · SI-2 · **RISK-SMB-19 · FIND-SMB-10 remains open.** Eleven local cases used five passes each, a synthetic 13-byte file and the [S2 fixture](smb-import-queue-review.md#residual). Each source type covered normal admission, two interruption points and two ownership cases. Simulated SMB also covered a transient download failure.

| Observation | Evidence and limit |
|---|---|
| Complete file published before either CLAIMED or SNAPSHOT_PINNED | On both paths recovery retained the ID and sequence, pinned the expected size and SHA-256 and emitted one pin event across all passes. Simulated SMB performed one rename and one download. |
| Transient SMB failure | The retry completed with one rename and two download attempts. No partial remained at final inspection. Cancellation latency and peak disk use were outside the exercise. |
| Ownership disputed | The [queue result](smb-import-queue-review.md#finding-13) governs admission even when the file is intact. A matching digest alone cannot authorize release. |

`LocalFilesystemImportSnapshotStore.materialize` (64–101) inspects an existing publication without invoking its writer. An independent expectation was available in the fixture. The store's own measurement alone cannot bind bytes to their producer. Require exclusive ownership through publication and evidence linking the delivery, source, claimed object and snapshot. If that link is uncertain, preserve the copy and its storage charge pending reconciliation.

Before [B-04 and C-02](../requirements/SD-SMB-03.md#acceptance) can close, check outstanding writers, crash before move, target permissions and volume accounting. The [G06 observations](smb-pilot-review.md#g06) do not establish that a cancelled writer has exited. See the [joint decision](smb-pilot-review.md#residual).

<a id="decision"></a>
## 6 and 9. Decision

**Draft.** Design approval would receive **FAIL** pending sizing, cancellation bounds, resolution of the joint case and owner disposition of High residual RISK-SMB-19. Findings block claims for their clauses. Review the three cards together before implementation. No exception, merge or release decision.
