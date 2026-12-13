---
id: TOOL-5
status: deferred
type: technical-debt
area: ci
owner: Test quality/module owners
github:
  publication: exclude
  management: managed
---
# Mutation testing expansion

[Русская версия](ru/TOOL-5.md) · [Catalog](../KNOWN-ISSUES.md#tool-5)

## Problem

PIT pilot is intentionally domain-only; no reviewed adoption matrix for other production scopes

## Completion criteria

Dedicated test-quality work or a demonstrated critical assertion gap; meet the acceptance contract below

## Ownership and references

Test quality/module owners; [mutation pilot](../TESTING.md#diagnostic-pilots)

## Detailed acceptance

### Mutation-expansion acceptance for TOOL-5

Use the current production universe from the build configuration, not the obsolete
21-module count; TCK stays outside production mutation denominators. Start with
pure application/platform scopes; do not admit integration-heavy adapters/bootstrap
by default. Record
adopt/defer/reject per scope, critical behavior/test consumers and rationale.
Admitted packages/consumers must have reproducible commands, HTML/XML reports,
commit/tree identity and no silent overlap/gaps. Measure time, memory,
mutation/test-strength signal, NO_COVERAGE and survivor noise; give survivors an
owner/disposition. Adopt cadence/gates only after stable pilots and reviewed policy.
Decide differential analysis separately, including cache correctness and licensing;
do not turn the diagnostic pilot into an unconditional PR score.
