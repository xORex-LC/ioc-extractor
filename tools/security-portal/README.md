# Offline Security Engineering portal

Start on the overview or open a record directly. Follow a link in either
direction and check the original document at the displayed revision. The
Russian interface preserves source wording and offers the paired document
where one exists. Use a current browser with JavaScript enabled.
No site, server, account, analytics or network access is needed to read the page.

## Build a public copy

Use a trusted, clean Linux checkout with Git and Python 3.11 or later. Run
`make github-bootstrap` once for the pinned PyYAML dependency of the
[public registry exporter](../security-debt/README.md). The portal itself uses
the Python standard library. The following commands run offline.

```bash
project=$(git rev-parse HEAD)
base=$(mktemp -d)
make security-portal-public PROJECT="$project" OUTPUT="$base/public"
printf '%s\n' "$base/public/index.html"
```

Open the file locally. In the registry choose `adapters/adapter-transport-smb` and search for
`SD-SMB-01.1`. Its accepted design and its planned cases are distinct. Open
`OPS-10` to read the published history and the bounded verification result.
Try `К04.2`, `K04.2` and `k04-2` to reach the same rule. Search terms are
matched together, including translated excerpts and evidence. Exact identifiers
rank first. Planned cases index their own translated acceptance row. Rule checks
index the corresponding C6 criterion. Try `заявлено 1023` for `SD-SMB-01.A-01`
or `подменить цель` for `CHECK-K01-1`. Filter values within a record come
from the selected snapshot.

## Navigate a snapshot

- The overview opens the exact set behind each indicator. One record can have
  several reasons for inclusion. Counts use distinct canonical IDs. The date
  of an event comes from the source. Use comparison to see what changed
  between revisions.
- The registry has one tab per record type. Choose values within a field to
  include any of them. Different fields must all match. Changing tabs retains
  valid conditions and reports dropped ones. Chips remove individual conditions.
  Reset clears search and selection filters. Sorting, column visibility and
  density are independent. Shared values may appear above the table.
- Public selection URLs include the query and filters. Anyone with a copy of
  the address can read these terms. Use only public text. Named views are
  optional and specific to the snapshot and browser profile. Deleting a view
  removes its saved configuration. One damaged entry can be removed separately.
  Browser history and backups can survive.
- Use the record ID after the fragment sign, for example `#SD-SMB-01.1`.
  Append `/source`, `/translation` or `/evidence` to open a view. Links open a
  side panel or a full-width panel on small screens. Open a standalone page
  from the panel. Use Back for one step and the return link or Escape to
  recover the original list, focus and scroll position. A direct link opened
  without that history starts a separate page.
- In analytics, the matrix follows threats, risks, clauses, rule bases,
  planned cases and their observations. Filter by module and gap category.
  The matrix matches the implementation map of the clause on that path.
  A shared case cannot pull in a different clause's modules or verdicts.
  The gaps view and matrix flag assets with no path to a module through
  either the clause or its operation. This describes the available mapping.
  The risk filter identifies risks without a direct requirement or matrix
  link to a clause. A missing link alone says nothing about whether
  treatment is mandatory or complete. The filter excludes a risk with a
  structured acceptance decision. Only the teaching example supplies that
  flag today. The current risk register reader preserves the treatment text
  and leaves acceptance for the owner to verify.
  Use the result freshness filter for a case with historical evidence.
  The gaps view explains the missing information per record. The results
  page separates scoped observations from plans and design reviews. Read
  the linked passage for the precise scope. Source text and embedded links
  remain inert.

Try `FIND-DOC-43`, its observation `RESULT-SD-DOC-04.scope-check`, case
`SD-DOC-04.B-03`, rule `К03.1`, clause `SD-DOC-04.3`, risk `RISK-DOC-43`,
threat `THR-DOC-43` and asset `ASSET-DOC-43`. The module names on this asset
come from the operation context. Direct links to the module in the clause
implementation map take precedence. Counts include both kinds of links.
Review the labelled path before attributing a control to a module. The
graph uses the same relationships as the accessible text lists.

The matrix binds each threat and risk pair to the assets on that row.
Several paths to the same risk count once. When a threat contributes
to different risks, only the listed assets follow each path. The build
checks the pairs and their asset groups in both languages. In the
objectives register, `Objective` identifies the entry type. An asset
links to that goal without acquiring a lifecycle status from it.

## Interpret the result

- [Catalog](catalog.py) reads the [explicit document list](sources.txt) as
  regular UTF-8 blobs at the requested HEAD. The committed exporter supplies
  the other allowed sources, English issue cards with their Russian pairs and
  the bilingual remediation queue. Local notes, untracked data and changes to
  the data in the checkout cannot change that snapshot.
- [Wire validation](wire.py) checks one complete version 1 packet per audience.
  The source owner maintains status and priority. Both audiences can include
  a proposed priority on a finding. It never sets the current priority.
  Where the source provides no applicability mapping, the portal leaves it
  unknown. An empty result cannot establish compliance.
