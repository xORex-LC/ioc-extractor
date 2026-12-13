---
id: TOOL-10
status: closed
type: technical-debt
area: ci
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Lifecycle load runner

[Русская версия](ru/TOOL-10.md) · [Catalog](../KNOWN-ISSUES.md#tool-10)

## Verification evidence

The lifecycle runner finds the delivered archive by submitted filename and SHA-256, including its sealed form. The 1,000-row isolated smoke passed expiry, retention and canonical ID non-reuse checks. The load profile has separate acceptance thresholds. [Harness](../../tools/dev/lifecycle-smoke.sh) · [Lifecycle operations](../guides/canonical-record-lifecycle.md)
