---
id: OPS-1
status: closed
type: technical-debt
area: sync
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Multi-file verification

[Русская версия](ru/OPS-1.md) · [Catalog](../KNOWN-ISSUES.md#ops-1)

## Verification evidence

Original multi-file/new-file verification is covered by recorded 100-DOCX intake; deterministic running-daemon/watch tests were freshly rechecked 2026-11-07. Full polling is the default; watcher is an accelerator. This does not qualify multi-endpoint identity/landing (OPS-12). [Daemon tests](../../bootstrap/ioc-app/src/test/java/com/iocextractor/DaemonIngestE2EIT.java), [batch history](../dev/native-capacity.md)
