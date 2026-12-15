# SD-OPS-04 · Operational health signals

[Русская версия](../ru/verification/ops-04-review.md) · [SD-OPS-04](../requirements/SD-OPS-04.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-04)

1 · Retrospective review of existing controls · SI-3 · 2026-12-14 · 398bdba1 · Bootstrap and operations

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#ops-04) · [THREAT-REGISTER](../THREAT-REGISTER.md#ops-04) · [RISK-REGISTER](../RISK-REGISTER.md#ops-04)

4–6 · [Design options](../requirements/SD-OPS-04.md#owners) · [Recovery](../requirements/SD-OPS-04.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Template exposes health and info at 127.0.0.1 port 8081 with details always. DEGRADED maps to HTTP 200. HealthCommand.call uses Java HttpClient with a 5 s default. O2 requests 10 s.

[HealthCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/HealthCommand.java), [SyncHealthIndicator](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/SyncHealthIndicator.java), [application.yml](../../../packaging/templates/application.yml), [ioc-config](../../../packaging/templates/ioc-config), [DataframeImportHealthIndicator](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportHealthIndicator.java), [JdbcImportStatusReader](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java)

HealthCommandTest checks UP, DOWN, component rendering and statusless responses. Operations must verify actual listeners. Open OPS-10 affects both CLI status and import health. The typed Long read of a NULL next_attempt_at_ms can fail. Compare empty, NULL and populated cases on SQLite before relying on either signal. A failed read cannot establish commit outcome.

[HealthCommandTest](../../../adapters/adapter-cli-picocli/src/test/java/com/iocextractor/adapter/in/cli/HealthCommandTest.java), [SyncHealthIndicatorTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/SyncHealthIndicatorTest.java), [DataframeImportHealthIndicatorTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DataframeImportHealthIndicatorTest.java)

**FIND-OPS-41** · Medium · Bootstrap and operations · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#ops-04) · [Return criteria](../requirements/SD-OPS-04.md#acceptance)

<a id="aggregate"></a>
### B-01, B-02 · Which signal governs activation?

2026-12-14 · `440b1d51` · Two isolated daemon starts with synthetic SQLite state. Both listeners bound only to IPv4 loopback on ephemeral ports. Local requests returned component details and build information without authentication. Startup included HTTP 200 DEGRADED before UP. Operations must still verify the installed profile, local readers and denial from unapproved networks.

| Observation | Aggregate / dataframeImport | CLI `health --json` |
| --- | --- | --- |
| Terminal parent | Both 200 UP | 0 |
| Replay child at SNAPSHOT_PINNED with NULL retry time | Both 500 with numeric `status` 500. Ping remained 200 UP and info remained readable. | 1 |
| Restart and successful child, two receipts | Both 200 UP | 0 |

**[OPS-10 and C4](csv-04-review.md#status).** [DataframeImportHealthIndicator](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportHealthIndicator.java#L48) reached [JdbcImportStatusReader](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java#L61). The server recorded the typed read failure. The HTTP error body contained only timestamp, status, error and path. Reading health left the sampled ledger, registration, rows and receipts unchanged. Check receipts before recovery. Track missing observations separately from process availability.

**CLI contract.** With a local HTTP fixture, [HealthCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/HealthCommand.java#L102) returned 1 for 200 DEGRADED with nested UP and 503 DOWN, 0 for 200 UP and 2 for missing status or malformed JSON. A deliberately inconsistent 503 with top-level UP also returned 0. Only the body determined success. This last combination was synthetic. No erroneous activation was observed on the daemon.

**[O2](ops-02-review.md#rollback).** The template required an active unit and requested the aggregate with host, port and a 10 s timeout. Replaying the measured CLI exit codes in a shell fixture accepted UP on attempt 40. Forty consecutive failures restored the previous file and checked it once. Unit control and validation were simulated. FIND-OPS-41 remains open. Verify the listener belongs to the intended service, require a successful HTTP response together with aggregate UP and repeat rollback under sustained degradation on the target.

<a id="callers"></a>
### B-02 and B-03 · Activation callers

2026-12-14 · `440b1d51` · **FIND-OPS-42 · High · Confirmed** mismatch with
draft .2. [Configuration activation](../../../packaging/templates/ioc-config#L70)
uses aggregate CLI status. [Install](../../../packaging/install.sh#L459)
when starting under systemd and [deployment including active rollback](../../../packaging/deploy-local-root.sh#L64)
require an active unit and [component checks](../../../packaging/release-bundle.sh#L137).
These require successful curl operations on three storage components and, with
a manifest, the parser. The text search accepts an UP status without checking
its JSON level. An unrelated aggregate failure can escape that decision.
Installation without startup makes no readiness check. [Installer failure recovery](ops-07-review.md#installer-recovery)
has a separate identity gap. Draft .2 requires aggregate UP. B-02 also
requires HTTP success, which needs explicit clause review. No incorrect live
deployment established. Retain component diagnostics, require
successful HTTP and top-level aggregate UP from the intended unit, then test
each caller with healthy components and failed aggregate, nested UP, restart
and rollback. The component fixture in `deploy-local-activation-test.sh` cannot
establish this condition.

**FIND-OPS-43 · Low · Confirmed** absence of an explicit response byte
budget in both paths. `HealthCommand.call` buffers a string and parses it,
and the shell captures the body. Timeouts and CLI heap limits do not establish
a per-response cap. Disruption is hypothetical. B-03 remains open.

<a id="activation"></a>
### O7 · Activation and rollback observations

2026-12-14 · `398bdba1` · A temporary variant of the local activation fixture recorded requests to [release-bundle.sh](../../../packaging/release-bundle.sh#L137) through a curl stub. The candidate passed with four successful component responses even though the fixture would reject the aggregate request. It also passed when each successful response had top-level DOWN and nested UP. The previous release without a manifest received three component probes on [rollback](ops-07-review.md#restart). Neither path requested aggregate health. This independently confirms FIND-OPS-42 for the shell decision. Actual endpoint replies and service identity remain target checks. The CLI uses [HealthCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/HealthCommand.java#L82) and evaluates the top-level status separately.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL for the proposed activation design** at 440b1d51 on 2026-12-14. FIND-OPS-42 prevents relying on .2 across all callers. This recommendation supersedes the earlier NOT VERIFIED assessment for that claim. The draft remains unapproved.

Project owner retains risk decisions. No merge or release decision.
