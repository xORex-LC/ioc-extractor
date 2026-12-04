# Canonical record lifecycle

[Русская версия](ru/canonical-record-lifecycle.md)

Canonical record lifecycle keeps only currently valid IOC records in active
storage while preserving bounded historical evidence. It starts after an
accepted canonical transaction and ends when the persisted `valid_until`
boundary is reached. It does not model source withdrawal, downstream firewall
acknowledgement, STIX revocation or per-record scheduler jobs.

## Runtime flow

```text
accepted observation
  -> validity policy returns absolute valid_until
  -> one canonical SQLite transaction inserts, renews or closes-and-recreates
  -> active-only mutable projection

nearest deadline hint OR 5s periodic deadline refresh
  -> one aggregate nearest-deadline timer
  -> only a due deadline starts reconciliation
  -> indexed bounded archive/delete batches
  -> durable projection generation
  -> active-only mutable projection convergence

independent hourly retention scheduler
  -> indexed bounded history/receipt deletion
```

The event path only reduces latency. SQLite deadlines, projection generations
and the latest reconciliation checkpoint are the correctness authority after
lost events or process restarts. An idle deadline refresh is read-only and does
not create a reconciliation cycle.

Expiry batches select the canonical row and lifecycle IDs together. The
transaction removes the lifecycle's match aliases through the existing
`(artifact, lifecycle_id)` index before deleting the active row.

## Confirmation and activation

The supported validity modes are `disabled` and `fixed`. The classpath default
is `disabled`; the fresh production template selects `fixed` with `fixed-ttl`
of `12h`. A fixed TTL must be positive; zero does not request migration or expiry.
The deadline is confirmation time plus TTL, stored internally as absolute UTC
epoch milliseconds in `_valid_until_epoch_ms`.

The deadline controls logical visibility immediately at a read's captured
`asOf`. Physical archive/delete and CSV replacement converge afterward. A due
row can therefore still occupy SQLite pages or appear in an older CSV without
being active in a new canonical read. A snapshot keeps its captured boundary
for the whole operation; a long-running read does not resample UTC for each row.

Confirmation after the processing checkpoint either renews an active lifecycle
or closes an expired lifecycle and creates a new one. A retry of the same
committed observation returns its durable result rather than granting another
TTL. Changing `fixed-ttl` affects subsequent confirmations; it does not rewrite
persisted deadlines or renew rows absent from the new observation.

Activation uses `DISABLED_COMPATIBLE -> ACTIVATING -> ACTIVE`. With legacy rows,
`existing-records: reject` refuses activation; explicit `expire` archives and
removes them in bounded transactions. Already committed batches survive a
failure, and restart resumes remaining work. Projection convergence precedes
completion. Once activation starts, returning to `disabled` is rejected.
`existing-records` governs this cutover, not ordinary expiry of active records.
The [operator guide](../guides/canonical-record-lifecycle.md) owns the procedure.

## Mutable projection ownership

`GenerationOwnedArtifactProjection` is the shared per-artifact owner for
oneshot, ingest, run recovery, activation and import/expiry convergence.
Bootstrap exposes that owner as `ArtifactProjection`; the raw CSV installer is
not a bean. A fair interruptible artifact lock spans snapshot/build/install/ack.
Building holds no canonical writer admission; lock order is artifact owner then
short database admission. Different artifacts can progress independently.

The ordered stream returns both row count and generation from one SQLite read
transaction. Atomic replacement installs that coverage, and a monotonic guarded
update acknowledges it. A mutation from g1 to g2 during a g1 build leaves g2
pending; it never lets g1 acknowledge g2. Runs return only after their installed
coverage is acknowledged. Convergence may report both covered progress and newer
pending work in the same pass.

Waiting callers reuse one successful outcome per artifact only if it matches
current durable coverage. Warning counts survive reuse with caller-specific
correlation; convergence also emits projection warnings. Generation zero is
untracked and always rebuilds serially. The owner creates no executor; waiting
is interruptible and streaming checks cancellation per row and before rename.

Before-rename failure preserves old output and deletes temporary output.
After-rename or acknowledgement failure leaves work pending, which startup or
the existing periodic backstop repairs without a new canonical mutation. CSV
and SQLite do not form one transaction. One service process must own its mutable
paths; external corruption/deletion of already acknowledged files requires
operational reprojection. Immutable slice ownership is unchanged. Decision:
[ADR 0035](../ADR/0035-generation-owned-mutable-projections.md).

## Boundaries

- `core/ioc-application` owns storage-neutral lifecycle values, the fixed
  validity strategy, admission, activation, reconciliation and retention use
  cases plus their ports.
- `adapter-store-jdbc` owns the SQLite representation, atomic SQL, typed history,
  receipts, monotonic allocators, active reads and indexed cleanup.
- `bootstrap/ioc-app` binds strict configuration, injects UTC and monotonic
  clocks, orders pre-admission recovery and owns the aggregate scheduler and
  health indicator.
