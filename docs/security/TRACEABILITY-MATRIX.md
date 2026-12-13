# Security traceability matrix

[Русская версия](ru/TRACEABILITY-MATRIX.md)

Current contract · [SD-SMB-01 revision 3](requirements/SD-SMB-01.md#requirements).
Read [assets and objectives](SECURITY-OBJECTIVES.md) through [B2 threats](THREAT-REGISTER.md#b2)
and [provisional risks](RISK-REGISTER.md). Follow the [implementation map](requirements/SD-SMB-01.md#trace)
to code and tests. The [case table](requirements/SD-SMB-01.md#acceptance)
defines the exact observations per clause.

| Asset and objective | Threat and risk | Clauses | Control placement | Planned evidence |
|---|---|---|---|---|
| ASSET-SMB-01 → OBJ-SMB-01 | THR-SMB-01 → RISK-SMB-01 | .1–.3, .6, .7 | Application, SMB and workspace adapters | A-01–09, B-01–04, B-06–07, C-01–02 |
| ASSET-SMB-02 → OBJ-SMB-02 | THR-SMB-02 → RISK-SMB-02 | .1, .4–.7 | Private staging, admission and SQLite | A-01–06, A-10, B-01–02, B-04–05, B-07 |
| ASSET-SMB-02/04 → OBJ-SMB-02/04 | THR-SMB-03 → RISK-SMB-03 | .4, [SD-SMB-01.8](requirements/SD-SMB-01.md#requirements) | Intake, local filesystem adapter and operations, OPS-12 | [B-08, B-09, C-03](requirements/SD-SMB-01.md#acceptance) |
| ASSET-SMB-03 → OBJ-SMB-03 | THR-SMB-04 → RISK-SMB-04 | .4–.6, .8, failure boundary | Fetch ledger and commit receipts | B-04 before move, B-09 after move |
| ASSET-SMB-04 → OBJ-SMB-04 | THR-SMB-05 → RISK-SMB-05 | Handoff condition | SEC-DATA-4, source owner | Verify producer role, session settings and closed-file handoff |
| ASSET-SMB-04 → OBJ-SMB-04 | THR-SMB-06 → RISK-SMB-06 | Deployment condition | SEC-OPS-3, SEC-LOG-1 | Inspect permissions and diagnostic access by role |
| ASSET-SMB-01/03 → OBJ-SMB-01/03 | THR-SMB-07 → RISK-SMB-07 | .7, .8, [SD-SMB-01.9](requirements/SD-SMB-01.md#requirements) | Source, intake and fetch ledger · [FIND-SMB-11](verification/smb-fetch-review.md#fixed-name) | [B-10, B-11, B-12, C-04](requirements/SD-SMB-01.md#acceptance) |

[Review findings](verification/smb-fetch-review.md#decision) · [Decisions](adr/README.md) · [Exceptions](SECURITY-EXCEPTIONS.md)

Case IDs identify required checks. Current evidence is partial. FIND-SMB-01
covers target cancellation and FIND-SMB-02 covers rejection and recovery. See the [service review](verification/service-review.md) for all paths.

[Joint review and implementation plan](verification/smb-pilot-review.md) · [Shared capacity check](verification/smb-pilot-review.md#shared)

<a id="queue"></a>
## SD-SMB-02 · [Draft](requirements/SD-SMB-02.md#requirements)

[Assets](SECURITY-OBJECTIVES.md#queue) · [Threats](THREAT-REGISTER.md#queue) · [Risks](RISK-REGISTER.md#queue) · [Evidence](verification/smb-import-queue-review.md#decision)

| Asset and objective | Threat and risk | Clauses | Control | [Planned checks](requirements/SD-SMB-02.md#acceptance) |
|---|---|---|---|---|
| ASSET-SMB-05 → OBJ-SMB-05 | THR-SMB-08 → RISK-SMB-08 | .1, .3, .4, .6 | [Early rejection](verification/smb-import-queue-review.md#rejection) · Admission and disposition | A-01–03, B-01–04, C-02 |
| ASSET-SMB-06 → OBJ-SMB-06 | THR-SMB-09 → RISK-SMB-09 | .2, .3, .6, .7 | [Source ownership and recovery](verification/smb-import-queue-review.md#ownership) | A-02, B-02–03, B-05, C-01–02 |
| ASSET-SMB-07 → OBJ-SMB-07 | THR-SMB-10 → RISK-SMB-10 | .1, .3, .5, .8 | Per-source FIFO and merge policy | A-01, B-01–04, B-07–08, C-02 |
| ASSET-SMB-06/07 → OBJ-SMB-06/07 | THR-SMB-11 → RISK-SMB-11 | .4, .5 | [Early rejection](verification/smb-import-queue-review.md#rejection) · [Commit receipt](verification/smb-import-queue-review.md#receipt) | B-01, B-03–05, B-08 |
| ASSET-SMB-05/06 → OBJ-SMB-05/06 | THR-SMB-12 → RISK-SMB-12 | .6, .7 | SEC-LOG-1, OPS-10 | A-03, B-05, C-02 |
| ASSET-SMB-05/06 → OBJ-SMB-05/06 | THR-SMB-13 → RISK-SMB-13 | .7 | Replay and retention | B-05, C-01 |
| ASSET-SMB-05/07 → OBJ-SMB-05/07 | THR-SMB-20 → RISK-SMB-20 | .1, .6, .8 | Source binding and reconciliation | B-06, B-08 |

<a id="copy"></a>
## [SD-SMB-03](requirements/SD-SMB-03.md#requirements)

[DFD](THREAT-MODEL.md#copy) · [STRIDE](THREAT-REGISTER.md#copy) · [RISK](RISK-REGISTER.md#copy) · [A/B/C](requirements/SD-SMB-03.md#acceptance) · [FIND](verification/smb-import-copy-review.md#decision)

| Asset and objective | Scenario | Clauses | Planned checks | Review |
|---|---|---|---|---|
| ASSET-SMB-08 → OBJ-SMB-08 | THR-SMB-14 → RISK-SMB-14 | .1 | A-01, B-01, C-01 | FIND-SMB-06 |
| ASSET-SMB-08 → OBJ-SMB-08 | THR-SMB-15 → RISK-SMB-15 | .2 | A-02, B-01 | FIND-SMB-07 |
| ASSET-SMB-09/10 → OBJ-SMB-09/10 | THR-SMB-16 → RISK-SMB-16 | .3, .6, .7 | A-03, B-02, B-04 | FIND-SMB-08 |
| ASSET-SMB-09 → OBJ-SMB-09 | THR-SMB-17 → RISK-SMB-17 | .4, .7 | A-04, B-03, B-05, C-01–02 | FIND-SMB-08 |
| ASSET-SMB-09 → OBJ-SMB-09 | THR-SMB-18 → RISK-SMB-18 | .5, .7 | A-05, B-02–05, C-02 | FIND-SMB-09 |
| ASSET-SMB-10 → OBJ-SMB-10 | THR-SMB-19 → RISK-SMB-19 | .6, .7 | B-04, C-02 | FIND-SMB-10 |
