# SD-STATE-04 · Validity and time admission

[Русская версия](../ru/verification/state-04-review.md) · [SD-STATE-04](../requirements/SD-STATE-04.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-04)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Lifecycle and host operations

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#state-04) · [THREAT-REGISTER](../THREAT-REGISTER.md#state-04) · [RISK-REGISTER](../RISK-REGISTER.md#state-04)

4–6 · [Design options](../requirements/SD-STATE-04.md#owners) · [Recovery](../requirements/SD-STATE-04.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Classpath TTL disabled. Installation template uses fixed 12h and rejects legacy records. JdbcLifecycleClock checks rollback against 2s skew and 30s clamp duration. Optional Trusted Time defaults off and persists a checkpoint. TrustedTimeRuntime refreshes the configured host file every second. HostTimeEvidenceFile checks regular file and write permissions, while L4 checks clock basis and evidence age. Protect the publishing directory separately.

[JdbcLifecycleClock](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleClock.java), [JdbcLifecycleActivationStore](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleActivationStore.java), [JdbcTrustedTimeCheckpoint](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcTrustedTimeCheckpoint.java), [LifecycleTimeWindow](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/LifecycleTimeWindow.java), [trusted-time-chrony.py](../../../packaging/trusted-time-chrony.py), [canonical-record-lifecycle.md](../../../docs/dev/canonical-record-lifecycle.md), [HostTimeEvidenceFile](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/HostTimeEvidenceFile.java), [TrustedTimeRuntime](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/TrustedTimeRuntime.java)

Tests cover rollback limits, persisted clamp age and fresh proof reaching the floor. Operations owes clock source qualification.

[JdbcLifecycleRuntimeIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleRuntimeIT.java), [DocumentPromotionRecoveryIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DocumentPromotionRecoveryIT.java), [HostTimeEvidenceFileTest](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/HostTimeEvidenceFileTest.java)

**FIND-STATE-41** · Medium · Lifecycle and host operations · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#state-04) · [Return criteria](../requirements/SD-STATE-04.md#acceptance)

<a id="residual"></a>
### P4 · Which deadlines are safe to act on?

2026-12-14 · `440b1d51` · SI-2 · Partial B-01 and B-02. The installation template specifies fixed 12-hour validity with Trusted Time disabled. The [L4 checks](lib-04-review.md#residual) and the following exercise used explicit test policies.

Four private SQLite databases used a matching proof, a trusted interval from T − 1 ms to T + 1 ms and a separate wall clock 30 days ahead. With an expiry request through T + 5 s the [JDBC window](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/LifecycleTimeWindow.java#L18) produced these results.

| Deadline | Active read | Expiry |
|---|---|---|
| T − 1 ms | Absent | One row expired |
| T or T + 1 ms | Deferred | Row retained |
| T + 2 ms | Present | Row retained |

With exact UTC equal to each remaining deadline, the read excluded the row and expiry moved it to history once. A separate JDBC test paused legacy activation on proof loss and resumed at the same cutoff. This leaves the installed one-way cutover and recovery set to verify.

[Bootstrap](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/TrustedTimeRuntime.java#L99) checks a matching revocation and whether the proposed upper bound reaches the stored floor. [JDBC](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleClock.java#L267) rechecks durable proof. In the [export exercise](out-02-review.md#residual) restart after revocation waited for time. An interval wholly behind the floor kept admission closed. A new measurement covering the floor permitted work. The original 12-hour deadline and source count remained unchanged.

Retain High for RISK-STATE-41 pending host qualification. On uncertainty defer the affected operation and preserve the record. Check the source before authorizing recovery. FIND-STATE-41 and [ING-16](../../../docs/KNOWN-ISSUES.md#ing-16) remain open.

2026-12-14 · [D5 B-03](doc-05-review.md#preview) separates fresh document promotion from changes to existing rows and projections during lifecycle admission. Recheck both effects on preview.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