- [Assembly](portal.py) checks identifiers, aliases, source membership,
  translations, explicit anchors and directed edges. Incoming links derive
  from outgoing links. A case number is local to its operation. An implementation
  reference does not establish coverage. A review recommendation, a planned
  check, an adopted rule and an executed observation have distinct scopes.
- A draft can contain agreed clauses. Inspect the clause status and the
  separate card decision. Links from a rule to planned cases name the shared
  clause. They establish traceability only. For example, follow `К03.1` through
  `SD-DOC-04.B-03` to `RESULT-SD-DOC-04.scope-check` and its full review.
  The section can have a different date and baseline from the original review.
  A short source revision stays verbatim and cannot prove an exact match.
- The snapshot date is the project commit date in UTC. Only an explicit
  `evidenceAt` can match that revision. Even a match does not imply a pass.
  A different SHA is historical. With no SHA inspect the named source manually.
  No timestamp on an output file refreshes evidence.
- [Assessment](assurance.py) separates a clause decision, applicability,
  implementation, an observed result and evidence freshness. The current
  cards do not declare a complete applicable set or a full mandatory run
  list. A map of implementation references cannot supply either decision.
  Confirmed coverage counts explicitly applicable, implemented and agreed
  or accepted clauses with dated, successful, in-scope evidence for every
  mandatory case on this revision. A design review or a method description
  cannot supply an execution result. Ambiguous latest dates, excluded cases,
  missing runs and expired evidence prevent credit. An explicit expiry includes that
  day. The denominator includes all applicable clauses, including exceptions.
  A missing denominator leaves the percentage unknown. The module chart
  measures the share of directly mapped clauses with observations.
- For a shared case the most recent result is selected per clause and
  case for coverage, the matrix and regression checks. An observation
  naming a different clause does not count towards this one. The case
  card still shows its latest observation across subjects. Where the
  plan explicitly limits the scope, an inconsistent observation stops
  generation and comparison. Adding the first run does not redefine the plan.
- A manual method can satisfy the planning check. Only an approved exception
  with a matching subject, scope, reason and valid interval can suppress its
  specified gap. Neither one confers a passing verdict. These structured
  decisions are exercised in synthetic examples. The current source readers
  do not infer them from free text. Confirm actual exceptions with the owner.
  Missing links declared in an export as out-of-catalog clause names remain
  diagnostics. A broken internal graph stops generation.
- The risk columns show the first current assessment and a conditional
  projection when stated. Proposed scenarios, context links and suggested
  actions give no assurance of acceptance or completion. Initial severity
  comes from the historical English-only inventory. Current priority, status
  and membership still come from the registry. A recorded repair may lead
  from a retired finding to its closure evidence without renaming the issue.
- Preserve canonical IDs and add old names as explicit aliases at the source.
  Never reuse a retired address. A removed record has no link target unless its
  owner retains a historical entry. Case, rule and section changes require
  updating readers, language pairs and tests together. Recheck the supported
  Markdown table shapes when changing a source. The build checks structure,
  while translation meaning and release decisions require human review.

## Compare local snapshots

Open the comparison tab and choose a trusted local page built with the
same comparison format and audience. Choose which snapshot is the base.
Follow an ID to the open page or expand the old projection for an item
from the other file. Only that projection is available for removed items.
Compare the displayed revisions with the trusted inputs independently.
The page cannot authenticate another file, its dates or its claimed origin.

[Comparison](compare.js) reads one bounded UTF-8 data block in memory.
The file is limited to 32 MiB and the block to 8 MiB. Version 3 accepts
arrays and scalar values, up to 8,000 records, 45,000 directed edges and
350,000 array delimiters (opening brackets and commas). Each record allows
up to 48 aliases, 1,024 outgoing edges, 512 required checks and 1,024 latest
observations. The generator and reader limit text fields in this projection
to 768 UTF-16 units, IDs to 120 and relation names to 128. Long narratives
stay in the source view. A limit violation stops the build.
The reader checks identities, aliases, edge endpoints and the internal
consistency of declared positive coverage. Cross-type, split or merged
identities require human reconciliation. A failed selection clears the
previous comparison. It cannot change the active registry, saved lists or
statuses. Regenerate older pages, including comparison versions 1 and 2, from
compatible source revisions. The registry export remains at version 1.

The document baseline, evidence revision and revision of the latest result
are separate fields. Only a unique latest observation with an explicit
evidence revision can supply a result revision. A short commit in the
source remains a baseline, even if it matches the beginning of a full SHA.

Differences describe the projected fields and links. The definition
fingerprint covers the record body, profile and scope. In the owner edition
it also covers the observation and the title, profile and body of any
merged supplement. Inspect the source for full text and event history.
A regression requires a comparable case changing
from pass to fail. The definition, subject and tested scope must match.
Both observations need evidence on their respective revisions dated no
later than each snapshot. That same date limit applies to coverage credit.
Regressions count distinct cases and list the affected subjects and
evidence. Errors and missing runs have their own labels. When the applicable set,
scope, mandatory checks or their definitions change, compare the two
denominators separately.

## Owner-only build

