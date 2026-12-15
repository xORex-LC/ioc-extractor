# Security objectives

[Русская версия](ru/SECURITY-OBJECTIVES.md)

The [policy](../SECURITY-ENGINEERING.md#1-область-действия-и-активы) covers the project from source to operations. Each section links its assets to the corresponding [trust boundaries](THREAT-MODEL.md).

| Asset and owner | Security objective | Boundary |
|---|---|---|
| ASSET-SMB-01 · intake capacity (intake) | OBJ-SMB-01 · preserve availability for later eligible work | B2 → B1, B5, B6 |
| ASSET-SMB-02 · inbox and canonical records (intake and storage) | OBJ-SMB-02 · preserve integrity when fetch rejects input | B2 → B1, B5, B6 |

Follow the [traceability matrix](TRACEABILITY-MATRIX.md) to the requirements and [service review](verification/service-review.md).

## Fetch dependencies

| Asset and owner | Security objective | Boundary |
|---|---|---|
| ASSET-SMB-03 · delivery identity and history (intake) | OBJ-SMB-03 · distinguish publication, ledger settlement and business commit during recovery | B1, B6 |
| ASSET-SMB-04 · credentials, endpoint and directories (operator) | OBJ-SMB-04 · restrict who can supply, read or replace documents and observe sensitive data | B2, B5, B6 |

[Authority and flows](THREAT-MODEL.md#fetch-flow)

<a id="queue"></a>
## Managed CSV import queue

| Asset and owner | Security objective | Boundary |
|---|---|---|
| ASSET-SMB-05 · source queues (import) | OBJ-SMB-05 · keep order per source and allow independent ready sources to progress during a hold | B2, B1, B6 |
| ASSET-SMB-06 · source, snapshot and evidence (adapters and operations) | OBJ-SMB-06 · preserve ownership, confidentiality and attribution through restart and cleanup | B2, B5, B6 |
| ASSET-SMB-07 · observation rank and canonical data (storage) | OBJ-SMB-07 · preserve merge order and prevent rejected or repeated mutations | B1, B6 |

[SD-SMB-02](requirements/SD-SMB-02.md#scope) · [STRIDE](THREAT-REGISTER.md#queue)

<a id="copy"></a>
## Managed CSV materialization

| Asset and owner | Objective | Boundary |
|---|---|---|
| ASSET-SMB-08 · directory observations and heap (detection) | OBJ-SMB-08 · bound each scan and isolate complete observations by source | B2, B5 |
| ASSET-SMB-09 · disk, workers and sessions (import and operations) | OBJ-SMB-09 · bound concurrent work and recover capacity for other clients | B1, B2, B6 |
| ASSET-SMB-10 · private bytes and delivery evidence (snapshot store) | OBJ-SMB-10 · protect partial data and admit only a verified complete snapshot | B2, B6 |

[SD-SMB-03](requirements/SD-SMB-03.md) · [STRIDE](THREAT-REGISTER.md#copy)

<a id="doc"></a>
## Document intake

| Asset and owner | Objective | Boundary |
|---|---|---|
| ASSET-DOC-01 · snapshot and registration (application) | OBJ-DOC-01 · process only the bytes bound to this run | B1, B6 |
| ASSET-DOC-02 · worker capacity and private data (runtime) | OBJ-DOC-02 · bound parsing and keep document contents private | B1, B5, B6 |
| ASSET-DOC-03 · rows and commit evidence (storage) | OBJ-DOC-03 · admit complete results once per managed operation | B1, B6 |

<!-- service-review -->
<a id="doc-02"></a>
## [SD-DOC-02](requirements/SD-DOC-02.md) · Inspect and resume document admissions

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-DOC-21 → OBJ-DOC-21 | Admission rank and retry → preserve a single recovery decision | CLI and intake owners |
| ASSET-DOC-22 → OBJ-DOC-22 | Status and audit → distinguish unavailable from empty, limit disclosure and attribute interventions | CLI and intake owners |

<a id="doc-03"></a>
## [SD-DOC-03](requirements/SD-DOC-03.md) · Inbox ownership and disposition

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-DOC-31 → OBJ-DOC-31 | Input → whole delivery | Daemon intake and operations |
| ASSET-DOC-32 → OBJ-DOC-32 | Claim → preserve occurrence | Daemon intake and operations |
| ASSET-DOC-33 → OBJ-DOC-33 | Rejection record → maintain ordered intake after a terminal parser decision | Daemon intake and JDBC owners |

<a id="doc-04"></a>
## [SD-DOC-04](requirements/SD-DOC-04.md) · IOC extraction and attribution

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-DOC-41 → OBJ-DOC-41 | Provenance → descriptive only | Domain, processing and adapter owners |
| ASSET-DOC-42 → OBJ-DOC-42 | Processing budget → bounded work | Domain, processing and adapter owners |
| ASSET-DOC-43 → OBJ-DOC-43 | Match semantics → preserve the intended scope of an actionable indicator | Domain, processing and adapter owners |

<a id="doc-05"></a>
## [SD-DOC-05](requirements/SD-DOC-05.md) · Plan execution and write eligibility

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-DOC-51 → OBJ-DOC-51 | Plan → approved destinations | Application, Camel adapter and bootstrap |
| ASSET-DOC-52 → OBJ-DOC-52 | Canonical rows → enforce policy | Application, Camel adapter and bootstrap |
| ASSET-DOC-53 → OBJ-DOC-53 | Existing lists → preserve active rows and projections during preview | Application, bootstrap and lifecycle owners |

<a id="csv-01"></a>
## [SD-CSV-01](requirements/SD-CSV-01.md) · Local CSV ownership and snapshot

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-CSV-11 → OBJ-CSV-11 | Delivery → exclusive ownership through recovery | Import admission and filesystem adapter |
| ASSET-CSV-12 → OBJ-CSV-12 | Snapshot → complete bounded bytes and progress for unrelated sources | Import admission and filesystem adapter |

<a id="csv-02"></a>
## [SD-CSV-02](requirements/SD-CSV-02.md) · CSV recognition and preview

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-CSV-21 → OBJ-CSV-21 | Schema → source-specific interpretation | CSV adapter and import application |
| ASSET-CSV-22 → OBJ-CSV-22 | Parser → bounded strict records | CSV adapter and import application |
| ASSET-CSV-23 → OBJ-CSV-23 | Mapped text → use only in the approved reader | CSV adapter and import application |

<a id="csv-03"></a>
## [SD-CSV-03](requirements/SD-CSV-03.md) · Import authority and canonical commit

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-CSV-31 → OBJ-CSV-31 | Canonical identity → constrained merge | Import application and JDBC storage |
| ASSET-CSV-32 → OBJ-CSV-32 | Delivery → one durable effect | Import application and JDBC storage |

<a id="csv-04"></a>
## [SD-CSV-04](requirements/SD-CSV-04.md) · Import status and operator replay

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-CSV-41 → OBJ-CSV-41 | Operator authority → separated access | CLI, import and operations |
| ASSET-CSV-42 → OBJ-CSV-42 | Replay lineage → preserve original observation and distinguish operator requests | CLI, import and operations |
| ASSET-CSV-43 → OBJ-CSV-43 | Status evidence → preserve visibility across retry states | CLI, import and operations |

<a id="state-01"></a>
## [SD-STATE-01](requirements/SD-STATE-01.md) · Canonical writes

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-STATE-11 → OBJ-STATE-11 | Row identity → preserve schema and full keys | Storage and processing |
| ASSET-STATE-12 → OBJ-STATE-12 | Committed rows → preserve transaction scope and recover after storage failure | Storage and processing |

<a id="state-02"></a>
## [SD-STATE-02](requirements/SD-STATE-02.md) · Recovering durable admissions

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-STATE-21 → OBJ-STATE-21 | Commit evidence → one effect | Application and JDBC |
| ASSET-STATE-22 → OBJ-STATE-22 | Source ownership → one current transition | Application and JDBC |

<a id="state-03"></a>
## [SD-STATE-03](requirements/SD-STATE-03.md) · Database upgrade and restore

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-STATE-31 → OBJ-STATE-31 | Schema versions → resume from the last committed step | Storage and operations |
| ASSET-STATE-32 → OBJ-STATE-32 | Backup set → protect and reconcile data and pending actions | Storage and operations |
| ASSET-STATE-33 → OBJ-STATE-33 | Stored IOC and evidence → controlled copies throughout retention | Storage and operations |

<a id="state-04"></a>
## [SD-STATE-04](requirements/SD-STATE-04.md) · Validity and time admission

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-STATE-41 → OBJ-STATE-41 | UTC authority → consistent membership | Lifecycle and host operations |
| ASSET-STATE-42 → OBJ-STATE-42 | Legacy data → explicit activation | Lifecycle and host operations |

<a id="state-05"></a>
## [SD-STATE-05](requirements/SD-STATE-05.md) · Evidence retention and cleanup

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-STATE-51 → OBJ-STATE-51 | Recovery evidence → retain input through replay and delivery | Maintenance and storage |
| ASSET-STATE-52 → OBJ-STATE-52 | Free space → advance past protected registrations | Maintenance and storage |

<a id="state-06"></a>
## [SD-STATE-06](requirements/SD-STATE-06.md) · Control events and reconciliation

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-STATE-61 → OBJ-STATE-61 | Durable work → reconcile lost, rejected and repeated hints | Bootstrap and application |
| ASSET-STATE-62 → OBJ-STATE-62 | Executor capacity → independent progress and controlled shutdown | Bootstrap and application |

<a id="out-01"></a>
## [SD-OUT-01](requirements/SD-OUT-01.md) · Mutable CSV projection

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-OUT-11 → OBJ-OUT-11 | Projection generation → acknowledge only installed coverage | CSV adapter and storage |
| ASSET-OUT-12 → OBJ-OUT-12 | CSV semantics → preserve values and missing fields for the intended reader | CSV adapter and storage |

<a id="out-02"></a>
## [SD-OUT-02](requirements/SD-OUT-02.md) · Immutable export and identity

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-OUT-21 → OBJ-OUT-21 | Slice contents → complete verified handoff | Export, JDBC and CSV |
| ASSET-OUT-22 → OBJ-OUT-22 | Delivery identity → preserve lifecycle changes | Export, JDBC and CSV |

<a id="out-03"></a>
## [SD-OUT-03](requirements/SD-OUT-03.md) · SMB publication and receiver trust

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-OUT-31 → OBJ-OUT-31 | Published bytes → verify content before adoption | Publication, transport and receiver |
| ASSET-OUT-32 → OBJ-OUT-32 | Destination binding → restrict retries and release to the intended recipient | Publication, transport and receiver |
| ASSET-OUT-33 → OBJ-OUT-33 | Accepted generation → authenticated and current view | Publication, transport and receiver |

<a id="out-04"></a>
## [SD-OUT-04](requirements/SD-OUT-04.md) · IOC eligibility by purpose

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-OUT-41 → OBJ-OUT-41 | IOC provenance → use limited to authorized purpose | Data owner and receiving integration |
| ASSET-OUT-42 → OBJ-OUT-42 | Correction → bounded use of superseded data | Data owner and receiving integration |
| ASSET-OUT-43 → OBJ-OUT-43 | Restricted IOC components → distribute only authorized content | Data owner and receiving integration |

<a id="ops-01"></a>
## [SD-OPS-01](requirements/SD-OPS-01.md) · Effective configuration

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-OPS-11 → OBJ-OPS-11 | Effective policy → consistent startup | Bootstrap and operators |
| ASSET-OPS-12 → OBJ-OPS-12 | Startup authority → approved configuration sources | Bootstrap and operators |

<a id="ops-02"></a>
## [SD-OPS-02](requirements/SD-OPS-02.md) · Configuration activation

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-OPS-21 → OBJ-OPS-21 | Active settings → validate the same effective sources | Installation maintainer and operations |
| ASSET-OPS-22 → OBJ-OPS-22 | Daemon continuity → recover the live file and report failed recovery | Installation maintainer and operations |

<a id="ops-03"></a>
## [SD-OPS-03](requirements/SD-OPS-03.md) · Shared SMB policy

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-OPS-31 → OBJ-OPS-31 | Network data → encrypted sessions | Transport and operations |
| ASSET-OPS-32 → OBJ-OPS-32 | Source identity → scoped authority | Transport and operations |
| ASSET-OPS-33 → OBJ-OPS-33 | SMB peer and credentials → current route authority | Transport and operations |

<a id="ops-04"></a>
## [SD-OPS-04](requirements/SD-OPS-04.md) · Operational health signals

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-OPS-41 → OBJ-OPS-41 | Health details → authorized visibility | Bootstrap and operations |
| ASSET-OPS-42 → OBJ-OPS-42 | Activation decision → require aggregate readiness of the intended unit | Bootstrap and operations |
| ASSET-OPS-43 → OBJ-OPS-43 | Health client resources → bounded response processing | Bootstrap and operations |

<a id="ops-05"></a>
## [SD-OPS-05](requirements/SD-OPS-05.md) · Diagnostic disclosure

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-OPS-51 → OBJ-OPS-51 | CLI output and failure records → bounded disclosure | Observability, event producers and operations |
| ASSET-OPS-52 → OBJ-OPS-52 | Trace volume → authorized observation | Observability, event producers and operations |
| ASSET-OPS-53 → OBJ-OPS-53 | Privileged action record → attributable outcome under failure | Observability, event producers and operations |

<a id="ops-06"></a>
## [SD-OPS-06](requirements/SD-OPS-06.md) · Installed execution boundary

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-OPS-61 → OBJ-OPS-61 | Executable identity → approved runtime | Packaging and host operations |
| ASSET-OPS-62 → OBJ-OPS-62 | Host capacity → bounded processes | Packaging and host operations |
| ASSET-OPS-63 → OBJ-OPS-63 | JVM maintenance → assess the patch state of each running image | Packaging and host operations |

<a id="ops-07"></a>
## [SD-OPS-07](requirements/SD-OPS-07.md) · Upgrade, recovery and removal

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-OPS-71 → OBJ-OPS-71 | Recovery set → verify the loaded unit, program pair, settings and both DBs before restart | Release maintainer and operations |
| ASSET-OPS-72 → OBJ-OPS-72 | Retained work → preserve a verified recovery set outside the removal scope | Release maintainer and operations |

<a id="lib-01"></a>
## [SD-LIB-01](requirements/SD-LIB-01.md) · Keyed execution and event callbacks

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-LIB-11 → OBJ-LIB-11 | Worker slots → bounded per-key backlog and visible rejection | Concurrency, events and Spring adapter maintainers |
| ASSET-LIB-12 → OBJ-LIB-12 | Delivery state → independent evidence after restart | Concurrency, events and Spring adapter maintainers |

<a id="lib-02"></a>
## [SD-LIB-02](requirements/SD-LIB-02.md) · Diagnostic and logging contracts

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-LIB-21 → OBJ-LIB-21 | Failure summary → exact counts and preserved stop decisions | Diagnostics and logging library owners |
| ASSET-LIB-22 → OBJ-LIB-22 | Context and secrets → isolate operations and limit disclosure | Diagnostics and logging library owners |

<a id="lib-03"></a>
## [SD-LIB-03](requirements/SD-LIB-03.md) · Configuration inspection API

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-LIB-31 → OBJ-LIB-31 | Source coverage and name status → validate effective fields independently | Config library and caller |
| ASSET-LIB-32 → OBJ-LIB-32 | Names and values → filter sensitive dynamic keys and exclude values from inspection output | Config library and caller |

<a id="lib-04"></a>
## [SD-LIB-04](requirements/SD-LIB-04.md) · Time evidence and recovery API

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-LIB-41 → OBJ-LIB-41 | UTC estimate → respect evidence bounds | Trusted Time maintainers and consumer |
| ASSET-LIB-42 → OBJ-LIB-42 | Revoked timeline → preserve recovery identity | Trusted Time maintainers and consumer |

<a id="build-01"></a>
## [SD-BUILD-01](requirements/SD-BUILD-01.md) · Build inputs and executable dependencies

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-BUILD-11 → OBJ-BUILD-11 | Build execution → trust known inputs | Build maintainers |
| ASSET-BUILD-12 → OBJ-BUILD-12 | Paired binaries → match scoped inventory | Build maintainers |

<a id="build-02"></a>
## [SD-BUILD-02](requirements/SD-BUILD-02.md) · CI authority and report handoff

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-BUILD-21 → OBJ-BUILD-21 | Runner authority → restrict privileged jobs | Repository and CI owners |
| ASSET-BUILD-22 → OBJ-BUILD-22 | Checks → attributable results for the reviewed commit | Repository and CI owners |
| ASSET-BUILD-23 → OBJ-BUILD-23 | Gate policy → independently authorize effective changes | Repository and CI owners |

<a id="build-03"></a>
## [SD-BUILD-03](requirements/SD-BUILD-03.md) · Dependency assessment

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-BUILD-31 → OBJ-BUILD-31 | Candidate evidence → bind both inventories and feed times to the scanned revision | CI and security maintainers |
| ASSET-BUILD-32 → OBJ-BUILD-32 | Feed credential → restrict use to reviewed refresh code | CI and security maintainers |

<a id="build-04"></a>
## [SD-BUILD-04](requirements/SD-BUILD-04.md) · Application release identity

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-BUILD-41 → OBJ-BUILD-41 | Release source → match reviewed commit | Release owner |
| ASSET-BUILD-42 → OBJ-BUILD-42 | Draft assets → recover one consistent set | Release owner |
| ASSET-BUILD-43 → OBJ-BUILD-43 | Disputed release → bounded withdrawal of trust | Release owner |

<a id="build-05"></a>
## [SD-BUILD-05](requirements/SD-BUILD-05.md) · Library publication and recovery

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-BUILD-51 → OBJ-BUILD-51 | Signing authority → sign admitted inputs only | Library release owners |
| ASSET-BUILD-52 → OBJ-BUILD-52 | Consumer artifacts → reproduce confirmed release | Library release owners |
