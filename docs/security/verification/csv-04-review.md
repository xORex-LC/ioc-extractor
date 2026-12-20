# SD-CSV-04 · Import status and operator replay

[Русская версия](../ru/verification/csv-04-review.md) · [SD-CSV-04](../requirements/SD-CSV-04.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-04)

<a id="ops-10-integration"></a>
## OPS-10 · Integration verification · 2026-12-20

The maintainer reviewed and accepted the fix. [PR #46](https://github.com/xORex-LC/ioc-extractor/pull/46) entered `main`
at [`f26846ffd3`](https://github.com/xORex-LC/ioc-extractor/commit/f26846ffd3fac116cf7891510f154365dd2c7188). The merged tree matches the tree that passed
[local verification](#ops-10-verification) and [CI](https://github.com/xORex-LC/ioc-extractor/actions/runs/50624246351). SQLite checks passed
in 22 JDBC cases and 183 paired CLI and Actuator scenarios. B-03 confirmed
queue visibility without a deadline, an explicit read failure and recovery
without changing deliveries.

**FIND-CSV-41 is closed for SD-CSV-04.3 case B-03.** Host role checks
remain open under C-01. Independent alert delivery, recovery and replay
policy need separate decisions. FIND-CSV-42, FIND-SMB-05 and FIND-OPS-42
remain open. The overall release hold remains in effect.

## Original assessment

1 · Retrospective review of existing controls · SI-2 · 2026-12-14 · 440b1d51 · CLI, import and operations

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#csv-04) · [THREAT-REGISTER](../THREAT-REGISTER.md#csv-04) · [RISK-REGISTER](../RISK-REGISTER.md#csv-04)

4–6 · [Design options](../requirements/SD-CSV-04.md#owners) · [Recovery](../requirements/SD-CSV-04.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Status prints counts and head metadata. replay requires TERMINAL, retains source and replayOf, and uses --new-delivery or a fresh UUID. Admission materializes a separate local snapshot even for SMB origin. Template retention is 30/90 days for success/failure.

[ImportStatusCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ImportStatusCommand.java), [ImportReplayCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ImportReplayCommand.java), [DataframeImportStatusService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportStatusService.java), [JdbcImportStatusReader](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java), [DataframeImportReplayService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportReplayService.java), [DataframeImportAdmissionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java), [LocalImportTerminalStore](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalImportTerminalStore.java), [application.yml](../../../packaging/templates/application.yml), [DataframeImportHealthIndicator](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportHealthIndicator.java)

materializesReplayWithoutTouchingTheForwardSource isolates replay. Terminal tests reject absent or ambiguous evidence. CLI owner must verify access and concurrent command output. Open OPS-10 affects both CLI status and import health. The typed Long read of a NULL next_attempt_at_ms can fail. Compare empty, NULL and populated cases on SQLite before relying on either signal. A failed read cannot establish commit outcome. The two queries for counts and head need a stable comparison fixture.

[DataframeImportAdmissionServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionServiceTest.java), [LocalImportTerminalStoreIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalImportTerminalStoreIT.java), [DataframeImportHealthIndicatorTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DataframeImportHealthIndicatorTest.java)

[Reader probe](service-review.md#probe) · [Component checks on 2026-12-13](smb-import-queue-review.md#current-evidence) reproduced the B-03 failure in both the CLI command and health indicator. See the [packaged checks](#status).

**FIND-CSV-41** · High · CLI, import and operations · Confirmed known gap for .3 [OPS-10](../../KNOWN-ISSUES.md#ops-10). JDBC and bootstrap own the nullable deadline and both consumers. The earlier deferral remains in force. Require B-03 before relying on recovery visibility. [Execution record](service-review.md#csv-04) · [Return criteria](../requirements/SD-CSV-04.md#acceptance)

<a id="g08"></a>
### G08 · Status versus the ledger

2026-12-14 · `440b1d51` · SI-2. `ImportStatusCommand.call` and `DataframeImportHealthIndicator.health` used the same `JdbcImportStatusReader` and fixed clock in a quiescent fixture. A missing table raised a read error in both. Empty and terminal-only projections returned zero pending work. A synthetic projection with all ten nonterminal state labels and a terminal row gave ten pending entries. A past, equal or 2.9-second future deadline gave delays of 0, 0 and 2 seconds in both channels. The private candidate marker stayed out of both views and SQLite change counts stayed fixed for the timed cases. The projection tests rendering only.

Separately, a real reservation on a newly migrated service database created a `DETECTED` head without a retry deadline. Both calls raised SQL exceptions while reading the optional timestamp (`JdbcImportStatusReader` 55–63). The CLI printed no successful status. The ledger returned the unchanged delivery afterward. This reproduces OPS-10 at the component boundary. B-03 still needs all legal transition and deadline combinations. See [replay and audit](ops-05-review.md#g08).

<a id="status"></a>
### B-01 and B-03 · Packaged CLI and Actuator · 2026-12-14

The [ioc](../../../packaging/templates/ioc#L14) wrapper requires root and runs the requested command as the service account. It forwards both operations. Operations must demonstrate that an observer cannot request a replay and that the initiating operator can be identified. We ran the JAR directly with local synthetic data. This does not qualify host grants, audit collection or installed units.

| Stable ledger | `import status` | Loopback `/actuator/health/dataframeImport` |
| --- | --- | --- |
| Terminal only | Exit 0, no pending deliveries | HTTP 200, zero pending |
| One `SNAPSHOT_PINNED` replay with no retry deadline | Exit 1, no successful status | HTTP 500 |
| Both terminal after restart | Exit 0, no pending deliveries | HTTP 200, zero pending |

Both failures reached [JdbcImportStatusReader](https://github.com/xORex-LC/ioc-extractor/blob/440b1d516bcf5f0f1ff0ff3a2fedae80208fb22c/adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java#L61) on the same head. **FIND-CSV-41 remains open.** Read the nullable deadline without losing absence. Retain the distinct error path for a failed query. Delivery, registration, mask and commit rows stayed equal across the paired reads. The test marker stayed out of status output and the component response. A separate `CLAIMING` retry with a deadline returned exit 0 and a pending count of one. The CLI recovery flag belongs to that process. Concurrent transitions and target permissions remain open.

<a id="replay"></a>
### B-02 · Registration and confirmation

[DataframeImportReplayService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportReplayService.java#L36) checks the terminal parent. Repeating the same explicit child ID in new CLI processes before and after completion kept one child and an unchanged parent. A nonterminal parent was refused. With the retained unit temporarily unavailable, [DataframeImportAdmissionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java#L109) reserved a linked child before materialization. Exit 0 left `CLAIMING` with no new receipt. Restoring the unit and repeating the ID pinned the same child. This confirms [FIND-SMB-04](smb-import-queue-review.md#finding-04). Under [S2.7](../requirements/SD-SMB-02.md#replay) check authority and evidence before registration and protect them through use.

**FIND-CSV-42 · High · Import and storage · Partial failure of [S2.8](smb-import-queue-review.md#historical-replay).** We replayed an active local IOC with the same source and bytes. With `renew-unchanged` enabled, its deadline advanced by 98,670 ms. With only this setting disabled on a copy, the active row stayed equal. Both children committed with zero public mutations. Both runs preserved the canonical ID, lifecycle ID and revision. The control used a different contract fingerprint, confirming current policy selection.

[DataframeImportPromotionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportPromotionService.java#L100) constructs the write command without the replay link. [JdbcCanonicalImportWriter](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriter.java#L730) decides renewal from the staged policy and merge result. Preserve the original observation through promotion and recovery. Keep the new request ID for audit. Verify that only a fresh eligible confirmation can extend validity. Changing one setting does not establish that guarantee across other merges, expired rows or SMB. The agreed [time rules](../requirements/SD-SMB-02.md#supplier-time) still need independent review for the SI-3 transition.

<a id="expiry"></a>
### B-02 · After expiry

With `renew-unchanged` disabled, we waited until a 15-second lifecycle had expired. On separate copies of the same databases we compared an operator replay with fresh supplier input. Source, contract fingerprint and snapshot digest matched. Only the operator request had a replay link. Both created a new active lifecycle, advanced the revision and put the IOC back into the mutable CSV. Only the fresh supplier delivery met the [S2.8 eligibility rule](../requirements/SD-SMB-02.md#expired-replay). This extends FIND-CSV-42. We did not test immutable export or recipient delivery.

2026-12-14 · [FIND-STATE-52](state-05-review.md#replay) confirms loss of retained input after replay registration at the ordinary age cutoff. Include concurrent cleanup and restart in [SD-SMB-02.7](../requirements/SD-SMB-02.md#replay).

2026-12-14 · [O4](ops-04-review.md#aggregate) confirmed HTTP 500 for aggregate health during OPS-10 while ping remained UP.

<a id="decision"></a>
## 6 and 9. Partial design agreement

2026-12-13 · The project owner [agreed to .3](../requirements/SD-CSV-04.md#history) (MUST · High). Clauses .1 and .2 remain open.

Design Gate · **FAIL · SD-CSV-04.3 and FIND-CSV-42**. Resolve the replay boundary with S2.7–.8. FIND-CSV-41 and OPS-10 remain open for SSDLC remediation and joint CLI and Actuator verification under [B-03](../requirements/SD-CSV-04.md#acceptance). The owner has not accepted [RISK-CSV-43](../RISK-REGISTER.md#csv-04). No exception, merge or release approval.

<a id="ops-10-design"></a>
## 1–6. Proposed status repair · 2026-12-20

**1–3 · SI-2 · [OPS-10](../../known-issues/OPS-10.md) · [#45](https://github.com/xORex-LC/ioc-extractor/issues/45).**
The status path matches on `e39dee3a` and `d8f5b29e`. A local SQLite
reservation and a pinned replay both reproduced exit 1 and HTTP 500 when
the first pending delivery had no retry deadline. This affects the
[operator signal](../SECURITY-OBJECTIVES.md#csv-04) for local and SMB
deliveries. An unavailable signal cannot establish a processing or commit
outcome. The proposal keeps storage, authority, replay and recovery unchanged.

**4–5 · [SD-CSV-04.3](../requirements/SD-CSV-04.md#requirements) · MUST · High.**
The proposed controls apply to the existing read path only.

| Owner | Proposed behavior | Required check |
| --- | --- | --- |
| JDBC | Check the SQLite storage class in the existing head query. Accept NULL or INTEGER. Pair `getLong` immediately with `wasNull`. Only NULL means absent. | Distinguish missing head, missing deadline, epoch zero and malformed values. Keep FIFO order and exclude terminal rows from both queries. |
| Import application and CLI | Propagate a distinct status-read failure. Exit 1 with `IMPORT.STATUS_UNAVAILABLE` on stderr and no partial summary or exception text. Preserve successful output. | Fail each query and the row conversion separately. Restore access and repeat the read without replay. |
| Bootstrap and operations | Return `OUT_OF_SERVICE` for an unavailable import status. Expose the same code when details are visible. Omit unavailable counts and head fields. Explicitly map this status to HTTP 503 in both supplied profiles. | Check the component, aggregate and health CLI with visible and hidden details. The mapping also affects other contributors returning this status. Check overrides and a concurrent higher-priority `DOWN`. |

The current driver rejects typed `Long` for NULL. Numeric conversion alone
can turn malformed text into zero. An isolated Spring Boot 4.0.8 probe with
a fixed health contributor returned HTTP 200 for `OUT_OF_SERVICE` under the
current mapping and 503 with the proposed entry. A hidden component may
return 404. A separate `DOWN` can determine the aggregate, so verify the
body and the component independently.

**6 · Design approved for implementation · 2026-12-20.** The project owner
approved the SI-2 proposal above for OPS-10 on the reviewed `e39dee3a`
status path, also present on `d8f5b29e`. The decision covers the two
separate queries, the CLI and component failure responses and HTTP 503
for every `OUT_OF_SERVICE` in both supplied configurations. Keep the
existing `DOWN` priority. This decision grants no risk exception, merge
or release approval.

**Planned verification.** Run
[B-03](../requirements/SD-CSV-04.md#acceptance) against a fixed clock and an
unchanged migrated ledger. Compare all legal states, retry boundaries and
mixed queues with independent row counts and head values. Check both
consumers, the packaged application, safe diagnostics, no writes and no
reprocessing. Concurrent commits can separate the two observations. A
shared snapshot would require a separate decision. At the design decision, implementation and
acceptance were pending. The earlier finding, restrictions and unrelated
replay decisions remain in force.

<a id="ops-10-verification"></a>
## 7–9 · OPS-10 · 2026-12-20 · Local verification

**7 · Implementation.** In the working tree based on `d8f5b29e` the reader
checks SQLite storage, calls `getLong` and immediately checks `wasNull`.
The two queries remain independent. Both consumers distinguish no deadline,
zero delay and a failed read. The latter produces `IMPORT.STATUS_UNAVAILABLE`.
Driver messages and unknown stored codes stay out of the summary. Migrations,
dependencies, processing order and replay authority are unchanged.

**8 · SD-CSV-04.3, B-03 · PASS within the tested scope.** Temurin 21.0.11,
Xerial 3.54.1.0, Boot 4.0.8, temporary SQLite files, service schema 19.
With time fixed at `2026-12-20T09:00:00Z` the original JDBC regression failed
only for an absent deadline. Four controls with deadlines passed.

- [JDBC tests](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReaderIT.java) distinguish absence, epoch, integer limits,
  loss of precision, invalid storage, unknown codes and failure on either borrow.
- [Paired tests](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DataframeImportStatusIT.java) check both consumers across ten states,
  attempts and deadlines. Of 180 combinations, 179 are valid. DETECTED has
  no incoming transition to clear a deadline while retaining attempts.
- An independent comparison covered 218 observations including mixed queues,
  14 failures and restored access. Delivery, transition and registration rows
  matched after every read. JDBC instrumentation recorded only SELECTs.
  The canonical database was isolated from this reader. A separate packaged
  run compared six tables across both temporary databases, including commit
  receipts and artifact rows. A real replay observed at SNAPSHOT_PINNED
  completed after restart. Reading status initiated no replay.
- A targeted read failure yielded CLI exit 1 without a summary and
  OUT_OF_SERVICE with HTTP 503 for both component and aggregate on loopback.
  The same queue was readable after recovery. A concurrent DOWN retained
  aggregate DOWN and HTTP 200. See [monitoring](../../../docs/guides/dataframe-import.md#observe-progress).
  A separate technical reviewer derived expectations from the input rows
  before comparing outputs and found no differences in scope.

**9 · Recommendation.** FIND-CSV-41 is fixed in the local candidate.
The import owner keeps the finding and [OPS-10](../../../docs/known-issues/OPS-10.md) open pending
integration verification and maintainer disposition. Merge requires diff
review, checks on the proposed revision and the owner's decision. Repeat
affected B-03 cases for code or profile changes. Startup or migration failure,
shared database outage, installed roles and C-01 remain unverified.
Concurrent commits can separate the observations. FIND-CSV-42, FIND-SMB-05,
FIND-OPS-42 and the overall block remain. No exception or release decision.
