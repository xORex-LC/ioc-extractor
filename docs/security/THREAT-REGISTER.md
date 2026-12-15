# Threat register

[Русская версия](ru/THREAT-REGISTER.md) · [Model](THREAT-MODEL.md) · [Risks](RISK-REGISTER.md)

The initial scenarios are grouped by boundary. Detailed scenarios have
stable identifiers. Refer to [Security Engineering](../SECURITY-ENGINEERING.md)
for section numbers and control states. These records describe scope and
assumptions. They cannot establish effectiveness on a specific deployment.

<a id="b1"></a>
## B1 · Documents and IOC

| STRIDE | Scenario | Control and remaining exposure |
|---|---|---|
| D | Regex input triggers costly backtracking | SEC-INP-1 defaults to RE2/J with compatible patterns. Explicit JDK mode changes this assumption. |
| D | Large, nested or compressed inputs exhaust parsing resources | SEC-INP-2 covers admission, isolated worker limits and typed rejection. SEC-OPS-1 bounds the service. [SRC-2](../KNOWN-ISSUES.md#src-2) covers a finite profile. |
| T/D | Corrupt input causes a partial durable write | SEC-DATA-1 separates preparation, policy checks and commit. Parser failures produce controlled diagnostics. |
| T/D/E | Managed CSV exceeds size or source authority, or matches ambiguous schemas | SEC-INP-4 covers recognition, fields, rows, formulas and source authority. Check [local](verification/csv-01-review.md) and [SMB](verification/smb-import-copy-review.md) copy limits separately. SEC-DATA-2 guards atomic promotion. Inbox permissions matter without sender signatures. |
| T/I | IOC values or metadata change SQL structure | SEC-INP-3 binds values, validates and quotes identifiers, and restricts health statements. Regression tests and SpotBugs baseline review cover known boundaries. |
| I | Documents or credentials reach logs | SEC-LOG-1 masks registered fields at INFO and above. Paths, DEBUG/TRACE and free-form exception chains require [producer review](../dev/observability.md#disclosure-and-redaction). |
| T | Marker changes introduce spreadsheet formulas | SEC-OUT-1 relies on shipped marker prefixes and constrained columns. OUT-2 tracks arbitrary text. Preserve machine semantics when considering [spreadsheet handling](https://owasp.org/www-community/attacks/CSV_Injection). |
| S | A document supplies a false source heading | The nearest marker describes provenance. Never use it to authorize an action. |

<a id="b2"></a>
## B2 · Remote SMB storage

[Objectives](SECURITY-OBJECTIVES.md) · [Fetch review](verification/smb-fetch-review.md) · [Requirement](requirements/SD-SMB-01.md#requirements)

| Objective | Fetch scenario |
|---|---|
| OBJ-SMB-01 | THR-SMB-01 (D) · A producer can supply changing lengths or the connection can stall. Repeated attempts may occupy the transfer slot or exhaust local storage. |
| OBJ-SMB-02 | THR-SMB-02 (T) · If incomplete bytes become visible during a failed handoff, the daemon may admit them and renew an IOC from a rejected document. |
| OBJ-SMB-02, OBJ-SMB-04 | THR-SMB-03 (T/D) · Another authorized writer competes for the final name. Loss of an independent input is possible under [OPS-12](../KNOWN-ISSUES.md#ops-12). |
| OBJ-SMB-03 | THR-SMB-04 (R/T) · A crash after publication leaves delivery uncertain. A later observation may repeat business processing. |
| OBJ-SMB-04 | THR-SMB-05 (S/T) · A trusted share may carry a document of uncertain origin. Its size and source marker cannot establish authorship. |
| OBJ-SMB-04 | THR-SMB-06 (I/E) · Excessive service or reader permissions expose credentials, paths or private content beyond the intended role. |
| OBJ-SMB-01, OBJ-SMB-03 | THR-SMB-07 (T/D) · An authorized producer replaces a settled document under the same listing identity. Discovery can omit the replacement, leaving consumers without a correction. |

| STRIDE | Scenario | Control and remaining exposure |
|---|---|---|
| T | A remote listing supplies paths outside the inbox | Safe leaf extraction and normalized containment checks reject dot, parent and trailing separator names. Fuzz coverage remains open under SEC-VER-3. |
| I | SMB credentials leak via logs or health | SEC-OPS-3 and SEC-LOG-1 restrict settings and error context. Paths, endpoint IDs and library logs have [separate limits](../dev/observability.md#disclosure-and-redaction). |
| E | An account has excessive share permissions | SEC-OPS-3 depends on operator grants and review. |
| D | Server errors trigger repeated work or unavailability | Document transfers share a retry budget per operation. Managed import can reschedule a delayed head repeatedly. Keyed execution and SEC-OPS-1 do not bound total delay. See [queue recovery](verification/smb-import-queue-review.md). |
| T | Untrusted network or share changes fetched bytes | SEC-DATA-4 requires encrypted SMB3 sessions by default before share access. Weaker modes increase network trust. B1 still applies and files lack producer signatures. |
| T/R | An import changes after listing or disconnects during claim | SEC-DATA-2 compares evidence around private rename and read, restricts write sharing and pins a flushed, hashed snapshot. Recovery attempts to adopt orphans. [Conflicting ownership](verification/smb-import-queue-review.md#finding-13) remains unresolved. Verify server semantics under OPS-8. |
| T/I/E | Another principal enters a private import namespace | SEC-DATA-3 requires a provisioned namespace, distinct identities and a service capability check. Only the operator can verify producer denial for the target under OPS-8. |
| I/D/R | Terminal copies outlive cleanup authority | SEC-DATA-3 removes the exact remote file first, accepts absence, stops on contradiction and removes the ledger last. Replay has separate remote disposition. [Parent evidence](verification/state-05-review.md#replay) can disappear before local replay pinning. OPS-9 is closed within scope. OPS-8 covers targets. |

<a id="b3"></a>
## B3 · Dependencies and build tooling

| STRIDE | Scenario | Control and remaining exposure |
|---|---|---|
| T | Direct or transitive dependency carries a known vulnerability | SEC-SCA-1 through SEC-SCA-4 cover version management, Enforcer, Dependabot and scheduled and candidate scans. Check activation and report freshness. |
| S/T | A Maven artifact or plugin changes under the expected coordinates | Version pins and transport checksums lack independent provenance. SEC-SCA-5 is planned. |
| T | A mutable Action reference changes | SEC-CI-3 pins full commit IDs. Tool checks reject tag references. Dependabot proposes updates. |
| D/E | Third-party build code consumes resources or uses runner authority | Pins, read-only permissions and isolated runners limit exposure. Maven digest assurance remains pending under SEC-SCA-5. |
| T/R | Overbroad suppression hides a finding | SEC-SCA-4 uses narrow selectors and fails on unused suppression rules. |
| R | Finding disposition lacks evidence | Retain run URL, report and applicability rationale under security policy section 11. Manual review remains necessary. |

<a id="b4"></a>
## B4 · GitHub Actions

| STRIDE | Scenario | Control and remaining exposure |
|---|---|---|
| E | A workflow token has excessive authority | SEC-CI-3 defaults to read access and scopes release writes to the publishing job. |
| I | Workflow output exposes credentials | SEC-CI-2 limits the NVD key to the required step and protected environment. |
| T | A privileged workflow executes untrusted checkout code | Security policy section 9 requires review of privileged triggers. Release checkout disables persisted credentials. |
| T | A rerun replaces published bytes | Build once, compare bytes and promote the selected digest. |
| D | Scheduled scanning stops without notice | A candidate scan remains required. Project monitoring of missed scheduled runs remains a gap. |

<a id="b5"></a>
## B5 · Operator configuration

| STRIDE | Scenario | Control and remaining exposure |
|---|---|---|
| T/E | Invalid or obsolete settings permit unintended execution | SEC-CFG-1 checks declared IOC keys and binding. [Activation](verification/ops-02-review.md) can select a different effective configuration. |
| I | Credentials enter versioned defaults | Use host or environment secrets. SEC-CI-5 scanning and push protection cover supported patterns only. |
| I | Startup diagnostics expose inputs or secrets | SEC-LOG-1 restricts [failure reports](../dev/configuration-failure-reports.md) to controlled categories and schema paths. Unknown names, filenames and framework logs have different limits. |
| E | The daemon runs as root | SEC-OPS-1 uses a dedicated user, NoNewPrivileges and service sandboxing. |
| E | Actuator becomes public | SEC-OPS-2 restricts health and info to loopback without shutdown. Public access reopens SEC-VER-2. |

<a id="b6"></a>
## B6 · Release delivery, hosts and output consumers

| STRIDE | Scenario | Control and remaining exposure |
|---|---|---|
| S/T | A release or checksum comes from the wrong source | Compare tag, commit, embedded identity and SHA-256 against trusted expected bytes. Signature and provenance remain separate work. |
| R | A deployment cannot be traced to its build | Retain version, build identity, deployment ID and checksum evidence. Operator verification remains manual. |
| T/I/E | Local users can alter files or read secrets | Dedicated identity, protected settings, least privilege and sandboxing. Operators own host security and backups. |
| D | Runtime data fills the disk | Retention, bounded diagnostics and service limits require operator quotas and monitoring. |
| T/E | A spreadsheet evaluates machine CSV as a formula | Structural quoting and SEC-OUT-1 defaults do not cover arbitrary downstream text. See OUT-2. |

<a id="fetch-stride"></a>
## SD-SMB-01 · STRIDE review by decision point

Use the [flow diagram](THREAT-MODEL.md#fetch-flow) and [risk register](RISK-REGISTER.md#smb-fetch).
The numbered entries refine B2 for document intake. The following checks apply
to the configured service identity and to each supported entry point.

| Boundary or store | STRIDE and scenario | Control and validation |
|---|---|---|
| Operator → bootstrap and share | S/E/I · 05, 06 | SEC-CFG-1, SEC-DATA-4, SEC-OPS-3. Operator verifies destination, role grants and network scope. Transport owner verifies effective encryption before share access. |
| Producer → listing and selection | S/T/D · 01, 05 | Require closed-file handoff, safe leaf and bounded listing. Check filters, unchanged metadata and dry run. A notification grants no authority. |
| Transfer → lease and private file | D/T · 01, 02 | Count actual bytes and elapsed time across attempts. Compare capacity on both volume layouts. Reject mismatches before visibility. |
| Staging → inbox | T/E/D · 02, 03, 06 | Restrict directory writers. Verify atomic publication and ownership independently. Existing-name refusal alone leaves OPS-12 open. |
| Ledger → recovery and daemon | R/T · 04, 02 | SEC-DATA-1. Compare scoped fetch identity, run state and canonical receipts across restart. Keep competing legitimate observations distinguishable. |
| Listing → ledger | T/D · 07 | Compare a replacement under a settled key with a distinct eligible delivery across restart. Check the producer’s naming policy and correction records. |
| Service → logs and health | I/R · 06, 04 | SEC-LOG-1. Inspect controlled failure categories and allowed path visibility with synthetic data. Operator restricts log readers and retention. |

<a id="queue"></a>
## SD-SMB-02 · STRIDE by decision point

[DFD](THREAT-MODEL.md#queue) · [SD-SMB-02](requirements/SD-SMB-02.md#requirements) · [RISK](RISK-REGISTER.md#queue)

| Objective and scenario | Boundary, actor and consequence | Control to verify |
|---|---|---|
| OBJ-SMB-05 · THR-SMB-08 (D) | Producer → admission. A stable out-of-policy object repeatedly fails before pinning. Other sources wait behind it. | Classify permanent failures, avoid registering the unchanged object again and bound time to escalation. |
| OBJ-SMB-06 · THR-SMB-09 (S/T/E) | Inbox → processing. A producer reuses a name during recovery or retains private write rights. An unrelated object might be accepted or removed. | Probe capabilities, verify ACLs separately, reconcile candidate and claimed evidence before adoption. A clean follow-up check cannot clear a prior ownership conflict. |
| OBJ-SMB-07 · THR-SMB-10 (T/D) | Concurrent sources submit conflicting updates. A future timestamp can suppress later updates. Completion order may change the result or a worker may skip a deferred predecessor. Operator replay may extend validity or return expired IOCs to downstream systems without fresh confirmation. | Choose the minimum per source. Test merge precedence in both completion orders. Validate supplier time, preserve the selected time and verify the deadline. |
| OBJ-SMB-06/07 · THR-SMB-11 (R/T) | Snapshot → databases. A worker restarts after a partial durable effect. A second worker may attribute old bytes to a new delivery or apply a commit twice. | Verify pin, report, disposition and commit receipt independently. Separate operator replay from recovery. |
| OBJ-SMB-05/06 · THR-SMB-12 (I/R/D) | Service → operator. Missing status masks a stalled head. Excess diagnostic detail can disclose paths or input to readers. | Test both retry deadline states, restrict readers and retain safe correlation through restart. |
| OBJ-SMB-05/06 · THR-SMB-13 (E/T/D) | Replay and retention → admission. An operator requests replay of an early rejection lacking retained bytes, or cleanup races materialization. A fresh unresolved occurrence can block FIFO or lose evidence. A count limit can select unexpired evidence for removal. | Check replay eligibility, pin retained bytes against cleanup and reconcile only the exact owned object. |
| OBJ-SMB-05, OBJ-SMB-07 · THR-SMB-20 (S/T/D) | A delayed, duplicate or misrouted event prompts the wrong worker. Lost events can delay a ready source. A sustained stream from a higher-priority source can also crowd out other ready sources. | Recheck source, version and durable head. Reconcile independently of events and recover by receipt. Verify progress under contention. |

<a id="copy"></a>
## SD-SMB-03 · STRIDE

[DFD](THREAT-MODEL.md#copy) · [SD-SMB-03](requirements/SD-SMB-03.md#requirements) · [RISK](RISK-REGISTER.md#copy)

| Scenario | Actor, precondition and effect | Control to verify |
|---|---|---|
| THR-SMB-14 (D) | Producer backlog or long names inflate the listing before filtering, delaying detection or exhausting heap. | Bound enumeration and retained observations. Discard incomplete scans. |
| THR-SMB-15 (T/D) | Concurrent source workers change shared samples during reconciliation. Detection may fail or use inconsistent stability history. | Isolate mutable state and replace a complete sample set per source. |
| THR-SMB-16 (T/D) | Inconsistent server metadata or a changing object lets the stream exceed the expected length before final validation. Temporary space is at risk. | Check remaining bytes before writing and verify final evidence. |
| THR-SMB-17 (D) | Slow or stalled service holds a worker and possibly an endpoint shared with fetch or publish. | Measure waiting, progress, cancellation and reuse independently. |
| THR-SMB-18 (D/R) | Multiple producers, replay and abandoned partials consume a shared volume even with valid individual sizes. Untracked cleanup failures hide usage. | Account per volume across owners, reconcile after restart and report pressure. |
| THR-SMB-19 (S/T/I/E) | A competing writer or excess local privileges expose partial data or substitute bytes during adoption. Processing could use the wrong delivery. | Separate service and producer rights, verify identity before pinning and restrict diagnostics. Verify who could write the published file before adoption. |

<a id="doc"></a>
## B1, B5, B6 · [Document intake](THREAT-MODEL.md#doc)

| Scenario | Preconditions and consequence | Treatment |
|---|---|---|
| THR-DOC-01 · S/T | A producer replaces a named file between observation and recovery. Another document could inherit the run. | RISK-DOC-01 · bind the snapshot to the run and verify reuse. |
| THR-DOC-02 · D | A costly document or stalled worker occupies shared slots and disk across attempts. Other intake stops. | RISK-DOC-02 · admission, deadlines, cleanup and durable retry accounting. |
| THR-DOC-03 · I/E | An overprivileged worker or log reader can see private data outside the intended exchange when host permissions or diagnostics allow it. | RISK-DOC-03 · minimise inherited data, restrict host rights and diagnostic output. |
| THR-DOC-04 · T/R | A worker fails after streaming a prefix or the daemon restarts during commit. Accepting incomplete or ambiguous evidence can change canonical data or repeat an effect. Another CLI invocation can renew earlier rows. | RISK-DOC-04 · require completion and reconcile against durable evidence. |

<!-- service-review -->
<a id="doc-02"></a>
## [SD-DOC-02](requirements/SD-DOC-02.md) · Inspect and resume document admissions

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-DOC-21 | T/D | An operator acts on stale status while the daemon advances the same registration. A second release could replay work or lose evidence. | RISK-DOC-21 |
| THR-DOC-22 | I/R | A shared operator session can expose admission metadata or obscure who released a hold. An unreadable journal may look empty or disclose error details. | RISK-DOC-22 |

<a id="doc-03"></a>
## [SD-DOC-03](requirements/SD-DOC-03.md) · Inbox ownership and disposition

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-DOC-31 | T | A writer pauses mid-copy. A prefix can reach IOC storage. | RISK-DOC-31 |
| THR-DOC-32 | S/T | A replacement during restart could inherit a prior observation and its disposition. | RISK-DOC-32 |
| THR-DOC-33 | D | A supported journal cannot represent a terminal decision. The held head prevents later admissions from completing. | RISK-DOC-33 |

<a id="doc-04"></a>
## [SD-DOC-04](requirements/SD-DOC-04.md) · IOC extraction and attribution

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-DOC-41 | S | A writer supplies an inaccurate heading and misleads list consumers. | RISK-DOC-41 |
| THR-DOC-42 | D | Costly operator expressions on long input can occupy preparation workers. | RISK-DOC-42 |
| THR-DOC-43 | T | Lexical detection and downstream interpretation disagree on identity or match width. A consumer treats an ambiguous token as a qualified match. | RISK-DOC-43 |

<a id="doc-05"></a>
## [SD-DOC-05](requirements/SD-DOC-05.md) · Plan execution and write eligibility

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-DOC-51 | T | A bad configuration could route values to an unintended artifact. | RISK-DOC-51 |
| THR-DOC-52 | T/R | A caller mistakes partial success for full coverage after rejected values. | RISK-DOC-52 |
| THR-DOC-53 | T/D | An operator previews a document against a populated database. Lifecycle admission changes the lists before the document write decision. | RISK-DOC-53 |

<a id="csv-01"></a>
## [SD-CSV-01](requirements/SD-CSV-01.md) · Local CSV ownership and snapshot

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-CSV-11 | S/T | After a producer reuses a filename, a retry may resume without resolving conflicting ownership. | RISK-CSV-11 |
| THR-CSV-12 | D/T | An oversized file can consume shared capacity and delay unrelated sources even if no partial snapshot reaches C2. | RISK-CSV-12 |

<a id="csv-02"></a>
## [SD-CSV-02](requirements/SD-CSV-02.md) · CSV recognition and preview

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-CSV-21 | T/E | Overlapping contracts could let a supplier choose unintended mappings by header order. | RISK-CSV-21 |
| THR-CSV-22 | D/T | A malformed large delivery could stall the head or silently shift columns. | RISK-CSV-22 |
| THR-CSV-23 | T/E | A spreadsheet interprets provider text after transformation, or an operator opens a retained original that still contains rejected fields. | RISK-CSV-23 |

<a id="csv-03"></a>
## [SD-CSV-03](requirements/SD-CSV-03.md) · Import authority and canonical commit

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-CSV-31 | E/T | A misconfigured contract could give a supplier unintended clearing or routing rights. Renewal can extend validity without replacing a value. | RISK-CSV-31 |
| THR-CSV-32 | T/R | A daemon restart between database commits could renew rows twice. A missing stage can coincide with a committed receipt. | RISK-CSV-32 |

<a id="csv-04"></a>
## [SD-CSV-04](requirements/SD-CSV-04.md) · Import status and operator replay

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-CSV-41 | I/E | A shared status account could also initiate deliveries affecting active IOC. | RISK-CSV-41 |
| THR-CSV-42 | R/T | An archive replay may extend validity or reactivate an expired IOC without a fresh supplier confirmation. A new request ID on a retry can also create a second occurrence. | RISK-CSV-42 |
| THR-CSV-43 | D/R | Normal delivery with no retry deadline can prevent operators and health checks from distinguishing a blocked queue from a query failure. | RISK-CSV-43 |

<a id="state-01"></a>
## [SD-STATE-01](requirements/SD-STATE-01.md) · Canonical writes

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-STATE-11 | T | Input producer controls values. Misinterpreted fields could overwrite unrelated rows. | RISK-STATE-11 |
| THR-STATE-12 | T/D | Capacity pressure can interrupt a write. Reusing an uncertain transaction state can prevent recovery or obscure which effects committed. | RISK-STATE-12 |

<a id="state-02"></a>
## [SD-STATE-02](requirements/SD-STATE-02.md) · Recovering durable admissions

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-STATE-21 | T/R | After interruption the journal can lag the commit. Treating unavailable or contradictory evidence as absence could repeat a change. Treating an incomplete plan as complete could conceal missing work. Registration acknowledgement may still be pending. | RISK-STATE-21 |
| THR-STATE-22 | T/D | Concurrent resume and recovery could overwrite newer state and stall later deliveries. A retry can race a claim. | RISK-STATE-22 |

<a id="state-03"></a>
## [SD-STATE-03](requirements/SD-STATE-03.md) · Database upgrade and restore

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-STATE-31 | T/D | An interrupted upgrade can leave earlier steps committed. An older binary may be incompatible. | RISK-STATE-31 |
| THR-STATE-32 | I/T | An administrator exposes WAL or restores a stale, incomplete or mixed set. IOC data leaks or receipts, registrations and files diverge despite individually valid databases. | RISK-STATE-32 |
| THR-STATE-33 | I/T | An unrelated local account or a backup reader obtains or replaces a less protected sidecar or temporary copy. | RISK-STATE-33 |

<a id="state-04"></a>
## [SD-STATE-04](requirements/SD-STATE-04.md) · Validity and time admission

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-STATE-41 | S/T | A faulty time supplier could prematurely expire or prolong active indicators. A point estimate may hide uncertainty at expiry. | RISK-STATE-41 |
| THR-STATE-42 | T/D | Operator error at first activation can retire all prior records. | RISK-STATE-42 |

<a id="state-05"></a>
## [SD-STATE-05](requirements/SD-STATE-05.md) · Evidence retention and cleanup

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-STATE-51 | T | Slow delivery or a registered replay may still need evidence selected for deletion. | RISK-STATE-51 |
| THR-STATE-52 | D | Protected entries can occupy every batch while eligible entries accumulate and threaten disk reserves. | RISK-STATE-52 |

<a id="state-06"></a>
## [SD-STATE-06](requirements/SD-STATE-06.md) · Control events and reconciliation

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-STATE-61 | T/R | Queue rejection, lost hints or duplicates can leave consumers with stale or repeated deliveries if listeners bypass the ledger. | RISK-STATE-61 |
| THR-STATE-62 | D | Slow listings under repeated signals can delay other sources or outlive downstream services. | RISK-STATE-62 |

<a id="out-01"></a>
## [SD-OUT-01](requirements/SD-OUT-01.md) · Mutable CSV projection

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-OUT-11 | T | An interruption after replacement during overlapping updates can leave readers behind the required generation. | RISK-OUT-11 |
| THR-OUT-12 | T | A reader may conflate missing fields with literal text or interpret producer text as a spreadsheet expression. | RISK-OUT-12 |

<a id="out-02"></a>
## [SD-OUT-02](requirements/SD-OUT-02.md) · Immutable export and identity

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-OUT-21 | T | Interrupted writer or unintended local changes could expose inconsistent files as complete. Staging may outlive its time authorization. | RISK-OUT-21 |
| THR-OUT-22 | T/R | Consumers treating a reusable slot as permanent could miss a new lifecycle with identical bytes. | RISK-OUT-22 |

<a id="out-03"></a>
## [SD-OUT-03](requirements/SD-OUT-03.md) · SMB publication and receiver trust

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-OUT-31 | T/R | After a lost response, marker recovery can mask inconsistent payloads from a receiver that trusts sender status. | RISK-OUT-31 |
| THR-OUT-32 | T/I/D | Reusing a target ID can route work to the prior directory and release local evidence. Sharing a root also risks unrelated files during retry cleanup. | RISK-OUT-32 |
| THR-OUT-33 | S/T | A writer presents an older intact slice or replaces both payload and local reference. A receiver accepts stale instructions. | RISK-OUT-33 |

<a id="out-04"></a>
## [SD-OUT-04](requirements/SD-OUT-04.md) · IOC eligibility by purpose

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-OUT-41 | T/E | An authorized provider supplies a well-formed false IOC. A receiver treats enrichment authority as permission to block a legitimate object. | RISK-OUT-41 |
| THR-OUT-42 | T/R | The receiver continues using a superseded list after a correction or expiry without a new slice. A delivery receipt hides the discrepancy. | RISK-OUT-42 |
| THR-OUT-43 | I | A host-list recipient receives a complete URL including restricted query or fragment data. | RISK-OUT-43 |

<a id="ops-01"></a>
## [SD-OPS-01](requirements/SD-OPS-01.md) · Effective configuration

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-OPS-11 | T | An operator partially overrides routing rules and drops intended outputs. A valid later list can remove intended routes. | RISK-OPS-11 |
| THR-OPS-12 | E | An unapproved writer of a loaded profile could change runtime authority outside operator review. Search locations may differ at startup. | RISK-OPS-12 |

<a id="ops-02"></a>
## [SD-OPS-02](requirements/SD-OPS-02.md) · Configuration activation

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-OPS-21 | T | Concurrent edits or different profile filenames can change execution policy or recipients between validation and startup. | RISK-OPS-21 |
| THR-OPS-22 | D | An unhealthy change can halt intake. Failed rollback preparation can leave the live configuration path empty. | RISK-OPS-22 |

<a id="ops-03"></a>
## [SD-OPS-03](requirements/SD-OPS-03.md) · Shared SMB policy

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-OPS-31 | I/T | A configuration editor enables fallback and an observer reads sensitive deliveries on a weak network. Missing session evidence leaves confidentiality uncertain. | RISK-OPS-31 |
| THR-OPS-32 | S/E | An account granted cross-source access could substitute protected delivery evidence. A service probe cannot establish producer isolation. | RISK-OPS-32 |
| THR-OPS-33 | S/E | An address change redirects a connection or a cached session retains revoked access to a share. | RISK-OPS-33 |

<a id="ops-04"></a>
## [SD-OPS-04](requirements/SD-OPS-04.md) · Operational health signals

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-OPS-41 | I | An unapproved observer on a shared host reads queue and endpoint state. | RISK-OPS-41 |
| THR-OPS-42 | T/D | Automation accepts ping, HTTP status, component or nested UP despite an unavailable or degraded aggregate. | RISK-OPS-42 |
| THR-OPS-43 | D | An oversized reply from a selected or misdirected listener exhausts probe resources and delays recovery. | RISK-OPS-43 |

<a id="ops-05"></a>
## [SD-OPS-05](requirements/SD-OPS-05.md) · Diagnostic disclosure

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-OPS-51 | I | A support reader receives sensitive URL parameters from captured CLI output or producer data from nested exceptions. | RISK-OPS-51 |
| THR-OPS-52 | I/D | An operator leaves detailed tracing enabled and broadens access to IOC while filling log storage. | RISK-OPS-52 |
| THR-OPS-53 | R/I | An operator action cannot be attributed after log loss or misleading record boundaries obscure its outcome. | RISK-OPS-53 |

<a id="ops-06"></a>
## [SD-OPS-06](requirements/SD-OPS-06.md) · Installed execution boundary

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-OPS-61 | S/T | A distributor supplies a different pair with matching local checksums. Unapproved code runs as the service. A valid parser receipt does not identify Java. | RISK-OPS-61 |
| THR-OPS-62 | E/D | Operator overrides relax service limits. Competing parser work can disrupt host workloads. | RISK-OPS-62 |
| THR-OPS-63 | T/D | An authentic installation remains on a superseded runtime while a scan of Maven artifacts gives operators misplaced confidence. | RISK-OPS-63 |

<a id="ops-07"></a>
## [SD-OPS-07](requirements/SD-OPS-07.md) · Upgrade, recovery and removal

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-OPS-71 | T/D | Recovery restarts after a partial restore. A stale loaded unit or mismatched program, configuration and databases can interrupt processing. | RISK-OPS-71 |
| THR-OPS-72 | D | A valid marker permits a purge request to reach deletion after a failed stop or with the only recovery copy inside the installation. | RISK-OPS-72 |

<a id="lib-01"></a>
## [SD-LIB-01](requirements/SD-LIB-01.md) · Keyed execution and event callbacks

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-LIB-11 | D | Client bursts on a hot key can delay independent sources if admission blocks the pool. Multiple keys fill the worker pool. A consumer assumes queued work will run after a later dispatch refusal. | RISK-LIB-11 |
| THR-LIB-12 | T/R | A listener returns normally after queue rejection. A caller relying on publication alone loses pending work. | RISK-LIB-12 |

<a id="lib-02"></a>
## [SD-LIB-02](requirements/SD-LIB-02.md) · Diagnostic and logging contracts

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-LIB-21 | T | Bursting producers can crowd a rejecting error out of a consumer sample, changing admission. A consumer treats a merge interrupted by a sink failure as complete and misses a later rejection. | RISK-LIB-21 |
| THR-LIB-22 | I | A producer leaves sensitive URL fragments or exception text visible or passes stale context to the next task. | RISK-LIB-22 |

<a id="lib-03"></a>
## [SD-LIB-03](requirements/SD-LIB-03.md) · Configuration inspection API

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-LIB-31 | T | A caller treats enumeration as approval. An opaque winner or a replaced list changes the settings actually used. | RISK-LIB-31 |
| THR-LIB-32 | I | A client prints a declaration or migration result. A sensitive map key reaches shared logs even if values are absent. | RISK-LIB-32 |

<a id="lib-04"></a>
## [SD-LIB-04](requirements/SD-LIB-04.md) · Time evidence and recovery API

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-LIB-41 | S/T | A misconfigured provider supplies stale evidence. Treating it as current invalidates expiration decisions. Even a fresh measurement can report the wrong UTC. | RISK-LIB-41 |
| THR-LIB-42 | T/R | Two operators can act on different revocations and mistakenly restore a newer suspended timeline. An operator may present approval for a previous revocation after a reboot. | RISK-LIB-42 |

<a id="build-01"></a>
## [SD-BUILD-01](requirements/SD-BUILD-01.md) · Build inputs and executable dependencies

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-BUILD-11 | T/E | A changed remote artifact or cached plugin runs with builder authority and alters outputs. A previous installation may outlive its approved digest. | RISK-BUILD-11 |
| THR-BUILD-12 | T/R | A maintainer relies on an incomplete dependency report and omits worker dependencies from assessment. The same coordinate can also hide a separate reactor build. | RISK-BUILD-12 |

<a id="build-02"></a>
## [SD-BUILD-02](requirements/SD-BUILD-02.md) · CI authority and report handoff

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-BUILD-21 | E | A contributor reaches publication authority through mis-scoped job permissions, changing trusted artifacts. A reporting identity can carry additional token permissions. | RISK-BUILD-21 |
| THR-BUILD-22 | R/T | Concurrent pushes leave a passing report for superseded code, misleading a reviewer. | RISK-BUILD-22 |
| THR-BUILD-23 | T/E | A current report for the correct commit reflects weakened criteria changed with the candidate. | RISK-BUILD-23 |

<a id="build-03"></a>
## [SD-BUILD-03](requirements/SD-BUILD-03.md) · Dependency assessment

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-BUILD-31 | T/R | A reviewer trusts a successful schedule or an older branch script. A skipped job, stale feed or omitted consumer graph hides unresolved matches. | RISK-BUILD-31 |
| THR-BUILD-32 | I | Build code on a selected branch can expose the refresh credential through arguments, logs or retained artifacts. | RISK-BUILD-32 |

<a id="build-04"></a>
## [SD-BUILD-04](requirements/SD-BUILD-04.md) · Application release identity

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-BUILD-41 | S/T | A recovery operator selects a different branch while repairing a tagged draft, publishing unrelated bytes. A tag name alone cannot identify the original object across checkouts. | RISK-BUILD-41 |
| THR-BUILD-42 | T/R | After interruption a retry partly changes the draft before failing. An operator may mistake inconsistent notes, archive and checksum for a verified set. | RISK-BUILD-42 |
| THR-BUILD-43 | S/T | Consumers continue installing an authentic-looking archive after its provenance or signing authority is disputed. | RISK-BUILD-43 |

<a id="build-05"></a>
## [SD-BUILD-05](requirements/SD-BUILD-05.md) · Library publication and recovery

| Threat | STRIDE | Scenario | Risk |
| --- | --- | --- | --- |
| THR-BUILD-51 | T/E | A maintainer passes a different component bundle into signing. Consumers trust an unintended dependency graph. A valid signature alone cannot establish approval of this publication attempt. | RISK-BUILD-51 |
| THR-BUILD-52 | R/T | An operator retries a partial publication and mistakes repository acknowledgement for usable artifacts. | RISK-BUILD-52 |
