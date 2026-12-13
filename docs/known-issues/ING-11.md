---
id: ING-11
status: closed
type: technical-debt
area: ingestion
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Plan per accepted observation

[Русская версия](ru/ING-11.md) · [Catalog](../KNOWN-ISSUES.md#ing-11)

## Verification evidence

One accepted plan per observation and durable evidence resume missing canonical writes, projection, archive and acknowledgement. Older partial runs without accepted-plan identity still require drain or manual reconciliation during cutover. [Recovery tests](../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DocumentPromotionRecoveryIT.java) · [Operator procedure](../guides/daemon-operations.md#understand-outcomes)

## History

`closed` for observation-linked runs
