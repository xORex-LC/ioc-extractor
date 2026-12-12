# Security traceability matrix

[Русская версия](ru/TRACEABILITY-MATRIX.md)

The first review covers [SD-SMB-01 revision 1](requirements/SD-SMB-01.md#requirements).
Read [assets and objectives](SECURITY-OBJECTIVES.md) through [B2 threats](THREAT-REGISTER.md#b2)
and [provisional risks](RISK-REGISTER.md). Follow the [implementation map](requirements/SD-SMB-01.md#trace)
to code and tests. The [case table](requirements/SD-SMB-01.md#acceptance)
defines the exact observations per clause.

| Asset and objective | Threat and risk | Clauses | Control placement | Planned evidence |
|---|---|---|---|---|
| ASSET-SMB-01 → OBJ-SMB-01 | THR-SMB-01 → RISK-SMB-01 | .1–.3, .6, .7 | Application, SMB and workspace adapters | A-01–09, B-01–04, B-06–07, C-01–02 |
| ASSET-SMB-02 → OBJ-SMB-02 | THR-SMB-02 → RISK-SMB-02 | .1, .4–.7 | Private staging, admission and SQLite | A-01–06, A-10, B-01–02, B-04–05, B-07 |
| ASSET-SMB-02/04 → OBJ-SMB-02/04 | THR-SMB-03 → RISK-SMB-03 | .4, writer assumption | Inbox owner, OPS-12 | Check same-name competition independently of B-06 |
| ASSET-SMB-03 → OBJ-SMB-03 | THR-SMB-04 → RISK-SMB-04 | .4–.6, failure boundary | Fetch ledger and commit receipts | B-04 before move, separate reconciliation after move |
| ASSET-SMB-04 → OBJ-SMB-04 | THR-SMB-05 → RISK-SMB-05 | Handoff condition | SEC-DATA-4, source owner | Verify producer role, session settings and closed-file handoff |
| ASSET-SMB-04 → OBJ-SMB-04 | THR-SMB-06 → RISK-SMB-06 | Deployment condition | SEC-OPS-3, SEC-LOG-1 | Inspect permissions and diagnostic access by role |
| ASSET-SMB-01/03 → OBJ-SMB-01/03 | THR-SMB-07 → RISK-SMB-07 | Eligibility assumption for .7 | Source owner and fetch ledger | [Compare unchanged and distinct keys](verification/smb-fetch-review.md#identity). B-01 uses a distinct key. |

[Review findings](verification/smb-fetch-review.md#decision) · [Decisions](adr/README.md) · [Exceptions](SECURITY-EXCEPTIONS.md)

Case IDs identify required checks. Current evidence is partial. FIND-SMB-01
covers target cancellation and FIND-SMB-02 covers rejection and recovery. Other boundaries have baseline scenarios
and await a requirements review.
