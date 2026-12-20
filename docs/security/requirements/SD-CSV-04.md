# SD-CSV-04 · Import status and operator replay

[Русская версия](../ru/requirements/SD-CSV-04.md) · [Review](../verification/csv-04-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-04)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-14 · SI-2 · 440b1d51 |
| Owner for all clauses | CLI, import and operations |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#csv-04) · [RISK-REGISTER](../RISK-REGISTER.md#csv-04) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B1 B2 B5 B6 · Local operator → aggregate service ledger status or new linked occurrence → retained terminal evidence → C2 and C3. Assume host-controlled CLI access.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-CSV-04.1 | TRUST · MUST · High | RISK-CSV-41 | Restrict replay to authorized operators and expose only aggregate status without raw input or paths. |
| SD-CSV-04.2 | REC · MUST · High | RISK-CSV-42 | Bind each authorized replay to terminal parent, source and distinct child ID. Block missing evidence from promotion. Apply [S2.7](SD-SMB-02.md#replay) before registration. Keep original observation time and eligibility under [S2.8](SD-SMB-02.md#expired-replay). |
| SD-CSV-04.3 | REC · MUST · High | RISK-CSV-43 | CLI and Actuator must report every valid delivery state, including those without a scheduled retry. Both must distinguish a read error from an empty queue, successful processing and failed processing. Reading status must neither change a delivery nor trigger replay. |

<a id="owners"></a>
## 3. Responsibilities and options

Operations should require a recorded replay ID for retries. Fresh IDs permit intentional separate occurrences but need audit and retention coordination with P5 and S2.

For .3 the application defines valid states and optional retry timing. JDBC preserves a missing deadline. CLI reports a failed query explicitly. The Actuator indicator reports unavailable status data. Operations checks the ledger before deciding on recovery if either view fails.

<a id="failure"></a>
## 4. Failure and recovery

Absent evidence can leave a reserved retry. Inspect ledger before repeating after interruption. Never reopen the original or infer completion from CLI success.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [ImportStatusCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ImportStatusCommand.java), [ImportReplayCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ImportReplayCommand.java) | [DataframeImportAdmissionServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionServiceTest.java) | B-01, C-01 |
| .2 | [ImportReplayCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ImportReplayCommand.java), [DataframeImportReplayService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportReplayService.java), [DataframeImportAdmissionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java), [LocalImportTerminalStore](../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalImportTerminalStore.java) | [DataframeImportAdmissionServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionServiceTest.java), [LocalImportTerminalStoreIT](../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalImportTerminalStoreIT.java) | B-02, C-01 |
| .3 | [ImportStatusCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ImportStatusCommand.java), [DataframeImportStatusService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportStatusService.java), [JdbcImportStatusReader](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java), [DataframeImportHealthIndicator](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportHealthIndicator.java) | [DataframeImportHealthIndicatorTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DataframeImportHealthIndicatorTest.java), [JdbcImportStatusReaderIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReaderIT.java), [DataframeImportStatusIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DataframeImportStatusIT.java) | B-03, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-04) · [Controls, tests and limits](../verification/csv-04-review.md#evidence)

<a id="acceptance"></a>
## 6. Acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Compare status output with ledger counts and synthetic private markers. Confirm no marker disclosure and no delivery creation by status. Compare command exit, HTTP component status, ledger and receipts on the same head. |
| B-02 | .2 | Repeat one ID during retention and restart. Expect at most one matching child and unchanged parent. Reject nonterminal parent. Refuse missing evidence before registration. Compare both renewal settings. Check original time, deadline, revision, receipt and active membership after restart. Cover expired and active rows and a fresh supplier delivery separately. |
| B-03 | .3 | Run CLI and the Actuator indicator against the same quiescent SQLite fixture with a fixed clock. Cover an empty queue, terminal deliveries only and all legal states. Exclude terminal deliveries from the counts and queue head. Compare the CLI sum with the nonterminal total and check the queue head against the ledger. Where valid, test no deadline (delay absent), due or past (0 s) and future (remaining whole seconds). Force a read error and verify distinct failure in both views. In every case verify unchanged deliveries and no replay. |
| C-01 | All | Operations verifies host role separation and audit attribution with a synthetic retained unit and read-only identity. Demonstrate that a status-only operator cannot request a replay through the installed launcher. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/csv-04-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

For releases affecting managed import, a violation of .3 or missing evidence of compliance blocks release subject to the project’s exception rules. Keep OPS-10 open through SSDLC remediation until the fix passes the B-03 integration regression on SQLite.

[Local repair verification](../verification/csv-04-review.md#ops-10-verification) does not qualify deployment or authorize release.

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-13 · The project owner agreed to .3 only (MUST · High) because a missing retry deadline is valid. Clauses .1 and .2 remain under review. The card remains a draft.

2026-12-14 · Proposed .2 and B-01/B-02 clarifications. The agreement on .3 stands. [Local review](../verification/csv-04-review.md#replay)
