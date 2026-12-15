# SD-OPS-05 · Diagnostic disclosure

[Русская версия](../ru/verification/ops-05-review.md) · [SD-OPS-05](../requirements/SD-OPS-05.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-05)

1 · Retrospective review of existing controls · SI-2 · 2026-12-14 · 440b1d51 · Observability, event producers and operations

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

<a id="g08"></a>
### G08 · Who can act and what survives?

2026-12-14 · `440b1d51` · SI-2 · Local CLI commands, Spring components, two journal implementations and synthetic data. The roles below are proposed duties for operations. They require enforcement and verification on the host.

| Authority | Observed boundary | Still required |
| --- | --- | --- |
| Reader · D2, C4, O4 | `ingest status` reads the journal. [Import status and Actuator](csv-04-review.md#g08) share a reader. The template exposes health and info on loopback with details and maps DEGRADED to HTTP 200. | Check identities allowed to read each channel. Compare body, queue state and last successful poll. Alert separately on read failure or missing observations. |
| Recovery operator · D2 | [DocumentAdmissionOperations](../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/admission/DocumentAdmissionOperations.java) 28–42 checks held state and version. Across three successive JVMs both file and JDBC journals rejected a stale request, resumed the exact version once and rejected reuse. Empty, named and missing status left the held record unchanged where present. | Require distinct rights for inspection and resume. Verify concurrent daemon access, registered order and attribution on the host. |
| Replay operator · C4 | A real `ImportReplayCommand` in an isolated application context created a linked child with the same source. Replaying a nonterminal parent failed. After restart the same explicit child ID returned the terminal child. Two deliveries and two receipts remained. | Verify denied callers and missing evidence separately. A new child ID requests another occurrence. Preserve operation identity across retries. |
| Configuration maintainer · O1–O3, L3 | [Inspection scope](ops-01-review.md#g08) depends on enumerable declarations. `ioc-config` 97–139 stages and validates, locks apply, saves the old file and checks readiness. Activation fixtures simulated service management. | Bind approval to all effective inputs and writers. Restrict backups and rejected candidates. Verify peer access and revocation under [O3](ops-03-review.md#g05). |
| Removal operator · O7 | [FIND-OPS-71](ops-07-review.md#evidence) remains open. | Require a confirmed stop and independently recoverable copy outside the removal tree. No purge was run. |

**Rotation and loss.** With the daemon logging profile an older synthetic event rolled into a readable gzip archive. A new event reached the current ECS file. We stopped only the file appender before replay. A control event reached the console only, and the child reached `SNAPSHOT_PINNED`. On restart ECS recorded child activity. The two terminal reports agreed with their receipts on public mutations (parent 2, child 0). That count alone says nothing about internal provenance or renewal.

**Recommendation for O5.3.** A delivery ID links business effects. Actor and authorization require independent evidence. Have the caller or a protected host service record actor, role, target, time and operation ID before a privileged change. If intent cannot be retained, refuse new privileged mutations. Reconcile committed work by ID and alert independently on missing outcomes. This remains a proposal. Console logging remained active. Total audit loss, denied OS users, post-commit interruption, journal retention and alarm receipt remain unverified. Masking and MDC belong to L2. Authorization belongs to the caller and operations.

<a id="outputs"></a>
### B-01–B-03 · What reaches each reader?

2026-12-14 · `440b1d51` · Synthetic markers, loopback and local files only. No live credentials or SMB server.

**FIND-OPS-54 · Medium · RISK-OPS-51 · SD-OPS-05.1 · FAIL** · CLI and operations · High confidence

With an explicit health URL containing a synthetic token in its query, [HealthCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/HealthCommand.java#L143) printed the marker in the success table (exit 0). A statusless error response printed it to [stderr](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/HealthCommand.java#L93) (exit 2). A retained transcript can disclose credentials to support readers. Exposure requires an operator-supplied sensitive URL. The [activation path](ops-04-review.md#aggregate) passes host and port. The CLI writes directly to the console outside the logging masks.

Keep credentials out of arguments. Prefer a fixed endpoint label and bounded error code. Reject credential-bearing overrides or omit sensitive parts from every rendering and exception. Retest stdout and stderr for successful, malformed, failed and unreachable responses, including JSON mode. Preserve exit semantics and verify access to retained copies under [G07](coverage-review.md#g07).

| Path | Observed result and limit |
| --- | --- |
| SMB failure → diagnostic | [SmbExceptionMapper](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbExceptionMapper.java#L26) mapped a simulated authentication error and cleanup failure. AUTH_FAILED survived. The original, nested and cleanup markers were absent from console and ECS. Existing transport exceptions pass through. |
| Separate synthetic producer → [SyncDiagnosticReporter](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/SyncDiagnosticReporter.java#L26) → [LoggingDiagnosticSink](../../../platform/platform-diagnostics-logging/src/main/java/com/iocextractor/observability/diagnostics/LoggingDiagnosticSink.java#L45) | A controlled reason still carried the attached cause and suppressed text to both outputs. CR/LF produced multiple console lines and one valid ECS record with the markers in the error field. This tests the producer contract. It does not establish a credential leak from SMB. |
| Packaged configuration check | Valid input exited 0. Unknown setting and malformed YAML exited 78 with CONFIG.UNKNOWN_PROPERTY and CONFIG.YAML_INVALID respectively. Neither stream contained the password marker. |
| [LoggingPipelineDecisionTracer](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/LoggingPipelineDecisionTracer.java#L43) | Only enabled + TRACE among four combinations emitted a decision in ECS. The URL retained host and path. User information and query markers were absent. Restoring defaults silenced decisions. Fragments and free text require separate review. |

FIND-OPS-51 remains open for other producers, reports, archives and access. [L2](lib-02-review.md#decision) owns encoding and context handling. Producers must supply safe exception trees. [G08](#g08) leaves FIND-OPS-53 open for protected intent, independent alarms and attribution.

2026-12-14 · [L2 B-02](lib-02-review.md#context) checked a colliding MDC key and partial URL masking through the packaged provider.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · FIND-OPS-54**. Close the CLI disclosure and verify remaining channels before approval.

Project owner retains risk decisions. No merge or release decision.
