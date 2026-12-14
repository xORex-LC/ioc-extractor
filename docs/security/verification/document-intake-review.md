# SD-DOC-01 · Document intake review

[Русская версия](../ru/verification/document-intake-review.md) · [Draft](../requirements/SD-DOC-01.md) · [Trace](../TRACEABILITY-MATRIX.md#doc)

## 1. Impact

2026-12-13 · Automated design review for the intake owner at `6899d35d`. SI-2 for existing controls in the installation template. No changes to permissions, dependencies or executable code. Reopen as SI-3 for a change of trust in parser output or worker authority.

## 2–3. Trace in both directions

- [ExtractCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ExtractCommand.java) takes the operator path. Daemon intake uses [DocumentAdmissionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/admission/DocumentAdmissionService.java) after local publication or [fetch](smb-fetch-review.md). Both pass through [IocExtractionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/service/IocExtractionService.java). The private snapshot becomes the reader input. A complete parse does not establish sender identity or accurate IOC attribution.
- [ProcessSourceReader](../../../adapters/adapter-source-process/src/main/java/com/iocextractor/adapter/out/source/process/ProcessSourceReader.java) sends the absolute snapshot path, charset and limits to [ParserWorker](../../../bootstrap/ioc-parser-worker/src/main/java/com/iocextractor/bootstrap/worker/ParserWorker.java). Text enters private storage before the final outcome. The reader checks framing, remaining text allowance, terminal status, EOF and exit. Protect the spool even on rejection.
- Back from the write, distinguish direct extraction from managed promotion. [DocumentPromotionCoordinator](../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/DocumentPromotionCoordinator.java) checks claim and evidence. A valid restored seal can bypass fresh preparation. A pinned commit receipt can bypass another write. Neither path permits treating a partial spool as a seal. A new CLI invocation has its own run. CSV mutation belongs to managed import.

A complete parse is a prerequisite for fresh promotion. Once admitted, lifecycle document commits can complete per artifact. Verify earlier receipts and recover missing effects without demanding whole-document rollback. See [storage](../requirements/SD-STATE-01.md).

## 4–6. Design

Keep the paired JVM and bounded exchange under [ADR 0049](../../ADR/0049-isolated-document-parser.md). In-process parsing would share the parent heap and failure domain. A separate service account would require new file access rules and upgrade checks. The current review assumes trusted installed code and protected local roots. It makes no claim of OS containment. [Four scenarios](../THREAT-REGISTER.md#doc) map to [five obligations](../requirements/SD-DOC-01.md#requirements). Review operator resume authority separately, including concurrent daemon ownership and audit history.

## 7–8. Evidence and limits

[Historical local run](smb-import-queue-review.md#local) · 2026-12-12 · `make verify` at `6c6906d8`. The [mapped suites](../requirements/SD-DOC-01.md#trace) covered workspace (98), parser worker (14), process reader (38), bundle (20), protocol (5), promotion (17) and availability (2). All 194 passed without skips in this subset. Only documentation changed between revisions. This is supporting evidence for individual mechanisms. The proposed cases were not separately executed. [SRC-2](../../KNOWN-ISSUES.md#src-2) retains its own candidate scope.

| Evidence gap | Consequence and action |
|---|---|
| FIND-DOC-01 · .1–.3 · Medium | Open, confirmed evidence gap. No target selected for C-01. Operations must demonstrate file privacy, quotas, diagnostic handling and cleanup on the installed profile before claiming containment. Intake owns A-01–03 and B-01–02. |
| FIND-DOC-02 · .4–.5 · High | Open, confirmed evidence gap. Component results alone cannot establish absence of partial or duplicate writes. Before approval intake and storage must compare A-04 and B-01–03 against independent database observations and reassess RISK-DOC-04. |

2026-12-13 · [G01 evidence and limits](state-02-review.md#g01) cover part of B-03 on `440b1d51`. The finding remains open.

<a id="residual"></a>
### D1 · What survived a failed command?

2026-12-14 · `440b1d51` · SI-2 · Partial B-01 and B-03. The packaged CLI and worker read synthetic HTML in isolated directories with fixed 12-hour validity and ordered registration. Dry run created no business rows, receipts or registrations. The uninterrupted control returned 0 and completed five artifacts.

A handled write failure before hashes returned 1. SQLite retained three artifact commits, including an empty one, and three of five entries in a `STAGING` receipt. The observation was `TERMINAL` and its registration closed. [Lifecycle handling](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/AppConfig.java#L482) ends the observation on both outcomes. Only the complete plan can justify success.

Calling [extract](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ExtractCommand.java#L67) again on identical bytes returned 0 with a new ID and rank 2. The old receipt stayed incomplete. The new one covered all five artifacts. The mask kept its ID and first confirmation. Source occurrences rose from one to two and expiry moved forward by 5.104 seconds. The [daemon comparison](state-02-review.md#g01) uses the original operation.

**RISK-DOC-04.** Keep Critical provisional. This case showed neither false success nor double application under one ID. An operator treating another command as a retry can change provenance and validity. Check the earlier plan and effects before authorizing a new observation. Intake and storage should retain explicit new-run semantics and assess same-ID resume separately, including ownership and evidence retention. High remains conditional on caller checks for incomplete input, policy rejection, abrupt termination and coherent recovery. FIND-DOC-02 remains open.

2026-12-14 · [D5 B-03](doc-05-review.md#preview) separates fresh document promotion from changes to existing rows and projections during lifecycle admission. Recheck both effects on preview.

<a id="decision"></a>
## 6 and 9. Decision

Design Gate for adopting the draft on 2026-12-13 · **FAIL**. Project owner review of [RISK-DOC-04](../RISK-REGISTER.md#doc) remains open. Current Critical, projected residual High. See [G01](coverage-review.md#g01). No exception or confirmed runtime defect recorded here. Merge and release decisions are pending a candidate and target. Continue the intake review with `ingest status/resume`.
