---
id: OPS-7
status: closed
type: technical-debt
area: sync
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Export scheduling after commits

[Русская версия](ru/OPS-7.md) · [Catalog](../KNOWN-ISSUES.md#ops-7)

## Verification evidence

Post-completion CanonicalArtifactsChanged nudges coalesced quiet-period export; interval/reconcile remains authority. ADR-0014 R2; [coordination](../dev/event-coordination.md)
