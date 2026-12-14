# SD-DOC-01 · Complete document intake

[Русская версия](../ru/requirements/SD-DOC-01.md) · [Register](README.md) · [Review](../verification/document-intake-review.md)

| Field | Value |
|---|---|
| Design | Draft · 2026-12-13 · SI-2 |
| Owner | Document intake in `ioc-application` |
| Basis | `6899d35d` · [installation template](../../../packaging/templates/application.yml) |
| Delivery | Partial evidence. Intake and operations own qualification before approval for a target. |
| Sources | [Objectives and risks](../TRACEABILITY-MATRIX.md#doc), SEC-INP-2, SEC-DATA-1, SEC-LOG-1, SEC-OPS-1 |
| Constraints | [ADR 0049](../../ADR/0049-isolated-document-parser.md) · no exception |

<a id="scope"></a>
## 1. Scope

[CLI and daemon](../THREAT-MODEL.md#doc) from file selection through eligibility for canonical writes. Includes recovery of managed runs. CSV, downstream delivery and operator permission to resume have separate reviews.

<a id="requirements"></a>
## 2. Guarantee

Only a complete, policy-approved result bound to the selected document may authorise a new write.

| Clause | Obligation · priority | Risk | Required outcome | Owner |
|---|---|---|---|---|
| SD-DOC-01.1 | DATA · MUST · High | RISK-DOC-01 | Pin a private copy within the byte cap. Verify run and content identity before reuse. | JDBC workspace |
| SD-DOC-01.2 | RES · MUST · High | RISK-DOC-02 | Reserve a shared slot, enforce parser budgets and retain the slot if termination is uncertain. | Process adapter |
| SD-DOC-01.3 | TRUST · MUST · High | RISK-DOC-03 | Use the paired worker with cleared inherited environment, private scratch and diagnostics free of document text and raw worker stderr. | Bootstrap and operations |
| SD-DOC-01.4 | DATA · MUST · Critical | RISK-DOC-04 | Require valid frames, final SUCCESS, EOF, successful process exit and policy approval before promotion of fresh data. Dry runs cannot promote. | Application and reader |
| SD-DOC-01.5 | REC · MUST · Critical | RISK-DOC-02/04 | Preserve daemon retry accounting across restart. Resume only from matching evidence. Never reapply a confirmed commit. | Ingestion and storage |

The snapshot cap is the lesser of the source limit and one quarter of workspace bytes. The template gives 512 MiB. Per attempt it specifies 256 MiB heap, 262144 HTML region and 268435456 decoded UTF-16 units, 4096 archive entries, 512 MiB expanded, 128 MiB scratch and 128 files. One shared slot, 64 MiB free headroom. Startup, read, no progress and cleanup budgets are 15/120/30/5 seconds respectively. Recompute from effective settings. Sampled scratch checks need host quotas for a hard ceiling. These timers do not bound queue time.

<a id="owners"></a>
## 3. Responsibilities

The producer completes publication. The operator restricts inbox writers, binaries, private roots and logs. The adapter supervises each worker. The application owns admission and recovery. No shared library API or migration changes. Recheck existing installations with their overrides.

<a id="failure"></a>
## 4. Failure and recovery

- Before approval allow private staging and diagnostics only for document data. CLI reports failure. The daemon records a confirmed input rejection before moving the file. Capacity or outage defers work in place. After worker failure a successful independent probe permits one journal-reserved retry. See [ingestion](../../dev/ingestion.md).
- Reuse verified sealed work under its claim. When commit is possible, reconcile first. A matching receipt allows completion without parsing. Hold contradictions for investigation. Clean only released resources.

<a id="trace"></a>
## 5. Control and test map

| Clause | Control | Existing evidence | Pending |
|---|---|---|---|
| .1 | [JdbcDocumentPreparationWorkspaceFactory](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentPreparationWorkspaceFactory.java) | [JdbcDocumentPreparationWorkspaceIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentPreparationWorkspaceIT.java) | A-01, B-01, C-01 |
| .2 | [ParserChild](../../../adapters/adapter-source-process/src/main/java/com/iocextractor/adapter/out/source/process/ParserChild.java) | [ParserWorkerIT](../../../bootstrap/ioc-parser-worker/src/test/java/com/iocextractor/bootstrap/worker/ParserWorkerIT.java), [ProcessSourceReaderIT](../../../adapters/adapter-source-process/src/test/java/com/iocextractor/adapter/out/source/process/ProcessSourceReaderIT.java) | A-02, B-02, C-01 |
| .3 | [ParserChild](../../../adapters/adapter-source-process/src/main/java/com/iocextractor/adapter/out/source/process/ParserChild.java) | [ParserBundleIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/ParserBundleIT.java), [ProcessSourceReaderIT](../../../adapters/adapter-source-process/src/test/java/com/iocextractor/adapter/out/source/process/ProcessSourceReaderIT.java) | A-03, C-01 |
| .4 | [ProcessSourceReader](../../../adapters/adapter-source-process/src/main/java/com/iocextractor/adapter/out/source/process/ProcessSourceReader.java), [IocExtractionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/service/IocExtractionService.java) | [ParserProtocolTest](../../../adapters/source-parser-protocol/src/test/java/com/iocextractor/sourceprotocol/ParserProtocolTest.java), [ProcessSourceReaderIT](../../../adapters/adapter-source-process/src/test/java/com/iocextractor/adapter/out/source/process/ProcessSourceReaderIT.java) | A-04, B-01 |
| .5 | [DocumentPromotionCoordinator](../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/DocumentPromotionCoordinator.java) | [DocumentPromotionCoordinatorTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DocumentPromotionCoordinatorTest.java), [DocumentParserAvailabilityTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/ingest/admission/DocumentParserAvailabilityTest.java) | B-02, B-03 |

<a id="acceptance"></a>
## 6. Acceptance cases

| Case | Clauses | Action and expected observation |
|---|---|---|
| A-01 | .1 | With a reduced cap, copy valid files at the limit and one byte over. Only the first gets a usable pin. Reject a mismatched existing identity. |
| A-02 | .2 | Check each text and archive counter at limit and +1 in isolation. Accept equality, report the exceeded budget on overflow. Interrupt a stalled worker and check slot ownership. |
| A-03 | .3 | Use synthetic environment and stderr markers. Verify no inherited marker in the worker and no private text or raw stderr in diagnostics. Reject mismatched protocol. |
| A-04 | .4 | Compare complete success with truncated text, trailing bytes and failed exit. Only complete success reaches policy evaluation as valid input. |
| B-01 | .1, .4 | Repeat through CLI and daemon with a valid document, changed original after pinning, incomplete response and policy refusal. Compare rows, generation and CSV to baseline. Only accepted pinned input changes them. Include CLI dry run with no writes to these outputs. |
| B-02 | .2, .5 | Hold the shared slot, then restore capacity. Restart after retry reservation. Observe preserved position and retry usage, no duplicate worker and progress of subsequent valid input after resolution. |
| B-03 | .5 | Interrupt before commit with sealed work and after commit before acknowledgement. Compare run, receipt and rows. Expect one effect per planned artifact with matching proof and no new mutation on contradiction. Include interruption between artifacts and restart. Compare surviving rows, lineage, TTL and revisions with a single complete run. Record CLI exit, registration and receipt completeness separately. Compare a new invocation with same-ID daemon recovery. |
| C-01 | .1–.3 | On the installed pair verify digests, effective limits, account rights, volume quota, log access and concurrent CLI/daemon recovery. Record peak disk use, cleanup, remaining leases and next successful run. |

<a id="release"></a>
## 7. Release and CI

A confirmed violation of .1–.5 or unapproved High residual blocks approval in scope. Missing proof otherwise leaves the claim unverified. No dedicated automated gate. For an affected PR and release candidate the maintainer must map fresh `make verify` Surefire and Failsafe reports to A/B on that revision. Require zero failures and no skipped required case. Keep unmapped cases open. Operations signs C separately for each installed profile. Apply the [exception rules](../../conventions/security-engineering-convention.md#gates).

<a id="history"></a>
## 8. History

2026-12-13 · Initial draft for existing intake. Reopen for changes to entry points, worker pairing, privileges, protocol, limits, retries or commit authority. [Pending decisions](../verification/document-intake-review.md#decision).

2026-12-14 · Refined proposed cases after the [local comparison](../verification/document-intake-review.md#residual).
