---
id: OPS-3
status: partial
type: technical-debt
area: sync
owner: SMB/sync
github:
  publication: exclude
  management: managed
---
# Remote transport capability checks

[Русская версия](ru/OPS-3.md) · [Catalog](../KNOWN-ISSUES.md#ops-3)

## Problem

generic sync lacks the full capability gate; managed import already has blocking per-source probes/health

## Completion criteria

Need for broader generic preflight; preserve operator-owned share/ACL and separate producer-denial qualification in OPS-8

## Ownership and references

SMB/sync; [import](../dev/dataframe-import.md)
