---
id: OPS-8
status: qualification
type: technical-debt
area: import
owner: SMB import/target deployment
github:
  publication: exclude
  management: managed
---
# Managed SMB import needs per-target qualification

[Русская версия](ru/OPS-8.md) · [Catalog](../KNOWN-ISSUES.md#ops-8)

## Problem

**Qualification · owner: SMB import/target deployment.** Historical P8 Samba results
do not establish the later two-identity ADR-0025 contract for every server family.
Each claimed target needs distinct producer/service identities, capability gate,
producer-denial, server no-replace rename/share modes, stable file ID, disconnect
recovery, exact terminal purge and `CHANGE_NOTIFY` evidence. Polling replaces lost
notifications, not ownership/retention checks.

## Completion criteria

Keep managed SMB import disabled until its configured source is qualified.
Close per claimed family with the full evidence; an offline skip or one family
cannot qualify another. This ID replaced an accidentally reused active OPS-7;
the historical OPS-7 fast path remains closed separately.
See [import operations](../guides/dataframe-import.md) and [ADR 0025](../ADR/0025-managed-import-smb-service-namespace-and-terminal-retention.md).
