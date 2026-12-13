---
id: TOOL-4
status: deferred
type: technical-debt
area: ci
owner: Integration/test infrastructure
github:
  publication: exclude
  management: managed
---
# External test infrastructure

[Русская версия](ru/TOOL-4.md) · [Catalog](../KNOWN-ISSUES.md#tool-4)

## Problem

external suites still require operator-provided fixtures; centralized capability/provisioning/evidence control is absent

## Completion criteria

Before another integration family or required external CI status; meet the acceptance contract below

## Ownership and references

Integration/test infrastructure; [external tests](../TESTING.md#external-and-slow-evidence)

## Detailed acceptance

### External-harness acceptance for TOOL-4

Require one suite registry with lifecycle, capabilities, expected counts, timeout,
owner, cadence and gate policy; a secret-free provisioned target descriptor;
readiness/capability checks; isolated namespace/lease; failure-safe verified cleanup
and bounded janitor. Credentials enter only through a secret boundary, not Maven
properties or retained reports. The verifier must prove expected equals executed,
reject silent provisioned skips and distinguish product/environment/capability/
cleanup/inconclusive outcomes. Evidence binds commit, suite/runner/provider
revision, redacted target, reports, diagnostics and cleanup. A stable Make/CI
facade must migrate SMB plus a second real integration family; abstractions alone
do not close it. Offline verify remains independent.
