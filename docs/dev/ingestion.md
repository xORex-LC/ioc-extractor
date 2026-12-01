# Daemon document ingestion

[Русская версия](ru/ingestion.md)

This capability takes stabilized files from a local inbox to canonical SQLite,
recoverable CSV projection and source disposition. Spring Integration is a driving
adapter. Extraction, routing, lifecycle rules and storage authority remain behind
application ports. See [processing.md](processing.md), [storage.md](storage.md)
and [ADR-0038](../ADR/0038-durable-bounded-document-execution.md).

## Execution flow

```text
periodic full listing -> include/exclude -> quiet-period stability
  -> durable observation reservation -> dataframe admission order
  -> atomic private token claim -> detector returns

bounded preparation workers:
  durable token -> private sealed source -> SHA-256 -> journal link
    -> pin eligible receipt or prepare extraction/routing -> sealed workspace

one promotion worker, oldest unresolved document first:
  prepared reference -> content-key guard -> accept plan -> prove/write artifacts
    -> converge projection -> verify archive -> terminal handshake
```

The detector remains single-threaded (`ioc.ingestion.concurrency=1`). It performs
metadata checks, short durable admission and atomic ownership only. Hashing,
source copying and extraction do not run on the poller. The dispatcher queues
job/workspace references, rather than documents or IOC collections. Every daemon
document uses admission, including artifacts with only KEEP_FIRST policies.

Preparation uses the repeatable bounded workspace described in
[processing.md](processing.md). Up to two workers may prepare independently. The
workspace owns decoded/refanged text, indexed extraction claims and ordered
occurrence cursors, as well as the reducer. HTML prunes completed subtrees and
DOCX uses SAX; parser-region and field limits reject preparation before promotion.
The admitted dispatch window is the smaller of the configured window and the
factory's global workspace capacity, preventing later ready jobs from consuming
every lease ahead of the oldest job. These bounds still require a separate
whole-process memory measurement. Only
the oldest unresolved admission may promote; a newer ready document cannot
change whole-row KEEP_FIRST by finishing preparation first. Registered mutable
field precedence still uses the durable dataframe rank. The source-key guard is
acquired at promotion, so a newer duplicate cannot hold it while waiting for an
older document. Preparation and promotion remain separate application operations.

## Admission and pressure

`ioc.ingestion.execution` configures preparation workers, window, pending count,
total pending source bytes and per-source bytes. Defaults are 2 workers, window 4,
64 pending documents, 4 GiB total source bytes and 512 MiB per source. Worker
count cannot exceed two or the window; the window cannot exceed the pending
count, which cannot exceed 256. Per-source bytes cannot exceed the workspace
source-pin allowance (one quarter of the workspace disk quota).

These are separate budgets: admission bounds owned input; the preparation window
bounds handles; workspace admission bounds shared cache, parser working
reservation, memory and disk. The streamed source protocol is defined in
[ADR 0039](../ADR/0039-streamed-document-source-processing.md).
Saturated unclaimed input remains in the listed inbox. Full polling rediscovers
it without an AcceptOnce filter. Verified oversized inputs use one admission
slot and bypass the byte budget for preparation. Claimed input never disappears because
an executor rejects a hint: the journal remains the recoverable queue. A coalesced
hint accelerates dispatch; a one-second journal scan is its correctness backstop.

Full polling (`ioc.ingestion.detect.use-watch-service=false`) is the default
correctness path. The optional WatchService scanner suits reliable local
filesystems only: quiet-period rejects enter its retry set, but it has no periodic
full-listing backstop for lost OS events. The dispatcher's journal scan recovers
already admitted jobs; it cannot discover files missed by that scanner.

The default filter accepts `*.htm`, `*.html` and `*.docx`, excluding `*.tmp`,
`*.part` and hidden names. The quiet-period filter accepts a file when its
modification time is old enough;
it does not require equal size/mtime samples across scans. A producer pause can
satisfy it before a copy finishes. Use an excluded `*.part` name followed by atomic rename on the inbox
filesystem, and stop writing before handoff. Private sealing protects the acquired bytes;
it cannot infer the producer's intended end of document.

## Identity and ownership

Each delivered occurrence gets a new UUID `ObservationId`. Retry and recovery keep
that identity and admission rank. Content identity is SHA-256 of the sealed source;
path, size and mtime are metadata, never a substitute content key.