- CSV remains a projection adapter. Lifecycle does not make CSV or immutable
  export a second source of truth.

Lifecycle state stays in the dataframe database because confirmation, active
membership and history movement must share the business-row transaction. The
service database continues to hold ingestion/export/sync coordination only.

Transaction owners explicitly roll back unsuccessful work, including fatal
`Error` paths, before restoring connection mode. Restoring auto-commit never
implicitly publishes partial canonical rows without their receipt. Cleanup
failures retain the original cause. Committed replay uses the durable observation
identity and can succeed without reopening preparation; that identity belongs
to one pinned ingestion event and must not be reused for a different payload.

## Invariants

1. **Validity belongs to one canonical row lifecycle.** Provenance confirms the
   row but does not own or independently schedule TTL.
2. **The active interval is half-open.** A row is active only while
   `valid_until > asOf`; equality is already expired on every read surface.
3. **Confirmation is commit-owned.** Parsing or preparation alone cannot renew
   validity. One write-owned effective UTC value decides renewal versus
   close-and-recreate.
4. **Canonical identity is never reused.** Reappearance creates a new lifecycle
   and canonical row ID. Durable internal allocators survive active and history
   deletion. Immutable export `id` is a separate reusable slot governed by
   [ADR-0021](../ADR/0021-stable-reusable-export-slots.md).
5. **Expiry is not an insert.** It does not advance `artifact_revision` or cause
   an immutable export by itself. A later export admitted by public-data or
   plan changes observes current active membership. Public-field changes from
   managed import can advance revision without inserting a new row.
6. **Public schemas stay stable.** Internal lifecycle columns are excluded from
   CSV/export. Lifecycle does not populate the business fields `time_first_seen`
   and `time_last_seen`; shipped mappings leave them `NULL`. Changing exported
   date semantics requires its own mapping and consumer contract.
7. **Work is bounded.** Deadline and retention indexes feed fixed-size SQLite
   transactions; there is no timer, thread or job per IOC.

## Failure and recovery

Safe UTC is sampled after acquiring write ownership and reading the durable
high-water snapshot. Read-only inspection likewise reads its snapshot before
sampling UTC. Pool or ownership waits must not make an older sample appear to
be a clock rollback. Actual backward skew and prolonged clamping still fail
closed under the unchanged configured limits.

| Situation | Behavior | Correctness source |
|---|---|---|
| Crash during expiry | Interrupted checkpoint is failed on admission and due rows are reconciled again | active row plus reconcile state |
| Projection failure after archive | Active reads already exclude the row; durable generation remains pending until projection converges | dataframe DB generation state |
| Lost deadline/event hint | Nearest-deadline lookup and five-second refresh rediscover work without an idle write | indexed absolute deadline |
| Small UTC rollback | Effective time clamps to the durable high-water; health is `DEGRADED` | lifecycle clock control |
| Material or prolonged rollback | Stateful admission/readiness fails closed with `DOWN` | lifecycle clock policy |
| Upgrade with legacy rows | Compatibility start is non-destructive; explicit resumable activation archives legacy rows before intake/export | activation state and progress |
| History retention failure | Active lifecycle remains correct; a later bounded pass retries cleanup | retained history plus scheduler |

History, compact source evidence and complete confirmation receipts have
bounded retention; the defaults are `30d`. They are not permanent audit storage.
Receipt reuse requires compatible source/policy pins and an unexpired complete
receipt. Cleanup never resets canonical or lifecycle ID allocators. Historical
immutable slices have a separate retention policy and delivery guard.

### Trusted Time admission

