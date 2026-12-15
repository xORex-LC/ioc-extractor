# SD-OPS-04 · Operational health signals

[Русская версия](../ru/requirements/SD-OPS-04.md) · [Review](../verification/ops-04-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-04)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-14 · SI-3 · 398bdba1 |
| Owner for all clauses | Bootstrap and operations |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#ops-04) · [RISK-REGISTER](../RISK-REGISTER.md#ops-04) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B5 B6 · Local observers → daemon Actuator → health consumers or CLI. Trust host users and the selected endpoint. CLI URL overrides host and port.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-OPS-04.1 | TRUST · MUST · High | RISK-OPS-41 | Limit detailed endpoints to the approved audience. Deny release of a profile with unintended exposure. |
| SD-OPS-04.2 | REC · MUST · High | RISK-OPS-42 | For activation accept only the intended service with aggregate UP. Never substitute component success. Use the aggregate endpoint without component or URL substitution. |
| SD-OPS-04.3 | RES · MUST · Medium | RISK-OPS-43 | Enforce the approved response byte limit while reading each health reply. Reject oversize and incomplete replies without signalling readiness. |

<a id="owners"></a>
## 3. Responsibilities and options

Operations should size N in body bytes before decoding against the largest approved profile. A streaming cap covers missing lengths. Header checks alone cannot. Keep the time budget independent.

Operations must retain local-only access or review authenticated monitoring before remote exposure. Reduced details cost diagnostics in O5.

<a id="failure"></a>
## 4. Failure and recovery

Concurrent probes are observations. After restart query again. Parsed non-UP returns 1, missing status or failed connection 2.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [application.yml](../../../packaging/templates/application.yml) | [HealthCommandTest](../../../adapters/adapter-cli-picocli/src/test/java/com/iocextractor/adapter/in/cli/HealthCommandTest.java) | B-01, C-01 |
| .2 | [HealthCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/HealthCommand.java), [SyncHealthIndicator](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/SyncHealthIndicator.java), [ioc-config](../../../packaging/templates/ioc-config), [DataframeImportHealthIndicator](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportHealthIndicator.java), [JdbcImportStatusReader](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java) | [HealthCommandTest](../../../adapters/adapter-cli-picocli/src/test/java/com/iocextractor/adapter/in/cli/HealthCommandTest.java), [SyncHealthIndicatorTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/SyncHealthIndicatorTest.java), [DataframeImportHealthIndicatorTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DataframeImportHealthIndicatorTest.java) | B-02, C-01 |
| .3 | HealthCommand.call and ioc_release_health have timeouts. No explicit response size budget identified. | HealthCommandTest covers status interpretation. | B-03, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-04) · [Controls, tests and limits](../verification/ops-04-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Compare approved local requests and denied external access before and after restart, including info. Confirm the listener belongs to the expected unit and inspect effective overrides. |
| B-02 | .2 | With nested UP and aggregate DEGRADED at HTTP 200 expect exit 1. Restore aggregate UP and expect 0. Compare a failing import status read with ping, aggregate and CLI on one ledger. Test contradictory HTTP and body status separately. Require successful HTTP and aggregate UP before activation. Repeat for configuration, install, upgrade and rollback with passing components and a failed aggregate. |
| B-03 | .3 | Use fixed and chunked replies of N−1, N and N+1 body bytes, interrupted reads and a following valid request on both clients. Accept complete valid UP through N only. Check bounded retention, release and recovery. C-01 records N and peak use. |
| C-01 | All | Operations verifies bind overrides, endpoint audience and rollback on persistent degradation in O2. Check permitted local readers individually and observe loss of status independently of process health. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/ops-04-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-14 · [Extend aggregate and activation checks](../verification/ops-04-review.md#aggregate).

2026-12-14 · SI-3 baseline review. Proposed .3 and [B-03](../verification/ops-04-review.md#callers). Owner approval and execution pending.

2026-12-14 · Recorded [O7 activation evidence](../verification/ops-04-review.md#activation). Keep B-02 open across all callers.
