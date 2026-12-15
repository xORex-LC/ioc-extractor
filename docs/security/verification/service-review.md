# Service review · design and evidence

[Русская версия](../ru/verification/service-review.md) · [Traceability](../TRACEABILITY-MATRIX.md) · [Controls](../../SECURITY-ENGINEERING.md)

2026-12-13 · `6899d35d123e82f0070a4fb87016cdf3dd77afcb` · installation template and documented overrides. Disabled paths assume explicit enablement with their prerequisites. The review covers the current architecture and separately identifies proposed behavior. S1–S3 denote SMB, D documents, C managed CSV, P persistence and coordination, E output, O operations, L library consumers and BLD build and distribution.

The original SI-2 review covered existing authority. A new trust model or new authority reopens SI-3 including the queue redesign in S2. The original 37 rows received an independent second agent review against implementation and evidence. This supplies technical feedback only. Qualified review and approvals remain with designated maintainers. No exceptions were granted.

[Coverage review G01–G09](coverage-review.md) adds E4 and extends the baseline. Independent review and execution of these additions remain open.

<a id="gates"></a>
## Verification and release rules

For each affected PR and candidate the owner named on the card compares fresh Surefire and Failsafe results from `make verify` and any listed shell checks with the exact revision and profile. A is component evidence, B exercises the stated contract through the caller including boundary and error behavior, C qualifies the installed or consumer profile. For new cards component evidence is mapped directly to B without a separate A identifier. Capture pre/post state, side effects, resource release and cleanup. Require zero failures and no skipped mandatory case. Existing suites support parts of B. The new cases have no dedicated CI gate or complete execution record.

