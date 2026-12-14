# SD-OPS-05 · Diagnostic disclosure

[Русская версия](../ru/requirements/SD-OPS-05.md) · [Review](../verification/ops-05-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-05)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-14 · SI-2 · 440b1d51 |
| Owner for all clauses | Observability, event producers and operations |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#ops-05) · [RISK-REGISTER](../RISK-REGISTER.md#ops-05) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B1 B2 B5 B6 · Document, configuration or SMB failure → producer → sink → CLI or daemon logs. Operators also retain rejection reports separately.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-OPS-05.1 | DATA · MUST · High | RISK-OPS-51 | Emit safe reasons at each producer. Exclude credentials from messages, causes, suppressed exceptions and reports. |
| SD-OPS-05.2 | RES · MUST · Medium | RISK-OPS-52 | Require both per-item-trace-enabled, default false, and TRACE logger level before per-item decision rendering. |
| SD-OPS-05.3 | DATA · MUST · High | RISK-OPS-53 | For privileged changes record actor, role, time, target, operation ID and outcome with bounded safe fields. Require durable intent before a new privileged mutation and an independent signal on audit loss. |

<a id="owners"></a>
## 3. Responsibilities and options

Operations chooses short restricted diagnostics or reduced detail with slower investigation. Review O4, D1 and L2 together.

The caller owns authorization and operation identity. Operations may supply an independent protected audit channel or qualify a durable local record with separate monitoring. Reusable logging libraries only encode events. Review availability implications before adopting refusal on audit loss.

<a id="failure"></a>
## 4. Failure and recovery

Preserve safe reasons across retry and restart. Isolate concurrent context and clear temporary tracing. Logging success cannot authorize writes.

Operator → CLI or service → audit store. If intent cannot be retained, refuse new privileged changes. Reconcile already committed work by receipt without replaying it to repair logging.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [HealthCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/HealthCommand.java#L93), [LoggingDiagnosticSink](../../../platform/platform-diagnostics-logging/src/main/java/com/iocextractor/observability/diagnostics/LoggingDiagnosticSink.java), [RedactingDiagnosticContextFormatter](../../../platform/platform-diagnostics-logging/src/main/java/com/iocextractor/observability/diagnostics/RedactingDiagnosticContextFormatter.java) | [RedactingDiagnosticContextFormatterTest](../../../platform/platform-diagnostics-logging/src/test/java/com/iocextractor/observability/diagnostics/RedactingDiagnosticContextFormatterTest.java), [LoggingDiagnosticSinkTest](../../../platform/platform-diagnostics-logging/src/test/java/com/iocextractor/observability/diagnostics/LoggingDiagnosticSinkTest.java) | B-01, C-01 |
| .2 | [LoggingPipelineDecisionTracer](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/LoggingPipelineDecisionTracer.java), [logback-spring.xml](../../../bootstrap/ioc-app/src/main/resources/logback-spring.xml) | [LoggingPipelineDecisionTracerTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/LoggingPipelineDecisionTracerTest.java) | B-02, C-01 |
| .3 | [G08](../verification/ops-05-review.md#g08) · Proposed control | Existing masks and logging tests do not establish end-to-end audit availability or actor identity. | B-03, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-05) · [Controls, tests and limits](../verification/ops-05-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Use synthetic secret markers during failed SMB and configuration checks. Keep error codes and confirm marker absence in every output. Check explicit health URLs in table and JSON modes on success, malformed replies, connection failure and HTTP errors. Inspect stdout, stderr and retained transcripts. |
| B-02 | .2 | Exercise four combinations. Only both enabled render, with sensitive URL components removed. Restore defaults and confirm silence. Check user information, query and fragment independently. |
| B-03 | .3 | Compare permitted and denied replay and configuration changes. Interrupt logging before and after commit. Recover one attributable outcome per ID. Check multiline fields, nested causes and suppressed exceptions for leakage or false records. Distinguish loss of one output from loss of the protected intent record. Verify authorized recovery after restart. |
| C-01 | All | Operations checks access and retention separately for archives, journal and sidecars after rotation and restart. Verify separate readers, rotation, restart, unavailable sink and independent alarm receipt. Compare D2 and C4 status with the ledger. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/ops-05-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-13 · Proposed .3 and B-03. Extend C-01. Approval pending.

2026-12-14 · [Include direct CLI output and exception trees](../verification/ops-05-review.md#outputs).
