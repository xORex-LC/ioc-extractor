# Known issues and technical debt

[Русская версия](ru/KNOWN-ISSUES.md)

This registry separates current defects and missing qualification from deliberate
extension options and completed work. IDs are stable and never reused. Capability
docs own mechanisms, ADRs own decisions, and release records own candidate-specific
results; this document owns the remaining problem, impact and completion condition.

Statuses reviewed **2026-12-03** against the `0.3.0-SNAPSHOT` source and retained
qualification evidence. A source review, passing focused test or historical load
result does not establish a fresh full release gate or qualify another deployment.

## How to use the registry

| State | Meaning |
|---|---|
| `open` | A demonstrated defect or accepted implementation task remains |
| `partial` | Part is implemented; the stated remainder is still open |
| `qualification` | Implementation exists, but the named target/acceptance evidence is missing |
| `deferred` | Deliberate extension or improvement; activate only on its stated trigger |
| `closed` | The original scope has implementation and supporting evidence; later limits stay separate |
| `out-of-scope` | The proposal was explicitly excluded from the current product scope |

Owners below identify responsibilities, not new assignments or delivery dates.
Legacy effort estimates are not a current schedule. Do not close an item solely
because an unrelated gate passes or an interface exists. On closure, keep its ID
and move the outcome and evidence to the archive. Link to an item with its lowercase
ID anchor, for example `KNOWN-ISSUES.md#ops-11`.

