# SD-LIB-02 · Diagnostic and logging contracts

[Русская версия](../ru/requirements/SD-LIB-02.md) · [Review](../verification/lib-02-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-02)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-14 · SI-2 · 398bdba1 |
| Owner for all clauses | Diagnostics and logging library owners |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#lib-02) · [RISK-REGISTER](../RISK-REGISTER.md#lib-02) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B3 B6 · Caller details → diagnostic batch → policy. Caller fields → SLF4J and thread context → O5 readers. Clients select values and provider.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-LIB-02.1 | DATA · MUST · High | RISK-LIB-21 | Collector retains policy-relevant counts despite bounded detail and rejects synthetic markers as inputs. |
| SD-LIB-02.2 | TRUST · MUST · High | RISK-LIB-22 | Producer omits secrets or masks them fully before dispatch and restores prior context on failure. |

<a id="owners"></a>
## 3. Responsibilities and options

Owners should retain explicit field masking and document caller duties. Automatic free-text rewriting would change diagnostics and cannot guarantee coverage.

<a id="failure"></a>
## 4. Failure and recovery

Do not infer success from truncated samples. Close scopes on the owning thread after failure. Avoid replaying an already delivered prefix.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [BoundedDiagnosticCollector](../../../platform/platform-diagnostics-api/src/main/java/com/iocextractor/platform/diagnostics/result/BoundedDiagnosticCollector.java) | [BoundedNotificationTest](../../../platform/platform-diagnostics-api/src/test/java/com/iocextractor/platform/diagnostics/result/BoundedNotificationTest.java) | B-01, C-01 |
| .2 | [LogRedaction](../../../platform/platform-logging-slf4j/src/main/java/com/iocextractor/platform/logging/redaction/LogRedaction.java), [MdcScope](../../../platform/platform-logging-slf4j/src/main/java/com/iocextractor/platform/logging/MdcScope.java), [LoggingPipelineObserver](../../../platform/platform-observability/src/main/java/com/iocextractor/observability/logging/LoggingPipelineObserver.java) | [LogRedactionTest](../../../platform/platform-logging-slf4j/src/test/java/com/iocextractor/platform/logging/LogRedactionTest.java), [MdcScopeTest](../../../platform/platform-logging-slf4j/src/test/java/com/iocextractor/platform/logging/MdcScopeTest.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-02) · [Controls, tests and limits](../verification/lib-02-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Compare budget one and a full reference stream with late errors. Check counts and decision after overflow. Compare both built-in policies across stage boundaries. Reject marker input. Distinguish interrupted delivery from a complete merge with a resilient sink. |
| B-02 | .2 | Nest scopes, throw inside, reuse thread. Verify restored keys and no synthetic secret in fields, message or cause. Include a colliding MDC key. Separately record the limits of partial URL masking and attached exceptions. |
| C-01 | All | Consumer checks provider output and context isolation at supported log levels on a packaged JVM. Include OPERATION traffic and sink failure. Reconcile total volume, final failure and cleared MDC with O5. Measure retained records, delivery attempts and counts independently. Test actual appenders and provider failures. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/lib-02-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-14 · [Extend consumer cases after local review](../verification/lib-02-review.md#counts).
