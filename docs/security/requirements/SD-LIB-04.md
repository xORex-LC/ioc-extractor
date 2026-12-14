# SD-LIB-04 · Time evidence and recovery API

[Русская версия](../ru/requirements/SD-LIB-04.md) · [Review](../verification/lib-04-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-04)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-13 · SI-2 · 6899d35d |
| Owner for all clauses | Trusted Time maintainers and consumer |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#lib-04) · [RISK-REGISTER](../RISK-REGISTER.md#lib-04) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B3 B6 · Host evidence, elapsed clock and checkpoint → TrustedTime estimate → strict clock or caller observation → P4. Consumer authenticates the provider.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-LIB-04.1 | TRUST · MUST · Critical | RISK-LIB-41 | Reject new evidence older than freshFor or above maximumUncertainty. Do not serve a strict estimate outside allowable holdover. |
| SD-LIB-04.2 | REC · MUST · High | RISK-LIB-42 | Consumer binds recovery to the current revoked proof. A mismatch leaves suspension intact. |

<a id="owners"></a>
## 3. Responsibilities and options

Consumers choose a bounded holdover or stop earlier at availability cost. Require the proof-checked path for concurrent recovery without removing the general API.

<a id="failure"></a>
## 4. Failure and recovery

On failed persistence do not claim new trust. Re-evaluate the stored anchor after restart. Serialize updates and preserve suspension until authorised recovery.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [TrustedTime](../../../platform/platform-trusted-time/src/main/java/com/iocextractor/platform/time/TrustedTime.java), [TimePolicy](../../../platform/platform-trusted-time/src/main/java/com/iocextractor/platform/time/TimePolicy.java) | [TrustedTimeTest](../../../platform/platform-trusted-time/src/test/java/com/iocextractor/platform/time/TrustedTimeTest.java) | B-01, C-01 |
| .2 | [TrustedTime](../../../platform/platform-trusted-time/src/main/java/com/iocextractor/platform/time/TrustedTime.java), [FileCheckpointStore](../../../platform/platform-trusted-time/src/main/java/com/iocextractor/platform/time/FileCheckpointStore.java), [TrustedTimeRuntime](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/TrustedTimeRuntime.java) | [TrustedTimeTest](../../../platform/platform-trusted-time/src/test/java/com/iocextractor/platform/time/TrustedTimeTest.java), [LinuxCheckpointIT](../../../platform/platform-trusted-time/src/test/java/com/iocextractor/platform/time/LinuxCheckpointIT.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-04) · [Controls, tests and limits](../verification/lib-04-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | With controlled clocks compare freshFor equality and one nanosecond beyond on new evidence. Exhaust holdover and require strict clock failure. Also confirm identical accepted evidence. Success must not refresh age or proof. Check the total age limit at equality and +1 ns. Exhaust uncertainty before freshness expires. |
| B-02 | .2 | Compare stale and matching proofs after restart with valid evidence. Only matching recovery can publish an updated checkpoint. Compare checkpoint bytes on refusal and reject reuse of the previous authorization. |
| C-01 | All | Consumer verifies provider permissions, restart across a boot change and unavailable-state handling before enabling P4. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/lib-04-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-14 · Refined proposed checks after the [local review](../verification/lib-04-review.md#residual).