Address possible lost/skipped input and inconsistent activation first
([OPS-12](#ops-12)),
alongside the security disposition in [SRC-3](#src-3). Then address retry/status
failures and outstanding resource/deployment qualification. New enrichment,
formats and tooling options do not replace this operational work.

## Sync, status and deployment defects

<a id="7-экспорт--упаковка--ops-exp--ops"></a>
<a id="ops-10"></a>
### OPS-10 — Import status fails on a NULL retry deadline

**Release disposition, 2026-11-17:** the maintainer deferred remediation beyond
0.3.0. The defect remains open; its impact and completion criteria below apply.

**Open · owner: JDBC status/bootstrap health.** `JdbcImportStatusReader` reads SQL
NULL with `getObject("next_attempt_at_ms", Long.class)`, which the selected SQLite
driver rejects. A real CLI reproduction after replay into `SNAPSHOT_PINNED` failed
with `Bad value for type Long`. `DataframeImportHealthIndicator` shares this reader;
this status failure does not establish that canonical commit failed.

Close with a nullable read and regressions for empty queue, NULL/non-NULL head
and actual CLI/health on nonterminal work. Do not patch database timestamps to
hide the error. See [reader](../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java)
and [import operations](guides/dataframe-import.md).

<a id="ops-12"></a>
### OPS-12 — Fetch landing can overwrite a concurrent input

**Release disposition, 2026-11-17:** the maintainer deferred remediation beyond
0.3.0. The defect remains open; coordinate all inbox writers and preserve the
landing restrictions below. Deferral does not provide no-replace ownership.

**Open · owner: fetch/local landing.** Before OPS-11, two synchronized endpoint
downloads on Linux produced two FETCHED records but one inbox file. The current
landing name includes the source ID in its digest, so equal metadata from
different sources gets separate filenames. The race remains when another writer
creates the same destination after `finalPathFor` checks absence and before
`Files.move(ATOMIC_MOVE)`. The move can replace that file.

Use distinct final names and coordinate all inbox writers; a separate CLI does
not share the daemon lane. Close with atomic ownership/no-replace landing,
deterministic endpoint/external-writer regressions and preserved crash-window
idempotency. See [fetch service](../core/ioc-application/src/main/java/com/iocextractor/application/sync/RemoteFetchService.java)
and [remote operations](guides/remote-storage-sync.md).

## Resource, security and target qualification

<a id="8-source-parsing--dependency-surface-src"></a>
<a id="src-3"></a>
### SRC-3 — Runtime advisory matches need security disposition

**Open · owner: dependency/security review and affected adapters.** The JAR from
the November 7 screen contained Jackson core/databind 2.21.5 and 3.1.5, Junrar 7.6.0,
Guava 33.3.1-jre and jsoup 1.23.1. The 2026-11-07 OSV refresh of its 171 external
coordinates returned 11 advisory IDs across these seven coordinates. This is an
affected-version screen, not proof that every vulnerable API is reachable in IOC.
Examples: [Guava](https://github.com/advisories/GHSA-xxph-c9ww-hj94),
[jsoup](https://github.com/advisories/GHSA-65r4-943x-97jj),
[Jackson](https://github.com/advisories/GHSA-cxp5-3px4-pw24).

The [dated affected-version matrix](../.github/release-evidence/0.3.0.md#src-3-dated-affected-version-screen)
retains all eleven advisory IDs, seven packaged coordinates and the screened JAR identity.

The release source now selects Jackson 2.21.7 and 3.1.7, Junrar 7.6.1, Guava
33.7.2-jre and jsoup 1.23.2 for those matches. The [November Dependency-Check
report for main](https://github.com/xORex-LC/ioc-extractor/actions/runs/43816366946)
also flagged SQLite. The release source selects sqlite-jdbc 3.54.1.0 with SQLite
3.54.1, which includes the fixes for ten reported engine CVEs. CVE-2026-119586
concerns the separate `sqlite3` recovery CLI. The application uses the embedded
JDBC library and never invokes `.recover`. The fresh candidate security gate
remains open. See the [SQLite advisory table](https://www.sqlite.org/cves.html).

Close with owner-reviewed reachability/disposition for each match or compatible
updates, regression/consumer checks and a fresh release security gate. Deployment
health is not a security result; an indefinite suppression is not disposition.
See [security policy](SECURITY-ENGINEERING.md) and [deployment dependencies](guides/deployment.md).

<a id="ing-15"></a>
### ING-15 — Large-document end-to-end resource acceptance

**Deferred by the maintainer on 2026-12-03 · owner: source/ingestion/private reducer/canonical storage and performance CI tooling.** Streaming
removed the historical million-IOC source OOM for HTML/DOCX; fatal dispatcher
failure is visible and recoverable. On the old 512-MiB profile, million-IOC runs
then exhausted the private SQLite quota before canonical commit; 100k runs
exceeded time/writer budgets. Later million-DOCX/100-document Native runs completed
on an explicitly expanded profile (2-GiB heap, 8-GiB workspace, 6-GiB cgroup).

On 2026-12-02 the [SRC-2 engineering candidate](../.github/release-evidence/0.3.0.md#src-2-candidate-f661de51)
delivered all five documents with one million occurrences each to Windows SMB.
The accepted finite batch used two preparation workers, batches of 1024 rows,
a 2 GiB heap, cgroup memory limits of 5/6 GiB and workspace quotas of 8/32 GiB.
Delivery took 119.10–881.25 seconds per document. Broader acceptance still
requires agreed complete-cycle resource and latency limits and evidence for the
workloads and concurrency claimed. Historical profile failures retain their
original results.
See [capacity measurements](dev/native-capacity.md) and [sizing](guides/bulk-resource-sizing.md).

The owner moved the remaining ING-15 investigation beyond 0.3.0 to a dedicated
load-testing CI effort under [TOOL-3](#tool-3), with its
[performance backlog](#performance-ci-backlog). That effort will compare SQLite
presets under equal conditions and establish minimum and recommended resource
profiles, sustainable intake and processing and delivery latency. Retained
SRC-2 results provide its starting measurements. Return when that CI work is
scheduled. Completion requires reproducible runs tied to binary, configuration,
corpus and host identities, agreed workload limits, correctness and recovery
checks, and retained performance reports. The current release retains the
measured finite-batch scope.

<a id="ing-16"></a>
### ING-16 — UTC versus durable high-water discrepancy

**Partial · owner: service coordination/canonical clock/operations.** Admission,
import retry, terminalization and retention progress now clamp timestamps to the
stored `updatedAt`; backward UTC no longer breaks those transitions. Canonical
safe-clock checks remain independent and still reject unsafe skew. The cause of
the historical raw-UTC/high-water discrepancy is not established; logs do not
prove a host-clock adjustment. The original 2.061-s failure and later
2.073–2.363-s rejections remain historical failures.

Optional Trusted Time now bounds automatic UTC corrections and requires fresh
host evidence after an unclean restart. Qualify the policy under load and on the
target deployment before enabling it. Close the remaining investigation with
clock/progress evidence and disposition.
See [ingestion](dev/ingestion.md#receipts-and-retry) and
[lifecycle](dev/canonical-record-lifecycle.md#trusted-time-admission).

<a id="out-4"></a>
### OUT-4 — Selected-processing resource budget remains unaccepted

**Qualification · owner: processing/application.** Historical selected-path
measurements preserved correctness but exceeded accepted allocation/heap budgets:
about 4.04× caller allocations for 100k/20 keys and about 1.255×/1.294× sampled heap
for 50%/0% duplicates against a 1.25× limit. A later URL→host/IP workload retained
occurrence-proportional mapping and about 3.67 GB caller allocations. These are
dated measurements, not a fresh comparison of every later cleanup.

Close with agreed workload/resource limits and measured improvement preserving
diagnostics, IDs, provenance and import participants, including concurrent
application SLOs. Passing build gates is insufficient.
See [processing](dev/processing.md) and [measurement history](dev/native-capacity.md).

<a id="ops-8"></a>
### OPS-8 — Managed SMB import needs per-target qualification

**Qualification · owner: SMB import/target deployment.** Historical P8 Samba results
do not establish the later two-identity ADR-0025 contract for every server family.
Each claimed target needs distinct producer/service identities, capability gate,
producer-denial, server no-replace rename/share modes, stable file ID, disconnect
recovery, exact terminal purge and `CHANGE_NOTIFY` evidence. Polling replaces lost
notifications, not ownership/retention checks.

Keep managed SMB import disabled until its configured source is qualified.
Close per claimed family with the full evidence; an offline skip or one family
cannot qualify another. This ID replaced an accidentally reused active OPS-7;
the historical OPS-7 fast path remains closed separately.
See [import operations](guides/dataframe-import.md) and [ADR 0025](ADR/0025-managed-import-smb-service-namespace-and-terminal-retention.md).

## Active library and developer-tooling work

<a id="9-developer-tooling--build-tool"></a>
<a id="tool-7"></a>
### TOOL-7 — Unexplained historical temporary GPG-key failure

**Partial · owner: publication tooling.** During E4 on 2026-10-25, the logging signing
fixture's `--quick-generate-key` returned 2 and its stderr was lost. The retained
176-test failure confirms the operation and exit code, not the cause. The helper
now reports stderr for nonzero exits and tests omission of stdin/private stdout.

Rechecked 2026-12-02 at `1093ffe2`: the unchanged offline suite passed all 231
tests in 28.789s, including six real disposable-key signing scenarios, on WSL2,
Python 3.12.3 and GnuPG 2.4.4/libgcrypt 1.10.3. No retry or exclusion was used;
the original generation failure did not recur. This does not establish its cause
or show a defect in published signatures.

The diagnostic/cleanup gaps found by failure injection were subsequently fixed:
fixture and release signer share bounded operation reports and checked agent
cleanup. Timeout stderr, operation/outcome, elapsed time, tool versions and
allowlisted context are retained without stdout/complete stdin or known secrets.
Cleanup failure alone fails; alongside a primary failure it adds a visible note
without replacing that exception. Regressions cover both paths and CLI rendering;
real disposable-key signing remains in the full offline suite. No retry or release
artifact change was introduced. See the dated evidence for final counts/hashes.

On 2026-12-03 the owner accepted deferring the investigation for the
application-only 0.3.0 release. The historical cause stays open and investigation
resumes when temporary-key generation fails again. See the
[release disposition](../.github/release-evidence/0.3.0.md#library-tooling-disposition-2026-12-03)
and [offline tests](../tools/tests/library-publication-test.py).


<a id="tool-9"></a>
### TOOL-9 — Activate independent library versions in Maven and CI

**Open · owner: Maven/publication tooling.** [ADR 0048](ADR/0048-independent-library-versions-and-reuse.md)
accepts separate concurrency/diagnostics/logging/configuration versions and one
events core/adapter family version. Current POM dependencies and admission by
`release-X.Y.Z` still use the shared revision; a global `-Drevision` does not
establish independence.

Close all [activation criteria](RELEASE-PROCESS.md#activation-of-independent-versions):
separate version sources, product/library-only scenarios, immutable source/tag/
recovery identity, exact-version events family and service consumption without
local reactor substitution. Trigger: before the first independently versioned
release. A policy change alone is insufficient.

<a id="tool-11"></a>
### TOOL-11 — Local deploy source guard compares status instead of contents

**Open · owner: local deployment/build identity.** `deploy-local.sh` records the
initial commit and compares only `git status --porcelain --untracked-files=all`
before/after Maven. Editing an already-dirty path leaves the same status, and a
commit can change `HEAD` without changing the final status. A 2026-11-15 isolated
Git fixture reproduced both cases. The guard can therefore accept an ambiguous
source tree; JAR checksum/staging checks do not establish its source provenance.

Keep the checkout frozen throughout verification and activation. `--allow-dirty`
labels an artifact as dirty but does not pin its inputs. Close with checked source
content fingerprints and unchanged source commit across the build, including
staged/unstaged/untracked inputs, plus regressions for same-status edits and HEAD
changes. The exact immutable bytes passed to root activation must remain tied to
that evidence. See [local build](../packaging/deploy-local.sh) and
[packaging reference](../packaging/README.md#deploy-localsh).

## Deferred improvements and extension options

These entries do not promise an implementation or a release date. A port, small
module or supported configuration knob is not itself a defect. Keep the inward
dependency rule and service-owned policies when activating a proposal.

<a id="3-экстракция--корпус-ext"></a>
<a id="4-наблюдаемость-obs"></a>
<a id="5-код-смелл-code"></a>
<a id="6-архитектура--модульность-arch"></a>

| ID | State and remaining scope | Trigger / completion | Owner and reference |
|---|---|---|---|
| <a id="ing-7"></a>ING-7 | `deferred`: eligible mutable projection refresh still reads and rewrites the full active artifact, O(N); immutable export has independent cadence | Measured projection cost warrants incremental/cache or generation policy; preserve snapshot/expiry/recovery consistency | Storage/projection; [export](dev/artifact-export.md) |
| <a id="ing-8"></a>ING-8 | `deferred`: HTTP use-case driving adapter; loopback actuator is not REST ingest/TAXII/BFF | A real API consumer; separate adapter, request correlation and authenticated non-loopback health/details | Application/web; [architecture](ARCHITECTURE.md) |
| <a id="out-1"></a>OUT-1 | `deferred`: no general enrichment providers; shipped reputation metadata defaults are NULL, but constants/import can populate configured fields | Consumer enrichment contract; public first/last-seen timestamps must not be confused with internal lifecycle validity | Processing/domain; [CSV contract](dev/csv-output-format.md) |
| <a id="out-2"></a>OUT-2 | `deferred`: CSV quoting is not spreadsheet formula neutralization; default source markers constrain dangerous prefixes, arbitrary future text may not | Broader marker/free-text policy; validate/reject or add explicit spreadsheet encoding without silently changing machine-feed values | Output/security; [threat model](THREAT-MODEL.md) |
| <a id="ext-1"></a>EXT-1 | `deferred`: IPv6/email types and their end-to-end contracts are absent; adding a regex is insufficient | A supported consumer needs them; define type, normalization, classification, carrier/export/import and tests | Domain/processing; [processing](dev/processing.md) |
| <a id="ext-2"></a>EXT-2 | `partial`: generic domain detection can emit `.onion`; exact v3 56-character base32 boundaries are not enforced | Adopt strict onion validation with positive/negative boundaries on both regex engines | Extraction/classification; [pattern contract](../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/PatternEngineConfigurationTest.java) |
| <a id="ext-3"></a>EXT-3 | `partial`: golden, boundary and engine-parity corpora exist; broad representative provider/non-PSL expectations are incomplete | Expand with independent expected outputs and explicit host/provider semantics; manual variant-1/3 examples are not a variant-2 oracle | Domain/fixtures; [testing](TESTING.md) |
| <a id="obs-4"></a>OBS-4 | `deferred`: durable diagnostic occurrence/report/quarantine contract, beyond synchronous best-effort delivery | Real audit/reprocess need; define identity, retention and whether report failure affects processing; do not derive durable IDs from MDC | Diagnostics/application; [observability](dev/observability.md) |
| <a id="obs-5"></a>OBS-5 | `deferred`: generated Elasticsearch mappings and rollover/reindex migration | First supported ES/data-stream consumer; install mappings from field metadata before indexing; a producer fix cannot repair old mappings | Observability/consumer; [logging](guides/libraries/logging-slf4j.md) |
| <a id="obs-6"></a>OBS-6 | `deferred`: invalid field type intentionally throws before log-level checking; fault-tolerant logging policy is undecided | A service needs isolation; define visible bounded failure without recursion/value disclosure. Strict current behavior is a supported contract | Logging/service integration; [LogEvent tests](../platform/platform-logging-slf4j/src/test/java/com/iocextractor/platform/logging/LogEventTest.java) |
| <a id="code-1"></a>CODE-1 | `partial`: convenience constructors were removed; extraction factory/production constructor still have a long dependency list | A meaningful cohesive composition boundary, not a parameter bundle merely to reduce argument count | Composition root; [modularization](MODULARIZATION.md) |
| <a id="code-5"></a>CODE-5 | `deferred`: no uniform explicit nullness contract/build analyzer; JDT automatic annotations differ by module classpath | Adopt one incremental contract/analyzer with explicit boundary nullability; preserve useful existing IDE diagnostics | Java/build; [JDT preferences](../tools/eclipse-jdt.prefs) |
| <a id="arch-1"></a>ARCH-1 | `deferred`: review platform module granularity only if dependency/release overhead is demonstrated; a tiny module is not a violation | Measured maintenance cost and boundary-preserving design; do not merge independent integration families merely by line count | Architecture/platform; [module map](MODULARIZATION.md) |
| <a id="arch-2"></a>ARCH-2 | `deferred`: `PatternEngine` remains an inward domain port, not a shared platform regex API | A genuinely generic external consumer; keep framework dependencies outward | Domain/platform; [architecture](ARCHITECTURE.md) |
| <a id="arch-3"></a>ARCH-3 | `deferred`: Spring Modulith/canvas is an evaluation option, not an installed seam | Concrete architecture-analysis need and a useful signal beyond current reactor/ArchUnit enforcement | Architecture/build; [testing](TESTING.md) |
| <a id="exp-1"></a>EXP-1 | `deferred`: STIX/OpenIOC export adapter absent; `stixType()` metadata is not a complete wire model | Real exchange consumer; define mapping, identity, version and independent consumer fixtures | Export/domain; [architecture](ARCHITECTURE.md) |
| <a id="exp-2"></a>EXP-2 | `deferred`: no `.deb` lifecycle; shell installer/deployment remain supported | Distribution requirement; define upgrade/config/permissions/rollback semantics and package tests | Packaging; [deployment](guides/deployment.md) |
| <a id="ops-2"></a>OPS-2 | `deferred`: no project-supplied OS logrotate policy; packaged daemon has Logback rolling files and journald | Host retention policy requires it; avoid competing rotation owners and qualify permissions/reopen behavior | Operations/packaging; [observability](dev/observability.md) |
| <a id="exp-3"></a>EXP-3 | `deferred`: active appliance delivery/API connectors beyond file-slice SMB publication | A concrete appliance; consumer-owned delivery ledger/retention view, AND-composed guards and separate driven adapter | Export/delivery; [ADR 0014](ADR/0014-event-driven-ingest-to-delivery.md) R3 |
| <a id="exp-4"></a>EXP-4 | `deferred`: DuckDB/Parquet analytics option, not an adopted engine | Columnar/analytics consumer plus measured value; keep SQLite canonical write authority | Read/export adapters; [storage](dev/storage.md) |
| <a id="exp-5"></a>EXP-5 | `deferred`: immutable export only executes `complete`; append/update modes require more than vocabulary | Durable watermark and explicit consumer contract; unsupported mode must fail before I/O | Export; [artifact export](dev/artifact-export.md) |
| <a id="ops-3"></a>OPS-3 | `partial`: generic sync lacks the full capability gate; managed import already has blocking per-source probes/health | Need for broader generic preflight; preserve operator-owned share/ACL and separate producer-denial qualification in OPS-8 | SMB/sync; [import](dev/dataframe-import.md) |
| <a id="ops-4"></a>OPS-4 | `deferred`: baseline event/reconcile/keyed coordination exists; durable outbox/broker and high/low-water hysteresis do not | Real interprocess delivery or measured pressure requiring hysteresis; events remain hints, ledgers/reconcile authority | Sync/events; [coordination](dev/event-coordination.md) |
| <a id="ops-5"></a>OPS-5 | `deferred`: fetch-history retention and targeted discovery | Bound historical ledger growth with reviewed idempotency retention; optimize listing only after detection-duration evidence | Fetch/storage; [sync](dev/sync.md) |
| <a id="ops-6"></a>OPS-6 | `deferred`: fetch is serial within an endpoint; cross-endpoint execution exists | Measured one-share batch SLO bottleneck; bounded sessions/admission/health and first address OPS-12. Parallel safety is not blanket-proven | SMB/concurrency; [sync](dev/sync.md) |
| <a id="src-1"></a>SRC-1 | `deferred`: Tika umbrella parser set exceeds the qualified HTML/PDF/DOCX/XLSX baseline | Measured size/security benefit justifies loss of best-effort formats; compare explicit modules and extraction quality | Source/packaging; [source reader](../adapters/adapter-source-tika/src/main/java/com/iocextractor/adapter/out/source/TikaDocumentParser.java) |
| <a id="tool-1"></a>TOOL-1 | `deferred`: safe affected-test accelerator; existing taxonomy/module targets already work | Measured local-cycle cost; include staged/unstaged/untracked paths and upstream/downstream closure, fall back to full gate for unknown/shared changes | Build; [testing](TESTING.md) |
| <a id="tool-2"></a>TOOL-2 | `deferred`: deterministic Java formatter/fmt-check absent; SpotBugs/CPD/PMD gates already exist separately | Dedicated mechanical-change slice after formatter/diff review; introduce check only after clean baseline | Build/style; [build quality](dev/build-quality.md) |
| <a id="tool-3"></a>TOOL-3 | `partial`: seeded fixtures and isolated smoke/load tools exist. A reproducible load-testing CI process and common performance report remain future work, including the deferred ING-15 investigation | Schedule dedicated CI work with a controlled runner, versioned workloads, SQLite and resource-profile comparisons, correctness and recovery checks, and retained results tied to binary/configuration/corpus/host identity. Choose cadence and regression thresholds during that design | Developer tooling and capability owners; [performance backlog](#performance-ci-backlog), [ING-15](#ing-15), [tools](../tools/dev/README.md) |
| <a id="tool-4"></a>TOOL-4 | `deferred`: external suites still require operator-provided fixtures; centralized capability/provisioning/evidence control is absent | Before another integration family or required external CI status; meet the acceptance contract below | Integration/test infrastructure; [external tests](TESTING.md#external-and-slow-evidence) |
| <a id="tool-5"></a>TOOL-5 | `deferred`: PIT pilot is intentionally domain-only; no reviewed adoption matrix for other production scopes | Dedicated test-quality work or a demonstrated critical assertion gap; meet the acceptance contract below | Test quality/module owners; [mutation pilot](TESTING.md#diagnostic-pilots) |

<a id="qual-review-1"></a>
### QUAL-REVIEW-1 — Complete the remaining module reviews in a patch release

**Deferred by the maintainer on 2026-12-02 · owner: maintainer and module owners.**
The remaining full QUAL/RETIRE/ARCH/TEST module reviews are excluded from 0.3.0
and will be selected for one of the later patch releases; no patch number is
assigned. The inventory is 29 functional JAR modules: six have previously
credited scoped reviews, while 23 retain deferred review work. Those 23 include
the new private `source-parser-protocol`, `adapter-source-process` and
`ioc-parser-worker` modules. Their complete module-documentation audits are
also deferred; current reference maps and READMEs remain maintained.

The impact is incomplete comprehensive review evidence, not 23 demonstrated
defects. Preserve prior source, tests, findings and accepted limitations for
credit when review resumes. This decision does not waive regression tests for
actual changes, enforced analyzer/coverage/boundary checks, security disposition,
known release blockers, or final source/binary/target qualification. It does not
authorize removing supported compatibility or migration/history surfaces.
Existing ARCH-6/CODE-6 implementation deferrals retain their own boundaries.

Return when the maintainer selects the patch scope. Reconcile the then-current
POM/README/code/test inventory with retained evidence, review the remaining
behavior/resource/concurrency/API/dependency/retirement risks, and give every
finding an owner and fix/accepted/deferred/not-applicable disposition. Close
each reviewed scope with named evidence and applicable checks; a green build
or deferred status alone is not review completion.
See the [module map](MODULARIZATION.md) and [testing policy](TESTING.md).

<a id="arch-5"></a>
### ARCH-5 — Review internal ETL contracts before external reuse

**Deferred · owner: ETL/platform architecture.** The internal runner and direct
`Pipeline` construction need a deliberate consumer-contract review before reuse
outside this application. The constructor does not validate payload-type chains;
custom failure policies inspect compacted retained details, rather than complete
history. Policy runs after stages: initial FATAL does not prevent the first stage,
and an empty chain has no checkpoint. Observer/cleanup failures can follow stage
effects, and `stageFailed` is not exhaustive. The runner owns no transaction,
rollback, retry, timeout or cancellation protocol.

Keep the kernel internal, use typed composition and keep effect/recovery ownership
in the application. Non-throwing observers and sinks avoid adding failures after
effects; they do not provide durable completion evidence. These limits are now
documented in Javadoc and the module README; that documentation is neither a
behavior fix nor library admission. This deferred review is not a release blocker.

Activate before external reuse/publication. Close with explicit supported contracts
and consumer regressions for direct type composition, compacted custom policy,
seed diagnostics/empty chains, callback/scope failures and resource ownership.
See the [module reference](../platform/platform-etl/README.md),
[Pipeline](../platform/platform-etl/src/main/java/com/iocextractor/platform/etl/Pipeline.java),
[runner](../platform/platform-etl/src/main/java/com/iocextractor/platform/etl/PipelineRunner.java)
and [observer](../platform/platform-etl/src/main/java/com/iocextractor/platform/etl/PipelineObserver.java).

<a id="arch-6"></a>
### ARCH-6 — Bootstrap capability boundaries and assembly coupling

**Deferred · owner: bootstrap/composition architecture.** On 2026-11-18 the
maintainer moved `QUAL-BOOT-1` and its structural refactoring outside 0.3.0.
The remaining debt is recorded here independently of temporary release plans;
no implementation version or completion date is promised.

The flat composition package combines configuration inspection, processing,
storage, lifecycle, import, sync/export and health. More significantly,
`IocRouterConfiguration` calls `AppConfig.artifactDefinitions/artifactPreparers`,
while `DataframeImportRuntimeConfiguration` calls its identity/schema/allocator
factories. Preflight, compilers and router consumers share package-private types.
These couplings make capability changes harder to isolate; moving files alone
would retain the coupling or require broader public visibility.

`ProcessingPolicyFingerprint.addValue` includes record class names and component
identity. Relocating configuration records can therefore change durable policy
identity without changing YAML. Preserve existing model FQCN and fingerprint
bytes until a deliberate compatibility decision. This is a maintainability and
relocation constraint, not proof of a new runtime failure.

Return when a dedicated bootstrap maintenance slice is selected or capability
changes require these boundaries. Close through separately verified changes:

- Characterize current fingerprint bytes, restart/admission behavior, Spring
  conditions/bean names and package-private collaborators before relocation.
- Reuse existing catalogs/factories to isolate cohesive artifact
  schema/identity/preparation assembly from neighboring configuration objects.
- Organize cohesive capabilities with minimal visibility and matching tests;
  keep health indicators with their capability. Separate moves from algorithm,
  public API, Maven boundary and fingerprint-version changes.
- Check resource/reflection/Spring FQCN, lifecycle/recovery behavior, affected
  documentation and normal reactor/analyzer gates.

See [AppConfig](../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/AppConfig.java),
[router composition](../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocRouterConfiguration.java),
[import composition](../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportRuntimeConfiguration.java),
[fingerprint](../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/ProcessingPolicyFingerprint.java)
and the [bootstrap reading map](../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/README.md).

<a id="code-6"></a>
### CODE-6 — Deferred consolidation and orchestration refactoring

**Deferred · owner: the capability maintainers below, coordinated by code-health
review.** On 2026-11-18 the maintainer moved the following proposed refactoring
outside 0.3.0 because its implementation and requalification scope is too large
for this release. The findings remain debt; lower analyzer counts are not an
acceptance criterion. The scope is finite, not a container for unrelated future
cleanup. Bootstrap organization is tracked separately as [ARCH-6](#arch-6).

| Retained intake / owner | Remaining debt | Return and acceptance boundary |
|---|---|---|
| `QUAL-CPD-14` / JDBC storage | Repeated schema-name indexing and ordered public-header knowledge | Shared package-private ownership after null/duplicate/order/error characterization; reuse `JdbcSql`; preserve SQL, transactions and migrations |
| `QUAL-CPD-16` / application lifecycle | Repeated unique/nonblank artifact-catalog validation in projection, history and reconciliation | Compare all three contracts before sharing validation; preserve copy/order and distinct invalid-input outcomes; retain separate cadence/work/clock owners |
| `QUAL-CPD-08` / daemon lifecycle | Repeated executor shutdown/await/interrupt protocol around different scheduler states | Local stop helper only after timeout/interruption/stop-versus-follow-up tests; timer/admission/cancellation remain local; no universal scheduler base |
| `QUAL-CPD-02/03` / IOC observability and bootstrap | Repeated diagnostic-summary fields and common event metadata MDC | Share only common mapping; preserve handler-specific fields, scope restoration and failure behavior; keep application result types and IOC schema out of reusable libraries |
| `QUAL-CPD-12` / CSV import | Repeated header/full-read parser opening and Reader stack | Local owned scope only after partial-initialization cleanup tests; preserve charset/separator/limit order, exception/cause/messages and consumer failures |
| `QUAL-PMD-03/04/06/14` / export, ingest, extraction and import composition | Long constructor lists mix explicit ports with operational settings | Consider cohesive immutable settings where justified; preserve validation; no dependency bundle or builder solely to reduce arity |
| `QUAL-PMD-01/02/05/07/10/11/15/16/17/19` / ingest, sync, import, storage and bootstrap | Complex durable workflows and fingerprint serialization | One behavior table and characterization per method, then bounded typed/private steps; preserve commit/recovery/idempotency, primary/suppressed failures and fingerprint bytes |

Activate a selected slice when its capability changes or a dedicated maintenance
iteration is accepted. Record the invariant, owner, compatibility boundary and
meaningful tests before changing it. Existing accepted enum/model duplication,
compatibility constructors and explicit port wiring are not automatically new
refactoring tasks. Deferral changes no analyzer rule, suppression, coverage floor,
test integrity check or release security obligation. Known runtime defects retain
their own IDs and dispositions.

See [storage](dev/storage.md), [lifecycle](dev/canonical-record-lifecycle.md),
[ingestion](dev/ingestion.md), [observability](dev/observability.md) and
[testing policy](TESTING.md) for the behavior that future slices must preserve.

<a id="performance-ci-backlog"></a>

### Performance Engineering and Capacity Planning — TOOL-3 backlog

**Planned / Backlog, accepted 2026-12-03 · owner: developer tooling and capability
maintainers.** Return when a dedicated performance CI iteration is selected.
The initiative covers the deferred ING-15 investigation. Design the harness for
local Linux, GitHub-hosted and dedicated/self-hosted runners, with GitHub Actions
orchestration and runs on demand and before releases. Select the applicable
pre-release suite, cadence and blocking policy during implementation planning.

The expected outputs are reproducible performance reports and comparisons,
minimum and recommended resource requirements, sustainable intake limits,
scaling limits, tuning guidance and documented bottlenecks. Preserve existing
capacity results with their binary, workload and host boundaries.

| Investigation | Planned scope |
|---|---|
| Baseline and regression | Fixed reference configuration and corpus, repeated comparisons with a selected release baseline |
| Configuration and scaling | SQLite presets, CPU quota, total memory, Java heap and worker concurrency, followed by validation of promising combinations |
| Load and capacity | Single documents, bursts and controlled continuous arrival rates, including spike and stress scenarios |
| Stability and resilience | Soak runs, target outage and delivery recovery, queue drainage, TTL, retention and database maintenance |

Use seeded, versioned corpora covering formats, sizes, IOC occurrence counts,
uniqueness and existing database sizes. Exercise processing, export, maintenance
and operator commands together. Define exact intake and delivery milestones.
Count completed, rejected, deferred and unfinished inputs and independently
verify canonical data, provenance, receipts and delivered artifacts.

Start with a fixed baseline, compare SQLite presets under equal conditions,
then explore CPU, memory and concurrency in bounded experiments. Determine
capacity by increasing arrivals and measuring queue growth and delivery latency.
Validate selected combinations under mixed workloads. Separate startup and
warmed operation, restore equivalent database state, alternate comparison order
and retain independent repetitions. Record the workload generator and harness
versions, exact binaries, configuration, dependencies, runner image and host.
Capture effective resource controls and SQLite PRAGMAs for each storage role.

Collect throughput, latency distributions, queue age and depth, JVM allocation
and GC, process and cgroup memory, CPU time and throttling, storage I/O and space,
SQLite transactions/BUSY/WAL, export and publication outcomes, and failures.
Candidate tools include Actuator/Micrometer, Prometheus/Grafana, JFR/JMC, NMT,
cgroups v2/systemd, sysstat, JMH and Python orchestration. Select tools by the
measurement needed and quantify collection overhead. Account for the parser
worker and native SQLite memory alongside the parent JVM.

Reuse the packaged application across test jobs and compare baseline/candidate
executions on the same runner where practical. Independent scenarios may use a
matrix. Keep scenario definitions and result analysis reusable outside Actions.
Retain machine-readable results, visual reports and diagnostic artifacts.
Runner provisioning, cleanup, host variability, disk capacity and job duration
need explicit treatment. Longer soak and larger configurations require suitable
dedicated infrastructure. Workflow names and their split remain design options.

Agree workload-specific delivery and resource limits before acceptance runs.
Select regression thresholds after baseline calibration. Sustainable capacity
requires correct output, bounded queue growth and memory, timely lifecycle work,
responsive operator commands and measured burst headroom. Resource requirements
apply to the tested workloads and hardware classes. Infrastructure failures or
insufficient evidence need a distinct outcome from accepted performance.

Review current architecture and existing tools before implementation. Keep the
harness in developer tooling and CI. Explicitly discuss and plan any required
extension in its owning reusable library. This backlog does not add a gate to
the current 0.3.0 release.

### External-harness acceptance for TOOL-4

Require one suite registry with lifecycle, capabilities, expected counts, timeout,
owner, cadence and gate policy; a secret-free provisioned target descriptor;
readiness/capability checks; isolated namespace/lease; failure-safe verified cleanup
and bounded janitor. Credentials enter only through a secret boundary, not Maven
properties or retained reports. The verifier must prove expected equals executed,
reject silent provisioned skips and distinguish product/environment/capability/
cleanup/inconclusive outcomes. Evidence binds commit, suite/runner/provider
revision, redacted target, reports, diagnostics and cleanup. A stable Make/CI
facade must migrate SMB plus a second real integration family; abstractions alone
do not close it. Offline verify remains independent.

### Mutation-expansion acceptance for TOOL-5

Use the current production universe from the build configuration, not the obsolete
21-module count; TCK stays outside production mutation denominators. Start with
pure application/platform scopes; do not admit integration-heavy adapters/bootstrap
by default. Record
adopt/defer/reject per scope, critical behavior/test consumers and rationale.
Admitted packages/consumers must have reproducible commands, HTML/XML reports,
commit/tree identity and no silent overlap/gaps. Measure time, memory,
mutation/test-strength signal, NO_COVERAGE and survivor noise; give survivors an
owner/disposition. Adopt cadence/gates only after stable pilots and reviewed policy.
Decide differential analysis separately, including cache correctness and licensing;
do not turn the diagnostic pilot into an unconditional PR score.

## Closed and excluded items

<a id="архив-закрытых-долгов"></a>

Archive entries preserve the original scope; they do not claim that all neighboring
features or resource budgets are complete. Dated qualification remains dated.

| ID | Disposition | Implemented outcome and evidence |
|---|---|---|
| <a id="tool-6"></a>TOOL-6 | `closed` | Library CI and fresh publication builds use Roseau to compare exact prepared JARs with pinned published baselines. [CI 46920546939](https://github.com/xORex-LC/ioc-extractor/actions/runs/46920546939) qualified all six comparisons with zero source or binary breaks. Retain the report for the exact bundle before signing each new library release. [ADR 0050](ADR/0050-library-api-compatibility.md) · [Local command](guides/library-publication.md#library-api-check) |
| <a id="tool-8"></a>TOOL-8 | `closed` 2026-12-02 | Publication tooling: protected [recovery 46845953175](https://github.com/xORex-LC/ioc-extractor/actions/runs/46845953175) reused the original configuration RC tag, signed files, validation `40087127800` and Central deployment, with build/signing skipped and owner environment approval. Both cold repository consumers passed API/recipe, dependency and routing checks; actual log/receipt hashes, four primary hashes/origins and original/recovered bundle equality were reviewed. The original Central failure hidden by `tee` and corrected local recovery remain separate historical evidence. [Component record](../.github/release-notes/ioc-config-spring-boot-0.3.0-rc.1.md#protected-ci-recovery-2026-12-02). |
| <a id="tool-10"></a>TOOL-10 | `closed` | The lifecycle runner finds the delivered archive by submitted filename and SHA-256, including its sealed form. The 1,000-row isolated smoke passed expiry, retention and canonical ID non-reuse checks. The load profile has separate acceptance thresholds. [Harness](../tools/dev/lifecycle-smoke.sh) · [Lifecycle operations](guides/canonical-record-lifecycle.md) |
| <a id="src-2"></a>SRC-2 | `closed` | Bounded source admission/snapshots, isolated paired parser JVM, typed budgets/rejection, durable retry and outage recovery. Clean `f661de51` / archive `d8120a01…154e4` passed source/CI/security, full five-document delivery/payload checks, live Windows SMB and real privileged install/upgrade/forced-failure rollback. Scope is the measured finite profile and engineering candidate; final-version/rebuilt archives and other targets require their own applicable gates. [Configuration](guides/configuration.md#source-reading), [rejection/recovery](dev/ingestion.md#parser-outage-and-rejection), [qualification](../.github/release-evidence/0.3.0.md#src-2-candidate-f661de51). |
| <a id="exp-7"></a>EXP-7 | `closed` | Pending export work compares per-artifact canonical/covered revisions; timestamps control cadence only. Lost-hint/interleaved-write regressions and the clean `f661de51` archive delivered all five workload documents with final 6/1/1/6/6 coverage. [Cadence](dev/artifact-export.md#cadence-and-retention), [dated qualification](../.github/release-evidence/0.3.0.md#src-2-candidate-f661de51). |
| <a id="ing-1"></a>ING-1 | `closed` | Declarative done/failed retention and delete/archive ports; obsolete partition retention removed. [Retention](dev/ingestion.md) |
| <a id="ing-2"></a>ING-2 | `out-of-scope` | Tail/offset/rotation mode excluded for discrete documents. A future streaming source needs a new source-mode contract, not a dormant promise. [Processing](dev/processing.md) |
| <a id="ing-3"></a>ING-3 | `closed` | Daemon-only loopback actuator/health transport; REST use-case adapter remains ING-8. [Daemon operations](guides/daemon-operations.md) |
| <a id="ing-4"></a>ING-4 | `closed` | Service ledger plus canonical JDBC dataframe truth, per-artifact identity and mutable CSV projection; partition staging removed. [Storage](dev/storage.md) |
| <a id="ing-4a"></a>ING-4a | `closed` | Durable STARTED→DB_COMMITTED→PROJECTION_COMPLETED→COMPLETED checkpoints and run recovery; Observation-linked recovery follows ING-11. [Ingestion](dev/ingestion.md) |
| <a id="ing-5"></a>ING-5 | `closed` | Separate aggregation trigger removed with partition staging; direct canonical ingest. [Ingestion](dev/ingestion.md) |
| <a id="ing-6"></a>ING-6 | `closed` | Partition-wrapper boundary removed; source identity belongs to application/adapters. [Architecture](ARCHITECTURE.md) |
| <a id="ing-9"></a>ING-9 | `closed` | Retention archive preserves relative target paths using baseDir instead of flattening leaves. [Retention tests](../core/ioc-application/src/test/java/com/iocextractor/application/maintenance/RetentionServiceTest.java) |
| <a id="ing-10"></a>ING-10 | `closed` | Recovery-before-poller startup, source-key guard and monotonic transitions; single daemon, not distributed fencing. Checkpoints f4f011e/c3a03e2/a44d10f/7ce5f8f; [ingestion](dev/ingestion.md) |
| <a id="1-демон--ингест-ing"></a><a id="ing-11"></a>ING-11 | `closed` for observation-linked runs | One accepted plan per observation and durable evidence resume missing canonical writes, projection, archive and acknowledgement. Older partial runs without accepted-plan identity still require drain or manual reconciliation during cutover. [Recovery tests](../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DocumentPromotionRecoveryIT.java) · [Operator procedure](guides/daemon-operations.md#understand-outcomes) |
| <a id="ing-12"></a>ING-12 | `closed` | Bounded hash retry and typed terminal unreadable-source diagnostic; physical disposition is covered by ING-13. [Ingestion](dev/ingestion.md) |
| <a id="ing-13"></a>ING-13 | `closed` | Verified pre-hash and oversized files reach failed storage by observation ID. Ambiguous ownership is held for versioned resume. [Ingestion](dev/ingestion.md#receipts-and-retry) |
| <a id="ing-18"></a>ING-18 | `closed` | Prepared-document rejection reconciles the sealed file, sidecar and ledger from durable intent. [Ingestion](dev/ingestion.md#receipts-and-retry) |
| <a id="ing-14"></a>ING-14 | `closed` | Quiet-period discards re-enter the WatchService retry set; default full polling remains correctness path. [Filter integration test](../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/IngestFileListFilterIT.java) |
| <a id="ing-17"></a>ING-17 | `closed` | Equivalent terminal CAS accepts only unchanged authority/evidence and verifies registration even on finalized retry. Completion regressions and the recorded corrected 100-DOCX run support closure; failed load windows remain failed. [Completion tests](../core/ioc-application/src/test/java/com/iocextractor/application/ingest/admission/DocumentAdmissionCompletionTest.java), [history](dev/native-capacity.md) |
| <a id="2-обогащение-вывода-out"></a><a id="out-3"></a>OUT-3 | `closed` | Fixed lifecycle confirms one lifecycle per mapped key, retains all accepted KEEP_FIRST observations and replays them in receipt order. Conflicts with another active match roll back the artifact. Dataframe v14 preserves existing typed receipts. [Storage](dev/storage.md#native-mutation-and-resource-ownership) |
| <a id="ops-1"></a>OPS-1 | `closed` | Original multi-file/new-file verification is covered by recorded 100-DOCX intake; deterministic running-daemon/watch tests were freshly rechecked 2026-11-07. Full polling is the default; watcher is an accelerator. This does not qualify multi-endpoint identity/landing (OPS-12). [Daemon tests](../bootstrap/ioc-app/src/test/java/com/iocextractor/DaemonIngestE2EIT.java), [batch history](dev/native-capacity.md) |
| <a id="ops-11"></a>OPS-11 | `closed` | Stable source ID scopes listing deduplication, in-flight work and the JDBC ledger. Equal metadata from parallel endpoints lands separate files. Schema v17 removes unscoped history and keeps records with a source ID. [Restart regression](../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/RemoteFetchSourceIsolationIT.java) · [Cutover](guides/remote-storage-sync.md#cut-over-the-legacy-fetch-ledger) |
| <a id="ops-13"></a>OPS-13 | `closed` | Local deployment stages the unit and both CLI helpers through preflight. A failed activation recovers their prior versions, the active link and, after a start attempt, the stopped database snapshot for that attempt. [Activation regression](../packaging/tests/deploy-local-activation-test.sh) · [Rollback procedure](guides/deployment.md#manual-application-rollback) |
| <a id="ops-14"></a>OPS-14 | `closed` | Ordered fields preserve active values and origins on absent, NULL or whitespace-only input. Document and CSV preparation use the same whitespace rule for `last-nonempty`. Sealed v2/v3 imports retain their selected rows. [SQLite contract](../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriterContractIT.java) · [Import semantics](dev/dataframe-import.md#cell-presence-merge-and-identity) |
| <a id="ops-15"></a>OPS-15 | `closed` for versioned migrations | The migrator rolls back DDL and schema version on SQL and unchecked failures, including `Error`, before restoring auto-commit. Success diagnostics follow commit. This fixes the partial-DDL incident observed on 2026-11-12. [Migration regression](../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/DataframeSchemaReconcilerIT.java) |
| <a id="obs-d1"></a>OBS-D1 | `closed` | ADR-0017 diagnostics, bounded outcomes, exactly-once runner delivery and prepare→checkpoint→commit; empty producer ratchet. [Observability](dev/observability.md) |
| <a id="obs-d3"></a>OBS-D3 | `closed` | Event-local scalar fields use typed SLF4J key/value; MDC owns ambient correlation. Current Boot 4 encoder preserves the contract. [Observability](dev/observability.md) |
| <a id="obs-1"></a>OBS-1 | `closed` | Six-level severity→log-level mapping documented/tested, including FATAL/ERROR→error. [Observability](dev/observability.md) |
| <a id="obs-2"></a>OBS-2 | `closed` | Unmappable mutable projection values yield counted, value-free OPERATION/WARN diagnostics in completion; immutable exports retain REPORT. [CSV contract](dev/csv-output-format.md) |
| <a id="obs-3"></a>OBS-3 | `closed` | Generated log catalog, live action/reference ratchet and doc-sync. [Catalog](LOGGING-CATALOG.md) |
| <a id="obs-7"></a>OBS-7 | `closed` | E2 keeps publication failure primary and distinct observer failure suppressed, including self/suppression-disabled cases. [Spring publisher](../adapters/adapter-events-spring/src/main/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisher.java) |
| <a id="obs-8"></a>OBS-8 | `closed` | E2 separates delivery/success observation and bounds fallback WARN RuntimeException; Error propagates. Synthetic provider failure was not a production Logback incident. [Spring publisher](../adapters/adapter-events-spring/src/main/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisher.java) |
| <a id="obs-9"></a>OBS-9 | `closed` | L3-2 moved internal names to ioc.event.type and skipped disposition to ioc.operation.disposition; scalar profile excludes ECS event.type/category. Real encoder branches are tested. [Migration IT](../bootstrap/ioc-app/src/test/java/com/iocextractor/observability/LoggingMigrationIT.java) |
| <a id="obs-10"></a>OBS-10 | `closed` | L3-2 removed explicit error.type from the Throwable branch; real encoder tests assert bytes/JSON/no internal errors and retain type-only logging separately. [Migration IT](../bootstrap/ioc-app/src/test/java/com/iocextractor/observability/LoggingMigrationIT.java) |
| <a id="cfg-1"></a>CFG-1 | `closed` | Typed auto/explicit-long ID-start parsing replaced silent numeric fallback. [Configuration](dev/configuration.md) |
| <a id="cfg-2"></a>CFG-2 | `closed` | Startup identity↔sink/schema/registry/id-policy cross-validation. [Configuration](dev/configuration.md) |
| <a id="cfg-3"></a>CFG-3 | `closed` | Legacy stage-number runtime message removed with old aggregation/storage; operator diagnostics use configuration vocabulary. [Failure reports](dev/configuration-failure-reports.md) |
| <a id="cfg-4"></a>CFG-4 | `closed` | Strict unknown-key checks across YAML/CLI/system/env, schema-aware IOC_* matcher and value-free override reporting; removed tombstones retain migration hints. [Configuration](dev/configuration.md) |
| <a id="cfg-5"></a>CFG-5 | `closed` | Controlled YAML/semantic/Boot reports exclude rejected values and raw causes; arbitrary framework DEBUG logs remain outside that guarantee. [Failure-report contract](dev/configuration-failure-reports.md) |
| <a id="code-2"></a>CODE-2 | `closed` | Legacy CSV lookup duplication removed; domain classification and canonical row keys own the behavior. [Processing](dev/processing.md) |
| <a id="code-3"></a>CODE-3 | `closed` | One materialized ClassificationDecision per NETWORK IOC reused by providers/filter/TRACE. [Processing](dev/processing.md) |
| <a id="code-4"></a>CODE-4 | `closed` | Catalog discovery/doc-sync replaced a brittle fixed diagnostic-count assertion. [Diagnostics catalog](DIAGNOSTICS-CATALOG.md) |
| <a id="arch-4"></a>ARCH-4 | `closed` | E2 unwraps Spring's Error wrapper and propagates the original Error; real annotated listener and direct Error are tested. Service owns listeners/executors. [Events Spring](guides/libraries/events-spring.md) |
| <a id="exp-6"></a>EXP-6 | `closed` | Publish ledger pins unfinished/missing deliveries; only SUCCEEDED/ABANDONED permit slice deletion. [Export](dev/artifact-export.md) |
| <a id="ops-7"></a>OPS-7 | `closed` | Post-completion CanonicalArtifactsChanged nudges coalesced quiet-period export; interval/reconcile remains authority. ADR-0014 R2; [coordination](dev/event-coordination.md) |
| <a id="ops-9"></a>OPS-9 | `closed` | Exact remote terminal/quarantine purge precedes CAS local/receipt/ledger cleanup; replay is detached, recursive deletion forbidden. Live family breadth remains OPS-8. [Import](dev/dataframe-import.md) |

Completed background changes also include framework-free pipeline contracts in
platform-etl, configured source/sink charset enforcement, and empty source labels
with SOURCE.MARKERS_UNMATCHED instead of the old UNKNOWN sentinel.
