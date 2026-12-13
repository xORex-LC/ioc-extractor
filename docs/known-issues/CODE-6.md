---
id: CODE-6
status: deferred
type: technical-debt
area: processing
owner: the capability maintainers below, coordinated by code-health review
github:
  publication: exclude
  management: managed
---
# Deferred consolidation and orchestration refactoring

[Русская версия](ru/CODE-6.md) · [Catalog](../KNOWN-ISSUES.md#code-6)

## Problem

**Deferred · owner: the capability maintainers below, coordinated by code-health
review.** On 2026-11-18 the maintainer moved the following proposed refactoring
outside 0.3.0 because its implementation and requalification scope is too large
for this release. The findings remain debt; lower analyzer counts are not an
acceptance criterion. The scope is finite, not a container for unrelated future
cleanup. Bootstrap organization is tracked separately as [ARCH-6](../KNOWN-ISSUES.md#arch-6).

| Retained intake / owner | Remaining debt | Return and acceptance boundary |
|---|---|---|
| `QUAL-CPD-14` / JDBC storage | Repeated schema-name indexing and ordered public-header knowledge | Shared package-private ownership after null/duplicate/order/error characterization; reuse `JdbcSql`; preserve SQL, transactions and migrations |
| `QUAL-CPD-16` / application lifecycle | Repeated unique/nonblank artifact-catalog validation in projection, history and reconciliation | Compare all three contracts before sharing validation; preserve copy/order and distinct invalid-input outcomes; retain separate cadence/work/clock owners |
| `QUAL-CPD-08` / daemon lifecycle | Repeated executor shutdown/await/interrupt protocol around different scheduler states | Local stop helper only after timeout/interruption/stop-versus-follow-up tests; timer/admission/cancellation remain local; no universal scheduler base |
| `QUAL-CPD-02/03` / IOC observability and bootstrap | Repeated diagnostic-summary fields and common event metadata MDC | Share only common mapping; preserve handler-specific fields, scope restoration and failure behavior; keep application result types and IOC schema out of reusable libraries |
| `QUAL-CPD-12` / CSV import | Repeated header/full-read parser opening and Reader stack | Local owned scope only after partial-initialization cleanup tests; preserve charset/separator/limit order, exception/cause/messages and consumer failures |
| `QUAL-PMD-03/04/06/14` / export, ingest, extraction and import composition | Long constructor lists mix explicit ports with operational settings | Consider cohesive immutable settings where justified; preserve validation; no dependency bundle or builder solely to reduce arity |
| `QUAL-PMD-01/02/05/07/10/11/15/16/17/19` / ingest, sync, import, storage and bootstrap | Complex durable workflows and fingerprint serialization | One behavior table and characterization per method, then bounded typed/private steps; preserve commit/recovery/idempotency, primary/suppressed failures and fingerprint bytes |

## Completion criteria

Activate a selected slice when its capability changes or a dedicated maintenance
iteration is accepted. Record the invariant, owner, compatibility boundary and
meaningful tests before changing it. Existing accepted enum/model duplication,
compatibility constructors and explicit port wiring are not automatically new
refactoring tasks. Deferral changes no analyzer rule, suppression, coverage floor,
test integrity check or release security obligation. Known runtime defects retain
their own IDs and dispositions.

See [storage](../dev/storage.md), [lifecycle](../dev/canonical-record-lifecycle.md),
[ingestion](../dev/ingestion.md), [observability](../dev/observability.md) and
[testing policy](../TESTING.md) for the behavior that future slices must preserve.
