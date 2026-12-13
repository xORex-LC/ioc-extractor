---
id: ARCH-4
status: closed
type: technical-debt
area: processing
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Error propagation

[Русская версия](ru/ARCH-4.md) · [Catalog](../KNOWN-ISSUES.md#arch-4)

## Verification evidence

E2 unwraps Spring's Error wrapper and propagates the original Error; real annotated listener and direct Error are tested. Service owns listeners/executors. [Events Spring](../guides/libraries/events-spring.md)
