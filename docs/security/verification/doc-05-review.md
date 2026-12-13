# SD-DOC-05 · Plan execution and write eligibility

[Русская версия](../ru/verification/doc-05-review.md) · [SD-DOC-05](../requirements/SD-DOC-05.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-05)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Application, Camel adapter and bootstrap

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#doc-05) · [THREAT-REGISTER](../THREAT-REGISTER.md#doc-05) · [RISK-REGISTER](../RISK-REGISTER.md#doc-05)

4–6 · [Design options](../requirements/SD-DOC-05.md#owners) · [Recovery](../requirements/SD-DOC-05.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

The template selects original-document, ALL and unmatched skip. Camel compiles local branches. collect-and-continue stops at FATAL, fail-fast also at ERROR. Dry runs skip canonical promotion.

[CamelPlanCompiler](../../../adapters/adapter-processing-camel/src/main/java/com/iocextractor/adapter/processing/camel/compile/CamelPlanCompiler.java), [CamelRouteRuntime](../../../adapters/adapter-processing-camel/src/main/java/com/iocextractor/adapter/processing/camel/runtime/CamelRouteRuntime.java), [ProcessingPlanCatalog](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/ProcessingPlanCatalog.java), [DocumentProcessingPolicyAdmission](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DocumentProcessingPolicyAdmission.java), [FailurePolicy](../../../platform/platform-diagnostics-api/src/main/java/com/iocextractor/platform/diagnostics/result/FailurePolicy.java), [IocExtractionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/service/IocExtractionService.java), [application.yml](../../../packaging/templates/application.yml)

concurrentCallersKeepTheirViewsAndRepliesSeparate checks isolation. Compiler tests reject unknown references. Policy tests distinguish ERROR and FATAL. Application owes joint persistence checks.

[CamelPlanCompilerTest](../../../adapters/adapter-processing-camel/src/test/java/com/iocextractor/adapter/processing/camel/CamelPlanCompilerTest.java), [CamelRuntimeLifecycleTest](../../../adapters/adapter-processing-camel/src/test/java/com/iocextractor/adapter/processing/camel/CamelRuntimeLifecycleTest.java), [FailurePolicyTest](../../../platform/platform-diagnostics-api/src/test/java/com/iocextractor/platform/diagnostics/result/FailurePolicyTest.java)

**FIND-DOC-51** · Medium · Application, Camel adapter and bootstrap · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#doc-05) · [Return criteria](../requirements/SD-DOC-05.md#acceptance)

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
