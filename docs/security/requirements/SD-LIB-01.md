# SD-LIB-01 · Keyed execution and event callbacks

[Русская версия](../ru/requirements/SD-LIB-01.md) · [Review](../verification/lib-01-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-01)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-14 · SI-2 · 398bdba1 |
| Owner for all clauses | Concurrency, events and Spring adapter maintainers |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#lib-01) · [RISK-REGISTER](../RISK-REGISTER.md#lib-01) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B3 B6 · Library clients → caller-owned keys and pool → callback. Service events → Spring listeners → P6. Code in one JVM shares authority.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-LIB-01.1 | RES · MUST · High | RISK-LIB-11 | Executor must reject the next queued item at capacity and preserve serial execution within the key. |
| SD-LIB-01.2 | REC · MUST · High | RISK-LIB-12 | Consumer advances durable state only on independent completion evidence, even after observer failure. |

<a id="owners"></a>
## 3. Responsibilities and options

Prefer client-side key admission over a new global library limit changing fairness. Maintainers to document pool rejection behavior and P6 fallback before BLD5.

<a id="failure"></a>
## 4. Failure and recovery

Shutdown rejects new submissions. On lost notification reconcile from storage on restart. Bound distinct keys outside the per-key executor.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [BoundedKeyedSerialExecutor](../../../platform/platform-concurrency/src/main/java/com/iocextractor/platform/concurrent/BoundedKeyedSerialExecutor.java), [SyncConfig](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/SyncConfig.java), [DataframeImportRuntimeConfiguration](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportRuntimeConfiguration.java) | [BoundedKeyedSerialExecutorTest](../../../platform/platform-concurrency/src/test/java/com/iocextractor/platform/concurrent/BoundedKeyedSerialExecutorTest.java) | B-01, C-01 |
| .2 | [SpringControlEventPublisher](../../../adapters/adapter-events-spring/src/main/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisher.java), [EventCoordinationConfig](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/EventCoordinationConfig.java) | [SpringControlEventPublisherTest](../../../adapters/adapter-events-spring/src/test/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisherTest.java), [SpringControlEventPublisherIT](../../../adapters/adapter-events-spring/src/test/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisherIT.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-01) · [Controls, tests and limits](../verification/lib-01-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Hold one callback, fill N waiters, reject N+1, run another key on a spare worker and verify FIFO after release. Include zero, callback failure and close during work. Distinguish immediate refusal from later abandonment when the pool rejects dispatch. |
| B-02 | .2 | Compare successful and failed listener paths plus dropped event. After restart reconcile once and verify durable state independently. Count publication, dispatch and receiver effects separately under observer exceptions and queue rejection. Repeat notifications after restart. |
| C-01 | All | Consumer owner verifies the published combination with a throwing pool rejection policy and confirms recovery without duplicates. Measure aggregate active keys and workers in the caller, including saturation and P6 recovery. Record drain timeout, independent receiver evidence and remaining ledger entries. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/lib-01-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-14 · [Extend consumer cases after local review](../verification/lib-01-review.md#admission).