Run separately on a trusted host with the authorized registry in a second,
clean Git checkout outside the project. Verify both full commit IDs independently,
including the registry exporter code. The private command executes that code
with the local user's privileges. A SHA identifies it but does not confer trust.
The owner supplies `REGISTRY` and `REVISION` in the environment. Keep all output,
temporary storage and logs separate from public jobs and shared directories.

```bash
umask 077
owner_base=$(mktemp -d)
mkdir "$owner_base/tmp"
TMPDIR="$owner_base/tmp" make security-portal-private PROJECT="$(git rev-parse HEAD)" \
  REGISTRY="${REGISTRY:?}" REVISION="${REVISION:?}" OUTPUT="$owner_base/view"
```

Only this process joins the public packet to the registry export. The page
contains the selected full source documents. Anyone who obtains a copy can read
them. Protect the file, the browser profile and any backups accordingly. A
matching `id` and `publicId` with the same status and priority gets one entry
with two sources. Its additional view uses `/supplement`. Other shared names
or unresolved local links fail the build. The page shows the evidence for
each source separately and keeps the published history apart from the
verification record. If both sources propose priorities, each keeps its
own proposal in the card and the comparison. Neither overrides the other.
Only the assigned priority enters the queue count. The comparison retains
the public evidence flag when an owner supplement is added or removed.
The registry narrative alone cannot substantiate a run.
A denied, incomplete or stale export stops the build. A successful complete
zero-count selection is valid.

The overview uses the latest dated activity per record across both sources.
It labels the source of the title and shows both titles for a tie. Each
source keeps its explicit record date, falling back to the maximum event
date in its own history when needed. Event order in the file is preserved.
The full dated list uses the same order as the preview. The main title
identifies the record. For merged records the date cell names the sources
and titles of the latest activity.
The comparison separates the explicit record date, the result date and
the latest event date for each source. Registry version 1 supplies only
event dates for the owner history. The card labels dates derived from that
history. Consult the source for the event text. An undated observation
keeps its date empty even when the clause has a date. Neither record nor
event dates can refresh a verification result.

An issue history consisting of a standalone `` `closed` YYYY-MM-DD `` marker
contributes a dated event when both language versions and the status agree.
The portal cross-checks date headings on the first nonblank line of each
verification section following the [bilingual example](../../docs/known-issues/OPS-10.md).
Only the English heading supplies a record date. The date forms are
`YYYY-MM-DD` after “Closed on” and `DD.MM.YYYY` after “Закрыто”. A conflicting
date, repeated heading or invalid calendar date in these markers stops
generation. A year alone, indented code, fenced examples and dates in
prose supply no dates. Free-form history remains available in the card.

Use a separate, access-controlled browser profile without sync for each
audience. A file URL or a storage key is no access boundary. Generated
owner record links bind a position to the two revisions and record order.
Incoming legacy addresses can still expose an ID in browser history.
Owner search terms and filter selections normally live only in tab memory.
Their temporary links do not survive a reload. Explicitly saving a named
view stores the name and conditions in plain text in browser storage.
Use that feature only in the protected profile. If storage is unavailable
the registry still works without it. Keep owner pages and screenshots out
of public directories, sessions and CI.

Each destination must be new, under an existing trusted parent. Only a
successful command makes the named output usable. Do not combine output trees,
add files to them or fall back to an older index after an error. Recheck access,
both revisions, schema and available storage, then rebuild in a fresh directory.
Nothing here publishes a page, uploads a file, changes the registry or grants
access.

The trusted tools and document list belong to the checkout running the
command. Run from a fresh clone at the named revision for a reproducible
delivery. Git and exporter reads have time and size limits. A document can
contain at most 1 MiB. A single batch of source documents or an exporter
response can contain at most 64 MiB. Review a new format or an unexpectedly
large input before changing those limits.

## Offline CI and browser checks

On an isolated public runner with a complete checkout, read-only contents and
the above dependencies, run the following without credentials or shared caches.
The [reference check](../workspace/README.md) requires its own Python dependency.
No deployment or artifact upload is configured.

```bash
make docs-references-check
make security-portal-check
```

The latter runs the equivalent of
`python3 -B -m unittest discover -s tools/security-portal -p 'test_*.py'`
in the card reader environment. Tests build the actual public page twice
around a synthetic owner build, compare bytes and logs, check source changes,
negative inputs, inverse links, isolation and recovery. No real registry is
needed. For browser qualification use a separate environment with Playwright
and its Chromium installed. From the project root run
`python3 -B tools/security-portal/browser.py "$base/public/index.html" --audience public`.
Pass `--audience private` with the owner file only on the authorized host.
Screenshot output is optional for public pages only. These checks cover keyboard
focus, narrow and wide layouts, navigation, filtering and network independence.
They do not certify accessibility across all browsers or assistive technologies.

For the public browser check, pass `--examples "$base/examples"` to create
and test two separate synthetic pages. Open the target page and select
the base file to try a rename, a regression, an error, a manual test, an
exception and a changed denominator. These pages use their own comparison
family. No teaching records enter either production build.
