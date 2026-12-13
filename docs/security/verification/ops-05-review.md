# SD-OPS-05 · Diagnostic disclosure

[Русская версия](../ru/verification/ops-05-review.md) · [SD-OPS-05](../requirements/SD-OPS-05.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-05)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Observability, event producers and operations

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#ops-05) · [THREAT-REGISTER](../THREAT-REGISTER.md#ops-05) · [RISK-REGISTER](../RISK-REGISTER.md#ops-05)

4–6 · [Design options](../requirements/SD-OPS-05.md#owners) · [Recovery](../requirements/SD-OPS-05.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

SEC-LOG-1 fingerprints registered indicator, value and item fields at INFO and above. LoggingDiagnosticSink forwards causes. Logback rolls daily and at 10MB with maxHistory 14 and totalSizeCap 512MB.

[LoggingDiagnosticSink](../../../platform/platform-diagnostics-logging/src/main/java/com/iocextractor/observability/diagnostics/LoggingDiagnosticSink.java), [RedactingDiagnosticContextFormatter](../../../platform/platform-diagnostics-logging/src/main/java/com/iocextractor/observability/diagnostics/RedactingDiagnosticContextFormatter.java), [LoggingPipelineDecisionTracer](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/LoggingPipelineDecisionTracer.java), [logback-spring.xml](../../../bootstrap/ioc-app/src/main/resources/logback-spring.xml)

Tests cover embedded values, URL handling and both trace gates. Producer owners must verify final logs, exception trees and reports.

[RedactingDiagnosticContextFormatterTest](../../../platform/platform-diagnostics-logging/src/test/java/com/iocextractor/observability/diagnostics/RedactingDiagnosticContextFormatterTest.java), [LoggingPipelineDecisionTracerTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/LoggingPipelineDecisionTracerTest.java), [LoggingDiagnosticSinkTest](../../../platform/platform-diagnostics-logging/src/test/java/com/iocextractor/observability/diagnostics/LoggingDiagnosticSinkTest.java)

**FIND-OPS-51** · Medium · Observability, event producers and operations · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#ops-05) · [Return criteria](../requirements/SD-OPS-05.md#acceptance)

**FIND-OPS-53** · Medium · Observability, event producers and operations · Existing masks and logging tests do not establish end-to-end audit availability or actor identity. [G08](coverage-review.md#g08) · [B-03, C-01](../requirements/SD-OPS-05.md#acceptance)

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