The admission journal follows `RESERVED -> ORDERED -> CLAIMED -> LINKED -> TERMINAL`.
Dataframe storage owns rank allocation; the service DB or fsync-backed file journal
owns the source/job recovery reference. Atomic token claim is no-replace and has no
copy/non-atomic fallback. After claim, `sealClaim` publishes a private inode using
fsync and atomic move; an open producer descriptor cannot modify the source read
by hashing and processing. Stable hash evidence is checked before and after read.
Growth after bounded admission is rejected before processing.

The ingest ledger follows `ABSENT -> CLAIMED -> SOURCE_ARCHIVED|FAILED`. Terminal
CAS is monotonic: same outcome is idempotent; opposite outcome conflicts. The run
saga follows `STARTED -> DB_COMMITTED -> PROJECTION_COMPLETED -> COMPLETED`, with
precommit failure marked FAILED. These are separate state machines: a file-backed
ingest/admission journal does not replace the JDBC run ledger wired by the daemon
composition. Canonical truth is SQLite; projection failure is recovered forward.
Document writes commit per artifact, rather than atomically across every artifact.
A later failure can follow earlier durable writes; it does not imply a whole-document
rollback. Managed import has a separate cross-artifact transaction contract. Service-journal
and dataframe transactions are independent;
the terminal registration handshake is retried from durable state.

Normal completion and reconciliation can race on the same terminal handshake.
If a terminal CAS loses, the service rereads durable state and accepts only the
same occurrence, source/candidate evidence, registration pins, execution state
and terminal outcome at an equal or newer version. A completed registration
handshake may satisfy a concurrent terminal transition; a pending handshake
cannot satisfy finalization. Different transition timestamps do not make these
terminal facts conflict. The dataframe registration reference is verified even
for an already finalized retry. Other admission CAS transitions retain their
strict equality check; incompatible outcomes or authority changes fail closed.

## Receipts and retry

A linked document has one run per `ObservationId`. The service DB pins its
namespace, rank, source key, processing policy and lifecycle mode. Ordered
promotion persists the artifacts accepted by the failure-policy checkpoint,
including an empty plan. It pins either the sealed SQLite preparation workspace
or the exact complete fixed-lifecycle receipt eligible at selection. An
expired or missing receipt at selection leads to extraction. Once pinned,
the receipt remains available to this observation through canonical recovery
even after its 30-day default reuse horizon. The code-policy epoch in the
fingerprint must advance when parsing or mapping semantics change outside config.

For each artifact, SQLite commits canonical mutations and a marker together.
The marker records the observation, exact plan, result and projection generation,
including empty or unchanged artifacts. Both lifecycle modes use these proofs.
On retry or startup, the dispatcher reopens the pinned plan only for artifacts
without proof. It skips completed writes, ID reservation and confirmations.
When all writes are proven, it advances the service run and uses the shared
projection owner until each artifact's acknowledged generation covers the commit.

The daemon moves the verified private source to its deterministic `done` path.
After an interruption it checks the same file's identity at that path before
recording the source and run as complete. It then records admission success,
marks the dataframe registration terminal, releases the plan, and makes
canonical proof eligible for retention. The final admission acknowledgement
closes that handshake. Retention pins the archive until that acknowledgement.
An unfinished handshake resumes without reopening the plan for writes.

Execution attempts and retry deadlines are durable in both admission journals.
Retries keep the original observation and rank. An unstable candidate, or a
candidate waiting for queue capacity, stays in the inbox. Failed inspection
without stable identity also leaves it there and uses bounded poll backoff.
The document count limits intake of oversized files too. A verified oversized
candidate takes one admission slot and is moved directly to failed storage
without copying or hashing its payload.

When retries are exhausted and canonical promotion has not started, the
admission records a versioned rejection intent with the exact private source,
target, filesystem evidence and a safe reason code. A claimed document can be
rejected without a content key. A linked document additionally gets a source
ledger failure with real paths. The failed basename encodes the observation ID
and ends in `__rejected`. The daemon verifies the moved file and atomically
publishes its `.error` before recording terminal outcomes and finalizing the
observation registration. Daemon retention skips both files while that
registration is pending. The failed and processing directories must support
atomic same-filesystem rename.

