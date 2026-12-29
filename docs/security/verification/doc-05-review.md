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

<a id="policy"></a>
### D5 · Plan admission and write checkpoint

2026-12-14 · `440b1d51` · SI-2 · Linux, SQLite. B-01 rejected an unknown plan and a branch referencing an unavailable artifact before document delivery. The corrected plan produced only the new input. Two concurrent calls to one application with two parser slots preserved distinct labels in the masks CSV. [CamelRuntimeLifecycleTest](../../../adapters/adapter-processing-camel/src/test/java/com/iocextractor/adapter/processing/camel/CamelRuntimeLifecycleTest.java#L125) checks invocation isolation separately.

B-02 used the real worker, Camel plan, workspace and JDBC writer. A temporary wrapper replaced the second of two results after routing. A counter observed projection requests. With the classpath fail-fast policy an ERROR stopped the run. With the [template policy](../../../packaging/templates/application.yml#L57) the first mask committed and the result was `COMPLETED_WITH_ERRORS`. FATAL and an unexpected exception stopped both policies. Repeating with one detail slot already occupied by WARN preserved every decision. The degraded result counted both diagnostics with one suppressed.

On stop, checked rows, allocators and revisions were unchanged and no projection was requested. Ordinary failed attempts still registered an observation. A subsequent clean run wrote both masks. The injected FATAL exercised the checkpoint before storage. Partial commits after a real storage failure belong to [P1](state-01-review.md#residual). FIND-DOC-51 and C-01 still require installed concurrency and shutdown evidence.

<a id="preview"></a>
### FIND-DOC-53 · Lifecycle changes during extract preview

High · High confidence locally · Blocks .2 and proposed .3 · Application, bootstrap and lifecycle owners.

The [CLI](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ExtractCommand.java#L55) promises no artifact writes. The [operator guide](../../guides/ioc-processing-routes.md#activate-and-recover) explicitly excludes projection writes during preview. [AppConfig](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/AppConfig.java#L483) runs lifecycle admission before the dry-run check. [LifecycleAdmissionService](../../../core/ioc-application/src/main/java/com/iocextractor/application/artifact/lifecycle/LifecycleAdmissionService.java#L47) can complete activation, reconcile expiry and refresh projections before the source is read. [WriteArtifactsStage](../../../core/ioc-application/src/main/java/com/iocextractor/application/pipeline/stage/WriteArtifactsStage.java#L91) skips fresh writes too late to prevent those effects.

| Local fixture | Observed outcome |
| --- | --- |
| Compatibility mode or active with no due rows or pending projection | Rows and CSV contents stable. Control timestamps could advance. |
| Legacy rows with activation refused | Exit 1. Old rows and projections remained. |
| Explicitly authorised legacy retirement | Exit 0. Existing rows moved to history and all five projections were rewritten with headers only. Repeated on a separate copy. |
| Active with due rows | Exit 0. Three projections changed as due rows moved to history. |
| Active with no expiry and a simulated pending projection | Exit 0. The missing masks CSV was restored and its generation acknowledged before the document was read. |

No preview IOC was committed. Expiry rules and the explicit [P4](state-04-review.md#residual) prerequisite held. The preview can still change lists consumed by other systems. No remote delivery was tested. Use an isolated copy pending a decision. Prefer preparation without mutating admission, or refuse before any change if that isolation is unavailable. Keep normal activation and expiry mandatory for real writes. Recheck [D1 B-01](../requirements/SD-DOC-01.md#acceptance) and B-03 on every supported profile.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · FIND-DOC-53**. Resolve the preview mismatch and reassess the open risks before approval.

Project owner retains risk decisions. No merge or release decision.
