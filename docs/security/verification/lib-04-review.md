# SD-LIB-04 · Time evidence and recovery API

[Русская версия](../ru/verification/lib-04-review.md) · [SD-LIB-04](../requirements/SD-LIB-04.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-04)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Trusted Time maintainers and consumer

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#lib-04) · [THREAT-REGISTER](../THREAT-REGISTER.md#lib-04) · [RISK-REGISTER](../RISK-REGISTER.md#lib-04)

4–6 · [Design options](../requirements/SD-LIB-04.md#owners) · [Recovery](../requirements/SD-LIB-04.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

confirm checks age and uncertainty under caller policy. clock permits bounded holdover. A material correction can revoke trust. Explicit rebase has a proof-checked overload. IOC owns lifecycle admission and SQLite persistence independently of FileCheckpointStore.

[TrustedTime](../../../platform/platform-trusted-time/src/main/java/com/iocextractor/platform/time/TrustedTime.java), [TimePolicy](../../../platform/platform-trusted-time/src/main/java/com/iocextractor/platform/time/TimePolicy.java), [FileCheckpointStore](../../../platform/platform-trusted-time/src/main/java/com/iocextractor/platform/time/FileCheckpointStore.java), [TrustedTimeRuntime](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/TrustedTimeRuntime.java)

Tests exercise corrections, corrupted state and cross-JVM restart. Host source authenticity and actual SQLite recovery remain P4 responsibilities.

[TrustedTimeTest](../../../platform/platform-trusted-time/src/test/java/com/iocextractor/platform/time/TrustedTimeTest.java), [LinuxCheckpointIT](../../../platform/platform-trusted-time/src/test/java/com/iocextractor/platform/time/LinuxCheckpointIT.java)

**FIND-LIB-41** · Medium · Trusted Time maintainers and consumer · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#lib-04) · [Return criteria](../requirements/SD-LIB-04.md#acceptance)

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · RISK-LIB-41**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
