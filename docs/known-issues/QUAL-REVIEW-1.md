---
id: QUAL-REVIEW-1
status: deferred
type: technical-debt
area: ci
owner: maintainer and module owners
github:
  publication: exclude
  management: managed
---
# Complete the remaining module reviews in a patch release

[Русская версия](ru/QUAL-REVIEW-1.md) · [Catalog](../KNOWN-ISSUES.md#qual-review-1)

## Problem

**Deferred by the maintainer on 2026-12-02 · owner: maintainer and module owners.**
The remaining full QUAL/RETIRE/ARCH/TEST module reviews are excluded from 0.3.0
and will be selected for one of the later patch releases; no patch number is
assigned. The inventory is 29 functional JAR modules: six have previously
credited scoped reviews, while 23 retain deferred review work. Those 23 include
the new private `source-parser-protocol`, `adapter-source-process` and
`ioc-parser-worker` modules. Their complete module-documentation audits are
also deferred; current reference maps and READMEs remain maintained.

The impact is incomplete comprehensive review evidence, not 23 demonstrated
defects. Preserve prior source, tests, findings and accepted limitations for
credit when review resumes. This decision does not waive regression tests for
actual changes, enforced analyzer/coverage/boundary checks, security disposition,
known release blockers, or final source/binary/target qualification. It does not
authorize removing supported compatibility or migration/history surfaces.
Existing ARCH-6/CODE-6 implementation deferrals retain their own boundaries.

## Completion criteria

Return when the maintainer selects the patch scope. Reconcile the then-current
POM/README/code/test inventory with retained evidence, review the remaining
behavior/resource/concurrency/API/dependency/retirement risks, and give every
finding an owner and fix/accepted/deferred/not-applicable disposition. Close
each reviewed scope with named evidence and applicable checks; a green build
or deferred status alone is not review completion.
See the [module map](../MODULARIZATION.md) and [testing policy](../TESTING.md).