Trusted Time is an opt-in Linux runtime policy for fixed lifecycle. Enable
`ioc.trusted-time.enabled` and specify `fresh-for`, `holdover-for`,
`maximum-uncertainty`, `maximum-correction`, `drift-ppm` and `slew-ppm`
under that prefix. An optional `host-evidence-file` points to an observation
published by the host. Bootstrap checks the file at startup and once per
second. The library checks continuity, freshness, uncertainty and correction
before persisting it. Offline restart requires a usable clean checkpoint from
the same Linux boot and time namespace under the same policy.
See [host setup](../guides/configuration.md#host-time-evidence).
The local record has five ASCII lines with a final line feed. They carry the
version `ioc-host-time-v1`, the elapsed basis, the elapsed tick in nanoseconds,
and inclusive lower and upper UTC bounds in nanoseconds since the Unix
epoch. A publisher replaces the whole regular file atomically and preserves
the original reference age across repeated reads. The host boundary and
its rationale are described in [ADR 0051](../ADR/0051-host-managed-time-evidence.md).

The SQLite checkpoint and proof identifier live together in dataframe format
15. A process using Trusted Time holds an exclusive cooperative lease on the
canonical database path. Run deployment and rollback with a single canonical
writer and restore compatible database snapshots. Existing lifecycle high-water
is a floor. A trusted interval wholly behind it blocks admission until the
source catches up or the operator restores a compatible state.

The checkpoint carries the remaining correction budget, the source policy
identity and the shutdown state. Confirmation spends budget on movement of
either bound relative to the prior evidence projected on elapsed time. The
budget refills at `slew-ppm` up to `maximum-correction`. An over-budget
sample preserves the previous proof and its original age. A recovered clean
checkpoint is marked in use before its proof becomes available. After an
unclean stop or a policy change, evidence must be measured after startup.
An in-use checkpoint fences the previous proof on restart even if saving
a later revocation failed.

A durable material conflict suspends the timeline until a proof-bound
operator recovery with fresh evidence. Bootstrap checks that the proposed
interval reaches the stored floor before rebasing. Lifecycle transactions
continue to check the current proof and floor as the final admission authority.

New lifecycle writes check proof after acquiring SQLite write ownership.
A deadline through the lower UTC bound is safe to expire. A touched deadline
above the lower bound and at or below the upper bound defers promotion and
materialization. Receipt reuse needs eligibility through the upper bound.
Committed proof remains available for recovery, and a time defer retains input
and the existing plan. Mutable projection leaves the previous complete file
available until a new snapshot can be materialized. An unfinished export with
unverified staging can be discarded and regenerated. Previously completed
slices retain their delivery identity.

The daemon waits with intake closed if no canonical time is available at
startup, then retries recovery before opening intake. After startup, each
time-sensitive operation continues to check authorization. Lifecycle health
reports admission, UTC trust, uncertainty and evidence age where available.
Due estimates are omitted while admission is unsafe. See
[event coordination](event-coordination.md#lifecycle-to-deadline-and-projection)
for timer wakeups.

### Native reservation authority

Row and lifecycle ID ranges are committed independently in the authoritative
dataframe database before Native canonical mutation. They use shared writer
admission and remain burned on failure or unused worst-case reservation.
Mutation, provenance, lifecycle and receipt effects then commit together in the
owning artifact transaction; there is no alternate mutation database or
effect-journal backend. Private source/row preparation is described in
[processing](processing.md). Retained KEEP_FIRST observations reserve for each
prepared row, including repeats. Confirmation creates, renews or restarts a
lifecycle once per final key and records every accepted occurrence. The same
committed observation reuses its outcome without renewing again.

## Extending the policy

A future type/risk/source-aware lifetime extends `RecordValidityPolicy` and its
configuration/fingerprint mapping. Persistence still receives an absolute
`valid_until`, so storage, active predicates and reconciliation do not depend on
the policy formula. Exporting a deadline or mapping lifecycle dates into public
business fields requires a separate versioned consumer contract.

## Sources of truth

- Decisions: [ADR-0020](../ADR/0020-canonical-record-expiration-lifecycle.md),
  [ADR-0021](../ADR/0021-stable-reusable-export-slots.md),
  [ADR-0022](../ADR/0022-revision-significant-identical-export.md) and
  [ADR-0023](../ADR/0023-bounded-lifecycle-reconciliation-runtime.md).
- Application contracts: [lifecycle package](../../core/ioc-application/src/main/java/com/iocextractor/application/artifact/lifecycle),
  [runtime services tests](../../core/ioc-application/src/test/java/com/iocextractor/application/artifact/lifecycle/LifecycleRuntimeServicesTest.java).
- SQLite schema and SQL: `adapter-store-jdbc` dataframe migration v4 for
  lifecycle, v5 for export slots, v6 for the bounded reconcile checkpoint, and
  adapter tests.
- Clock and active semantics: [JdbcLifecycleRuntimeIT](../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleRuntimeIT.java),
  [lifecycle TCK binding](../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalRecordLifecycleContractIT.java).
- Projection ownership: [GenerationOwnedArtifactProjectionTest](../../core/ioc-application/src/test/java/com/iocextractor/application/artifact/lifecycle/GenerationOwnedArtifactProjectionTest.java),
  [MutableProjectionOwnershipIT](../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/MutableProjectionOwnershipIT.java).
- Production assembly/defaults: [AppConfig](../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/AppConfig.java),
  [classpath configuration](../../bootstrap/ioc-app/src/main/resources/application.yml) and
  [production template](../../packaging/templates/application.yml).
- Operator behavior: [canonical record lifecycle guide](../guides/canonical-record-lifecycle.md).
- Runtime harness: [lifecycle smoke](../../tools/dev/lifecycle-smoke.sh) verifies
  sealed delivery, expiry, retention and canonical ID non-reuse.

## When to update this document

- the validity owner, active predicate or canonical transaction boundary changes;
- activation, expiry, retention or clock recovery semantics change;
- expiry starts affecting artifact revision or immutable-export triggering;
- a new supported validity policy or downstream lifecycle contract is added.

## Related documents

- Storage mechanics: [storage.md](storage.md).
- Export behavior: [artifact-export.md](artifact-export.md).
- Ingestion confirmation point: [ingestion.md](ingestion.md).
- Module map: [MODULARIZATION.md](../MODULARIZATION.md).
