# SD-DOC-05 · Plan execution and write eligibility

[Русская версия](../ru/requirements/SD-DOC-05.md) · [Review](../verification/doc-05-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-05)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-13 · SI-2 · 6899d35d |
| Owner for all clauses | Application, Camel adapter and bootstrap |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#doc-05) · [RISK-REGISTER](../RISK-REGISTER.md#doc-05) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B1 B5 B6 · CLI or daemon → D4 views and operator plan → registered local destinations → private preparation → policy → P1. Only trusted registries define operations.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-DOC-05.1 | TRUST · MUST · High | RISK-DOC-51 | Reject unknown operations, cycles and unresolved destinations before intake. Separate invocation state. |
| SD-DOC-05.2 | DATA · MUST · High | RISK-DOC-52 | Evaluate policy before mutation. Report degraded outcomes and prohibit writes on stop or dry run. |

<a id="owners"></a>
## 3. Responsibilities and options

Data owner should choose degraded output versus fail-fast loss of availability per supported profile and document accepted omissions for E1.

<a id="failure"></a>
## 4. Failure and recovery

Isolate simultaneous invocations. Propagate unexpected failures once. Resume accepted work on matching policy evidence via D1, hold contradictory state.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [CamelPlanCompiler](../../../adapters/adapter-processing-camel/src/main/java/com/iocextractor/adapter/processing/camel/compile/CamelPlanCompiler.java), [CamelRouteRuntime](../../../adapters/adapter-processing-camel/src/main/java/com/iocextractor/adapter/processing/camel/runtime/CamelRouteRuntime.java), [ProcessingPlanCatalog](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/ProcessingPlanCatalog.java) | [CamelPlanCompilerTest](../../../adapters/adapter-processing-camel/src/test/java/com/iocextractor/adapter/processing/camel/CamelPlanCompilerTest.java), [CamelRuntimeLifecycleTest](../../../adapters/adapter-processing-camel/src/test/java/com/iocextractor/adapter/processing/camel/CamelRuntimeLifecycleTest.java) | B-01, C-01 |
| .2 | [DocumentProcessingPolicyAdmission](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DocumentProcessingPolicyAdmission.java), [FailurePolicy](../../../platform/platform-diagnostics-api/src/main/java/com/iocextractor/platform/diagnostics/result/FailurePolicy.java), [IocExtractionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/service/IocExtractionService.java) | [FailurePolicyTest](../../../platform/platform-diagnostics-api/src/test/java/com/iocextractor/platform/diagnostics/result/FailurePolicyTest.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-05) · [Controls, tests and limits](../verification/doc-05-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Start with an invalid branch then the approved plan. Expect zero initial deliveries and correct separate destinations for concurrent inputs. |
| B-02 | .2 | Compare canonical rows and counters for ERROR under both policies and FATAL under either. Only collect may admit remaining valid rows on ERROR. |
| C-01 | All | Operations confirms effective plans and limits on concurrent CLI and daemon jobs. Verify separate output and bounded shutdown. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/doc-05-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.
