---
id: OPS-13
status: closed
type: technical-debt
area: packaging
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Deployment staging

[Русская версия](ru/OPS-13.md) · [Catalog](../KNOWN-ISSUES.md#ops-13)

## Verification evidence

Local deployment stages the unit and both CLI helpers through preflight. A failed activation recovers their prior versions, the active link and, after a start attempt, the stopped database snapshot for that attempt. [Activation regression](../../packaging/tests/deploy-local-activation-test.sh) · [Rollback procedure](../guides/deployment.md#manual-application-rollback)
