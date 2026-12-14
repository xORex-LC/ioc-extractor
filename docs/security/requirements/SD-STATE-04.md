# SD-STATE-04 · Validity and time admission

[Русская версия](../ru/requirements/SD-STATE-04.md) · [Review](../verification/state-04-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-04)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-13 · SI-2 · 6899d35d |
| Owner for all clauses | Lifecycle and host operations |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#state-04) · [RISK-REGISTER](../RISK-REGISTER.md#state-04) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B5 B6 · Host clock or approved evidence → UTC admission → SQLite deadlines → active readers and export. Assume protected evidence and policy.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-STATE-04.1 | TRUST · MUST · High | RISK-STATE-41 | Admission rejects unsafe time. Expire at deadline equality with exact time. Defer touched deadlines inside the trusted interval above its lower bound. |
| SD-STATE-04.2 | REC · MUST · Critical | RISK-STATE-42 | Reject implicit legacy cutover and withhold intake and export until activation completes. |

<a id="owners"></a>
## 3. Responsibilities and options

Operations to select host clock or qualify L4 with host evidence for stronger assurance at the cost of possible intake pauses. Coordinate P1 and E1.

<a id="failure"></a>
## 4. Failure and recovery

Recheck after write admission. Defer uncertain deadlines without losing work. Unclean restart requires fresh trusted evidence when enabled.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [JdbcLifecycleClock](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleClock.java), [JdbcTrustedTimeCheckpoint](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcTrustedTimeCheckpoint.java), [LifecycleTimeWindow](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/LifecycleTimeWindow.java), [trusted-time-chrony.py](../../../packaging/trusted-time-chrony.py), [HostTimeEvidenceFile](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/HostTimeEvidenceFile.java), [TrustedTimeRuntime](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/TrustedTimeRuntime.java) | [JdbcLifecycleRuntimeIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleRuntimeIT.java), [DocumentPromotionRecoveryIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DocumentPromotionRecoveryIT.java), [HostTimeEvidenceFileTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/HostTimeEvidenceFileTest.java) | B-01, C-01 |
| .2 | [JdbcLifecycleActivationStore](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleActivationStore.java) | [JdbcLifecycleRuntimeIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleRuntimeIT.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-04) · [Controls, tests and limits](../verification/state-04-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Read before and at expiry. With uncertainty check lower bound and upper bound separately. Verify no premature renewal after restart. Repeat across a changed boot identity. Require fresh evidence before trusting a discontinuous timeline. With a future wall clock compare reads and expiry at both UTC bounds and immediately above the upper bound. |
| B-02 | .2 | Verify reject leaves old rows. Interrupt explicit expire and verify archive and active counts on resume. Refuse disabled rollback. |
| C-01 | All | Operations tests evidence loss and recovery on the configured host profile. Reopen intake only with valid time and completed activation. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/state-04-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-14 · Refined proposed checks after the [local review](../verification/state-04-review.md#residual).
