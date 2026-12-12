# Security objectives

[Русская версия](ru/SECURITY-OBJECTIVES.md)

[Policy scope](../SECURITY-ENGINEERING.md#1-область-действия-и-активы) covers the project from source to operations. Use [boundary IDs](THREAT-MODEL.md#smb-fetch) to locate the assets. The table below assigns permanent identifiers to the objectives reviewed for document fetch. Extend it as other scenarios are reviewed.

| Asset and owner | Security objective | Boundary |
|---|---|---|
| ASSET-SMB-01 · intake capacity (intake) | OBJ-SMB-01 · preserve availability for later eligible work | B2 → B1, B5, B6 |
| ASSET-SMB-02 · inbox and canonical records (intake and storage) | OBJ-SMB-02 · preserve integrity when fetch rejects input | B2 → B1, B5, B6 |

Follow the [traceability matrix](TRACEABILITY-MATRIX.md) to the requirements and evidence. Managed CSV, release integrity, secrets and other policy assets still need their own assessment.
