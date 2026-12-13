# Threat model

[Coverage review and changes G01–G09](verification/coverage-review.md) · 2026-12-13 · proposals and verification limits.

[Русская версия](ru/THREAT-MODEL.md)

This initial baseline describes supported flows and trust assumptions.
It provides a starting point for [change reviews](../conventions/security-engineering-convention.md#workflow).
Follow the [objectives](SECURITY-OBJECTIVES.md), [threats](THREAT-REGISTER.md)
and [risk decisions](RISK-REGISTER.md) for individual scenarios. Control
states belong to [Security Engineering](../SECURITY-ENGINEERING.md).

## Context and flows

```text
 [untrusted document] ── B1 ──┐
                              │
 [remote SMB source] ── B2 ───┤
                              ▼
                      [IOC runtime process]
                       │       │       │
                       │       │       └──▶ [logs / diagnostics]
                       │       └───────────▶ [SQLite truth + ledgers]
                       └───────────────────▶ [CSV/export + manifest]
                                                    │
                                                    └── B6 ──▶ [SMB/downstream consumer]

 [Maven repositories] ── B3 ──┐
                               ├──▶ [CI build] ──▶ [release jar + checksum]
 [GitHub/workflows] ──── B4 ───┘                         │
                                                         └── B6 ──▶ [operator host]

 [operator config + secrets] ───────── B5 ─────────────▶ [IOC runtime process]
```

## Trust assumptions

- Maintainers, operators and host administrators are privileged and fallible. Application controls assume a trusted host and administrative accounts.
- The supported deployment uses a single-tenant Linux host, dedicated service identity and host-owned settings. Deny other local users write access to runtime, configuration and release directories.
- Documents, remote metadata and bytes, Maven artifacts and action code still require checks inside the boundary. Individual input files carry no sender signature.
- Machine consumers depend on CSV values. Review spreadsheet use separately. Release identity and export integrity have separate owners.
- The actuator is local. Public APIs, an authentication boundary and multi-tenancy require new design review.

<a id="consumer-use"></a>
### How security systems use the lists at B6

On 2026-12-13 the project owner confirmed two intended uses. Stale entries
can distort enrichment in other security systems or cause automatic blocking
of legitimate activity. See [RISK-SMB-02](RISK-REGISTER.md#smb-fetch).

**Current service.** [Canonical expiry](../dev/canonical-record-lifecycle.md)
changes active membership. The mutable CSV reflects that change
after refresh. Expiry alone does not trigger a new [immutable export](../dev/artifact-export.md).
SMB delivery does not confirm that a target applied or withdrew a rule.

**Future service agent.** The owner plans for the agent to manage rule delivery,
monitor application and actual operation, and ensure timely withdrawal. The
mechanism depends on each target system. Review the agent's authority, feedback
and withdrawal behavior when designing each integration. The agent provides
no assurance for the current service.

<a id="smb-fetch"></a>
## Boundary coverage

Use [STRIDE](https://cheatsheetseries.owasp.org/cheatsheets/Threat_Modeling_Cheat_Sheet.html)
as prompts for spoofing, tampering, repudiation, disclosure, denial of service
and privilege elevation. The table indexes recorded scenarios. A dash means
there is no separate entry in the current scope. Read the [register](THREAT-REGISTER.md)
for preconditions and gaps.

| Boundary | S | T | R | I | D | E |
|---|---:|---:|---:|---:|---:|---:|
| [B1 · Documents and IOC](THREAT-REGISTER.md#b1) | ✓ | ✓ | — | ✓ | ✓ | ✓ |
| [B2 · Remote SMB storage](THREAT-REGISTER.md#b2) | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| [B3 · Dependencies and build tooling](THREAT-REGISTER.md#b3) | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| [B4 · GitHub Actions](THREAT-REGISTER.md#b4) | — | ✓ | — | ✓ | ✓ | ✓ |
| [B5 · Operator configuration](THREAT-REGISTER.md#b5) | — | ✓ | — | ✓ | — | ✓ |
| [B6 · Release delivery, hosts and output consumers](THREAT-REGISTER.md#b6) | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |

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

The diagram shows current behavior. Under [ADR 0052](../ADR/0052-source-scoped-import-queues.md) events wake a scheduler that checks each source head in the service ledger. Independent deliveries converge at a shared commit stage. Source authority and conflict policy govern updates. Broker ingress is outside this model.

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

Revisit on changes to source mapping, ownership, retry, order, replay or retention. The diagram shows the current normal path. Early rejection in the card is proposed.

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

<a id="state-01"></a>
## [SD-STATE-01](requirements/SD-STATE-01.md) · Canonical writes

B1 B5 B6 · CLI extract or daemon → document commits per artifact. Daemon import including admitted replay → cross-artifact transaction. Both reach SQLite and E1/E2. CLI validate and status cannot promote.

[STRIDE](THREAT-REGISTER.md#state-01) · [Storage and processing](verification/state-01-review.md)

<a id="state-02"></a>
## [SD-STATE-02](requirements/SD-STATE-02.md) · Recovering durable admissions

B1 B2 B6 · Daemon restart → service DB claim → dataframe registration and commit proof → finish source handling. Both databases must belong to the same installation.

[STRIDE](THREAT-REGISTER.md#state-02) · [Application and JDBC](verification/state-02-review.md)

<a id="state-03"></a>
## [SD-STATE-03](requirements/SD-STATE-03.md) · Database upgrade and restore

B5 B6 · Operator selects local DB paths → startup opens SQLite → migration and artifact reconciliation → runtime writers. Assume exclusive upgrade access.

Runtime → temporary or durable copy → restore or disposal. Assume trusted host administration. Isolate suspect copies, retain required evidence and block restore until independently reconciled.

[STRIDE](THREAT-REGISTER.md#state-03) · [Storage and operations](verification/state-03-review.md)

<a id="state-04"></a>
## [SD-STATE-04](requirements/SD-STATE-04.md) · Validity and time admission

B5 B6 · Host clock or approved evidence → UTC admission → SQLite deadlines → active readers and export. Assume protected evidence and policy.

[STRIDE](THREAT-REGISTER.md#state-04) · [Lifecycle and host operations](verification/state-04-review.md)

<a id="state-05"></a>
## [SD-STATE-05](requirements/SD-STATE-05.md) · Evidence retention and cleanup

B1 B2 B6 · Daemon timers → terminal registrations, history, receipts and completed slices → deletion under application authority. Assume private roots.

[STRIDE](THREAT-REGISTER.md#state-05) · [Maintenance and storage](verification/state-05-review.md)

<a id="state-06"></a>
## [SD-STATE-06](requirements/SD-STATE-06.md) · Control events and reconciliation

B1 B2 B5 · Daemon signals from ingestion, lifecycle and SMB → Spring listeners and timers → authorised application work. Events only prompt checks.

[STRIDE](THREAT-REGISTER.md#state-06) · [Bootstrap and application](verification/state-06-review.md)
