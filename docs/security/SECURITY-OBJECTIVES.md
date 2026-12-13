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
