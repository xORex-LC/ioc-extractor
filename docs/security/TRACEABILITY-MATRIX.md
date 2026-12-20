# Security traceability matrix

[Русская версия](ru/TRACEABILITY-MATRIX.md)

Current contract · [SD-SMB-01 revision 3](requirements/SD-SMB-01.md#requirements).
Read [assets and objectives](SECURITY-OBJECTIVES.md) through [B2 threats](THREAT-REGISTER.md#b2)
and [provisional risks](RISK-REGISTER.md). Follow the [implementation map](requirements/SD-SMB-01.md#trace)
to code and tests.

Each row groups checks by risk. For the exact checks and expected observations
per clause, use the case table on the relevant card, such as
[SD-SMB-01](requirements/SD-SMB-01.md#acceptance). Parentheses after a case ID
identify the clauses it addresses in that row.

| Asset and objective | Threat and risk | Clauses | Control placement | Planned evidence |
|---|---|---|---|---|
| ASSET-SMB-01 → OBJ-SMB-01 | THR-SMB-01 → RISK-SMB-01 | .1–.3, .6, .7 | Application, SMB and workspace adapters | A-01–09, B-01–04, B-06–07, [B-12 (.1–.3, .6)](requirements/SD-SMB-01.md#acceptance), C-01–02 · [G06](verification/smb-pilot-review.md#g06) |
| ASSET-SMB-02 → OBJ-SMB-02 | THR-SMB-02 → RISK-SMB-02 | .1, .4–.7 | Private staging, admission and SQLite | A-01–06, A-10, B-01–02, B-04–05, B-07, [B-12 (.4–.5)](requirements/SD-SMB-01.md#acceptance) |
| ASSET-SMB-02/04 → OBJ-SMB-02/04 | THR-SMB-03 → RISK-SMB-03 | .4, [SD-SMB-01.8](requirements/SD-SMB-01.md#requirements) | Intake, local filesystem adapter and operations, OPS-12 | [B-08, B-09, C-03](requirements/SD-SMB-01.md#acceptance) |
| ASSET-SMB-03 → OBJ-SMB-03 | THR-SMB-04 → RISK-SMB-04 | .4–.6, .8, failure boundary | Fetch ledger and commit receipts | B-04 before move, B-09 after move |
| ASSET-SMB-04 → OBJ-SMB-04 | THR-SMB-05 → RISK-SMB-05 | Handoff condition | SEC-DATA-4, source owner | Verify producer role, session settings and closed-file handoff · [O3 · SD-OPS-03 B-01, B-02, B-03, C-01](requirements/SD-OPS-03.md#acceptance) |
| ASSET-SMB-04 → OBJ-SMB-04 | THR-SMB-06 → RISK-SMB-06 | Deployment condition | SEC-OPS-3, SEC-LOG-1 | Inspect permissions and diagnostic access by role · [O5 · SD-OPS-05 B-01, B-02, B-03, C-01](requirements/SD-OPS-05.md#acceptance) |
| ASSET-SMB-01/03 → OBJ-SMB-01/03 | THR-SMB-07 → RISK-SMB-07 | .7, .8, [SD-SMB-01.9](requirements/SD-SMB-01.md#requirements) | Source, intake and fetch ledger · [FIND-SMB-11](verification/smb-fetch-review.md#fixed-name) | [B-10, B-11, B-12 (.8–.9), C-04](requirements/SD-SMB-01.md#acceptance) |

[Review findings](verification/smb-fetch-review.md#decision) · [Decisions](adr/README.md) · [Exceptions](SECURITY-EXCEPTIONS.md)

Case IDs identify required checks. Current evidence is partial. FIND-SMB-01
on target cancellation and FIND-SMB-02 on rejection and recovery remain open.
See the [service review](verification/service-review.md) for all paths.

[Joint review and implementation plan](verification/smb-pilot-review.md) · [Shared capacity check](verification/smb-pilot-review.md#shared)

<a id="queue"></a>
## SD-SMB-02 · [Draft](requirements/SD-SMB-02.md#requirements)

[Assets](SECURITY-OBJECTIVES.md#queue) · [Threats](THREAT-REGISTER.md#queue) · [Risks](RISK-REGISTER.md#queue) · [Evidence](verification/smb-import-queue-review.md#decision)

| Asset and objective | Threat and risk | Clauses | Control | [Planned checks](requirements/SD-SMB-02.md#acceptance) |
|---|---|---|---|---|
| ASSET-SMB-05 → OBJ-SMB-05 | THR-SMB-08 → RISK-SMB-08 | .1, .3, .4, .6 | [Early rejection](verification/smb-import-queue-review.md#rejection) · Admission and disposition · [Notification](verification/smb-import-queue-review.md#escalation) · [Scheduling](verification/smb-import-queue-review.md#scheduling) · [Failure classification](verification/smb-import-queue-review.md#classification) · [FIND-SMB-03](verification/smb-import-queue-review.md#finding-03) | A-01–03, B-01–04, B-06, C-02 |
| ASSET-SMB-06 → OBJ-SMB-06 | THR-SMB-09 → RISK-SMB-09 | .2, .3, .6, .7 | [Source ownership and recovery](verification/smb-import-queue-review.md#ownership) · [Replay](verification/smb-import-queue-review.md#replay) · [FIND-SMB-13](verification/smb-import-queue-review.md#finding-13) | A-02, [B-01 (.2)](requirements/SD-SMB-02.md#acceptance), B-02–03, B-05, C-01–02 |
| ASSET-SMB-07 → OBJ-SMB-07 | THR-SMB-10 → RISK-SMB-10 | .1, .3, .5, .7, .8 | Per-source FIFO and merge policy · [Failure classification](verification/smb-import-queue-review.md#classification) · [Historical replay](verification/smb-import-queue-review.md#historical-replay) · [After expiry](verification/smb-import-queue-review.md#expired-replay) · [Missing timestamps](verification/smb-import-queue-review.md#missing-time) · [First insert](verification/smb-import-queue-review.md#first-insert) · [Supplier time](verification/smb-import-queue-review.md#supplier-time) | A-01–03, B-01–05, B-07–08, C-02 |
| ASSET-SMB-06/07 → OBJ-SMB-06/07 | THR-SMB-11 → RISK-SMB-11 | .4, .5 | [Early rejection](verification/smb-import-queue-review.md#rejection) · [Commit receipt](verification/smb-import-queue-review.md#receipt) · [FIND-SMB-04](verification/smb-import-queue-review.md#finding-04) · [B-04](verification/smb-import-queue-review.md#residual) | B-01, B-03–05, B-08, [C-01 (.4)](requirements/SD-SMB-02.md#acceptance) |
| ASSET-SMB-05/06 → OBJ-SMB-05/06 | THR-SMB-12 → RISK-SMB-12 | .6, .7 | SEC-LOG-1, OPS-10 · [Notification](verification/smb-import-queue-review.md#escalation) · [Replay](verification/smb-import-queue-review.md#replay) · [FIND-SMB-05](verification/smb-import-queue-review.md#finding-05) | A-03, B-05, C-01–02 |
| ASSET-SMB-05/06 → OBJ-SMB-05/06 | THR-SMB-13 → RISK-SMB-13 | .7 | [.7](verification/smb-import-queue-review.md#replay) · [FIND-SMB-04](verification/smb-import-queue-review.md#finding-04) · [FIND-SMB-12](verification/smb-import-queue-review.md#finding-12) | B-05, C-01 |
| ASSET-SMB-05/07 → OBJ-SMB-05/07 | THR-SMB-20 → RISK-SMB-20 | .1, .3, .6, .8 | Source binding and reconciliation · [Notification](verification/smb-import-queue-review.md#escalation) · [Scheduling](verification/smb-import-queue-review.md#scheduling) · [Failure classification](verification/smb-import-queue-review.md#classification) | A-02–03, B-02, B-06, B-08, C-02 |

The [risk column in SD-SMB-02](requirements/SD-SMB-02.md#requirements) defines direct links.
The possible supporting roles of .3 and .6 for RISK-SMB-09 and of .7 for
RISK-SMB-10 remain open. [Component checks](verification/smb-import-queue-review.md#local)
leave the two-source scenario B-01 and the target permissions in C-01 unverified.

<a id="copy"></a>
## [SD-SMB-03](requirements/SD-SMB-03.md#requirements)

[DFD](THREAT-MODEL.md#copy) · [STRIDE](THREAT-REGISTER.md#copy) · [RISK](RISK-REGISTER.md#copy) · [A/B/C](requirements/SD-SMB-03.md#acceptance) · [FIND](verification/smb-import-copy-review.md#decision)

| Asset and objective | Scenario | Clauses | Planned checks | Review |
|---|---|---|---|---|
| ASSET-SMB-08 → OBJ-SMB-08 | THR-SMB-14 → RISK-SMB-14 | .1 | A-01, B-01, C-01 | FIND-SMB-06 |
| ASSET-SMB-08 → OBJ-SMB-08 | THR-SMB-15 → RISK-SMB-15 | .2 | A-02, B-01 | FIND-SMB-07 |
| ASSET-SMB-09/10 → OBJ-SMB-09/10 | THR-SMB-16 → RISK-SMB-16 | .3, .6, .7 | A-03, B-02, B-04 | FIND-SMB-08 |
| ASSET-SMB-09 → OBJ-SMB-09 | THR-SMB-17 → RISK-SMB-17 | .4, .7 | A-04, B-03, B-05, C-01–02 | FIND-SMB-08 · [G06](verification/smb-pilot-review.md#g06) |
| ASSET-SMB-09 → OBJ-SMB-09 | THR-SMB-18 → RISK-SMB-18 | .5, .7 | A-05, B-02–05, C-02 | FIND-SMB-09 · [G06](verification/smb-pilot-review.md#g06) |
| ASSET-SMB-10 → OBJ-SMB-10 | THR-SMB-19 → RISK-SMB-19 | .6, .7 | B-04, C-02 | [FIND-SMB-10](verification/smb-import-copy-review.md#residual) |

<a id="doc"></a>
## [SD-DOC-01](requirements/SD-DOC-01.md#requirements) · [Review](verification/document-intake-review.md#decision)

| [Objective](SECURITY-OBJECTIVES.md#doc) | [Scenario](THREAT-REGISTER.md#doc) → [risk](RISK-REGISTER.md#doc) | Clause | [Cases](requirements/SD-DOC-01.md#acceptance) | Evidence gap |
|---|---|---|---|---|
| ASSET-DOC-01 → OBJ-DOC-01 | THR-DOC-01 → RISK-DOC-01 | .1 | A-01, B-01, C-01 | FIND-DOC-01 |
| ASSET-DOC-02 → OBJ-DOC-02 | THR-DOC-02 → RISK-DOC-02 | .2, .5 | A-02, B-02, C-01 | FIND-DOC-01 |
| ASSET-DOC-02 → OBJ-DOC-02 | THR-DOC-03 → RISK-DOC-03 | .3 | A-03, C-01 | FIND-DOC-01 |
| ASSET-DOC-03 → OBJ-DOC-03 | THR-DOC-04 → RISK-DOC-04 | .4, .5 | A-04, B-01, B-02, B-03 | FIND-DOC-02 · [G01](verification/state-02-review.md#g01) · [D1](verification/document-intake-review.md#residual) · [D5 B-03](verification/doc-05-review.md#preview) |

<!-- service-review -->
<a id="doc-02"></a>
## [SD-DOC-02](requirements/SD-DOC-02.md) · Inspect and resume document admissions

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-DOC-21 → OBJ-DOC-21 | THR-DOC-21 → RISK-DOC-21 | [SD-DOC-02.1](requirements/SD-DOC-02.md#requirements) | [B-01, C-01](requirements/SD-DOC-02.md#acceptance) | [FIND-DOC-21](verification/doc-02-review.md#evidence) · [G08](verification/ops-05-review.md#g08) · [D2](verification/doc-02-review.md#residual) |
| ASSET-DOC-22 → OBJ-DOC-22 | THR-DOC-22 → RISK-DOC-22 | [SD-DOC-02.2](requirements/SD-DOC-02.md#requirements) | [B-02, C-01](requirements/SD-DOC-02.md#acceptance) | [FIND-DOC-21](verification/doc-02-review.md#evidence) · [G08](verification/ops-05-review.md#g08) · [FIND-DOC-22](verification/doc-02-review.md#access) |

<a id="doc-03"></a>
## [SD-DOC-03](requirements/SD-DOC-03.md) · Inbox ownership and disposition

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-DOC-31 → OBJ-DOC-31 | THR-DOC-31 → RISK-DOC-31 | [SD-DOC-03.1](requirements/SD-DOC-03.md#requirements) | [B-01, C-01](requirements/SD-DOC-03.md#acceptance) | [FIND-DOC-31](verification/doc-03-review.md#evidence) · [D3](verification/doc-03-review.md#residual) |
| ASSET-DOC-32 → OBJ-DOC-32 | THR-DOC-32 → RISK-DOC-32 | [SD-DOC-03.2](requirements/SD-DOC-03.md#requirements) | [B-02, C-01](requirements/SD-DOC-03.md#acceptance) | [FIND-DOC-31](verification/doc-03-review.md#evidence) · [D3](verification/doc-03-review.md#residual) |
| ASSET-DOC-33 → OBJ-DOC-33 | THR-DOC-33 → RISK-DOC-33 | [SD-DOC-03.3](requirements/SD-DOC-03.md#requirements) | [B-03, C-01](requirements/SD-DOC-03.md#acceptance) | [FIND-DOC-33](verification/doc-03-review.md#disposition) |

<a id="doc-04"></a>
## [SD-DOC-04](requirements/SD-DOC-04.md) · IOC extraction and attribution

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-DOC-41 → OBJ-DOC-41 | THR-DOC-41 → RISK-DOC-41 | [SD-DOC-04.1](requirements/SD-DOC-04.md#requirements) | [B-01, C-01](requirements/SD-DOC-04.md#acceptance) | [FIND-DOC-41](verification/doc-04-review.md#evidence) · [D4](verification/doc-04-review.md#local) |
| ASSET-DOC-42 → OBJ-DOC-42 | THR-DOC-42 → RISK-DOC-42 | [SD-DOC-04.2](requirements/SD-DOC-04.md#requirements) | [B-02, C-01](requirements/SD-DOC-04.md#acceptance) | [FIND-DOC-41](verification/doc-04-review.md#evidence) · [D4](verification/doc-04-review.md#local) |
| ASSET-DOC-43 → OBJ-DOC-43 | THR-DOC-43 → RISK-DOC-43 | [SD-DOC-04.3](requirements/SD-DOC-04.md#requirements) | [B-03, C-01](requirements/SD-DOC-04.md#acceptance) | [FIND-DOC-43](verification/doc-04-review.md#scope-check) |

<a id="doc-05"></a>
## [SD-DOC-05](requirements/SD-DOC-05.md) · Plan execution and write eligibility

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-DOC-51 → OBJ-DOC-51 | THR-DOC-51 → RISK-DOC-51 | [SD-DOC-05.1](requirements/SD-DOC-05.md#requirements) | [B-01, C-01](requirements/SD-DOC-05.md#acceptance) | [FIND-DOC-51](verification/doc-05-review.md#evidence) · [D5](verification/doc-05-review.md#policy) |
| ASSET-DOC-52 → OBJ-DOC-52 | THR-DOC-52 → RISK-DOC-52 | [SD-DOC-05.2](requirements/SD-DOC-05.md#requirements) | [B-02, B-03, C-01](requirements/SD-DOC-05.md#acceptance) | [FIND-DOC-51](verification/doc-05-review.md#evidence) · [D5](verification/doc-05-review.md#policy) · [FIND-DOC-53](verification/doc-05-review.md#preview) |
| ASSET-DOC-53 → OBJ-DOC-53 | THR-DOC-53 → RISK-DOC-53 | [SD-DOC-05.3](requirements/SD-DOC-05.md#requirements) | [B-03, C-01](requirements/SD-DOC-05.md#acceptance) | [FIND-DOC-53](verification/doc-05-review.md#preview) |

<a id="csv-01"></a>
## [SD-CSV-01](requirements/SD-CSV-01.md) · Local CSV ownership and snapshot

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-CSV-11 → OBJ-CSV-11 | THR-CSV-11 → RISK-CSV-11 | [SD-CSV-01.1](requirements/SD-CSV-01.md#requirements) | [B-01, C-01](requirements/SD-CSV-01.md#acceptance) | [FIND-CSV-11](verification/csv-01-review.md#evidence) · [B-01](verification/csv-01-review.md#local) · [FIND-SMB-13](verification/smb-import-queue-review.md#finding-13) |
| ASSET-CSV-12 → OBJ-CSV-12 | THR-CSV-12 → RISK-CSV-12 | [SD-CSV-01.2](requirements/SD-CSV-01.md#requirements) | [B-02, C-01](requirements/SD-CSV-01.md#acceptance) | [FIND-CSV-11](verification/csv-01-review.md#evidence) · [B-02](verification/csv-01-review.md#queue) · [FIND-SMB-03](verification/smb-import-queue-review.md#finding-03) |

<a id="csv-02"></a>
## [SD-CSV-02](requirements/SD-CSV-02.md) · CSV recognition and preview

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-CSV-21 → OBJ-CSV-21 | THR-CSV-21 → RISK-CSV-21 | [SD-CSV-02.1](requirements/SD-CSV-02.md#requirements) | [B-01, C-01](requirements/SD-CSV-02.md#acceptance) | [FIND-CSV-21](verification/csv-02-review.md#evidence) · [B-01/B-02](verification/csv-02-review.md#local) |
| ASSET-CSV-22 → OBJ-CSV-22 | THR-CSV-22 → RISK-CSV-22 | [SD-CSV-02.2](requirements/SD-CSV-02.md#requirements) | [B-02, C-01](requirements/SD-CSV-02.md#acceptance) | [FIND-CSV-21](verification/csv-02-review.md#evidence) · [CLI effects](verification/csv-02-review.md#preview) · [B-02](verification/csv-02-review.md#local) |
| ASSET-CSV-23 → OBJ-CSV-23 | THR-CSV-23 → RISK-CSV-23 | [SD-CSV-02.3](requirements/SD-CSV-02.md#requirements) | [B-03, C-01](requirements/SD-CSV-02.md#acceptance) | [FIND-CSV-23](verification/csv-02-review.md#evidence) · [G03](verification/csv-02-review.md#g03) |

<a id="csv-03"></a>
## [SD-CSV-03](requirements/SD-CSV-03.md) · Import authority and canonical commit

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-CSV-31 → OBJ-CSV-31 | THR-CSV-31 → RISK-CSV-31 | [SD-CSV-03.1](requirements/SD-CSV-03.md#requirements) | [B-01, C-01](requirements/SD-CSV-03.md#acceptance) | [FIND-CSV-31](verification/csv-03-review.md#evidence) · [C3](verification/csv-03-review.md#residual) |
| ASSET-CSV-32 → OBJ-CSV-32 | THR-CSV-32 → RISK-CSV-32 | [SD-CSV-03.2](requirements/SD-CSV-03.md#requirements) | [B-02, C-01](requirements/SD-CSV-03.md#acceptance) | [FIND-CSV-31](verification/csv-03-review.md#evidence) · [G01](verification/state-02-review.md#g01) · [C3](verification/csv-03-review.md#residual) |

<a id="csv-04"></a>
## [SD-CSV-04](requirements/SD-CSV-04.md) · Import status and operator replay

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-CSV-41 → OBJ-CSV-41 | THR-CSV-41 → RISK-CSV-41 | [SD-CSV-04.1](requirements/SD-CSV-04.md#requirements) | [B-01, C-01](requirements/SD-CSV-04.md#acceptance) | [Pending](verification/csv-04-review.md#evidence) · [G08](verification/ops-05-review.md#g08) · [B-01](verification/csv-04-review.md#status) |
| ASSET-CSV-42 → OBJ-CSV-42 | THR-CSV-42 → RISK-CSV-42 | [SD-CSV-04.2](requirements/SD-CSV-04.md#requirements) | [B-02, C-01](requirements/SD-CSV-04.md#acceptance) | [Pending](verification/csv-04-review.md#evidence) · [G08](verification/ops-05-review.md#g08) · [FIND-CSV-42](verification/csv-04-review.md#replay) · [Expiry](verification/csv-04-review.md#expiry) · [FIND-SMB-04](verification/smb-import-queue-review.md#finding-04) |
| ASSET-CSV-43 → OBJ-CSV-43 | THR-CSV-43 → RISK-CSV-43 | [SD-CSV-04.3](requirements/SD-CSV-04.md#requirements) | [B-03, C-01](requirements/SD-CSV-04.md#acceptance) | [FIND-CSV-41](verification/csv-04-review.md#evidence) · [G08](verification/csv-04-review.md#g08) · [B-03](verification/csv-04-review.md#status) · [integration evidence](verification/csv-04-review.md#ops-10-integration) |

<a id="state-01"></a>
## [SD-STATE-01](requirements/SD-STATE-01.md) · Canonical writes

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-STATE-11 → OBJ-STATE-11 | THR-STATE-11 → RISK-STATE-11 | [SD-STATE-01.1](requirements/SD-STATE-01.md#requirements) | [B-01, C-01](requirements/SD-STATE-01.md#acceptance) | [FIND-STATE-11](verification/state-01-review.md#evidence) · [G07](verification/state-01-review.md#g07) · [B-01](verification/state-01-review.md#local) |
| ASSET-STATE-12 → OBJ-STATE-12 | THR-STATE-12 → RISK-STATE-12 | [SD-STATE-01.2](requirements/SD-STATE-01.md#requirements) | [B-02, C-01](requirements/SD-STATE-01.md#acceptance) | [FIND-STATE-11](verification/state-01-review.md#evidence) · [G01](verification/state-02-review.md#g01) · [FIND-STATE-12](verification/state-01-review.md#local) |

<a id="state-02"></a>
## [SD-STATE-02](requirements/SD-STATE-02.md) · Recovering durable admissions

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-STATE-21 → OBJ-STATE-21 | THR-STATE-21 → RISK-STATE-21 | [SD-STATE-02.1](requirements/SD-STATE-02.md#requirements) | [B-01, C-01](requirements/SD-STATE-02.md#acceptance) | [FIND-STATE-21](verification/state-02-review.md#evidence) · [G01](verification/state-02-review.md#g01) · [P2](verification/state-02-review.md#residual) |
| ASSET-STATE-22 → OBJ-STATE-22 | THR-STATE-22 → RISK-STATE-22 | [SD-STATE-02.2](requirements/SD-STATE-02.md#requirements) | [B-02, C-01](requirements/SD-STATE-02.md#acceptance) | [FIND-STATE-21](verification/state-02-review.md#evidence) · [P2](verification/state-02-review.md#residual) |

<a id="state-03"></a>
## [SD-STATE-03](requirements/SD-STATE-03.md) · Database upgrade and restore

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-STATE-31 → OBJ-STATE-31 | THR-STATE-31 → RISK-STATE-31 | [SD-STATE-03.1](requirements/SD-STATE-03.md#requirements) | [B-01, C-01](requirements/SD-STATE-03.md#acceptance) | [FIND-STATE-31](verification/state-03-review.md#evidence) · [B-01](verification/state-03-review.md#interruption) |
| ASSET-STATE-32 → OBJ-STATE-32 | THR-STATE-32 → RISK-STATE-32 | [SD-STATE-03.2](requirements/SD-STATE-03.md#requirements) | [B-02, C-01](requirements/SD-STATE-03.md#acceptance) | [FIND-STATE-31](verification/state-03-review.md#evidence) · [G04](verification/state-03-review.md#g04) · [B-02](verification/state-03-review.md#restore-set) |
| ASSET-STATE-33 → OBJ-STATE-33 | THR-STATE-33 → RISK-STATE-33 | [SD-STATE-03.3](requirements/SD-STATE-03.md#requirements) | [B-03, C-01](requirements/SD-STATE-03.md#acceptance) | [FIND-STATE-33](verification/state-03-review.md#evidence) · [G07](verification/state-03-review.md#g07) · [B-03](verification/state-03-review.md#restore-set) |

<a id="state-04"></a>
## [SD-STATE-04](requirements/SD-STATE-04.md) · Validity and time admission

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-STATE-41 → OBJ-STATE-41 | THR-STATE-41 → RISK-STATE-41 | [SD-STATE-04.1](requirements/SD-STATE-04.md#requirements) | [B-01, C-01](requirements/SD-STATE-04.md#acceptance) | [FIND-STATE-41](verification/state-04-review.md#evidence) · [P4](verification/state-04-review.md#residual) |
| ASSET-STATE-42 → OBJ-STATE-42 | THR-STATE-42 → RISK-STATE-42 | [SD-STATE-04.2](requirements/SD-STATE-04.md#requirements) | [B-02, C-01](requirements/SD-STATE-04.md#acceptance) | [FIND-STATE-41](verification/state-04-review.md#evidence) · [D5 B-03](verification/doc-05-review.md#preview) |

<a id="state-05"></a>
## [SD-STATE-05](requirements/SD-STATE-05.md) · Evidence retention and cleanup

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-STATE-51 → OBJ-STATE-51 | THR-STATE-51 → RISK-STATE-51 | [SD-STATE-05.1](requirements/SD-STATE-05.md#requirements) | [B-01, B-03, C-01](requirements/SD-STATE-05.md#acceptance) | [FIND-STATE-51](verification/state-05-review.md#evidence) · [FIND-STATE-52](verification/state-05-review.md#replay) · [B-01](verification/state-05-review.md#slices) |
| ASSET-STATE-52 → OBJ-STATE-52 | THR-STATE-52 → RISK-STATE-52 | [SD-STATE-05.2](requirements/SD-STATE-05.md#requirements) | [B-02, C-01](requirements/SD-STATE-05.md#acceptance) | [FIND-STATE-51](verification/state-05-review.md#evidence) · [FIND-STATE-53](verification/state-05-review.md#batches) |

<a id="state-06"></a>
## [SD-STATE-06](requirements/SD-STATE-06.md) · Control events and reconciliation

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-STATE-61 → OBJ-STATE-61 | THR-STATE-61 → RISK-STATE-61 | [SD-STATE-06.1](requirements/SD-STATE-06.md#requirements) | [B-01, C-01](requirements/SD-STATE-06.md#acceptance) | [FIND-STATE-61](verification/state-06-review.md#evidence) · [B-01](verification/state-06-review.md#delivery) |
| ASSET-STATE-62 → OBJ-STATE-62 | THR-STATE-62 → RISK-STATE-62 | [SD-STATE-06.2](requirements/SD-STATE-06.md#requirements) | [B-02, C-01](requirements/SD-STATE-06.md#acceptance) | [FIND-STATE-61](verification/state-06-review.md#evidence) · [B-02](verification/state-06-review.md#shutdown) |

<a id="out-01"></a>
## [SD-OUT-01](requirements/SD-OUT-01.md) · Mutable CSV projection

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-OUT-11 → OBJ-OUT-11 | THR-OUT-11 → RISK-OUT-11 | [SD-OUT-01.1](requirements/SD-OUT-01.md#requirements) | [B-01, C-01](requirements/SD-OUT-01.md#acceptance) | [FIND-OUT-11](verification/out-01-review.md#evidence) · [B-01](verification/out-01-review.md#generation) |
| ASSET-OUT-12 → OBJ-OUT-12 | THR-OUT-12 → RISK-OUT-12 | [SD-OUT-01.2](requirements/SD-OUT-01.md#requirements) | [B-02, C-01](requirements/SD-OUT-01.md#acceptance) | [FIND-OUT-11](verification/out-01-review.md#evidence) · [G03](verification/csv-02-review.md#g03) · [B-02](verification/out-01-review.md#dialect) |

<a id="out-02"></a>
## [SD-OUT-02](requirements/SD-OUT-02.md) · Immutable export and identity

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-OUT-21 → OBJ-OUT-21 | THR-OUT-21 → RISK-OUT-21 | [SD-OUT-02.1](requirements/SD-OUT-02.md#requirements) | [B-01, C-01](requirements/SD-OUT-02.md#acceptance) | [FIND-OUT-21](verification/out-02-review.md#evidence) · [G05](verification/out-03-review.md#g05) · [E2](verification/out-02-review.md#residual) |
| ASSET-OUT-22 → OBJ-OUT-22 | THR-OUT-22 → RISK-OUT-22 | [SD-OUT-02.2](requirements/SD-OUT-02.md#requirements) | [B-02, C-01](requirements/SD-OUT-02.md#acceptance) | [FIND-OUT-21](verification/out-02-review.md#evidence) |

<a id="out-03"></a>
## [SD-OUT-03](requirements/SD-OUT-03.md) · SMB publication and receiver trust

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-OUT-31 → OBJ-OUT-31 | THR-OUT-31 → RISK-OUT-31 | [SD-OUT-03.1](requirements/SD-OUT-03.md#requirements) | [B-01, C-01](requirements/SD-OUT-03.md#acceptance) | [FIND-OUT-31](verification/out-03-review.md#evidence) · [G05](verification/out-03-review.md#g05) · [B-01](verification/out-03-review.md#receipt) |
| ASSET-OUT-32 → OBJ-OUT-32 | THR-OUT-32 → RISK-OUT-32 | [SD-OUT-03.2](requirements/SD-OUT-03.md#requirements) | [B-02, C-01](requirements/SD-OUT-03.md#acceptance) | [FIND-OUT-31](verification/out-03-review.md#evidence) · [FIND-OUT-32](verification/out-03-review.md#binding) |
| ASSET-OUT-33 → OBJ-OUT-33 | THR-OUT-33 → RISK-OUT-33 | [SD-OUT-03.3](requirements/SD-OUT-03.md#requirements) | [B-03, C-01](requirements/SD-OUT-03.md#acceptance) | [FIND-OUT-33](verification/out-03-review.md#evidence) · [G05](verification/out-03-review.md#g05) · [B-03](verification/out-03-review.md#history-check) |

<a id="out-04"></a>
## [SD-OUT-04](requirements/SD-OUT-04.md) · IOC eligibility by purpose

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-OUT-41 → OBJ-OUT-41 | THR-OUT-41 → RISK-OUT-41 | [SD-OUT-04.1](requirements/SD-OUT-04.md#requirements) | [B-01, C-01](requirements/SD-OUT-04.md#acceptance) | [FIND-OUT-41](verification/out-04-review.md#evidence) |
| ASSET-OUT-42 → OBJ-OUT-42 | THR-OUT-42 → RISK-OUT-42 | [SD-OUT-04.2](requirements/SD-OUT-04.md#requirements) | [B-02, C-01](requirements/SD-OUT-04.md#acceptance) | [FIND-OUT-42](verification/out-04-review.md#evidence) |
| ASSET-OUT-43 → OBJ-OUT-43 | THR-OUT-43 → RISK-OUT-43 | [SD-OUT-04.1](requirements/SD-OUT-04.md#requirements) | [B-03, C-01](requirements/SD-OUT-04.md#acceptance) | [FIND-OUT-43](verification/out-04-review.md#fields) |

<a id="ops-01"></a>
## [SD-OPS-01](requirements/SD-OPS-01.md) · Effective configuration

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-OPS-11 → OBJ-OPS-11 | THR-OPS-11 → RISK-OPS-11 | [SD-OPS-01.1](requirements/SD-OPS-01.md#requirements) | [B-01, C-01](requirements/SD-OPS-01.md#acceptance) | [FIND-OPS-11](verification/ops-01-review.md#evidence) · [O1](verification/ops-01-review.md#residual) |
| ASSET-OPS-12 → OBJ-OPS-12 | THR-OPS-12 → RISK-OPS-12 | [SD-OPS-01.2](requirements/SD-OPS-01.md#requirements) | [B-02, C-01](requirements/SD-OPS-01.md#acceptance) | [FIND-OPS-11](verification/ops-01-review.md#evidence) · [G08](verification/ops-01-review.md#g08) · [O1](verification/ops-01-review.md#residual) |

<a id="ops-02"></a>
## [SD-OPS-02](requirements/SD-OPS-02.md) · Configuration activation

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-OPS-21 → OBJ-OPS-21 | THR-OPS-21 → RISK-OPS-21 | [SD-OPS-02.1](requirements/SD-OPS-02.md#requirements) | [B-01, C-01](requirements/SD-OPS-02.md#acceptance) | [FIND-OPS-21](verification/ops-02-review.md#evidence) · [FIND-OPS-22](verification/ops-02-review.md#profile) |
| ASSET-OPS-22 → OBJ-OPS-22 | THR-OPS-22 → RISK-OPS-22 | [SD-OPS-02.2](requirements/SD-OPS-02.md#requirements) | [B-02, C-01](requirements/SD-OPS-02.md#acceptance) | [FIND-OPS-21](verification/ops-02-review.md#evidence) · [FIND-OPS-23](verification/ops-02-review.md#rollback) |

<a id="ops-03"></a>
## [SD-OPS-03](requirements/SD-OPS-03.md) · Shared SMB policy

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-OPS-31 → OBJ-OPS-31 | THR-OPS-31 → RISK-OPS-31 | [SD-OPS-03.1](requirements/SD-OPS-03.md#requirements) | [B-01, C-01](requirements/SD-OPS-03.md#acceptance) | [FIND-OPS-31](verification/ops-03-review.md#evidence) · [O3](verification/ops-03-review.md#residual) |
| ASSET-OPS-32 → OBJ-OPS-32 | THR-OPS-32 → RISK-OPS-32 | [SD-OPS-03.2](requirements/SD-OPS-03.md#requirements) | [B-02, C-01](requirements/SD-OPS-03.md#acceptance) | [FIND-OPS-31](verification/ops-03-review.md#evidence) · [O3](verification/ops-03-review.md#residual) |
| ASSET-OPS-33 → OBJ-OPS-33 | THR-OPS-33 → RISK-OPS-33 | [SD-OPS-03.3](requirements/SD-OPS-03.md#requirements) | [B-03, C-01](requirements/SD-OPS-03.md#acceptance) | [FIND-OPS-33](verification/ops-03-review.md#evidence) · [G05](verification/ops-03-review.md#g05) |

<a id="ops-04"></a>
## [SD-OPS-04](requirements/SD-OPS-04.md) · Operational health signals

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-OPS-41 → OBJ-OPS-41 | THR-OPS-41 → RISK-OPS-41 | [SD-OPS-04.1](requirements/SD-OPS-04.md#requirements) | [B-01, C-01](requirements/SD-OPS-04.md#acceptance) | [FIND-OPS-41](verification/ops-04-review.md#evidence) · [G08](verification/ops-05-review.md#g08) · [Listener](verification/ops-04-review.md#aggregate) |
| ASSET-OPS-42 → OBJ-OPS-42 | THR-OPS-42 → RISK-OPS-42 | [SD-OPS-04.2](requirements/SD-OPS-04.md#requirements) | [B-02, C-01](requirements/SD-OPS-04.md#acceptance) | [FIND-OPS-41](verification/ops-04-review.md#evidence) · [B-02 · OPS-10](verification/ops-04-review.md#aggregate) · [FIND-OPS-42](verification/ops-04-review.md#callers) · [Activation](verification/ops-04-review.md#activation) |
| ASSET-OPS-43 → OBJ-OPS-43 | THR-OPS-43 → RISK-OPS-43 | [SD-OPS-04.3](requirements/SD-OPS-04.md#requirements) | [B-03, C-01](requirements/SD-OPS-04.md#acceptance) | [FIND-OPS-43](verification/ops-04-review.md#callers) |

<a id="ops-05"></a>
## [SD-OPS-05](requirements/SD-OPS-05.md) · Diagnostic disclosure

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-OPS-51 → OBJ-OPS-51 | THR-OPS-51 → RISK-OPS-51 | [SD-OPS-05.1](requirements/SD-OPS-05.md#requirements) | [B-01, C-01](requirements/SD-OPS-05.md#acceptance) | [FIND-OPS-51](verification/ops-05-review.md#evidence) · [FIND-OPS-54](verification/ops-05-review.md#outputs) |
| ASSET-OPS-52 → OBJ-OPS-52 | THR-OPS-52 → RISK-OPS-52 | [SD-OPS-05.2](requirements/SD-OPS-05.md#requirements) | [B-02, C-01](requirements/SD-OPS-05.md#acceptance) | [FIND-OPS-51](verification/ops-05-review.md#evidence) · [B-02 · TRACE](verification/ops-05-review.md#outputs) |
| ASSET-OPS-53 → OBJ-OPS-53 | THR-OPS-53 → RISK-OPS-53 | [SD-OPS-05.3](requirements/SD-OPS-05.md#requirements) | [B-03, C-01](requirements/SD-OPS-05.md#acceptance) | [FIND-OPS-53](verification/ops-05-review.md#evidence) · [G08](verification/ops-05-review.md#g08) · [Exception boundaries](verification/ops-05-review.md#outputs) |

<a id="ops-06"></a>
## [SD-OPS-06](requirements/SD-OPS-06.md) · Installed execution boundary

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-OPS-61 → OBJ-OPS-61 | THR-OPS-61 → RISK-OPS-61 | [SD-OPS-06.1](requirements/SD-OPS-06.md#requirements) | [B-01, C-01](requirements/SD-OPS-06.md#acceptance) | [FIND-OPS-61](verification/ops-06-review.md#evidence) · [O6](verification/ops-06-review.md#residual) |
| ASSET-OPS-62 → OBJ-OPS-62 | THR-OPS-62 → RISK-OPS-62 | [SD-OPS-06.2](requirements/SD-OPS-06.md#requirements) | [B-02, C-01](requirements/SD-OPS-06.md#acceptance) | [FIND-OPS-61](verification/ops-06-review.md#evidence) |
| ASSET-OPS-63 → OBJ-OPS-63 | THR-OPS-63 → RISK-OPS-63 | [SD-OPS-06.3](requirements/SD-OPS-06.md#requirements) | [B-03, C-01](requirements/SD-OPS-06.md#acceptance) | [FIND-OPS-63](verification/ops-06-review.md#advisories) |

<a id="ops-07"></a>
## [SD-OPS-07](requirements/SD-OPS-07.md) · Upgrade, recovery and removal

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-OPS-71 → OBJ-OPS-71 | THR-OPS-71 → RISK-OPS-71 | [SD-OPS-07.1](requirements/SD-OPS-07.md#requirements) | [B-01, C-01](requirements/SD-OPS-07.md#acceptance) | [FIND-OPS-72](verification/ops-07-review.md#installer-recovery) · [G04](verification/state-03-review.md#g04) · [Restart](verification/ops-07-review.md#restart) |
| ASSET-OPS-72 → OBJ-OPS-72 | THR-OPS-72 → RISK-OPS-72 | [SD-OPS-07.2](requirements/SD-OPS-07.md#requirements) | [B-02, C-01](requirements/SD-OPS-07.md#acceptance) | [FIND-OPS-71](verification/ops-07-review.md#evidence) · [G04](verification/state-03-review.md#g04) · [Removal](verification/ops-07-review.md#removal) · [External copy](verification/ops-07-review.md#external) |

<a id="lib-01"></a>
## [SD-LIB-01](requirements/SD-LIB-01.md) · Keyed execution and event callbacks

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-LIB-11 → OBJ-LIB-11 | THR-LIB-11 → RISK-LIB-11 | [SD-LIB-01.1](requirements/SD-LIB-01.md#requirements) | [B-01, C-01](requirements/SD-LIB-01.md#acceptance) | [FIND-LIB-11](verification/lib-01-review.md#evidence) · [B-01](verification/lib-01-review.md#admission) |
| ASSET-LIB-12 → OBJ-LIB-12 | THR-LIB-12 → RISK-LIB-12 | [SD-LIB-01.2](requirements/SD-LIB-01.md#requirements) | [B-02, C-01](requirements/SD-LIB-01.md#acceptance) | [FIND-LIB-11](verification/lib-01-review.md#evidence) · [B-02](verification/lib-01-review.md#restart) |

<a id="lib-02"></a>
## [SD-LIB-02](requirements/SD-LIB-02.md) · Diagnostic and logging contracts

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-LIB-21 → OBJ-LIB-21 | THR-LIB-21 → RISK-LIB-21 | [SD-LIB-02.1](requirements/SD-LIB-02.md#requirements) | [B-01, C-01](requirements/SD-LIB-02.md#acceptance) | [FIND-LIB-21](verification/lib-02-review.md#evidence) · [B-01](verification/lib-02-review.md#counts) |
| ASSET-LIB-22 → OBJ-LIB-22 | THR-LIB-22 → RISK-LIB-22 | [SD-LIB-02.2](requirements/SD-LIB-02.md#requirements) | [B-02, C-01](requirements/SD-LIB-02.md#acceptance) | [FIND-LIB-21](verification/lib-02-review.md#evidence) · [B-02](verification/lib-02-review.md#context) |

<a id="lib-03"></a>
## [SD-LIB-03](requirements/SD-LIB-03.md) · Configuration inspection API

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-LIB-31 → OBJ-LIB-31 | THR-LIB-31 → RISK-LIB-31 | [SD-LIB-03.1](requirements/SD-LIB-03.md#requirements) | [B-01, C-01](requirements/SD-LIB-03.md#acceptance) | [FIND-LIB-31](verification/lib-03-review.md#evidence) · [G08](verification/ops-01-review.md#g08) · [Binding](verification/lib-03-review.md#binding) |
| ASSET-LIB-32 → OBJ-LIB-32 | THR-LIB-32 → RISK-LIB-32 | [SD-LIB-03.2](requirements/SD-LIB-03.md#requirements) | [B-02, C-01](requirements/SD-LIB-03.md#acceptance) | [FIND-LIB-31](verification/lib-03-review.md#evidence) · [Output](verification/lib-03-review.md#names) |

<a id="lib-04"></a>
## [SD-LIB-04](requirements/SD-LIB-04.md) · Time evidence and recovery API

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-LIB-41 → OBJ-LIB-41 | THR-LIB-41 → RISK-LIB-41 | [SD-LIB-04.1](requirements/SD-LIB-04.md#requirements) | [B-01, C-01](requirements/SD-LIB-04.md#acceptance) | [FIND-LIB-41](verification/lib-04-review.md#evidence) · [L4](verification/lib-04-review.md#residual) |
| ASSET-LIB-42 → OBJ-LIB-42 | THR-LIB-42 → RISK-LIB-42 | [SD-LIB-04.2](requirements/SD-LIB-04.md#requirements) | [B-02, C-01](requirements/SD-LIB-04.md#acceptance) | [FIND-LIB-41](verification/lib-04-review.md#evidence) · [L4](verification/lib-04-review.md#residual) |

<a id="build-01"></a>
## [SD-BUILD-01](requirements/SD-BUILD-01.md) · Build inputs and executable dependencies

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-BUILD-11 → OBJ-BUILD-11 | THR-BUILD-11 → RISK-BUILD-11 | [SD-BUILD-01.1](requirements/SD-BUILD-01.md#requirements) | [B-01, C-01](requirements/SD-BUILD-01.md#acceptance) | [FIND-BUILD-11](verification/build-01-review.md#evidence) · [BLD1](verification/build-01-review.md#residual) |
| ASSET-BUILD-12 → OBJ-BUILD-12 | THR-BUILD-12 → RISK-BUILD-12 | [SD-BUILD-01.2](requirements/SD-BUILD-01.md#requirements) | [B-02, C-01](requirements/SD-BUILD-01.md#acceptance) | [FIND-BUILD-11](verification/build-01-review.md#evidence) · [BLD1](verification/build-01-review.md#residual) |

<a id="build-02"></a>
## [SD-BUILD-02](requirements/SD-BUILD-02.md) · CI authority and report handoff

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-BUILD-21 → OBJ-BUILD-21 | THR-BUILD-21 → RISK-BUILD-21 | [SD-BUILD-02.1](requirements/SD-BUILD-02.md#requirements) | [B-01, C-01](requirements/SD-BUILD-02.md#acceptance) | [FIND-BUILD-21](verification/build-02-review.md#evidence) · [BLD2](verification/build-02-review.md#residual) |
| ASSET-BUILD-22 → OBJ-BUILD-22 | THR-BUILD-22 → RISK-BUILD-22 | [SD-BUILD-02.2](requirements/SD-BUILD-02.md#requirements) | [B-02, C-01](requirements/SD-BUILD-02.md#acceptance) | [FIND-BUILD-21](verification/build-02-review.md#evidence) · [BLD2](verification/build-02-review.md#residual) |
| ASSET-BUILD-23 → OBJ-BUILD-23 | THR-BUILD-23 → RISK-BUILD-23 | [SD-BUILD-02.3](requirements/SD-BUILD-02.md#requirements) | [B-03, C-01](requirements/SD-BUILD-02.md#acceptance) | [FIND-BUILD-23](verification/build-02-review.md#policy-change) |

[Issue intake and publication](verification/github-issues-review.md) also uses SD-BUILD-02.1 for job authority and .2 for plan freshness. Production qualification remains open.

<a id="build-03"></a>
## [SD-BUILD-03](requirements/SD-BUILD-03.md) · Dependency assessment

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-BUILD-31 → OBJ-BUILD-31 | THR-BUILD-31 → RISK-BUILD-31 | [SD-BUILD-03.1](requirements/SD-BUILD-03.md#requirements) | [B-01, C-01](requirements/SD-BUILD-03.md#acceptance) | [FIND-BUILD-31](verification/build-03-review.md#evidence) · [Reports](verification/build-03-review.md#reports) |
| ASSET-BUILD-32 → OBJ-BUILD-32 | THR-BUILD-32 → RISK-BUILD-32 | [SD-BUILD-03.2](requirements/SD-BUILD-03.md#requirements) | [B-02, C-01](requirements/SD-BUILD-03.md#acceptance) | [FIND-BUILD-31](verification/build-03-review.md#evidence) · [Refresh](verification/build-03-review.md#refresh) |

<a id="build-04"></a>
## [SD-BUILD-04](requirements/SD-BUILD-04.md) · Application release identity

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-BUILD-41 → OBJ-BUILD-41 | THR-BUILD-41 → RISK-BUILD-41 | [SD-BUILD-04.1](requirements/SD-BUILD-04.md#requirements) | [B-01, C-01](requirements/SD-BUILD-04.md#acceptance) | [FIND-BUILD-41](verification/build-04-review.md#evidence) · [BLD4](verification/build-04-review.md#residual) |
| ASSET-BUILD-42 → OBJ-BUILD-42 | THR-BUILD-42 → RISK-BUILD-42 | [SD-BUILD-04.2](requirements/SD-BUILD-04.md#requirements) | [B-02, C-01](requirements/SD-BUILD-04.md#acceptance) | [FIND-BUILD-41](verification/build-04-review.md#g09) |
| ASSET-BUILD-43 → OBJ-BUILD-43 | THR-BUILD-43 → RISK-BUILD-43 | [SD-BUILD-04.3](requirements/SD-BUILD-04.md#requirements) | [B-03, C-01](requirements/SD-BUILD-04.md#acceptance) | [FIND-BUILD-43](verification/build-04-review.md#evidence) |

<a id="build-05"></a>
## [SD-BUILD-05](requirements/SD-BUILD-05.md) · Library publication and recovery

| Objective | Exposure | Requirement | Cases | Review |
| --- | --- | --- | --- | --- |
| ASSET-BUILD-51 → OBJ-BUILD-51 | THR-BUILD-51 → RISK-BUILD-51 | [SD-BUILD-05.1](requirements/SD-BUILD-05.md#requirements) | [B-01, C-01](requirements/SD-BUILD-05.md#acceptance) | [FIND-BUILD-51](verification/build-05-review.md#evidence) · [BLD5](verification/build-05-review.md#residual) |
| ASSET-BUILD-52 → OBJ-BUILD-52 | THR-BUILD-52 → RISK-BUILD-52 | [SD-BUILD-05.2](requirements/SD-BUILD-05.md#requirements) | [B-02, C-01](requirements/SD-BUILD-05.md#acceptance) | [FIND-BUILD-51](verification/build-05-review.md#evidence) · [BLD5](verification/build-05-review.md#residual) |
