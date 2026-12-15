# Threat model

[Coverage review and changes G01–G09](verification/coverage-review.md) · 2026-12-13 · proposals and verification limits.

[Русская версия](ru/THREAT-MODEL.md)

This initial baseline describes supported flows and trust assumptions.
It provides a starting point for [change reviews](../conventions/security-engineering-convention.md#workflow).
Follow the [objectives](SECURITY-OBJECTIVES.md), [threats](THREAT-REGISTER.md)
and [risk decisions](RISK-REGISTER.md) for individual scenarios. Control
states belong to [Security Engineering](../SECURITY-ENGINEERING.md).

## Context and flows

Current paths at `440b1d51` on 2026-12-14. Brackets indicate separate
components. The arrows show authority or data transfer. Optional routes
require their own configuration and admission checks.

```text
B5  settings, secrets, CLI and optional time evidence ─► [app JVM]
B1  local document ──────┐
B2  SMB fetch ─► inbox ──┴─► [app JVM] ◄─private IPC─► [parser JVM / Tika]
B1  local managed CSV ───┐
B2  SMB managed CSV ─────┴─► [app JVM] ─► managed import

[app JVM] ─┬─► logs and diagnostic output
           ├─► service SQLite + configured intake journal
           └─► dataframe SQLite ─┬─► mutable CSV ─► B6 readers
                                 └─► slice + manifest ─┬─► B6 readers
                                                       └─► B2 SMB ─► B6 receiver
B5  health CLI / activation ─► daemon Actuator (default loopback)
B3  repositories and tools ─► B4 CI ─┬─► release archive + checksum ─► B6 host
                                     └─► library bundles ─► B6 consumers
```

The archive pairs the app and worker. The [child process](../../adapters/adapter-source-process/)
has a separate heap and a cleared environment. File and network authority
still depend on the host. Compare the [daemon unit](../../packaging/templates/ioc-extractor.service)
with the [transient CLI](../../packaging/templates/ioc) before applying resource assumptions.
A document CSV enters the parser. Only a managed source enters the import contract.
The [assessment](verification/security-baseline-assessment-report.md) distinguishes
observed controls from proposed outcomes in the scenarios below.

## Trust assumptions

- Maintainers, operators and host administrators are privileged and fallible. Application controls assume a trusted host and administrative accounts.
- The supported deployment uses a single-tenant Linux host, dedicated service identity and host-owned settings. Deny other local users write access to runtime, configuration and release directories.
- Documents, remote metadata and bytes, Maven artifacts and action code still require checks inside the boundary. Individual input files carry no sender signature.
- Machine consumers depend on CSV values. Review spreadsheet use separately. Release identity and export integrity have separate owners.
- The default Actuator listener uses loopback. Verify effective overrides and local readers. Public APIs, an authentication boundary and multi-tenancy require new design review.

<a id="consumer-use"></a>
### How security systems use the lists at B6

On 2026-12-13 the project owner confirmed two intended uses. Stale entries
can distort enrichment in other security systems or cause automatic blocking
of legitimate activity. See [RISK-SMB-02](RISK-REGISTER.md#smb-fetch).

**Current service.** [Canonical expiry](../dev/canonical-record-lifecycle.md)
changes active membership. The [mutable CSV](#out-01) reflects that change
after refresh. Expiry alone does not trigger a new [immutable export](../dev/artifact-export.md).
[SMB delivery](#out-03) does not confirm that a target applied or withdrew a rule.

**Future service agent.** The owner plans for the agent to manage rule delivery,
monitor application and actual operation, and ensure timely withdrawal. The
mechanism depends on each target system. Review the agent's authority, feedback
and withdrawal behavior when designing each integration. The agent provides
no assurance for the current service.

<a id="smb-fetch"></a>
## Boundary coverage

Use [STRIDE](https://cheatsheetseries.owasp.org/cheatsheets/Threat_Modeling_Cheat_Sheet.html)
as prompts for spoofing, tampering, repudiation, disclosure, denial of service
and privilege elevation. The table indexes recorded scenarios. A check denotes a recorded scenario, without implying a tested mitigation. Read the [register](THREAT-REGISTER.md)
for preconditions and gaps.

| Boundary | S | T | R | I | D | E |
|---|---:|---:|---:|---:|---:|---:|
| [B1 · Documents and IOC](THREAT-REGISTER.md#b1) | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| [B2 · Remote SMB storage](THREAT-REGISTER.md#b2) | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| [B3 · Dependencies and build tooling](THREAT-REGISTER.md#b3) | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| [B4 · GitHub Actions](THREAT-REGISTER.md#b4) | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| [B5 · Operator configuration](THREAT-REGISTER.md#b5) | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| [B6 · Release delivery, hosts and output consumers](THREAT-REGISTER.md#b6) | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |

Read the summary together with the detailed rows. Examples include
THR-DOC-04 for disputed B1 effects, THR-BUILD-41 and THR-BUILD-22 for
B4 identity and accountability, and THR-OPS-33, THR-OPS-53 and THR-OPS-22
for peer selection, operator attribution and configuration outages at B5.

<a id="fetch-flow"></a>
## SD-SMB-01 · document fetch

Scope on 2026-12-12 at `9ad34e580b199a54dd3ed4e3b7212421e366dd6f`.
Use the [card profile](requirements/SD-SMB-01.md#scope) with JDBC and fetch
enabled. Assume a dedicated Linux identity, protected staging and coordinated
inbox writers. Deployment evidence must establish these assumptions.

```mermaid
flowchart TD
  O["Operator / B5"] -->|profile, identity, limits| F
  U["Producer"] -->|closed file| S[("SMB share / B2")]
  C["CLI fetch / all"] -->|selection| F
  D["Daemon poll / notify"] --> M["Monitor"]
  S -->|listing| M
  M -->|detected objects| F["Fetch admission"]
  S -->|CLI listing| F
  F <-->|identity, status| L[("Service DB")]
  F <-->|capacity, lease| W[("Workspace / B6")]
  F -->|admitted| T["SMB adapter + transfer budget"]
  S -->|bytes| T
  T -->|bounded copy| P[("Private staging")]
  P --> V["Check length and flush"]
  V -->|atomic move| I[("Inbox / B1")]
  V -->|after move| L
  I --> G["Daemon intake"]
  G -->|pinned source| X["Parser JVM"]
  X -->|bounded IPC| G
  G <-->|run state| L
  G -->|accepted plan| A["Promotion"]
  A -->|commit or renew| B[("Dataframe DB")]
  T -->|transport errors| F
  F -->|diagnostics| H["Operations"]
```

Detection uses source, remote path, size and modification time. The ledger
can stop processing before any bytes are read. A [missed correction](verification/smb-fetch-review.md#identity)
is therefore possible even with reliable transport. Reconciliation needs
an independent delivery inventory. For [updates at a fixed path](verification/smb-fetch-review.md#fixed-name),
a stable path can represent successive versions. The current listing key
cannot distinguish changes with identical metadata. Overwritten intermediate
versions may be unavailable even to a reader that compares contents.
[SD-SMB-01.9](requirements/SD-SMB-01.md#requirements) covers the latest complete
version observable during a successful check. Repeated reads must not turn
unchanged content into new IOC observations. FIND-SMB-11 remains open.

### Authority and trust

- The producer controls file contents and handoff timing. The server supplies
  names, metadata and bytes. The operator restricts destinations, grants read
  and list access, protects credentials and validates the effective profile.
  Required session encryption protects transport. File authorship depends on
  producer controls. Equal lengths permit different contents.
- CLI listing and daemon detection converge at admission. CHANGE_NOTIFY prompts
  detection. Polling recovers missed hints. A dry run may list objects but
  skips download, reservation and fetch status changes. CLI delivery ends at
  the inbox. The publish part of `sync all` and managed CSV have separate owners.
- The application checks parser availability, settles oversized keys and
  reserves capacity before copying. The workspace adapter accounts for shared
  or separate volumes. One transfer budget spans retries. Fresh detection can
  start another budget for unsettled work. The host owns backlog capacity.
- An independent CLI or local producer can claim the final name during download.
  [SD-SMB-01.8](requirements/SD-SMB-01.md#requirements) requires exclusive publication
  per name. The current absence check cannot reserve it. Until OPS-12 closes,
  operations must coordinate all inbox writers.
- The atomic move grants visibility. Before it, rejection permits diagnostic
  and coordination effects only, with private remnants subject to recovery.
  After it, ingestion can proceed even if recording FETCHED fails. Preserve
  the remote original and reconcile. Directory flush is best effort.
- Trace a renewal backwards from the dataframe transaction through promotion,
  the accepted plan and daemon admission. A parser result, event or fetch
  ledger row alone confers no commit authority. For B-05 isolate other inputs,
  independent expiry and concurrent writers before attributing a change.

[Fetch protocol](../dev/sync.md) · [STRIDE review](THREAT-REGISTER.md#fetch-stride) · [Evidence](verification/smb-fetch-review.md#decision)

## Reassessment

Update the model with changes to parsers, formats, transports, network or
authentication interfaces, durable data and output channels. Revisit SEC-OUT-1
for source markers and free text, SEC-SCA-5 and provenance for library publication
or builder changes. Review changes in host trust, release channels, consumers
and exposure after incidents. Record any uncovered scenario with its owner
and a planned control or [tracked issue](../KNOWN-ISSUES.md).

<a id="queue"></a>
## SD-SMB-02 · current global queue and target isolation

The diagram shows current behavior. The ledger selects one global unfinished head before checking its retry time. In the **target design** under [ADR 0052](../ADR/0052-source-scoped-import-queues.md) events wake a scheduler that checks each source head in the service ledger. Independent deliveries converge at a shared commit stage. Source authority and conflict policy govern updates. Broker ingress is outside this model.

[Profile and revision](requirements/SD-SMB-02.md#scope) · [Scenarios](THREAT-REGISTER.md#queue) · [Risk](RISK-REGISTER.md#queue)

```mermaid
flowchart TD
  O["Operator / B5"] -->|roots, roles, limits| D["Readiness and detection"]
  P["Producer"] --> S[("SMB inbox / B2")]
  L["Local producer"] --> F[("Local inbox / B1")]
  S -->|listing| D
  F -->|listing| D
  D -->|stable candidate| A["Admission and recovery"]
  R["CLI replay / B6"] -->|new occurrence| A
  A <-->|reserve, retry, pin| Q[("Service DB / B6")]
  A <-->|register rank| B[("Dataframe DB / B6")]
  A -->|delivery ID| C["Claim by source"]
  S -->|rename| C
  F -->|local claim| C
  C --> M[("Owned processing area")]
  M -->|copy and check| X[("Private snapshot / B6")]
  T[("Terminal evidence")] -->|retained replay bytes| X
  X -->|reference and digest| A
  C -->|failure| A
  Q -->|earliest unfinished| H["Ordered processing"]
  X -->|pinned input| H
  H <-->|promotion and receipt| B
  H -->|report and disposition| T
  H -->|terminal outcome| Q
  Q --> V["Status and health"]
  V --> O
```

- Producers control names, timing and bytes. Operators bind source IDs to roots and credentials. Verify service access and producer exclusion separately. A notification only prompts detection. An unavailable source before reservation has no place in FIFO.
- A reserved occurrence can acquire an observation rank before owning bytes. The processing object may exist while the ledger still says CLAIMING. A complete local copy can precede SNAPSHOT_PINNED. Reconcile all three stores after interruption. Replay materializes retained local bytes through admission without claiming a producer file. Validation and status cannot authorize promotion.
- Trace a business change back from the dataframe transaction and `import_commit` through the staged plan, contract, pinned snapshot, delivery and source. FIFO selects the import head. The separate observation rank governs precedence against documents. Later snapshots can wait while detection continues. No general outage of document ingestion follows from this queue alone.

- Under the [target replay policy](requirements/SD-SMB-02.md#expired-replay), distinguish operator replay from a new producer confirmation through export and publication. A replay ID alone gives no authority to deliver an expired observation to a security system.

Revisit on changes to source mapping, ownership, retry, order, replay or retention. The diagram shows the current normal path. Early rejection in the card is proposed.

The [joint S2 and S3 assessment](verification/smb-pilot-review.md#residual) separates authority to resume, integrity of the recovered copy and evidence of a committed mutation. Each check answers a different question even for the same delivery ID.

<a id="copy"></a>
## SD-SMB-03 · managed CSV copy

[Profile](requirements/SD-SMB-03.md#scope) · [STRIDE](THREAT-REGISTER.md#copy) · [Queue](#queue)

```mermaid
flowchart TD
  O["Operator B5"] -->|roots, roles, limits| D["Readiness and detection"]
  P["Producer"] --> S[("SMB inbox B2")]
  S -->|poll or hint then listing| D
  D <--> M[("Stability samples")]
  D -->|candidate| A["Admission and recovery"]
  A <-->|delivery, retry, pin| Q[("Service DB B6")]
  S -->|rename by service| R[("Private processing B2")]
  A -->|claim or reconcile| R
  R -->|stat, stream, stat| C["SMB session and copy"]
  C --> W[("snapshot.part B6")]
  L["Local claim or CLI replay"] -->|bounded local copy| W
  W -->|inspect, force, move| X[("snapshot.csv B6")]
  X -->|inspect, size, digest| A
  Q -->|pinned reference| H["Ordered processing"]
  X --> H
  A -->|safe status| O
```

- Current flow. Producers control timing, names and contents. The trusted operator restricts private paths and selects endpoints. Session encryption and denied producer writes reduce interference. Neither establishes the actual stream length. A hint cannot replace polling.
- Different sources can run concurrently. An endpoint lock covers individual pooled calls. Separate processes, local copies and recovery can still share storage. Include retained copies and stalled owners in the capacity model. The proposed reservation is absent from the diagram of current behavior.
- Trace a staged input backwards from the queue through the pinned reference and digest to the private file and claimed object. Existing published bytes may be inspected on restart without running the writer. A digest identifies bytes but cannot prove who supplied them. Reconciliation must bind the delivery and exclude competing writers. The [queue review](verification/smb-import-queue-review.md) follows subsequent commits.

<a id="doc"></a>
## SD-DOC-01 · document intake

```text
CLI extract --source ─────────────────┐
SMB fetch → inbox ← local producer    │
              └→ daemon claim ────────┴→ private snapshot (B1/B6)
                                          ↓ path + limits (B5)
                                      parser JVM → scratch (B6)
                                          ↓ framed text + outcome
                         parent → private spool → policy + sealed plan
                                                         ↓
daemon recovery ← admission + source journals, service DB plan and canonical commit evidence
```

The CLI operator chooses a readable path. Inbox writers supply bytes under the daemon's configured root. Fetch ends at [handoff](requirements/SD-SMB-01.md). Neither names nor headings authenticate a sender. An input owner must finish publishing before intake. Pinning preserves a particular copy and cannot prove the producer's intent.

The worker opens the snapshot by path. IPC checks completeness. Even a complete response contains untrusted text. Separate JVMs share host permissions unless operations restrict them. The host protects the paired binaries, workspace, scratch and ledgers. Revisit for any new worker privileges, remote parser or shared writable root. See [scenarios](THREAT-REGISTER.md#doc).

Each [CLI invocation](verification/document-intake-review.md#residual) has its own identity. Check the plan even after registration closes.

<!-- service-review -->
<a id="doc-02"></a>
## [SD-DOC-02](requirements/SD-DOC-02.md) · Inspect and resume document admissions

B1 B5 B6 · Local operator → picocli ingest status or resume → admission journal → daemon. The OS grants journal access. Only the daemon acts on the file.

A [conditional release](verification/doc-02-review.md#residual) changes scheduling. The daemon still owns disposition. [Loss of journal access](verification/doc-02-review.md#access) can mislead the operator.

[STRIDE](THREAT-REGISTER.md#doc-02) · [CLI and intake owners](verification/doc-02-review.md)

<a id="doc-03"></a>
## [SD-DOC-03](requirements/SD-DOC-03.md) · Inbox ownership and disposition

B1 B6 · Local writer or S1 → shared inbox → private claim → D1 → archive or rejection. Trust ends at publication.

A [durable rejection](verification/doc-03-review.md#disposition) connects parser policy, the service journal, physical disposition and registration. Failure to record the decision can hold later ranks.

[STRIDE](THREAT-REGISTER.md#doc-03) · [Daemon intake, JDBC and operations](verification/doc-03-review.md)

<a id="doc-04"></a>
## [SD-DOC-04](requirements/SD-DOC-04.md) · IOC extraction and attribution

B1 B5 · Writer text from D1 → private refanged text → matches and nearest preceding marker → classified views for D5. Trust only operator rules.

A lexical candidate can survive with unknown host features. Verify [match scope](verification/doc-04-review.md#scope-check) before use. The [source label](verification/doc-04-review.md#local) follows the text into downstream lists. Observation registration separately records the invocation origin.

[STRIDE](THREAT-REGISTER.md#doc-04) · [Domain, processing and adapter owners](verification/doc-04-review.md)

<a id="doc-05"></a>
## [SD-DOC-05](requirements/SD-DOC-05.md) · Plan execution and write eligibility

B1 B5 B6 · CLI or daemon → D4 views and operator plan → registered local destinations → private preparation → policy → P1. Only trusted registries define operations.

The [write checkpoint](verification/doc-05-review.md#policy) controls new rows. [Preview](verification/doc-05-review.md#preview) also reaches P4 and E1 through lifecycle admission before reading the document.

[STRIDE](THREAT-REGISTER.md#doc-05) · [Application, Camel adapter and bootstrap](verification/doc-05-review.md)

<a id="csv-01"></a>
## [SD-CSV-01](requirements/SD-CSV-01.md) · Local CSV ownership and snapshot

B1 B6 · With import enabled, daemon listing → ordered reservation → private claim → C2 snapshot. Producers close files before transfer.

The service must remember a conflict after a restart even if the second name disappears. Apply [S2](requirements/SD-SMB-02.md#requirements) to local admission and isolate delays by source.

[STRIDE](THREAT-REGISTER.md#csv-01) · [Import admission and filesystem adapter](verification/csv-01-review.md)

<a id="csv-02"></a>
## [SD-CSV-02](requirements/SD-CSV-02.md) · CSV recognition and preview

B1 B5 · Operator file via import validate or daemon snapshot C1/S3 → source contract → typed rows. Only staged runtime rows reach C3.

Contract → mapping → CSV reader. Deny unauthorized preservation at configuration. Under `reject`, a prohibited field rejects the whole logical row. `accept-valid` allows the remaining valid rows. `reject-delivery` excludes all business changes but can leave a receipt. Do not silently rewrite an IOC.

Check the submitted file and the owned snapshot independently. A successful preview cannot authorize a later delivery. Compare startup effects on existing stores and projections as well as row counts.

[STRIDE](THREAT-REGISTER.md#csv-02) · [CSV adapter and import application](verification/csv-02-review.md)

<a id="csv-03"></a>
## [SD-CSV-03](requirements/SD-CSV-03.md) · Import authority and canonical commit

B1 B5 B6 · Configured supplier via C2 → sealed stage → due head → active lifecycle matches → P1 transaction → P2 acknowledgement. Trust catalog owners only for approved scopes.

[Renewal authority](verification/csv-03-review.md#residual) affects expiry even when protected fields remain unchanged.

[STRIDE](THREAT-REGISTER.md#csv-03) · [Import application and JDBC storage](verification/csv-03-review.md)

<a id="csv-04"></a>
## [SD-CSV-04](requirements/SD-CSV-04.md) · Import status and operator replay

B1 B2 B5 B6 · Local operator → aggregate service ledger status or new linked occurrence → retained terminal evidence → C2 and C3. Assume host-controlled CLI access.

The host controls status and replay privileges. Check the retained unit before registration. An operator request identifies an action. The proposed rule reserves renewal to eligible supplier evidence. Current replay can [renew](verification/csv-04-review.md#replay) or [reactivate](verification/csv-04-review.md#expiry) an IOC.

[STRIDE](THREAT-REGISTER.md#csv-04) · [CLI, import and operations](verification/csv-04-review.md)

<a id="state-01"></a>
## [SD-STATE-01](requirements/SD-STATE-01.md) · Canonical writes

B1 B5 B6 · CLI extract or daemon → document commits per artifact. Daemon import including admitted replay → cross-artifact transaction. Both reach SQLite and E1/E2. CLI validate and status cannot promote. Separate [statement inputs](verification/state-01-review.md#g07) from [access to copies](verification/state-03-review.md#g07).

After a storage error, check the receipt and transaction state separately. The next writer must use a known clean connection and recover only outstanding work.

[STRIDE](THREAT-REGISTER.md#state-01) · [Storage and processing](verification/state-01-review.md)

<a id="state-02"></a>
## [SD-STATE-02](requirements/SD-STATE-02.md) · Recovering durable admissions

B1 B2 B6 · Daemon restart → file or JDBC document journals and service DB plan, or service DB import ledger → dataframe registration and commit evidence → source disposition. Check the [recovery set](verification/state-02-review.md#g01) as a unit.

[Registration completion](verification/state-02-review.md#residual) crosses both stores after the canonical transaction.

[STRIDE](THREAT-REGISTER.md#state-02) · [Application and JDBC](verification/state-02-review.md)

<a id="state-03"></a>
## [SD-STATE-03](requirements/SD-STATE-03.md) · Database upgrade and restore

B5 B6 · Operator selects local DB paths → startup opens SQLite → migration and artifact reconciliation → runtime writers. Assume exclusive upgrade access.

Runtime → temporary or durable copy → restore or disposal. Assume trusted host administration. Isolate suspect copies, retain required evidence and block restore until independently reconciled. [G04](verification/state-03-review.md#g04) also checks the expected recovery point across files.

A recovery point spans both files, uncheckpointed commits, held slices and effective destinations. A committed migration step can survive a later failure.

[STRIDE](THREAT-REGISTER.md#state-03) · [Storage and operations](verification/state-03-review.md)

<a id="state-04"></a>
## [SD-STATE-04](requirements/SD-STATE-04.md) · Validity and time admission

B5 B6 · Host clock or approved evidence → UTC admission → SQLite deadlines → active readers and export. Assume protected evidence and policy.

Apply the [UTC interval](verification/state-04-review.md#residual) on reads and expiry.

[STRIDE](THREAT-REGISTER.md#state-04) · [Lifecycle and host operations](verification/state-04-review.md)

<a id="state-05"></a>
## [SD-STATE-05](requirements/SD-STATE-05.md) · Evidence retention and cleanup

B1 B2 B6 · Daemon timers → terminal registrations, history, receipts and completed slices → deletion under application authority. Assume private roots.

A registered replay may still depend on the terminal archive. Field origins may protect a whole cleanup batch.

[STRIDE](THREAT-REGISTER.md#state-05) · [Maintenance and storage](verification/state-05-review.md)

<a id="state-06"></a>
## [SD-STATE-06](requirements/SD-STATE-06.md) · Control events and reconciliation

B1 B2 B5 · Daemon signals from ingestion, lifecycle and SMB → Spring listeners and timers → authorised application work. Events only prompt checks.

A full queue can reject a hint. An active listing can finish after the coordinator closes.

[STRIDE](THREAT-REGISTER.md#state-06) · [Bootstrap and application](verification/state-06-review.md)

<a id="out-01"></a>
## [SD-OUT-01](requirements/SD-OUT-01.md) · Mutable CSV projection

B1 B6 · Accepted documents, import or expiry → canonical stream → private temporary CSV → local machine reader. Assume exclusive output ownership.

The installed file can lead the acknowledged generation. The reader must preserve the format’s missing-value semantics.

[STRIDE](THREAT-REGISTER.md#out-01) · [CSV adapter and storage](verification/out-01-review.md)

<a id="out-02"></a>
## [SD-OUT-02](requirements/SD-OUT-02.md) · Immutable export and identity

B5 B6 · CLI export or daemon → configured profile → canonical snapshot → staging → final slice for E3. Assume exclusive control of export root.

Recheck [time authority before visibility](verification/out-02-review.md#residual).

[STRIDE](THREAT-REGISTER.md#out-02) · [Export, JDBC and CSV](verification/out-02-review.md)

<a id="out-03"></a>
## [SD-OUT-03](requirements/SD-OUT-03.md) · SMB publication and receiver trust

B2 B5 B6 · CLI sync publish or all, daemon polling or event → E2 catalog → ledger pair → O3 share → consumer. Require exclusive target namespace.

**Proposed receiver contract.** E2 slice → E3 marker → receiver history. Reject untrusted or regressive output. Retain prior use only inside its approved validity window, then suspend and alert. Compare with the [independent history](verification/out-03-review.md#g05) even if the CSV is unchanged.

**Proposed retry condition.** Compare the current destination with the durable pair before retry and retention. The receiver makes a separate decision to adopt the data.

[STRIDE](THREAT-REGISTER.md#out-03) · [Publication, transport and receiver](verification/out-03-review.md)

<a id="out-04"></a>
## [SD-OUT-04](requirements/SD-OUT-04.md) · IOC eligibility by purpose

B1 B2 B5 B6 · Authorized document (D4/D5) or managed import (C2/C3) → canonical record and provenance (P1/P4) → projection or slice (E1/E2) → local or SMB receiver (E3) → enrichment or automatic blocking.

Assume trustworthy channel configuration. A writer can still be mistaken. Permission to receive a host need not include [the full URL](verification/out-04-review.md#fields). Check eligibility at the point of use and on every correction. External enforcement remains outside current runtime authority.

[STRIDE](THREAT-REGISTER.md#out-04) · [Data owner and receiving integration](verification/out-04-review.md)

<a id="ops-01"></a>
## [SD-OPS-01](requirements/SD-OPS-01.md) · Effective configuration

B5 B6 · Trusted operators → Boot ConfigData and overrides → typed settings for CLI and daemon. Restrict imports like the primary file.

Compare [checker and startup search paths](verification/ops-01-review.md#residual).

[STRIDE](THREAT-REGISTER.md#ops-01) · [Bootstrap and operators](verification/ops-01-review.md)

<a id="ops-02"></a>
## [SD-OPS-02](requirements/SD-OPS-02.md) · Configuration activation

B5 B6 · Root operator → ioc-config check/apply → staged YAML → service user validation → live file and daemon. Imports and environment must remain stable.

Staging changes the filename used to resolve profile inputs. Restoring the previous file is a separate operation with its own failure window.

[STRIDE](THREAT-REGISTER.md#ops-02) · [Installation maintainer and operations](verification/ops-02-review.md)

<a id="ops-03"></a>
## [SD-OPS-03](requirements/SD-OPS-03.md) · Shared SMB policy

B2 B5 B6 · CLI and daemon → configured SMBJ endpoint → share or separate CHANGE_NOTIFY session. Operators control host resolution, firewall, account and ACLs.

**Target peer and recovery policy.** Resolver → network policy → peer → share. If peer identity is uncertain, suspend affected I/O and notify operations. Restore only after revalidation. Polling still requires a trusted data session. Verify [revocation](verification/ops-03-review.md#g05) on active sessions. Account for [shared session waits](verification/smb-pilot-review.md#g06).

Verify [route permissions independently of encryption](verification/ops-03-review.md#residual).

[STRIDE](THREAT-REGISTER.md#ops-03) · [Transport and operations](verification/ops-03-review.md)

<a id="ops-04"></a>
## [SD-OPS-04](requirements/SD-OPS-04.md) · Operational health signals

B5 B6 · Local observers → daemon Actuator → health consumers or CLI. Trust host users and the selected endpoint. CLI URL overrides host and port.

When managed import is active the aggregate depends on its ledger. Configuration activation uses the health CLI. [Installation and release activation](verification/ops-04-review.md#callers) check selected components. A reachable component can survive loss of the aggregate signal. [Evidence](verification/ops-04-review.md#aggregate)

Probe the intended unit after restart. A nested status can disagree with the overall result. Bound response consumption even when the listener is local.

[STRIDE](THREAT-REGISTER.md#ops-04) · [Bootstrap and operations](verification/ops-04-review.md)

<a id="ops-05"></a>
## [SD-OPS-05](requirements/SD-OPS-05.md) · Diagnostic disclosure

B1 B2 B5 B6 · Document, configuration or SMB failure → producer → sink → CLI or daemon logs. Operators also retain rejection reports separately.

**Proposed audit boundary.** Operator → CLI or service → audit store. If intent cannot be retained, refuse new privileged changes. Reconcile already committed work by receipt without replaying it to repair logging. [G08](verification/ops-05-review.md#g08) distinguishes single-output loss and missing audit evidence.

The health CLI also renders the selected URL directly. A captured terminal session becomes another copy outside logging filters. [Evidence](verification/ops-05-review.md#outputs)

[STRIDE](THREAT-REGISTER.md#ops-05) · [Observability, event producers and operations](verification/ops-05-review.md)

<a id="ops-06"></a>
## [SD-OPS-06](requirements/SD-OPS-06.md) · Installed execution boundary

B3 B5 B6 · Privileged installer → release pair and JDK → systemd service and parser. Trust verified distribution and controlled host identities.

Verify [the Java runtime separately from the parser receipt](verification/ops-06-review.md#residual).

[STRIDE](THREAT-REGISTER.md#ops-06) · [Packaging and host operations](verification/ops-06-review.md)

<a id="ops-07"></a>
## [SD-OPS-07](requirements/SD-OPS-07.md) · Upgrade, recovery and removal

B5 B6 · Root operator → deployment scripts → unit, binary, configuration and databases. Operator serializes all maintenance and excludes other writers.

The [standalone installer](verification/ops-07-review.md#installer-recovery) may attempt restart despite restoration errors. The deletion scope includes local rollback sets. The agreed requirement calls for an independent restorable copy. [Purge](verification/ops-07-review.md) checks neither that copy nor successful shutdown.

A restored file can differ from the unit loaded by the service manager. Compare both before restart. The external recovery set must also preserve work that survived in a WAL and the destination of pending deliveries.

[STRIDE](THREAT-REGISTER.md#ops-07) · [Release maintainer and operations](verification/ops-07-review.md)

<a id="lib-01"></a>
## [SD-LIB-01](requirements/SD-LIB-01.md) · Keyed execution and event callbacks

B3 B6 · Library clients → caller-owned keys and pool → callback. Service events → Spring listeners → P6. Code in one JVM shares authority.

Admission, dispatch and delivery have distinct outcomes. P6 reconciles incomplete work from slices and the ledger. [Local checks](verification/lib-01-review.md#admission)

[STRIDE](THREAT-REGISTER.md#lib-01) · [Concurrency, events and Spring adapter maintainers](verification/lib-01-review.md)

<a id="lib-02"></a>
## [SD-LIB-02](requirements/SD-LIB-02.md) · Diagnostic and logging contracts

B3 B6 · Caller details → diagnostic batch → policy. Caller fields → SLF4J and thread context → O5 readers. Clients select values and provider.

The caller owns OPERATION volume, callback failure policy and exception content. Context restoration covers touched keys on the owning thread. [Local checks](verification/lib-02-review.md#counts)

[STRIDE](THREAT-REGISTER.md#lib-02) · [Diagnostics and logging library owners](verification/lib-02-review.md)

<a id="lib-03"></a>
## [SD-LIB-03](requirements/SD-LIB-03.md) · Configuration inspection API

B3 B6 · Consumer record and Spring property sources → declarations and coverage → caller policy O1. Source implementations run in the caller JVM.

The caller combines two observations. Inspection enumerates names and gaps. Binding resolves effective values and replaces lists across sources. A dynamic key can cross into diagnostics even when no value is read.

[STRIDE](THREAT-REGISTER.md#lib-03) · [Config library and caller](verification/lib-03-review.md)

<a id="lib-04"></a>
## [SD-LIB-04](requirements/SD-LIB-04.md) · Time evidence and recovery API

B3 B6 · Host evidence, elapsed clock and checkpoint → TrustedTime estimate → strict clock or caller observation → P4. Consumer authenticates the provider.

Separate [evidence acceptance from current authority](verification/lib-04-review.md#residual).

[STRIDE](THREAT-REGISTER.md#lib-04) · [Trusted Time maintainers and consumer](verification/lib-04-review.md)

<a id="build-01"></a>
## [SD-BUILD-01](requirements/SD-BUILD-01.md) · Build inputs and executable dependencies

B3 B4 · Contributors and repositories → Maven wrapper and plugins → reactor, TCK and test fixtures → paired archives and reports. Trust includes the build JDK and cache.

The [installed distribution](verification/build-01-review.md#residual) and local plugins can execute before downstream artifact verification. Include the cache writer in the trust boundary.

[STRIDE](THREAT-REGISTER.md#build-01) · [Build maintainers](verification/build-01-review.md)

<a id="build-02"></a>
## [SD-BUILD-02](requirements/SD-BUILD-02.md) · CI authority and report handoff

B3 B4 · PR or push → checkout and jobs → reports → branch decision. Scheduled or manual test pilots have separate runs. Treat contributor code as untrusted.

A [check result](verification/build-02-review.md#residual) names a revision. The checkout can select a merge commit. Verify the relationship and the job authority before relying on the result.

[STRIDE](THREAT-REGISTER.md#build-02) · [Repository and CI owners](verification/build-02-review.md)

<a id="build-03"></a>
## [SD-BUILD-03](requirements/SD-BUILD-03.md) · Dependency assessment

B3 B4 · Dependabot and reviewed updates → Maven graph. Scheduled or manual workflow → NVD refresh → reactor and standalone consumer assessment → release review.

The workflow selects a branch. Its checked-out script controls refresh and scan scope. A successful schedule may skip scanning. Reviewers need the job result, both revisions, feed timestamps and the actual inventories.

[STRIDE](THREAT-REGISTER.md#build-03) · [CI and security maintainers](verification/build-03-review.md)

<a id="build-04"></a>
## [SD-BUILD-04](requirements/SD-BUILD-04.md) · Application release identity

B3 B4 B6 · Tag push or manual dispatch → validated source → archive and digest → privileged draft → release owner and installer O6. Trust includes repository tag controls.

[Repair](verification/build-04-review.md#g09) changes notes, archive and checksum in separate operations. Reread all three after failure before promotion.

Build evidence → distribution → operator cache. Preserve contested bytes and identity. Block reuse and same-version replacement pending disposition. Evaluate installed copies separately.

The [second checkout](verification/build-04-review.md#residual) resolves the tag again under write authority. Bind the approved source and notes to the archive across jobs.

[STRIDE](THREAT-REGISTER.md#build-04) · [Release owner](verification/build-04-review.md)

<a id="build-05"></a>
## [SD-BUILD-05](requirements/SD-BUILD-05.md) · Library publication and recovery

B3 B4 B6 · Manual component and tag → admission → bundle → protected signing and repository operations → consumer qualification L1–L4.

The [recovery workflow](verification/build-05-review.md#residual) and the signed component can have different revisions. Account for the authority of each and preserve the original file set.

[STRIDE](THREAT-REGISTER.md#build-05) · [Library release owners](verification/build-05-review.md)
