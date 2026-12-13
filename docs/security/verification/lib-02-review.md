# SD-LIB-02 · Diagnostic and logging contracts

[Русская версия](../ru/verification/lib-02-review.md) · [SD-LIB-02](../requirements/SD-LIB-02.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-02)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Diagnostics and logging library owners

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#lib-02) · [THREAT-REGISTER](../THREAT-REGISTER.md#lib-02) · [RISK-REGISTER](../RISK-REGISTER.md#lib-02)

4–6 · [Design options](../requirements/SD-LIB-02.md#owners) · [Recovery](../requirements/SD-LIB-02.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

ELEMENT and RUN share a positive detail limit plus up to two representatives (error and fatal). OPERATION is exempt. fullMask returns a constant. urlComponents may retain paths and fragments. MdcScope restores touched keys on close. Application observers also receive ambient context.

[BoundedDiagnosticCollector](../../../platform/platform-diagnostics-api/src/main/java/com/iocextractor/platform/diagnostics/result/BoundedDiagnosticCollector.java), [LogRedaction](../../../platform/platform-logging-slf4j/src/main/java/com/iocextractor/platform/logging/redaction/LogRedaction.java), [MdcScope](../../../platform/platform-logging-slf4j/src/main/java/com/iocextractor/platform/logging/MdcScope.java), [LoggingPipelineObserver](../../../platform/platform-observability/src/main/java/com/iocextractor/observability/logging/LoggingPipelineObserver.java)

BoundedNotificationTest covers budget one and sink failure. MdcScopeTest covers nested restoration and exceptions. O5 must check actual appenders.

[BoundedNotificationTest](../../../platform/platform-diagnostics-api/src/test/java/com/iocextractor/platform/diagnostics/result/BoundedNotificationTest.java), [LogRedactionTest](../../../platform/platform-logging-slf4j/src/test/java/com/iocextractor/platform/logging/LogRedactionTest.java), [MdcScopeTest](../../../platform/platform-logging-slf4j/src/test/java/com/iocextractor/platform/logging/MdcScopeTest.java)

**FIND-LIB-21** · Medium · Diagnostics and logging library owners · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#lib-02) · [Return criteria](../requirements/SD-LIB-02.md#acceptance)

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
