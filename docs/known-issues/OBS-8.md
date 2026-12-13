---
id: OBS-8
status: closed
type: technical-debt
area: processing
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Delivery and observer outcomes

[Русская версия](ru/OBS-8.md) · [Catalog](../KNOWN-ISSUES.md#obs-8)

## Verification evidence

E2 separates delivery/success observation and bounds fallback WARN RuntimeException; Error propagates. Synthetic provider failure was not a production Logback incident. [Spring publisher](../../adapters/adapter-events-spring/src/main/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisher.java)
