# Known issues and technical debt

[Русская версия](ru/KNOWN-ISSUES.md) · [Registry rules](known-issues/README.md)

Generated from issue cards. Dates and results apply only to the stated scope and targets.

This registry separates current defects and missing qualification from deliberate
extension options and completed work. IDs are stable and never reused. Capability
docs own mechanisms, ADRs own decisions, and release records own candidate-specific
results. This document owns the remaining problem, impact and completion condition.

Statuses reviewed **2026-12-03** against the `0.3.0-SNAPSHOT` source and retained
qualification evidence. A source review, passing focused test or historical load
result does not establish a fresh full release gate or qualify another deployment.
The December 5 release verification updates the SRC-3 and ING-16 entries below.

## How to use the registry

| State | Meaning |
|---|---|
| `open` | A demonstrated defect or accepted implementation task remains |
| `partial` | Part is implemented; the stated remainder is still open |
| `qualification` | Implementation exists, but the named target/acceptance evidence is missing |
| `deferred` | Deliberate extension or improvement; activate only on its stated trigger |
| `closed` | The original scope has implementation and supporting evidence; later limits stay separate |
| `out-of-scope` | The proposal was explicitly excluded from the current product scope |

Owners below identify responsibilities, not new assignments or delivery dates.
Legacy effort estimates are not a current schedule. Do not close an item solely
because an unrelated gate passes or an interface exists. On closure, keep its ID
and move the outcome and evidence to the archive. Link to an item with its lowercase
ID anchor, for example `KNOWN-ISSUES.md#ops-11`.