Recovery uses the same intent at startup and during periodic execution. If the
file already reached its target, the daemon checks its stored evidence and
recreates an incomplete or missing sidecar. A conflicting target, unknown
ownership, missing evidence, or a source record that leaves canonical effects
uncertain keeps the admission at its original rank. A held head prevents later
promotions and sets `dataProcessingCapacity` to `DOWN`. The [operator
procedure](../guides/daemon-operations.md#understand-outcomes) explains exact-version
resume. A pinned plan with missing or contradictory evidence retries within the execution
budget and can be held with `PROMOTION_RECOVERY_FAILED`. An older source claim
with no linked run proof remains held with `PROMOTION_OUTCOME_UNKNOWN`.

Document admission progress timestamps never precede the record's durable
`updatedAt`. Retry deadlines use absolute UTC. Canonical publication still uses
its independent safe clock.

### Parser outage and rejection

The parser attempt has its own state and timestamp in the admission journal.
Service schema v19 adds these fields and optional rejection budget evidence.
File and JDBC journals decode older rows with an unknown parser attempt.
A failed worker triggers a bounded independent check. A successful check
permits one journal-reserved retry in a new worker. Restart and operator resume
preserve its use. Unavailability and shared capacity defer the observation at
its original position. Existing intents, sealed plans and pinned receipts keep
their recovery paths.

Confirmed input limits, unsupported media, password-required documents and
textless PDFs create a durable rejection before the file moves. A sidecar
contains the safe reason and any available budget name, unit, limit and measured
value. The daemon's live parser state is shared with the installed CLI and
ordinary SMB fetch through a lease and a bounded snapshot. A download already
admitted can finish. Export, publication and managed CSV import have separate
admission.

The default inbox reconciliation advances a bounded directory slice per scan.
Transfers and document preparation share reservations when their storage is on
the same filesystem. The worker holds its installation slot through parsing.
The JVM watchdog samples private scratch usage. Host storage quotas offer an
additional bound between observations.

## Startup, recovery and shutdown

`CanonicalIntakeStartupCoordinator` is the highest-precedence ApplicationRunner.
It keeps intake closed while recovering the run saga, pending rejection intents
at the head of the document queue, legacy source work, lifecycle admission and
managed imports. The ordered dispatcher resumes other admissions from the
durable queue when execution starts. Legacy source recovery leaves ordered
admissions to that dispatcher. A failed barrier stops both intake paths,
fails readiness and reports the original diagnostic once. Admission recovery
preserves the existing rank; unresolved legacy work without rank under ordered
field policy requires drain/restore and never receives an invented new rank.

The dispatcher closes admission, joins the coordinator/preparation/promotion
workers within a bounded grace period, then closes unpromoted handles. Cancelled
preparation releases its workspace lease and preserves the linked run and claim. A worker
that fails to terminate causes an explicit shutdown failure; its live handle is
not discarded underneath it. Periodic journal discovery resumes pending work on
restart. This is at-least-once orchestration with idempotent durable steps.

A fatal worker `Error` stops intake and promotion scheduling, releases ready
handles and interrupts other workers. An already active promotion retains its
own handle until its cleanup. Every independently owned release is attempted,
including when another release throws `Error`; primary and suppressed failures
remain visible. Durable admissions are retained for startup recovery. The failed
dispatcher object cannot restart itself, and `dataProcessingCapacity` is DOWN
while dispatch is stopped, even when no admission is marked blocked. This is a
fail-stop ownership contract, not a guarantee that a depleted JVM can recover
without process restart.

One daemon process per inbox/database namespace is supported. Multiple processes
would need a separate lease/fencing contract. Managed CSV import uses its own
intake, delivery ledger, workspace and atomic promotion; document queue order does
not replace the import ordering contract.

## Operational evidence

`ingestionLifecycle` is UP only after recovery and running intake. The daemon's
`dataProcessingCapacity` health view adds metadata-only document phase counts,
pending source bytes and oldest age, completed documents/rows/bytes, saturation and
blocked counts. It also reports writer wait/hold totals and maxima by operation
class, active/queued snapshot readers, WAL bytes and cached workspace pressure.
Health reads do not advance admissions or enumerate IOC rows. Failure summaries
expose the exception type; detailed causes belong to diagnostics.

The existing export/publish health views report durable publication lag. Writer
admission is non-preemptive: priority and aging apply between transactions and
cannot bound an already-running atomic promotion. Long snapshot readers can pin
WAL checkpoint progress even while canonical writes continue.

Terminal `source_ingest` logs preserve run id, completion and diagnostic severity
counts; COMPLETED_WITH_ERRORS has failure outcome. Receipt replay carries
`ioc.ingest.disposition=duplicate` without fabricated extraction completion.
Startup recovery logs one start and one terminal outcome with duration and counts.
Events remain latency hints; durable ledgers and periodic reconcile own correctness.

## Verification boundaries

`NativeDeliveryLifecycleIT` connects the production Spring configuration and
route preflight to physical source processing, canonical storage, typed receipts,
CSV export, fetch and publication ledgers. Only the SMB wire and the wall clock
are substituted. It checks host/IP cleanup, final keys, selected-row provenance,
retry after a lost publication response, receipt replay without the source file,
and a new lifecycle and export slice at TTL equality even when CSV bytes repeat.
This deterministic test is not evidence of a live SMB server or a load budget.

The JDBC lifecycle tests separately exercise rollback of expiration when history
writing fails, pinned receipt reads during physical retirement, malformed ordered
positions and connection release on failed cursor closure. Admission/reference
tests reject changed file evidence, namespaces and ranks on retry and preserve
version checks during finalization and cleanup. The managed-import delivery test
connects actual YAML, processing and canonical commit to receipt-only recovery;
import atomicity remains separate from per-artifact document commits.

A live Native smoke on 2026-10-13 used a normally packaged Maven application
JAR (`08f6c799c6025130c2082e0480e9067bea0132a4f35ce9ca3acf7e7688a5be65`)
with diagnostic helpers, temporary service/dataframe databases and an owned
SMB namespace. Ten DOCX files contained 1,000 IOC; pre-existing and recovery
fixtures were additional input. Independent checks passed for all five artifacts,
keys, provenance, complete receipts, mutable generations, export slots and remote
manifest/CSV hashes. The final canonical set contained 2,490 artifact rows and
12 complete receipts. Durable SMB completion took 14.91 seconds from local
handoff; completion including independent remote readback took 18.02 seconds.
These are smoke timings, not capacity acceptance. There were no terminalization
CAS conflicts or cleanup errors; the namespace was removed and the private
process terminated. Raw reports remain local and are not repository artifacts.

This historical smoke does not qualify the current lifecycle harness;
[TOOL-10](../KNOWN-ISSUES.md) records its archive-name mismatch. Live SMB and
whole-process capacity still require their own exact-bundle evidence; see
[native capacity](native-capacity.md).

## Extension and maintenance

New detection transports still need stable candidates, durable occurrence
identity and private ownership. Streaming/tailing requires its own checkpoint
identity, including offset/rotation. New storage implementations implement inward
ports; Spring/JDBC remain outside core. Parallel promotion or transaction chunking
requires an explicit visibility/ordering/recovery decision, rather than executor
configuration alone.

## Sources of truth

- [Ingest flow configuration](../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/IngestFlowConfiguration.java)
  owns detection wiring; [dispatcher](../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/DurableDocumentDispatcher.java)
  owns bounded preparation, ordered promotion and shutdown.
- [Admission service](../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/admission/DocumentAdmissionService.java)
  owns durable occurrence transitions; [ingestion service](../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/IngestionService.java)
  owns source disposition, receipt replay and the run saga.
- [Application configuration](../../bootstrap/ioc-app/src/main/resources/application.yml)
  owns defaults; [application composition](../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/AppConfig.java)
  wires journals, storage and lifecycle support.
- [Dispatcher tests](../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/FileSourceMessageHandlerIT.java)
  cover ordering, pressure, durable retry, blocked pre-hash work and fail-stop cleanup.
  [Native delivery test](../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/NativeDeliveryLifecycleIT.java)
  connects processing to canonical receipts and publication.

## When to update

Update this document when claim/identity, phase order, admission limits, retry,
shutdown, startup recovery or terminal semantics change. Apply the same change to
its translation and affected [daemon runbook](../guides/daemon-operations.md).
Module references live in [adapter-ingest](../../adapters/adapter-ingest/README.md);
related capabilities are [artifact export](artifact-export.md),
[event coordination](event-coordination.md) and [managed import](dataframe-import.md).
