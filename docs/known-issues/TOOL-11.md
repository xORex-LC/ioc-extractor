---
id: TOOL-11
status: closed
type: technical-debt
area: packaging
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Deployment build isolation

[Русская версия](ru/TOOL-11.md) · [Catalog](../KNOWN-ISSUES.md#tool-11)

## Verification evidence

Local deployment builds from a private source copy, checks the original commit, index and file contents, and records the source digest in the bundle manifest. Regression tests cover same-status edits, clean HEAD movement and the archive passed to activation. [Packaging](../../packaging/README.md#deploy-localsh)
