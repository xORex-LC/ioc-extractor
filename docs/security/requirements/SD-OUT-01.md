# SD-OUT-01 · Mutable CSV projection

[Русская версия](../ru/requirements/SD-OUT-01.md) · [Review](../verification/out-01-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#out-01)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-13 · SI-2 · 6899d35d |
| Owner for all clauses | CSV adapter and storage |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#out-01) · [RISK-REGISTER](../RISK-REGISTER.md#out-01) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B1 B6 · Accepted documents, import or expiry → canonical stream → private temporary CSV → local machine reader. Assume exclusive output ownership.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-OUT-01.1 | DATA · MUST · High | RISK-OUT-11 | Projection replaces atomically and never acknowledges beyond installed generation. |
| SD-OUT-01.2 | DATA · MUST · High | RISK-OUT-12 | Output owners preserve the declared dialect and withhold spreadsheet approval for unreviewed free text. |

<a id="owners"></a>
## 3. Responsibilities and options

Output owner to keep machine semantics or define separate spreadsheet export under OUT-2. Automatic rewriting would change IOC values for E2 consumers.

<a id="failure"></a>
## 4. Failure and recovery

Before rename keep old file. Recover missed acknowledgments from P1 state without new canonical writes. Untracked generations rebuild.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [GenerationOwnedArtifactProjection](../../../core/ioc-application/src/main/java/com/iocextractor/application/artifact/lifecycle/GenerationOwnedArtifactProjection.java), [JdbcArtifactProjectionWorkStore](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcArtifactProjectionWorkStore.java), [LifecycleProjectionScheduler](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/LifecycleProjectionScheduler.java) | [MutableProjectionOwnershipIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/MutableProjectionOwnershipIT.java), [GenerationOwnedArtifactProjectionTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/artifact/lifecycle/GenerationOwnedArtifactProjectionTest.java) | B-01, C-01 |
| .2 | [CsvArtifactProjection](../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/out/sink/csv/CsvArtifactProjection.java) | [CsvArtifactProjectionIT](../../../adapters/adapter-csv/src/test/java/com/iocextractor/adapter/out/sink/csv/CsvArtifactProjectionIT.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#out-01) · [Controls, tests and limits](../verification/out-01-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Interleave two generations and interrupt after rename. Compare file rows and acknowledged generation through recovery. |
| B-02 | .2 | Round-trip Unicode, delimiters and formula-like text through an independent machine parser. Reject incompatible unquoted values before replacement. Preserve exact machine values. Exclude spreadsheet use until a separate profile is qualified against the intended reader, including transformed free text. |
| C-01 | All | Operations verifies restricted directory rights and old-or-new complete visibility to concurrent readers on the target filesystem. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/out-01-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.
