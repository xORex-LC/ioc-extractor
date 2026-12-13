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

<a id="state-01"></a>
## [SD-STATE-01](requirements/SD-STATE-01.md) · Canonical writes

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-STATE-11 → OBJ-STATE-11 | Row identity → preserve schema and full keys | Storage and processing |
| ASSET-STATE-12 → OBJ-STATE-12 | Committed rows → preserve transaction scope | Storage and processing |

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
| ASSET-STATE-31 → OBJ-STATE-31 | Schema versions → recoverable migration | Storage and operations |
| ASSET-STATE-32 → OBJ-STATE-32 | Backup set → private and consistent recovery | Storage and operations |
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
| ASSET-STATE-51 → OBJ-STATE-51 | Recovery proof → preserve outstanding work | Maintenance and storage |
| ASSET-STATE-52 → OBJ-STATE-52 | Free space → sustained progress | Maintenance and storage |

<a id="state-06"></a>
## [SD-STATE-06](requirements/SD-STATE-06.md) · Control events and reconciliation

| Trace | Asset and objective | Owner |
| --- | --- | --- |
| ASSET-STATE-61 → OBJ-STATE-61 | Durable work → reliable resumption | Bootstrap and application |
| ASSET-STATE-62 → OBJ-STATE-62 | Executor capacity → independent progress | Bootstrap and application |
