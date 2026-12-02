# ADR 0049: Isolate document parsing in a release-owned worker

Status: Accepted, 2026-12-01. Release qualification is tracked separately.

[Русская версия](ru/0049-isolated-document-parser.md)

## Context

The daemon accepts documents from a local inbox and ordinary SMB fetch. Their
format libraries can retain memory, consume scratch space or stall while the
application also owns canonical writes and publication. Existing data and sealed
plans must remain recoverable after a parser failure or a release transition.

## Decision

Use one child JVM per admitted parse. The application owns admission, immutable
input snapshots, the bounded request/response exchange, supervision and cleanup.
The worker owns format detection and text extraction. It receives one private
source and validated settings, returns typed outcomes and bounded text frames,
and stops when it loses its control channel. The worker has no canonical store,
transport or operator interface. Tika stays in the worker's runtime closure.

An unavailable parser pauses ordinary document work and new ordinary SMB copies.
The daemon exposes this lane through its own health component and can continue
independent work, including publication. Durable admission, confirmation receipts
and sealed plans retain their recovery roles. Recovery of a sealed plan does
not parse the source again. A new copy submitted after a terminal resource
rejection follows ordinary admission and receives its own observation.

Build and distribute both executables in one checksummed application archive.
The running executable resolves its sibling from the same immutable directory.
Deployment verifies the archive, both executables, the build/protocol pairing
and a bounded parser smoke before activation. Runtime readiness of the parser
is checked separately from YAML semantics and other health components. An upgrade
may require the coordinated recovery point for both executables, configuration,
unit, private intake state and both databases.

## Alternatives and consequences

A parser in the application JVM would save launch cost, but cancellation would
share the main JVM's memory and failure domain. A persistent parser service or
pool could amortize initialization, but it would add lifecycle, IPC or queuing
state before there is evidence that reuse is needed. A child process uses the
existing Java installation and systemd service. Optional OS containment can
tighten its resource limits. Startup and combined parent/child headroom remain
part of target capacity qualification.

The process protocol is internal. Structured feeds can reuse admission and
canonical processing without loading a document parser. A new transport can
implement bounded staging and delivery through the sync ports while keeping
its own network semantics.

[Processing](../dev/processing.md) · [Ingestion](../dev/ingestion.md) ·
[Packaging](../../packaging/README.md)
