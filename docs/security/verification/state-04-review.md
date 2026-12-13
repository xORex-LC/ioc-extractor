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

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
