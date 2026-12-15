# SD-OPS-01 · Effective configuration

[Русская версия](../ru/requirements/SD-OPS-01.md) · [Review](../verification/ops-01-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-01)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-13 · SI-2 · 6899d35d |
| Owner for all clauses | Bootstrap and operators |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#ops-01) · [RISK-REGISTER](../RISK-REGISTER.md#ops-01) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B5 B6 · Trusted operators → Boot ConfigData and overrides → typed settings for CLI and daemon. Restrict imports like the primary file.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-OPS-01.1 | DATA · MUST · High | RISK-OPS-11 | Reject incomplete required elements before intake and compare complete replacement lists against operator intent. |
| SD-OPS-01.2 | TRUST · MUST · High | RISK-OPS-12 | Restrict writes across loaded channels and reject additional bean sources in semantic check. |

<a id="owners"></a>
## 3. Responsibilities and options

Keep Boot profiles for compatibility or restrict imports for reproducibility. Operations must choose allowed sources for O2 and O3.

<a id="failure"></a>
## 4. Failure and recovery

Stop invalid startup. Repeat validation after restart or concurrent changes. Bound lists replace whole lists.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [IocUnknownConfigurationPreflight](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocUnknownConfigurationPreflight.java), [IocConfigPreflight](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocConfigPreflight.java), [IocSemanticConfigurationCheck](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocSemanticConfigurationCheck.java) | [IocConfigurationContextIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/IocConfigurationContextIT.java) | B-01, C-01 |
| .2 | [IocConfigPreflight](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocConfigPreflight.java), [IocConfigurationOverrideReporter](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocConfigurationOverrideReporter.java) | [IocConfigurationContextIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/IocConfigurationContextIT.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-01) · [Controls, tests and limits](../verification/ops-01-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Replace two rules with one complete rule and observe exactly one. Remove a required field and expect validation failure. Compare a list in the importing document with two successive imports. Assert the exact surviving endpoint set. |
| B-02 | .2 | Check scalar and indexed spring.main.sources and ordinary profile. Only ordinary profile succeeds, no extra bean marker. |
| C-01 | All | Operations compares service and checker inputs, profiles and winning source names without recording secrets. For YAML, imports, environment, JVM and CLI identify authorized writers and verify denied changes by a read-only role. For incomplete enumeration, compare binding with the reported source and flag any unresolved winner. [G08](../verification/ops-01-review.md#g08) Include default search paths and test a permitted setting absent from the candidate. Resolve differences before activation. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/ops-01-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-14 · Refined proposed checks after the [local review](../verification/ops-01-review.md#residual).
