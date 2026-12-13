---
id: OBS-D3
status: closed
type: technical-debt
area: processing
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Structured event fields

[Русская версия](ru/OBS-D3.md) · [Catalog](../KNOWN-ISSUES.md#obs-d3)

## Verification evidence

Event-local scalar fields use typed SLF4J key/value; MDC owns ambient correlation. Current Boot 4 encoder preserves the contract. [Observability](../dev/observability.md)
