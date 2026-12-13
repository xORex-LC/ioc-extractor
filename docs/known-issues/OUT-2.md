---
id: OUT-2
status: deferred
type: technical-debt
area: export
owner: Output/security
github:
  publication: exclude
  management: managed
---
# Spreadsheet formula handling

[Русская версия](ru/OUT-2.md) · [Catalog](../KNOWN-ISSUES.md#out-2)

## Problem

CSV quoting is not spreadsheet formula neutralization; default source markers constrain dangerous prefixes, arbitrary future text may not

## Completion criteria

Broader marker/free-text policy; validate/reject or add explicit spreadsheet encoding without silently changing machine-feed values

## Ownership and references

Output/security; [threat model](../security/THREAT-MODEL.md)
