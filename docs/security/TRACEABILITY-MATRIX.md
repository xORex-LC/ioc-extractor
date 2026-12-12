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

[Review findings](verification/smb-fetch-review.md#decision) · [Decisions](adr/README.md) · [Exceptions](SECURITY-EXCEPTIONS.md)

Case IDs identify required checks. Current evidence is partial. FIND-SMB-01
remains open for target cancellation. Other boundaries have baseline scenarios
and await a requirements review.
