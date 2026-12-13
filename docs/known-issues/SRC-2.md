---
id: SRC-2
status: closed
type: technical-debt
area: ingestion
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Parser isolation and bounded intake

[Русская версия](ru/SRC-2.md) · [Catalog](../KNOWN-ISSUES.md#src-2)

## Verification evidence

Bounded source admission/snapshots, isolated paired parser JVM, typed budgets/rejection, durable retry and outage recovery. Clean `f661de51` / archive `d8120a01…154e4` passed source/CI/security, full five-document delivery/payload checks, live Windows SMB and real privileged install/upgrade/forced-failure rollback. Scope is the measured finite profile and engineering candidate; final-version/rebuilt archives and other targets require their own applicable gates. [Configuration](../guides/configuration.md#source-reading), [rejection/recovery](../dev/ingestion.md#parser-outage-and-rejection), [qualification](../../.github/release-evidence/0.3.0.md#src-2-candidate-f661de51).
