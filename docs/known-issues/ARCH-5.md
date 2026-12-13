---
id: ARCH-5
status: deferred
type: technical-debt
area: processing
owner: ETL/platform architecture
github:
  publication: exclude
  management: managed
---
# Review internal ETL contracts before external reuse

[Русская версия](ru/ARCH-5.md) · [Catalog](../KNOWN-ISSUES.md#arch-5)

## Problem

**Deferred · owner: ETL/platform architecture.** The internal runner and direct
`Pipeline` construction need a deliberate consumer-contract review before reuse
outside this application. The constructor does not validate payload-type chains;
custom failure policies inspect compacted retained details, rather than complete
history. Policy runs after stages: initial FATAL does not prevent the first stage,
and an empty chain has no checkpoint. Observer/cleanup failures can follow stage
effects, and `stageFailed` is not exhaustive. The runner owns no transaction,
rollback, retry, timeout or cancellation protocol.

Keep the kernel internal, use typed composition and keep effect/recovery ownership
in the application. Non-throwing observers and sinks avoid adding failures after
effects; they do not provide durable completion evidence. These limits are now
documented in Javadoc and the module README; that documentation is neither a
behavior fix nor library admission. This deferred review is not a release blocker.

## Completion criteria

Activate before external reuse/publication. Close with explicit supported contracts
and consumer regressions for direct type composition, compacted custom policy,
seed diagnostics/empty chains, callback/scope failures and resource ownership.
See the [module reference](../../platform/platform-etl/README.md),
[Pipeline](../../platform/platform-etl/src/main/java/com/iocextractor/platform/etl/Pipeline.java),
[runner](../../platform/platform-etl/src/main/java/com/iocextractor/platform/etl/PipelineRunner.java)
and [observer](../../platform/platform-etl/src/main/java/com/iocextractor/platform/etl/PipelineObserver.java).
