---
id: CFG-5
status: closed
type: technical-debt
area: configuration
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Safe configuration diagnostics

[Русская версия](ru/CFG-5.md) · [Catalog](../KNOWN-ISSUES.md#cfg-5)

## Verification evidence

Controlled YAML/semantic/Boot reports exclude rejected values and raw causes; arbitrary framework DEBUG logs remain outside that guarantee. [Failure-report contract](../dev/configuration-failure-reports.md)
