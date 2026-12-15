# SD-CSV-04 · Import status and operator replay

[Русская версия](../ru/verification/csv-04-review.md) · [SD-CSV-04](../requirements/SD-CSV-04.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-04)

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

Both failures reached [JdbcImportStatusReader](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java#L61) on the same head. **FIND-CSV-41 remains open.** Read the nullable deadline without losing absence. Retain the distinct error path for a failed query. Delivery, registration, mask and commit rows stayed equal across the paired reads. The test marker stayed out of status output and the component response. A separate `CLAIMING` retry with a deadline returned exit 0 and a pending count of one. The CLI recovery flag belongs to that process. Concurrent transitions and target permissions remain open.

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
