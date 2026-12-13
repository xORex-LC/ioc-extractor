---
id: OBS-7
status: closed
type: technical-debt
area: processing
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Observer failure order

[Русская версия](ru/OBS-7.md) · [Catalog](../KNOWN-ISSUES.md#obs-7)

## Verification evidence

E2 keeps publication failure primary and distinct observer failure suppressed, including self/suppression-disabled cases. [Spring publisher](../../adapters/adapter-events-spring/src/main/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisher.java)
