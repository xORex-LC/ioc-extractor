---
id: OUT-4
status: closed
type: technical-debt
area: export
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Export latency qualification

[Русская версия](ru/OUT-4.md) · [Catalog](../KNOWN-ISSUES.md#out-4)

## Verification evidence

The residual latency is accepted for the measured document profile with isolated parsing, full SQLite synchronization and complete candidate retention for replay. On 100,000 occurrences of 20 keys, the current path measured 2.68× elapsed time, 1.63× caller allocations and 0.59× sampled peak heap relative to the historical path. The current path is the baseline for later comparisons. Sustained load and host sizing belong to TOOL-3. [Release evidence](../../.github/release-evidence/0.3.0.md#out-4-qualification) · [Measurements](../dev/native-capacity.md#december-2026-document-preparation-measurements)

## History

`closed` for 0.3.0