A confirmed MUST violation or unapproved High or Critical residual blocks the affected decision. Otherwise missing proof leaves it NOT VERIFIED. Project owners decide residual risk independently of implementation. Every evidence gap remains open until its owner records case results and reassesses the risk. Medium evidence findings denote incomplete assurance, separate from the severity of potential harm. See [gates and exceptions](../../conventions/security-engineering-convention.md#gates).

## Local execution

- Isolated checkout, JDK 21.0.11, Maven 3.9.9. First verify interrupted (143). A new `MAVEN_ARGS=-o JAVA_TOOL_OPTIONS=-XX:ActiveProcessorCount=4 make verify` passed, including SpotBugs. 331 XML reports, 2930 executed, zero failures or errors, 8 skipped (seven SMB and one JDBC load). Coverage 92.27% lines, 86.72% branches. No test retry was used to dismiss a failure.
- Separate checkout. `make ci-packaging` and `make library-publication-test` (247 tests) passed. `python3 -B tools/tests/library-api-test.py` initially lacked Roseau. All six passed after provisioning local Roseau 0.7.0. No deployment, publication, live SMB, remote settings verification or production credentials.
- `./mvnw -o -B -ntp dependency:tree` passed. Resolved examples include picocli 4.7.6, Boot 4.0.8, RE2/J 1.8, Tika core 3.3.2, Commons CSV 1.14.1, SQLite JDBC 3.54.1.0 and SMBJ 0.14.0. Plugin inventory and provisioned JDK review remain separate.
- Maven offline mode prevented Dependency-Check from starting. Standard `make security-scan` passed the 7.0 threshold using a private copy of existing data with advisory refresh disabled. Both JSON reports list NVD API last checked 2026-12-02. Reactor 138 entries, seven Medium matches across Camel core engine 4.22.1 (5), ioc-processing 0.3.0 (1) and jbig2-imageio 3.0.5 (1). Standalone consumer 27 entries, no matches. Dependency owners must check identity, applicability and fresh results alongside [SRC-3](../../KNOWN-ISSUES.md#src-3). Counts alone cannot confirm exposure or clear a release.

## Independent review and evidence by path

Numbers show executed tests, then skips after a slash where applicable. A check mark identifies a successful script. The isolated reader probe below covers part of C4 B-03 only. Shared suites count once in the run totals. The notes below record cross-checks, corrections and limits carried into each review.

<a id="smb-01"></a>
### S1 · [SD-SMB-01](smb-fetch-review.md)

RemoteFetchServiceTest exercises one budget across retries. A delivery still needs independent receipt and expiry observations for RISK-SMB-02.

RemoteFetchServiceTest 30

<a id="smb-02"></a>
### S2 · [SD-SMB-02](smb-import-queue-review.md)

JdbcImportDeliveryLedger selects the global minimum before due time. Idle head tests cannot qualify per-source progress or snapshot-free terminal reports.

JdbcImportDeliveryLedgerContractIT 21

<a id="smb-03"></a>
### S3 · [SD-SMB-03](smb-import-copy-review.md)

The SMB claim path checks size before and after download. Mutation tests support rejection only. Stream limits and cancellation remain open.

SmbManagedImportSourceLifecycleIT 14, SmbManagedImportContractIT 0/3

<a id="doc-01"></a>
### D1 · [SD-DOC-01](document-intake-review.md)

ProcessSourceReader checks EOF, exit and outcome. No proof of OS isolation or end-to-end single mutation follows from protocol tests.

ParserProtocolTest 5, ProcessSourceReaderIT 38, ParserWorkerIT 14, DocumentPromotionCoordinatorTest 17, JdbcDocumentPreparationWorkspaceIT 98, ParserBundleIT 20, DocumentParserAvailabilityTest 2

<a id="doc-02"></a>
### D2 · [SD-DOC-02](doc-02-review.md)

AppConfig resolves the file journal under the configured ledger. Held success can resume until final acknowledgement. Keep both stores in race tests.

EarlyCliLauncherTest 10, DocumentAdmissionCompletionTest 26, FileSourceMessageHandlerIT 50

<a id="doc-03"></a>
### D3 · [SD-DOC-03](doc-03-review.md)

IngestFlowConfiguration caps each scan via BoundedInboxScanner in both modes. The two-second age check still requires closed-file publication by producers.

IngestFileListFilterIT 8, FileSystemSourceLifecycleIT 49, FileSourceMessageHandlerIT 50

<a id="doc-04"></a>
### D4 · [SD-DOC-04](doc-04-review.md)

Cursor tests cover UTF-16 offsets. Low residual reliance on false headings requires downstream enforcement. The writer still controls the heading itself.

JdbcDocumentSourceWorkspaceIT 18, PatternEngineContractTest 6

<a id="doc-05"></a>
### D5 · [SD-DOC-05](doc-05-review.md)

Camel tests cover separate invocation state and compiler rejection. FailurePolicy distinguishes retained ERROR from FATAL. Verify downstream durable effects separately.

CamelPlanCompilerTest 7, CamelRuntimeLifecycleTest 10, FailurePolicyTest 5

<a id="csv-01"></a>
### C1 · [SD-CSV-01](csv-01-review.md)

copyBounded counts bytes during local copy, unlike S3. Snapshot cleanup tests do not establish aggregate disk reservations or operator ACLs.

LocalManagedImportSourceLifecycleIT 11, LocalFilesystemImportSnapshotStoreIT 3

<a id="csv-02"></a>
### C2 · [SD-CSV-02](csv-02-review.md)

ImportHeaderPlan rejects alias collisions and wrong row width. Confirm that permutation preserves contract identity rather than source digest and that preview leaves both stores unchanged.

DataframeImportRecognizerTest 3, CommonsCsvDelimitedRecordReaderTest 12, DataframeImportRowMapperTest 21

<a id="csv-03"></a>
### C3 · [SD-CSV-03](csv-03-review.md)

JdbcCanonicalImportWriter checks receipt identity before reusing a stage. Reverse-completion tests rely on registration rank and cannot confirm the proposed S2 merge policy.

DataframeImportCatalogCompilerTest 8, JdbcCanonicalImportWriterContractIT 39, DataframeImportPromotionServiceTest 7

<a id="csv-04"></a>
### C4 · [SD-CSV-04](csv-04-review.md)

Replay checks TERMINAL and binds the new ID. CLI success means admission only. Include OPS-10 with both NULL and present retry deadlines before relying on status for reconciliation.

DataframeImportAdmissionServiceTest 9, LocalImportTerminalStoreIT 11, DataframeImportHealthIndicatorTest 4

<a id="state-01"></a>
### P1 · [SD-STATE-01](state-01-review.md)

Contrasted lifecycle rollback of the last artifact with whole-import rollback in JDBC tests. Preserve different recovery scopes.

SqlTrustBoundaryTest 3, JdbcCanonicalLifecycleWriterIT 49, JdbcCanonicalImportWriterContractIT 39

<a id="state-02"></a>
### P2 · [SD-STATE-02](state-02-review.md)

Confirmed journal version and phase predicates and separate recovery limits. Recheck global head assumptions when changing S2.

DocumentPromotionRecoveryIT 6, DataframeImportRecoveryServiceTest 2, JdbcObservationRegistrationStoreIT 9

<a id="state-03"></a>
### P3 · [SD-STATE-03](state-03-review.md)

Verified versions 19 and 15 and downgrade refusal tests. Two successful migrations cannot prove that restored files belong together.

SqliteUserVersionSchemaMigratorIT 8, DataframeSchemaReconcilerIT 20

<a id="state-04"></a>
### P4 · [SD-STATE-04](state-04-review.md)

Compared 12h template with 2s skew and 30s clamp and checked rollback tests. Trusted Time is optional and affects E2 recovery.

JdbcLifecycleRuntimeIT 16, DocumentPromotionRecoveryIT 6, HostTimeEvidenceFileTest 7

<a id="state-05"></a>
### P5 · [SD-STATE-05](state-05-review.md)

Verified registration batch 1000 and guard dependency on configured targets. Replay C4 also depends on retained terminal evidence until import cleanup.

LifecycleHistoryRetentionSchedulerTest 2, SliceRetentionServiceTest 2, JdbcLifecycleRuntimeIT 16, DataframeImportRetentionServiceTest 3, SmbManagedImportSourceLifecycleIT 14

<a id="state-06"></a>
### P6 · [SD-STATE-06](state-06-review.md)

Checked push coalescing tests and five-second detector close wait. Requesting interruption does not prove that transport work stopped.

RemoteFetchDetectionCoordinatorTest 7, DaemonPublishSchedulerTest 10, LifecycleDeadlineSchedulerTest 8

<a id="out-01"></a>
### E1 · [SD-OUT-01](out-01-review.md)

Verified local projection lock and acknowledgement failure tests. Separate process writers still require coordinated ownership.

MutableProjectionOwnershipIT 9, CsvArtifactProjectionIT 10, GenerationOwnedArtifactProjectionTest 7

<a id="out-02"></a>
### E2 · [SD-OUT-02](out-02-review.md)

Scope recovery by P4. trustedRecoveryDiscardsUnpublishedStagingAndCompletesAlreadyVisibleSlice confirms that Trusted Time discards unpublished staging and finishes visible output.

CsvArtifactSliceWriterIT 21, JacksonSliceManifestCodecIT 8, ReusableExportSlotIntegrationIT 1, ExportRunRecoveryServiceTest 18

<a id="out-03"></a>
### E3 · [SD-OUT-03](out-03-review.md)

Checked crash recovery and marker mismatch tests. An existing matching marker still leaves full byte validation to the receiver.

ArtifactPublishServiceTest 23, JdbcPublishLedgerIT 11, SmbFileTransportIT 14

<a id="out-04"></a>
### E4 · [SD-OUT-04](out-04-review.md)

SI-3 proposal. Verify the decision of the actual consumer. Independent review pending.

B-01, B-02, C-01 pending.

<a id="ops-01"></a>
### O1 · [SD-OPS-01](ops-01-review.md)

Checked incomplete list exit 78 and indexed bean source rejection in IocConfigurationContextIT. Deployment overlays remain conditional.

IocConfigurationContextIT 11

<a id="ops-02"></a>
### O2 · [SD-OPS-02](ops-02-review.md)

Checked that apply uses flock and tests active state plus health after both restart attempts. This does not restore databases.

packaging-contract-test.sh ✓, IocConfigurationContextIT 11

<a id="ops-03"></a>
### O3 · [SD-OPS-03](ops-03-review.md)

Both factories call the same encryption check before share access. Unit tests cover unencrypted refusal. ACLs require the target.

SmbjShareClientFactoryTest 9, SmbjChangeNotifySessionFactoryTest 7, SmbEncryptionContractIT 0/1

<a id="ops-04"></a>
### O4 · [SD-OPS-04](ops-04-review.md)

Compared HTTP 200 for DEGRADED with the CLI top-level status check. Existing DOWN and statusless cases leave the exact degradation profile to verify.

HealthCommandTest 11, SyncHealthIndicatorTest 16, DataframeImportHealthIndicatorTest 4

<a id="ops-05"></a>
### O5 · [SD-OPS-05](ops-05-review.md)

Confirmed TRACE gating and cause forwarding. Field masking tests cannot establish safety of unstructured exception messages.

RedactingDiagnosticContextFormatterTest 16, LoggingPipelineDecisionTracerTest 5, LoggingDiagnosticSinkTest 17

<a id="ops-06"></a>
### O6 · [SD-OPS-06](ops-06-review.md)

Checked pinned Java options, unit restrictions and worker pairing tests. A checksum supplied with the artifact alone cannot qualify origin.

packaging-contract-test.sh ✓, ParserBundleIT 20

<a id="ops-07"></a>
### O7 · [SD-OPS-07](ops-07-review.md)

Confirmed best-effort stop before purge and separate deployment backup locks. Require independent evidence of quiescence before removal.

deploy-local-activation-test.sh ✓, packaging-contract-test.sh ✓

<a id="lib-01"></a>
### L1 · [SD-LIB-01](lib-01-review.md)

The bound excludes the dispatched task even before execution. Zero permits one outstanding task per key. A spare-worker test cannot establish a global key bound.

BoundedKeyedSerialExecutorTest 14, SpringControlEventPublisherTest 16, SpringControlEventPublisherIT 4

<a id="lib-02"></a>
### L2 · [SD-LIB-02](lib-02-review.md)

Budget-one tests preserve aggregate policy signals. OPERATION details remain exempt, and urlComponents retains fragments. Verify total volume and full masking separately.

BoundedNotificationTest 31, LogRedactionTest 22, MdcScopeTest 9

<a id="lib-03"></a>
### L3 · [SD-LIB-03](lib-03-review.md)

PropertyInspection distinguishes complete enumeration from ambiguity and unknown names. Enumeration errors propagate. Neither complete coverage nor tests of composite sources establish successful binding.

PropertyInspectionTest 13, PropertySchemaTest 6, MigrationInspectionTest 13

<a id="lib-04"></a>
### L4 · [SD-LIB-04](lib-04-review.md)

TrustedTime checks freshness for new evidence. Replaying an identical anchor can return success without renewing age or proof. Test both branches and inspect trust independently of confirm.

TrustedTimeTest 17, LinuxCheckpointIT 1

<a id="build-01"></a>
### BLD1 · [SD-BUILD-01](build-01-review.md)

The licensing fixture distinguishes nested Spring Boot libraries from classes shaded into the parser worker. Use staged worker dependencies and metadata as well as application JAR entries when reconciling inventory.

ArchitectureTest 36, release-licenses-test.py ✓

<a id="build-02"></a>
### BLD2 · [SD-BUILD-02](build-02-review.md)

The CI workflow requires local coverage input verification and allows the external upload to fail. The branch ruleset file lists protected refs but cannot establish effective GitHub permissions or the results for this head.

tools-contract-test.sh ✓

<a id="build-03"></a>
### BLD3 · [SD-BUILD-03](build-03-review.md)

The update step names the key environment variable. The scan disables advisory updates but Maven may resolve dependencies. The consumer scanner checks fixture inventory and missing runtime JARs outside reactor suppressions.

tools-contract-test.sh ✓

<a id="build-04"></a>
### BLD4 · [SD-BUILD-04](build-04-review.md)

The draft helper can repair draft title and notes and upload missing draft assets. It rejects different bytes under an existing name. Matching published assets can be checked without modifying them.

tools-contract-test.sh ✓, packaging-contract-test.sh ✓

<a id="build-05"></a>
### BLD5 · [SD-BUILD-05](build-05-review.md)

The publication tests exercise changed bytes and mismatched component or events versions. The qualify job requires publication mode and successful publication. Staging alone supplies no remote consumer qualification.

library-publication-test.py ✓, library-api-test.py ✓

<a id="effects"></a>
## Reverse review and outstanding decisions

- **Inbox and parser.** Local writers and S1 meet at D3. Scanning continues in both modes. Keep [OPS-12](../../KNOWN-ISSUES.md#ops-12) open for competing writers. D2 changes the ledger version. D1 uses a snapshot and paired IPC before D4 and D5. SEC-INP-2 and [SRC-2](../../KNOWN-ISSUES.md#src-2) were verified on a limited profile. Tika remains broad pending the explicit module comparison in [SRC-1](../../KNOWN-ISSUES.md#src-1). The parser has 24 Tika metadata entries. This does not establish invocation or qualification of every parser. Track [QUAL-REVIEW-1](../../KNOWN-ISSUES.md#qual-review-1) separately.
- **SQLite and cleanup.** P1 leads back to direct extraction, managed document writes per artifact and the shared C3 transaction. P2 reconciles service records with canonical receipts. P3 and O7 restore both databases. C1 and S3 assume stable contents during copying. Size and time cannot establish producer intent. C4 replay depends on retained evidence. Under SEC-DATA-3, P5 removes exact terminal objects before releasing local evidence ([OPS-9](../../KNOWN-ISSUES.md#ops-9)). Check server semantics and denial of producer access under [OPS-8](../../KNOWN-ISSUES.md#ops-8). Revisit C3, C4 and P2 if S2 ordering changes.
- **Time and output.** The host publisher and boot identity feed L4. P4 owns the UTC lower bound, activation and admission to E1 and E2. O4 must expose lost trust. Keep [ING-16](../../KNOWN-ISSUES.md#ing-16) open regardless of checkpoint success. Trace the E3 consumer file back to its manifest, marker, destination and retained slice. O3 protects transport. The consumer verifies bytes. P6 and L1 accelerate work while durable evidence remains authoritative. O1/O2 determine effective policy. L2/O5 and L3 limit diagnostic disclosure.
- **Release.** O6 and library consumers lead back to BLD4 and BLD5, then BLD1–3. The local annotated v0.3.0 tag points to b98072e2. The [release record](../../../.github/release-evidence/0.3.0.md#published-release-2026-12-05) supports SEC-REL-1 for that archive and SEC-REL-2 for that candidate. Current server settings and the environment were not requalified. Library clients have their own trust boundary. Revisit B3/B6 for remote APIs, brokers or new publication authority. The later [G09 review](coverage-review.md#g09) samples live settings and a separate installation. [Failed repair](build-04-review.md#g09) can leave a changed draft.

- **Proposed use.** From an [E4](out-04-review.md) decision trace the receiver, purpose, revision and expiry back to the original authority and current correction. Record any missing link. Review E4 independently before granting blocking authority.

<a id="probe"></a>
### C4 and O4 · [OPS-10](../../KNOWN-ISSUES.md#ops-10)

The local probe used the packaged JdbcImportStatusReader, SQLite JDBC 3.54.1.0, an in-memory table, a clock at 1000 ms from epoch and one SNAPSHOT_PINNED record. On JDK 21.0.11 and 21.0.13.1 the counters were initially empty. After insertion the count was one with a 2 s delay for a deadline of 3000 or 0 s for 500. SQL NULL raised `java.sql.SQLException: Bad value for type Long`. This reproduces the reader failure. The [later C4](csv-04-review.md#status) and [O4](ops-04-review.md#aggregate) checks observed both on one local ledger. Target verification remains pending. The deferral stands.

<a id="inventory"></a>
### BLD1 and BLD3 · [0.3.0](../../../.github/release-evidence/0.3.0.md#src-3-release-scan-triage)

Seven local identifiers match the previous analysis. The 120 nested Boot libraries and the combined parser archive lacked Camel component packages for Keycloak, Docling, AWS2 S3 and CoAP. The local processing module contains IOC classes. The parser contains PDFBox 3.0.8 without the cited examples. The observations support the earlier inventory and CPE dispositions. Revisit on route, parser, packaging or advisory changes. SHA-256 values apply only to the inspected local build.

- `ioc-app-0.3.0.jar` · `d37d3d5418789563056cdad201b60b907a81aab83959a75a5434e2235b626408`
- `ioc-parser-worker.jar` · `9908d58388b9a46c8796aee50cdc61d73db5aeb9975788b9358f1f8509a51ac0`
