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

<a id="residual"></a>
### L4 · When may a consumer use UTC?

2026-12-14 · `440b1d51` · SI-2 · B-01 and B-02. A temporary Java consumer used a controlled elapsed clock, a private file checkpoint and a nonempty restart policy ID. The following limits apply only to this fixture.

| Observation | Result |
|---|---|
| New measurement aged 2 s, then a separate sample aged 2 s + 1 ns | Accepted at `freshFor`, rejected beyond it. |
| New measurement at age zero, radius 100 ms or 100 ms + 1 ns | Accepted at `maximumUncertainty`, rejected beyond it. With 10 ppm drift and 5 µs margin, the strict clock was unavailable after 1 s even inside the fresh interval. |
| One accepted measurement, age 2 s through clean restart | CONFIRMED at 2 s, HOLDOVER 1 ns later and still usable at total age 5 s. At 5 s + 1 ns the strict clock refused service. Repeating the measurement returned true without changing checkpoint bytes or extending trust. |
| Material correction, then reopen with a different simulated boot identity | Recovery at the opening tick failed. A later observation with a different proof left the checkpoint unchanged. The matching revoked proof admitted a new timeline once. Repeating that authorization failed. |

[Confirmation](../../../platform/platform-trusted-time/src/main/java/com/iocextractor/platform/time/TrustedTime.java#L262) recognizes a previous anchor. Use a current observation or the strict clock to authorize work. The [host publisher](../../../packaging/trusted-time-chrony.py#L61) preserves measurement age using [Chrony reference time](https://chrony-project.org/doc/4.6/chronyc.html). The publisher tests used fixed reports. Neither local freshness nor a proof ID establishes that the upstream clock is correct.

**RISK-LIB-41.** Retain Low × Critical = High assuming protected provider selection and publishing rights. A plausible but wrong initial interval can affect every expiry decision. Recommend bounded holdover only with a qualified source and drift budget. Stopping at loss of confirmation reduces reliance on extrapolation at the cost of earlier pauses. For RISK-LIB-42 use the [proof-checked overload](../../../platform/platform-trusted-time/src/main/java/com/iocextractor/platform/time/TrustedTime.java#L201) for operator recovery. Keep provider authorization, the SQLite floor and [lifecycle admission](state-04-review.md#residual) with IOC. No public API or version change.

FIND-LIB-41 remains open. Operations must verify upstream authentication, publication rights, suspend and real boot changes under the selected policy. Requalify after source, namespace, policy or checkpoint changes.

**Scope for L4, P4 and E2.** Filtered offline Maven run on Temurin 21.0.11+10, 189 Surefire and 158 Failsafe tests across 25 classes with no skips. Three publisher tests and the temporary comparisons ran separately. No installed service, real time provider, release qualification or independent review of these additions.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · RISK-LIB-41**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
