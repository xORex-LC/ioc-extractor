# SD-DOC-05 · Plan execution and write eligibility

[Русская версия](../ru/requirements/SD-DOC-05.md) · [Review](../verification/doc-05-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-05)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-14 · SI-2 · 440b1d51 |
| Owners | Application, Camel adapter and bootstrap for .1 and .2. Application, bootstrap and lifecycle owners for .3. |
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
| SD-DOC-05.2 | DATA · MUST · High | RISK-DOC-52 | Evaluate policy before reserving IDs or mutating canonical rows. Report degraded outcomes. On stop or dry run, prohibit document writes and projection updates. Apply .3 to the whole preview command. |
| SD-DOC-05.3 | DATA · MUST · High | RISK-DOC-53 | Extend the dry-run guarantee across startup and lifecycle admission. A preview must not activate a database, move rows to history, reserve IDs or refresh projections. Refuse before these effects when preparation needs a transition. |

<a id="owners"></a>
## 3. Responsibilities and options

Data owner should choose degraded output versus fail-fast loss of availability per supported profile and document accepted omissions for E1.

<a id="failure"></a>
## 4. Failure and recovery

Isolate simultaneous invocations. Propagate unexpected failures once. Resume accepted work on matching policy evidence via D1, hold contradictory state.

Until [preview isolation](../verification/doc-05-review.md#preview) is verified, use a separate copy. If activation has started, follow [lifecycle recovery](../../guides/canonical-record-lifecycle.md). Changing YAML cannot undo committed batches.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [CamelPlanCompiler](../../../adapters/adapter-processing-camel/src/main/java/com/iocextractor/adapter/processing/camel/compile/CamelPlanCompiler.java), [CamelRouteRuntime](../../../adapters/adapter-processing-camel/src/main/java/com/iocextractor/adapter/processing/camel/runtime/CamelRouteRuntime.java), [ProcessingPlanCatalog](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/ProcessingPlanCatalog.java) | [CamelPlanCompilerTest](../../../adapters/adapter-processing-camel/src/test/java/com/iocextractor/adapter/processing/camel/CamelPlanCompilerTest.java), [CamelRuntimeLifecycleTest](../../../adapters/adapter-processing-camel/src/test/java/com/iocextractor/adapter/processing/camel/CamelRuntimeLifecycleTest.java) | B-01, C-01 |
| .2 | [DocumentProcessingPolicyAdmission](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DocumentProcessingPolicyAdmission.java), [FailurePolicy](../../../platform/platform-diagnostics-api/src/main/java/com/iocextractor/platform/diagnostics/result/FailurePolicy.java), [IocExtractionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/service/IocExtractionService.java) | [FailurePolicyTest](../../../platform/platform-diagnostics-api/src/test/java/com/iocextractor/platform/diagnostics/result/FailurePolicyTest.java) | B-02, B-03, C-01 |
| .3 | [ExtractCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ExtractCommand.java#L55), [AppConfig](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/AppConfig.java#L483), [LifecycleAdmissionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/artifact/lifecycle/LifecycleAdmissionService.java#L47), [WriteArtifactsStage](../../../core/ioc-application/src/main/java/com/iocextractor/application/pipeline/stage/WriteArtifactsStage.java#L91) | [FIND-DOC-53](../verification/doc-05-review.md#preview) | B-03, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-05) · [Controls, tests and limits](../verification/doc-05-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Start with an invalid branch then the approved plan. Expect zero initial deliveries and correct separate destinations for concurrent inputs. |
| B-02 | .2 | Compare canonical rows and counters for ERROR under both policies and FATAL under either. Only collect may admit remaining valid rows on ERROR. Include a full diagnostic buffer and an unexpected failure. Compare revisions and projection calls, then run a valid document. |
| B-03 | .2, .3 | Compare a populated copy before preview, after exit and on reopen. Cover compatibility, refused and authorised activation, due and future deadlines and pending projection work. Check active rows, history, activation, allocations, generations and CSV bytes. Record bookkeeping separately. Verify real intake still reconciles. |
| C-01 | All | Operations confirms effective plans and limits on concurrent CLI and daemon jobs. Verify separate output and bounded shutdown. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/doc-05-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-14 · Proposed .3 and B-03 after the [local review](../verification/doc-05-review.md#preview). Approval pending.