Address possible lost/skipped input and inconsistent activation first
([OPS-12](#ops-12)),
alongside the security disposition in [SRC-3](#src-3). Then address retry/status
failures and outstanding resource/deployment qualification. New enrichment,
formats and tooling options do not replace this operational work.

Completed background changes also include framework-free pipeline contracts in
platform-etl, configured source/sink charset enforcement, and empty source labels
with SOURCE.MARKERS_UNMATCHED instead of the old UNKNOWN sentinel.

These entries do not promise an implementation or a release date. A port, small
module or supported configuration knob is not itself a defect. Keep the inward
dependency rule and service-owned policies when activating a proposal.

Archive entries preserve the original scope. They do not claim that all neighboring
features or resource budgets are complete. Dated qualification remains dated.

## Open (`open`)

| ID | Issue | GitHub |
|---|---|---|
| <a id="ops-12"></a><a id="ops-12--fetch-landing-can-overwrite-a-concurrent-input"></a>[OPS-12](known-issues/OPS-12.md) | Fetch landing can overwrite a concurrent input | — |
| <a id="8-source-parsing--dependency-surface-src"></a><a id="src-3"></a><a id="resource-security-and-target-qualification"></a><a id="src-3--runtime-advisory-matches-need-security-disposition"></a>[SRC-3](known-issues/SRC-3.md) | Runtime advisory matches need security disposition | — |
| <a id="tool-9"></a><a id="tool-9--activate-independent-library-versions-in-maven-and-ci"></a>[TOOL-9](known-issues/TOOL-9.md) | Activate independent library versions in Maven and CI | — |

## Partially implemented (`partial`)

| ID | Issue | GitHub |
|---|---|---|
| <a id="5-код-смелл-code"></a><a id="code-1"></a>[CODE-1](known-issues/CODE-1.md) | Remaining extraction cleanup | — |
| <a id="ext-2"></a>[EXT-2](known-issues/EXT-2.md) | Onion domain recognition | — |
| <a id="ext-3"></a>[EXT-3](known-issues/EXT-3.md) | Extraction corpus coverage | — |
| <a id="ing-16"></a><a id="ing-16--utc-versus-durable-high-water-discrepancy"></a>[ING-16](known-issues/ING-16.md) | UTC versus durable high-water discrepancy | — |
| <a id="ops-3"></a>[OPS-3](known-issues/OPS-3.md) | Remote transport capability checks | — |
| <a id="performance-ci-backlog"></a><a id="tool-3"></a><a id="performance-engineering-and-capacity-planning--tool-3-backlog"></a>[TOOL-3](known-issues/TOOL-3.md) | Performance CI and capacity | — |
| <a id="9-developer-tooling--build-tool"></a><a id="tool-7"></a><a id="active-library-and-developer-tooling-work"></a><a id="tool-7--unexplained-historical-temporary-gpg-key-failure"></a>[TOOL-7](known-issues/TOOL-7.md) | Unexplained historical temporary GPG-key failure | — |

## Awaiting qualification (`qualification`)

| ID | Issue | GitHub |
|---|---|---|
| <a id="ops-8"></a><a id="ops-8--managed-smb-import-needs-per-target-qualification"></a>[OPS-8](known-issues/OPS-8.md) | Managed SMB import needs per-target qualification | — |

<a id="deferred-improvements-and-extension-options"></a>

## Deferred (`deferred`)

| ID | Issue | GitHub |
|---|---|---|
| <a id="6-архитектура--модульность-arch"></a><a id="arch-1"></a>[ARCH-1](known-issues/ARCH-1.md) | Platform module granularity | — |
| <a id="arch-2"></a>[ARCH-2](known-issues/ARCH-2.md) | Pattern engine port ownership | — |
| <a id="arch-3"></a>[ARCH-3](known-issues/ARCH-3.md) | Module modeling tools | — |
| <a id="arch-5"></a><a id="arch-5--review-internal-etl-contracts-before-external-reuse"></a>[ARCH-5](known-issues/ARCH-5.md) | Review internal ETL contracts before external reuse | — |
| <a id="arch-6"></a><a id="arch-6--bootstrap-capability-boundaries-and-assembly-coupling"></a>[ARCH-6](known-issues/ARCH-6.md) | Bootstrap capability boundaries and assembly coupling | — |
| <a id="code-5"></a>[CODE-5](known-issues/CODE-5.md) | Nullness contracts | — |
| <a id="code-6"></a><a id="code-6--deferred-consolidation-and-orchestration-refactoring"></a>[CODE-6](known-issues/CODE-6.md) | Deferred consolidation and orchestration refactoring | — |
| <a id="exp-1"></a>[EXP-1](known-issues/EXP-1.md) | STIX and OpenIOC export | — |
| <a id="exp-2"></a>[EXP-2](known-issues/EXP-2.md) | Debian package lifecycle | — |
| <a id="exp-3"></a>[EXP-3](known-issues/EXP-3.md) | Appliance delivery adapters | — |
| <a id="exp-4"></a>[EXP-4](known-issues/EXP-4.md) | Columnar analytics | — |
| <a id="exp-5"></a>[EXP-5](known-issues/EXP-5.md) | Incremental export modes | — |
| <a id="3-экстракция--корпус-ext"></a><a id="ext-1"></a>[EXT-1](known-issues/EXT-1.md) | IPv6 and email indicators | — |
| <a id="ing-15"></a><a id="ing-15--large-document-end-to-end-resource-acceptance"></a>[ING-15](known-issues/ING-15.md) | Large-document end-to-end resource acceptance | — |
| <a id="ing-7"></a>[ING-7](known-issues/ING-7.md) | Incremental projection refresh | — |
| <a id="ing-8"></a>[ING-8](known-issues/ING-8.md) | HTTP entry point | — |
| <a id="4-наблюдаемость-obs"></a><a id="obs-4"></a>[OBS-4](known-issues/OBS-4.md) | Durable diagnostic records | — |
| <a id="obs-5"></a>[OBS-5](known-issues/OBS-5.md) | Elasticsearch mappings | — |
| <a id="obs-6"></a>[OBS-6](known-issues/OBS-6.md) | Invalid logging field types | — |
| <a id="ops-2"></a>[OPS-2](known-issues/OPS-2.md) | Log rotation policy | — |
| <a id="ops-4"></a>[OPS-4](known-issues/OPS-4.md) | Durable event delivery | — |
| <a id="ops-5"></a>[OPS-5](known-issues/OPS-5.md) | Fetch history and discovery | — |
| <a id="ops-6"></a>[OPS-6](known-issues/OPS-6.md) | Parallel fetch within an endpoint | — |
| <a id="out-1"></a>[OUT-1](known-issues/OUT-1.md) | Enrichment providers | — |
| <a id="out-2"></a>[OUT-2](known-issues/OUT-2.md) | Spreadsheet formula handling | — |
| <a id="qual-review-1"></a><a id="qual-review-1--complete-the-remaining-module-reviews-in-a-patch-release"></a>[QUAL-REVIEW-1](known-issues/QUAL-REVIEW-1.md) | Complete the remaining module reviews in a patch release | — |
| <a id="src-1"></a>[SRC-1](known-issues/SRC-1.md) | Parser dependency scope | — |
| <a id="tool-1"></a>[TOOL-1](known-issues/TOOL-1.md) | Affected test selection | — |
| <a id="tool-2"></a>[TOOL-2](known-issues/TOOL-2.md) | Java formatting | — |
| <a id="tool-4"></a><a id="external-harness-acceptance-for-tool-4"></a>[TOOL-4](known-issues/TOOL-4.md) | External test infrastructure | — |
| <a id="tool-5"></a><a id="mutation-expansion-acceptance-for-tool-5"></a>[TOOL-5](known-issues/TOOL-5.md) | Mutation testing expansion | — |

<a id="closed-and-excluded-items"></a>

<a id="архив-закрытых-долгов"></a>

## Closed (`closed`)

| ID | Issue | GitHub |
|---|---|---|
| <a id="arch-4"></a>[ARCH-4](known-issues/ARCH-4.md) | Error propagation | — |
| <a id="cfg-1"></a>[CFG-1](known-issues/CFG-1.md) | ID start validation | — |
| <a id="cfg-2"></a>[CFG-2](known-issues/CFG-2.md) | Configuration cross-checks | — |
| <a id="cfg-3"></a>[CFG-3](known-issues/CFG-3.md) | Runtime stage numbering | — |
| <a id="cfg-4"></a>[CFG-4](known-issues/CFG-4.md) | Strict configuration binding | — |
| <a id="cfg-5"></a>[CFG-5](known-issues/CFG-5.md) | Safe configuration diagnostics | — |
| <a id="code-2"></a>[CODE-2](known-issues/CODE-2.md) | CSV lookup duplication | — |
| <a id="code-3"></a>[CODE-3](known-issues/CODE-3.md) | Classification decision reuse | — |
| <a id="code-4"></a>[CODE-4](known-issues/CODE-4.md) | Diagnostic catalog discovery | — |
| <a id="exp-6"></a>[EXP-6](known-issues/EXP-6.md) | Pinned export retention | — |
| <a id="exp-7"></a>[EXP-7](known-issues/EXP-7.md) | Pending export revisions | — |
| <a id="ing-1"></a>[ING-1](known-issues/ING-1.md) | Ingestion retention | — |
| <a id="ing-10"></a>[ING-10](known-issues/ING-10.md) | Recovery before polling | — |
| <a id="1-демон--ингест-ing"></a><a id="ing-11"></a>[ING-11](known-issues/ING-11.md) | Plan per accepted observation | — |
| <a id="ing-12"></a>[ING-12](known-issues/ING-12.md) | Bounded hash retry | — |
| <a id="ing-13"></a>[ING-13](known-issues/ING-13.md) | Oversized source handling | — |
| <a id="ing-14"></a>[ING-14](known-issues/ING-14.md) | Quiet-period recovery | — |
| <a id="ing-17"></a>[ING-17](known-issues/ING-17.md) | Terminal state comparison | — |
| <a id="ing-18"></a>[ING-18](known-issues/ING-18.md) | Prepared document rejection | — |
| <a id="ing-3"></a>[ING-3](known-issues/ING-3.md) | Daemon health transport | — |
| <a id="ing-4"></a>[ING-4](known-issues/ING-4.md) | Durable ingestion state | — |
| <a id="ing-4a"></a>[ING-4a](known-issues/ING-4a.md) | Run recovery after commit | — |
| <a id="ing-5"></a>[ING-5](known-issues/ING-5.md) | Aggregation trigger | — |
| <a id="ing-6"></a>[ING-6](known-issues/ING-6.md) | Partition wrapper removal | — |
| <a id="ing-9"></a>[ING-9](known-issues/ING-9.md) | Relative archive paths | — |
| <a id="obs-1"></a>[OBS-1](known-issues/OBS-1.md) | Severity mapping | — |
| <a id="obs-10"></a>[OBS-10](known-issues/OBS-10.md) | Throwable field mapping | — |
| <a id="obs-2"></a>[OBS-2](known-issues/OBS-2.md) | Projection diagnostics | — |
| <a id="obs-3"></a>[OBS-3](known-issues/OBS-3.md) | Logging catalog | — |
| <a id="obs-7"></a>[OBS-7](known-issues/OBS-7.md) | Observer failure order | — |
| <a id="obs-8"></a>[OBS-8](known-issues/OBS-8.md) | Delivery and observer outcomes | — |
| <a id="obs-9"></a>[OBS-9](known-issues/OBS-9.md) | Event identity fields | — |
| <a id="obs-d1"></a>[OBS-D1](known-issues/OBS-D1.md) | Diagnostics integration | — |
| <a id="obs-d3"></a>[OBS-D3](known-issues/OBS-D3.md) | Structured event fields | — |
| <a id="ops-1"></a>[OPS-1](known-issues/OPS-1.md) | Multi-file verification | — |
| <a id="7-экспорт--упаковка--ops-exp--ops"></a><a id="ops-10"></a><a id="sync-status-and-deployment-defects"></a><a id="ops-10--import-status-fails-on-a-null-retry-deadline"></a>[OPS-10](known-issues/OPS-10.md) | Import status and health fail when the head delivery has no retry deadline | [#45](https://github.com/xORex-LC/ioc-extractor/issues/45) |
| <a id="ops-11"></a>[OPS-11](known-issues/OPS-11.md) | Source identity in discovery | — |
| <a id="ops-13"></a>[OPS-13](known-issues/OPS-13.md) | Deployment staging | — |
| <a id="ops-14"></a>[OPS-14](known-issues/OPS-14.md) | Configuration field origins | — |
| <a id="ops-15"></a>[OPS-15](known-issues/OPS-15.md) | Schema migration rollback | — |
| <a id="ops-7"></a>[OPS-7](known-issues/OPS-7.md) | Export scheduling after commits | — |
| <a id="ops-9"></a>[OPS-9](known-issues/OPS-9.md) | Remote retention cleanup | — |
| <a id="2-обогащение-вывода-out"></a><a id="out-3"></a>[OUT-3](known-issues/OUT-3.md) | Fixed lifecycle confirmation | — |
| <a id="out-4"></a>[OUT-4](known-issues/OUT-4.md) | Export latency qualification | — |
| <a id="src-2"></a>[SRC-2](known-issues/SRC-2.md) | Parser isolation and bounded intake | — |
| <a id="tool-10"></a>[TOOL-10](known-issues/TOOL-10.md) | Lifecycle load runner | — |
| <a id="tool-11"></a>[TOOL-11](known-issues/TOOL-11.md) | Deployment build isolation | — |
| <a id="tool-6"></a>[TOOL-6](known-issues/TOOL-6.md) | Library API compatibility | — |
| <a id="tool-8"></a>[TOOL-8](known-issues/TOOL-8.md) | Publication recovery | — |

## Excluded (`out-of-scope`)

| ID | Issue | GitHub |
|---|---|---|
| <a id="ing-2"></a>[ING-2](known-issues/ING-2.md) | Tail and rotation modes | — |
