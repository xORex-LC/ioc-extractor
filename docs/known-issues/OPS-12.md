---
id: OPS-12
status: open
type: bug
area: sync
owner: fetch/local landing
github:
  publication: exclude
  management: managed
---
# Fetch landing can overwrite a concurrent input

[Русская версия](ru/OPS-12.md) · [Catalog](../KNOWN-ISSUES.md#ops-12)

## Problem

**Release disposition, 2026-11-17:** the maintainer deferred remediation beyond
0.3.0. The defect remains open; coordinate all inbox writers and preserve the
landing restrictions below. Deferral does not provide no-replace ownership.

**Open · owner: fetch/local landing.** Before OPS-11, two synchronized endpoint
downloads on Linux produced two FETCHED records but one inbox file. The current
landing name includes the source ID in its digest, so equal metadata from
different sources gets separate filenames. The race remains when another writer
creates the same destination after `finalPathFor` checks absence and before
`Files.move(ATOMIC_MOVE)`. The move can replace that file.

## Completion criteria

Use distinct final names and coordinate all inbox writers; a separate CLI does
not share the daemon lane. Close with atomic ownership/no-replace landing,
deterministic endpoint/external-writer regressions and preserved crash-window
idempotency. See [fetch service](../../core/ioc-application/src/main/java/com/iocextractor/application/sync/RemoteFetchService.java)
and [remote operations](../guides/remote-storage-sync.md).
