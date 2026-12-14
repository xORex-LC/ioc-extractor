# SD-OPS-04 · Operational health signals

[Русская версия](../ru/verification/ops-04-review.md) · [SD-OPS-04](../requirements/SD-OPS-04.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-04)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Bootstrap and operations

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#ops-04) · [THREAT-REGISTER](../THREAT-REGISTER.md#ops-04) · [RISK-REGISTER](../RISK-REGISTER.md#ops-04)

4–6 · [Design options](../requirements/SD-OPS-04.md#owners) · [Recovery](../requirements/SD-OPS-04.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Template exposes health and info at 127.0.0.1 port 8081 with details always. DEGRADED maps to HTTP 200. HealthCommand.call uses Java HttpClient with a 5 s default. O2 requests 10 s.

[HealthCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/HealthCommand.java), [SyncHealthIndicator](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/SyncHealthIndicator.java), [application.yml](../../../packaging/templates/application.yml), [ioc-config](../../../packaging/templates/ioc-config), [DataframeImportHealthIndicator](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportHealthIndicator.java), [JdbcImportStatusReader](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java)

HealthCommandTest checks UP, DOWN, component rendering and statusless responses. Operations must verify actual listeners. Open OPS-10 affects both CLI status and import health. The typed Long read of a NULL next_attempt_at_ms can fail. Compare empty, NULL and populated cases on SQLite before relying on either signal. A failed read cannot establish commit outcome.

[HealthCommandTest](../../../adapters/adapter-cli-picocli/src/test/java/com/iocextractor/adapter/in/cli/HealthCommandTest.java), [SyncHealthIndicatorTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/SyncHealthIndicatorTest.java), [DataframeImportHealthIndicatorTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DataframeImportHealthIndicatorTest.java)

**FIND-OPS-41** · Medium · Bootstrap and operations · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#ops-04) · [Return criteria](../requirements/SD-OPS-04.md#acceptance)

2026-12-14 · [C4 B-03](csv-04-review.md#status) reproduced OPS-10 at the loopback HTTP component and CLI on one ledger. The aggregate response, installed listener and access controls still need separate checks.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
