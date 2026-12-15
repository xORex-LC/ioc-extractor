# SD-LIB-03 · Configuration inspection API

[Русская версия](../ru/requirements/SD-LIB-03.md) · [Review](../verification/lib-03-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-03)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-14 · SI-2 · 398bdba1 |
| Owner for all clauses | Config library and caller |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#lib-03) · [RISK-REGISTER](../RISK-REGISTER.md#lib-03) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B3 B6 · Consumer record and Spring property sources → declarations and coverage → caller policy O1. Source implementations run in the caller JVM.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-LIB-03.1 | TRUST · MUST · High | RISK-LIB-31 | Report inaccessible coverage and ambiguous names separately. Require caller resolution before claiming full validation. |
| SD-LIB-03.2 | DATA · MUST · High | RISK-LIB-32 | Inspector returns name evidence without retaining source values. Caller filters sensitive names before reporting. |

<a id="owners"></a>
## 3. Responsibilities and options

Consumers choose rejection or an explicit independent check for incomplete coverage. Universal rejection in the library could break dynamic sources.

<a id="failure"></a>
## 4. Failure and recovery

Retain uncertainty for non-enumerable sources and repeated names. Reinspect effective sources after changes rather than reuse stale results. Coverage alone does not establish validity. Propagate source enumeration failure.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [PropertyInspector](../../../adapters/adapter-config-spring-boot/src/main/java/com/iocextractor/config/boot/PropertyInspector.java), [PropertyInspection](../../../adapters/adapter-config-spring-boot/src/main/java/com/iocextractor/config/boot/PropertyInspection.java), [IocUnknownConfigurationPreflight](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocUnknownConfigurationPreflight.java) | [PropertyInspectionTest](../../../adapters/adapter-config-spring-boot/src/test/java/com/iocextractor/config/boot/PropertyInspectionTest.java), [PropertySchemaTest](../../../adapters/adapter-config-spring-boot/src/test/java/com/iocextractor/config/boot/PropertySchemaTest.java) | B-01, C-01 |
| .2 | [PropertyInspector](../../../adapters/adapter-config-spring-boot/src/main/java/com/iocextractor/config/boot/PropertyInspector.java), [MigrationInspector](../../../adapters/adapter-config-spring-boot/src/main/java/com/iocextractor/config/boot/MigrationInspector.java), [IocConfigurationOverrideReporter](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocConfigurationOverrideReporter.java) | [PropertyInspectionTest](../../../adapters/adapter-config-spring-boot/src/test/java/com/iocextractor/config/boot/PropertyInspectionTest.java), [MigrationInspectionTest](../../../adapters/adapter-config-spring-boot/src/test/java/com/iocextractor/config/boot/MigrationInspectionTest.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-03) · [Controls, tests and limits](../verification/lib-03-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Compare enumerable input with a composite containing a non-enumerable child. Check incomplete coverage and independently compare binding. Include an opaque winner, an ambiguous environment key and an enumeration failure. Check coverage, status and bound fields separately. |
| B-02 | .2 | Use a shadowed declaration and a synthetic sensitive key. Check both source ordinals and absence of sensitive markers in rendered reports. Mark dynamic keys, values and source labels independently. Inspect filtered diagnostics on both success and failure. |
| C-01 | All | Consumer qualifies the published artifact against its Boot version and effective overlay order, checking both validation and reporting. Include indexed list replacement and compare the reported declarations with the actual bound record. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/lib-03-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-14 · Clarified acceptance after [focused verification](../verification/lib-03-review.md#binding). C-01 remains open.
