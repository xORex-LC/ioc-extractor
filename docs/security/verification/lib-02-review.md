# SD-LIB-02 · Diagnostic and logging contracts

[Русская версия](../ru/verification/lib-02-review.md) · [SD-LIB-02](../requirements/SD-LIB-02.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-02)

1 · Retrospective review of existing controls · SI-2 · 2026-12-14 · 398bdba1 · Diagnostics and logging library owners

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#lib-02) · [THREAT-REGISTER](../THREAT-REGISTER.md#lib-02) · [RISK-REGISTER](../RISK-REGISTER.md#lib-02)

4–6 · [Design options](../requirements/SD-LIB-02.md#owners) · [Recovery](../requirements/SD-LIB-02.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

ELEMENT and RUN share a positive detail limit plus up to two representatives (error and fatal). OPERATION is exempt. fullMask returns a constant. urlComponents may retain paths and fragments. MdcScope restores touched keys on close. Application observers also receive ambient context.

[BoundedDiagnosticCollector](../../../platform/platform-diagnostics-api/src/main/java/com/iocextractor/platform/diagnostics/result/BoundedDiagnosticCollector.java), [LogRedaction](../../../platform/platform-logging-slf4j/src/main/java/com/iocextractor/platform/logging/redaction/LogRedaction.java), [MdcScope](../../../platform/platform-logging-slf4j/src/main/java/com/iocextractor/platform/logging/MdcScope.java), [LoggingPipelineObserver](../../../platform/platform-observability/src/main/java/com/iocextractor/observability/logging/LoggingPipelineObserver.java)

BoundedNotificationTest covers budget one and sink failure. MdcScopeTest covers nested restoration and exceptions. O5 must check actual appenders.

[BoundedNotificationTest](../../../platform/platform-diagnostics-api/src/test/java/com/iocextractor/platform/diagnostics/result/BoundedNotificationTest.java), [LogRedactionTest](../../../platform/platform-logging-slf4j/src/test/java/com/iocextractor/platform/logging/LogRedactionTest.java), [MdcScopeTest](../../../platform/platform-logging-slf4j/src/test/java/com/iocextractor/platform/logging/MdcScopeTest.java)

**FIND-LIB-21** · Medium · Diagnostics and logging library owners · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#lib-02) · [Return criteria](../requirements/SD-LIB-02.md#acceptance)

<a id="counts"></a>
### B-01 · Decisions at a detail budget of one

2026-12-14 · `398bdba1` · External caller, local 0.3.0 JARs. For all 1,296 four-item severity sequences, two stage batches with alternating ELEMENT and RUN impacts matched the full stream on counts per severity. Both built-in policies agreed on stop or continue with the retained sample alone and with the display marker. The selected reason may differ.

With 64 item warnings, 64 OPERATION warnings, then ERROR and FATAL, [BoundedDiagnosticCollector](../../../platform/platform-diagnostics-api/src/main/java/com/iocextractor/platform/diagnostics/result/BoundedDiagnosticCollector.java#L58) retained 67 details. [BoundedNotification](../../../platform/platform-diagnostics-api/src/main/java/com/iocextractor/platform/diagnostics/result/BoundedNotification.java#L93) retained 65 and counted 65 suppressed out of 130. Both rejected the synthetic marker as input. Replacements accounted for two extra delivery attempts. OPERATION needs its own caller budget.

A raw delivery exception interrupted the merge after one counted item. Treat that partial result as incomplete. With a resilient sink, all 67 attempts and failure handlers threw, yet the complete summary and stop decisions survived. Compare [PipelineRunner](../../../platform/platform-etl/src/main/java/com/iocextractor/platform/etl/PipelineRunner.java#L271) and [AppConfig](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/AppConfig.java#L383). Independent evidence is still required for audit delivery.

<a id="context"></a>
### B-02 · Reusing a worker with Logback

A separate caller used the classes and libraries extracted from the local application JAR with the daemon ECS configuration, SLF4J 2.0.18 and Logback 1.5.38. At TRACE, DEBUG, INFO, WARN and ERROR the explicitly masked event field replaced a colliding synthetic MDC value. [LogEvent](../../../platform/platform-logging-slf4j/src/main/java/com/iocextractor/platform/logging/LogEvent.java#L132) restored the ambient value after logging. On an exception [MdcScope](../../../platform/platform-logging-slf4j/src/main/java/com/iocextractor/platform/logging/MdcScope.java#L97) restored the outer scope. The next task on the same thread inherited neither test key. The five ECS records had unique JSON keys and no marker.

In a separate control [LogRedaction](../../../platform/platform-logging-slf4j/src/main/java/com/iocextractor/platform/logging/redaction/LogRedaction.java#L37) hid URL user information and query, leaving path and fragment markers in ECS. The attached exception marker reached ECS and console. This is documented behavior with caller-supplied values. Omit sensitive fields or mask them fully and build safe exceptions before dispatch.

**FIND-LIB-21 · C-01 remains open.** Qualify the published libraries with actual consumer providers, volume limits and delivery failure handling. [O5](ops-05-review.md#outputs) owns the direct CLI finding. [G08](ops-05-review.md#g08) covers attribution and audit loss.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
