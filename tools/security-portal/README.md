# Offline Security Engineering portal

[Open the public portal](https://xorex-lc.github.io/ioc-extractor/) or
[build a local copy](#build-a-public-copy). Follow a link in either
direction and check the original document at the displayed revision. The
Russian interface preserves source wording and offers the paired document
where one exists. Use a current browser with JavaScript enabled.
The local copy works without a server, account or network connection.
Use only public inputs on the hosted site. Keep restricted comparisons offline.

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
  When returning to a view that changed or disappeared in this or another
  tab, the browser keeps the displayed selection and drops the stale name.
  It restores an ordinary selection URL in the public edition. The owner
  edition uses a temporary in-memory address. Browser history and backups
  can survive deletion.
- Use the record ID after the fragment sign, for example `#SD-SMB-01.1`.
  Append `/source`, `/translation` or `/evidence` to open a view. Links open a
  side panel or a full-width panel on small screens. Open a standalone page
  from the panel. Use Back for one step and the return link or Escape to
  recover the original list, focus and scroll position. Escape returns to
  the last control that opened a record, including links outside the table.
  If that control has disappeared, focus moves to the page. A direct link opened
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

Try `FIND-DOC-43`, the source analysis `RESULT-SD-DOC-04.scope-check`, case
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
- [Review sections](review_sections.py) follow anchored Markdown headings
  through their children. The design indicator counts each operation's
  explicit negative Design Gate recommendation once. A dated recommendation
  and emphasis markup are supported. Conditional recommendations, joint
  reviews, activation decisions and finding verdicts have separate scopes.
  An explicitly dated gate carries its own decision date. For example,
  [the activation decision](../../docs/security/verification/ops-04-review.md#decision)
  cites a different baseline from the report header. The card preserves both.
  A negative recommendation cannot change the approved status of a card.
  Missing, duplicate or conflicting primary recommendations stop the build.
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
  measures the share of directly mapped clauses with observations. Its
  numerator includes partial observations and failures. Follow the
  indicator to see each distinct clause once, even across several paths.
- A group heading identifies cases. Each excerpt has its own subjects.
  For instance, [the output checks](../../docs/security/verification/ops-05-review.md#outputs)
  give a failure for `SD-OPS-05.1`, a four-way configuration exercise for
  `.2` and a separate output-format exercise for `.3`. The latter two have
  no verdict. The open questions in the closing paragraph have their own
  scope. For instance, the protected audit trail in
  [G08](../../docs/security/verification/ops-05-review.md#g08) concerns
  `.3`. It appears separately from the format observation. A search for
  `FIND-OPS-53` with a failure filter must not return the CLI failure on
  `.1`. The matrix shows the clause verdict in the requirement column
  and any case result in the check column. Open a record to inspect the
  matched passages. Separate paragraphs can capture a control, the failure
  and recovery after restart.
  A case without a mapped subject can still have an observation. Neither
  the whole operation nor every clause of that case inherits it.
  In the [shared volume experiment](../../docs/security/verification/smb-pilot-review.md#g06)
  the document allocation could be reused after close and the completed CSV
  snapshot had no remaining partial. These observations concern resource
  release. The interrupted document request was waiting for a session.
  Cancellation of an active CSV writer, crash recovery and a later daemon
  commit remain unverified in this experiment.
  The [copy recovery report](../../docs/security/verification/smb-import-copy-review.md#residual)
  distinguishes a restart with an already published copy from a transient
  transfer failure. The first preserved the delivery identity and pinned
  the expected size and digest once (`SD-SMB-03.B-04`, clause `.6`).
  The second left no partial at final inspection after a retry. It gives
  no evidence of cleanup on restart. Clause `.7` retains its separate
  observation from the shared volume experiment (`SD-SMB-03.B-05`).
- The [review reader](review_notes.py) matches paragraphs, table rows or
  list items in both languages. The [data path](data_reviews.py) and
  [service and build](service_reviews.py) indexes locate passages in their
  owning reports. A selector supplies no verdict, date or revision. A case
  number identifies the plan. Crediting an observation requires evidence
  of the action or its effect on that subject in both editions.
  A source analysis, test assertion,
  host setting, related control or tabletop exercise can appear as context
  only. The protocol link opens the cited section. For example, the
  [withdrawal exercise](../../docs/security/verification/build-04-review.md#g09)
  gives context for B-03 and C-01. It did not demonstrate withdrawal at
  an installed client. [The retry delay](../../docs/security/verification/smb-import-queue-review.md#current-evidence)
  is an observation of both status readers for `SD-CSV-04.B-03`. It provides
  context for `SD-SMB-02.A-03` and the timing aspect of `SD-SMB-02.B-05`.
  It establishes neither failure classification nor alarm delivery.
  A separately documented outcome on the same input stays
  with its original subject. Follow the [cleanup experiment](../../docs/security/verification/state-05-review.md#replay)
  from `SD-STATE-05.B-03` and `SD-SMB-02.B-05` to see the distinction.
- The results list splits shared evidence by case. A paragraph can describe
  several experiments. In that case the reader selects the relevant sentences
  or spans in each language. An ellipsis in brackets marks skipped material.
  Observation tables must keep the header's column count on every row.
  A merged row or a missing condition in a required passage stops the build.
  Search within results uses the passages for that row in both languages.
  When following a case, clause or rule to related evidence, a free-text
  query stays within the linked observations even with no outcome filter.
  For a shared record, the module, operation, text and outcome filters must
  match one observation. Its modules come from the clauses it exercised.
  A case with no observed clause can identify the operation alone.
  For instance, in the [CLI experiment](../../docs/security/verification/document-intake-review.md#residual)
  the five completed artifacts belong to the uninterrupted control for
  `SD-DOC-01.B-03`. Both `SD-DOC-01.B-01` and `SD-DOC-05.B-03` cite
  the dry run in the same paragraph.
  Search for `Dry run and reconciliation` to find the binding failure
  in [OUT-03](../../docs/security/verification/out-03-review.md#binding).
  The separate cleanup observation uses its own excerpt. Totals for a
  [mixed input set](../../docs/security/verification/csv-02-review.md#local)
  appear once on the evidence card. The source gives no per-case breakdown.
  The distinct count is a count of **evidence records**. A summary such as
  [the publication review](../../docs/security/verification/build-05-review.md#residual)
  links back to [the same run](../../docs/security/verification/build-05-review.md#g09).
  In the evidence registry, related evidence and results, a complete
  finding ID selects its links even in reviews that have no outcome.
  For observations, a complete case, clause or rule ID also selects the
  linked subject.
  Both translations can abbreviate the case in prose. For instance,
  `SD-CSV-04.B-03` and the successful outcome select both the local and
  integration records for `OPS-10`. Neither `OPS-1` nor the open follow-up
  `SD-CSV-04.C-01` selects those two results. Outside a passage filter
  ordinary text search also covers the complete source. A direct observation,
  a verification result and a passing mention have different meanings. For example, both local and integration records for
  `OPS-10` mention `FIND-OPS-42`. Neither verifies its closure. Only the
  integration record provides closure evidence for `OPS-10` itself.
  Follow a finding to its evidence list to see the same passage, subjects
  and result filters. A match on a mention shows the outcome of that
  passage for the named subject. A mention outside the passages keeps its
  link and contributes no result. For example, the
  [expiry note](../../docs/security/verification/csv-04-review.md#expiry)
  mentions `OPS-10`. It belongs to the evidence registry under either
  name of the finding. It contributes no observation of that finding to
  the results table and cannot satisfy an observation filter for a
  module, operation or outcome.
  One record can match both a clause
  verdict and a partial case observation. It still occupies one row in the
  related list. A text query and a result filter must match the same
  passage. For instance, `CONFIG.YAML_INVALID` is part of the partial
  B-01 observation. It cannot explain the CLI failure in the same section.
  The reverse route shows the finding's own lifecycle state.
  A reference can use a retired name or a link to the issue card.
  For instance, [the status experiment](../../docs/security/verification/csv-04-review.md#status)
  mentions `FIND-CSV-41` in B-03. Both that name and `OPS-10` lead to
  the same excerpt. B-01 retains its own set of references.
  Finding links also follow the excerpt. For example, the
  [replay check](../../docs/security/verification/csv-04-review.md#replay)
  describes two deviations for `SD-CSV-04.B-02`. Each has a separate SMB
  subject. This does not supply a verdict for the entire case.
- Each distinct evidence record can cover several clauses. At
  [local verification](../../docs/security/verification/csv-04-review.md#ops-10-verification)
  the comparison of six tables supports the read-only status check.
  A concurrent failure is relevant to aggregate health. Only
  `SD-CSV-04.B-03` for `.3` has the explicit PASS. The integration record
  keeps its own scope. The [queue review](../../docs/security/verification/smb-import-queue-review.md#residual)
  also refers to an existing replay experiment. The case card links to the
  original without adding another execution for that reference.
  Similarly the [copy recovery check](../../docs/security/verification/smb-import-copy-review.md#residual)
  refers to the ownership hold in `SD-SMB-02.B-03`. Its deviation belongs
  to `SD-SMB-02.2`. Follow `FIND-SMB-13` to see only that clause
  and its modules. The observation for `SD-SMB-02.1` remains available
  separately from the finding.
- A missing or ambiguous locator, a lost or unclassified numbered section
  or a reference outside the plan stops generation. This check also covers
  simultaneous heading changes in both editions. A new prose observation
  requires manual indexing. When a report changes, compare both versions
  with the affected acceptance plans, including those of other operations.
  Check the control, failure, recovery and limits before updating selectors
  and independent test expectations. Structural checks cannot determine
  whether all free text has been interpreted correctly.
- For a shared case the most recent result is selected per clause and
  case for coverage, the matrix, links in both directions, related-record
  lists and regression checks. An observation
  naming a different clause does not count towards this one. The case
  card still shows its latest explicit result across subjects. Where the
  plan explicitly limits the scope, an inconsistent observation stops
  generation and comparison. Adding the first run does not redefine the plan.
- Two same-day results remain ambiguous unless the [integration record](../../docs/security/verification/csv-04-review.md#ops-10-integration)
  explicitly links the local check of the matching tree. The reader requires
  the same source, case, clause, rule and scope, both passes, a working-tree
  baseline and an exact integration revision. The history preserves both
  results. The local baseline cannot serve as the revision of the tested
  working tree. An undated member of a series prevents choosing the latest
  result by order of appearance.
- A manual method can satisfy the planning check. Only an approved exception
  with a matching subject, scope, reason and valid interval can suppress its
  specified gap. Neither one confers a passing verdict. These structured
  decisions are exercised in synthetic examples. The current source readers
  do not infer them from free text. Confirm actual exceptions with the owner.
  Missing links declared in an export as out-of-catalog clause names remain
  diagnostics. A broken internal graph stops generation.
- [Risk assessments](ratings.py) check both language versions against the
  likelihood and impact matrix in the
  [engineering convention](../../docs/conventions/security-engineering-convention.md).
  Read the section conditions together with the row. The columns distinguish
  an initial, provisional or proposed assessment, an alternative assumption,
  a future scenario, a conditional projection and a retained level. A
  residual level awaiting acceptance stays labelled. Proposed scenarios,
  context links and suggested actions give no assurance of acceptance or
  completion. Initial finding severity
  comes from the historical English-only inventory. Current priority, status
  and membership still come from the registry. A recorded repair may lead
  from a retired finding to its closure evidence without renaming the issue.
- Preserve canonical IDs and add old names as explicit aliases at the source.
  Never reuse a retired address. A removed record has no link target unless its
  owner retains a historical entry. Case, rule and section changes require
  updating readers, language pairs and tests together. Recheck the supported
  Markdown table shapes when changing a source. The build checks structure,
  while translation meaning and release decisions require human review.
- [Identifiers](identifiers.py) begin with a Unicode alphanumeric character
  or underscore. Later characters can also include a period or hyphen.
  Canonical, former, retired and reserved addresses share one namespace
  under full Unicode case folding. For example, `Straße` and `STRASSE`
  collide. The reader uses the generating interpreter's embedded character
  ranges and folding table. Free-text search additionally uses NFC and treats
  Russian `ё` and `е` alike. Those letters remain distinct in addresses.

## Compare local snapshots

Open the comparison tab and choose a trusted local page built with the
same comparison format and audience. Choose which snapshot is the base.
Follow an ID to the open page or expand the old projection for an item
from the other file. Only that projection is available for removed items.
Compare the displayed revisions with the trusted inputs independently.
The page cannot authenticate another file, its dates or its claimed origin.

[Comparison](compare.js) reads one bounded UTF-8 data block in memory.
The file is limited to 32 MiB and the block to 8 MiB. Version 4 accepts
arrays and scalar values, up to 8,000 records, 45,000 directed edges and
observation pairs combined and 350,000 array delimiters (opening brackets and
commas). Each record allows up to 48 aliases, 48 retired finding IDs,
1,024 outgoing edges, 1,024 observation pairs, 512 required checks and 1,024
latest observations. The generator and reader limit text fields in this projection
to 768 UTF-16 units, IDs to 120 and relation names to 128. Long narratives
stay in the source view. A limit violation stops the build.
The reader checks identities, aliases, edge endpoints and the internal
consistency of declared positive coverage. Each observation retains the
case and the clause it exercised. An empty clause identifies evidence
limited to the case. The reader reconciles these pairs with the plan and
the evidence links. This makes a change visible even if the same set of
cases and clauses appears in both snapshots. Cross-type, split or merged
identities require human reconciliation. A failed selection clears the
previous comparison. It cannot change the active registry, saved lists or
statuses. Comparison requires matching Unicode data versions. For older
pages, including comparison versions 1 through 3, rebuild the inputs in
separate directories with compatible tools. Keep the originals for history.
The registry export remains at version 1.

The document baseline, evidence revision and revision of the latest result
are separate fields. Only a unique latest observation with an explicit
evidence revision can supply a result revision. A short commit in the
source remains a baseline, even if it matches the beginning of a full SHA.
Each side of the comparison computes partial observations from that
snapshot's own links. An observation without a verdict, a missing run
and an ambiguous latest result have separate labels. A design review
has no execution outcome.

Differences describe the projected fields and links. The definition
fingerprint covers the obligation or action, profile and scope. A separate
digest tracks each requirement row and the text of its implementation map.
Changing a progress note alone leaves the obligation comparable. The
affected modules and libraries remain part of the scope. Each planned case
and clause includes its operation's boundary, common test setup, shared
limits and recovery conditions. For example, changing the
[byte limit formula](../../docs/security/requirements/SD-SMB-01.md#requirements)
or the [transport exercise](../../docs/security/requirements/SD-SMB-02.md#acceptance)
changes the definition even with identical table rows. A condition specific
to one case family stays with that family.

[Scenario resolution](plan_scope.py) incorporates the actions a case calls,
including nested calls. It also includes the referenced
[recovery procedure](../../docs/guides/daemon-operations.md#backup-and-recovery)
and selected instructions in review reports. A follow-up assigned to operations
belongs to that target check. Both sides of the [shared volume exercise](../../docs/security/verification/smb-pilot-review.md#shared)
depend on the document budget and the copy reservations. The target repeat
inherits those conditions. The participants share the fixture, including
the number of sources, deferral, cancellation, retained charges, restart
and alarm delivery. Capacity shortage requires preserving queue position
and rechecking capacity before resuming. A change to the procedure for
quarantining an oversized input leaves this exercise comparable.
Comparison checks both the case and the tested clause. The recovery
tables contain several independent branches. The operation
retains the full table and the case incorporates its applicable steps.
Both participants in a joint test share their setup and recovery steps.
Listing limits, transfer budgets and immediate alarms for a rejection
have different scopes. An unassigned phase in a reviewed recovery table
requires updating the selection before the build can proceed.
For example, the [replay race](../../docs/security/requirements/SD-SMB-02.md#replay)
checks eligibility again when cleanup wins. That condition applies to
all subjects of B-05, alongside the separate status checks called by B-05.
The [historical replay](../../docs/security/requirements/SD-SMB-02.md#supplier-time)
in B-07 shares the cleanup rule and depends on supplier time and its
fallback. It also recovers a committed operation with a matching receipt.
The unavailable and contradictory receipt experiments belong to B-04 and
the cutover run B-08. Both depend on the outage timer, including time
before restart, and the fields required in each alert. A change to the
quarantine alert affects B-04, which
exercises rejection, and leaves B-08 comparable. An ownership conflict,
unconfirmed rejection and contradictory receipt each have a separate
trigger under the same immediate notification rule.
B-07 does not call the status checks.
Both sides of the [disconnect exercise](../../docs/security/verification/smb-import-copy-review.md#joint)
must follow the retry policy. A-03 and its target checks cover the alert
deadline and immediate exceptions. The capacity experiment covers only
the deadline for a continuing delay.
The [target repeat](../../docs/security/verification/smb-pilot-review.md#g06)
also checks effective settings, child processes and the separate CLI.
The [permission check on the target](../../docs/security/verification/smb-import-copy-review.md#fixture)
also requires a positive control. A transport failure cannot demonstrate denial.
The [joint recovery case](../../docs/security/verification/smb-import-copy-review.md#joint)
also includes the queue's escalation deadlines.
The [missing-time check](../../docs/security/verification/smb-import-queue-review.md#missing-time)
uses the cleanup part of B-05, independently of the CLI status checks.
Historical measurements and conclusions in those
reports do not define a future run. Reconcile new instructions with the affected
cases and check that unrelated neighbours remain comparable. The primary
English text defines the conditions. The build compares bilingual case
references, revision slots, design dates and profile link targets. Human
review covers the meaning of the translated prose.

The reader separates the initial commit in a Basis row, the revision after the linked fetch flow
or the trailing Design revision from the profile. A baseline change alone
preserves comparability. Policy hashes, Markdown targets and other conditions
in the profile remain significant. In the owner edition
it also covers the observation and the title, profile and body of any
merged supplement. Inspect the source for full text and event history.
A regression requires a comparable case changing
from pass to fail. The definition, subject and tested scope must match.
Both observations need evidence on their respective revisions dated no
later than each snapshot. That same date limit applies to coverage credit.
Regressions count distinct cases and list the affected subjects and
evidence. The comparison explains exclusions such as a changed profile
or stale evidence for a pass/fail pair. Errors and missing runs have their
own labels. When the applicable set,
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
zero-count selection is valid and stays in the owner audience through delivery.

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
The build commands run locally. They do not publish a page, upload a file,
change the registry or grant access.

The trusted tools and document list belong to the checkout running the
command. Run from a fresh clone at the named revision for a reproducible
delivery. Git and exporter reads have time and size limits. A document can
contain at most 1 MiB. A single batch of source documents or an exporter
response can contain at most 64 MiB. Review a new format or an unexpectedly
large input before changing those limits.

## Update the public portal

GitHub Pages serves the root of `gh-pages` over HTTPS. Only a separate delivery
to that branch updates the site. The initial snapshot uses project commit
`04b701af2d4c18afbebcb94c982d757ee35954b3`. Its HTML is 7,642,442 bytes with
SHA-256 `62875f396df6e77d55920565647ecc26d3de3f43f00b4c063968c07b747572cd`.
Records and the source revision inside the page describe that snapshot.
Use the source documents to check references missing from the graph.

1. Build from the reviewed public revision in a clean checkout without
   credentials or access to restricted inputs. Run the [offline checks](#offline-ci-and-browser-checks).
   Review the source list, records, embedded data and rendered page. Obtain the
   approved audience, full project commit, byte count and SHA-256 independently
   of the file being staged. A digest identifies the reviewed bytes. It cannot
   establish that their contents are safe to disclose.
2. In a trusted checkout containing the delivery tool, set `BUILD` to the
   build directory containing only `index.html`. Set `STAGE` to a new directory
   under a protected existing parent. Use one writer. Supply `PROJECT`, `SIZE`
   and `DIGEST` from the approval. Stop on any error and leave incomplete
   directories unused.

   ```bash
   umask 077
   python3 -B tools/security-portal/delivery.py public \
     --source "$BUILD/index.html" --output "$STAGE" \
     --project "$PROJECT" --size "$SIZE" --sha256 "$DIGEST"
   ```

3. Use a separate, clean delivery checkout on the reviewed `gh-pages` tip of
   `https://github.com/xORex-LC/ioc-extractor.git` (repository ID `1275425692`).
   Copy only the prepared `index.html` and empty `.nojekyll` into its root.
   Commit those paths with the previous delivery as the sole parent. Inspect
   `git ls-tree -l HEAD` for exactly those two regular files. Verify
   `git show HEAD:index.html | sha256sum` against the approved digest.
4. Verify the single push URL of `origin`, repository ID, audience, permissions,
   Pages settings and tip again. Stop if any changed. In a fresh Bash process,
   set `PREVIOUS` and `RELEASE` to the approved full IDs of the previous and
   new delivery. Run the entire block together. It permits a single direct
   descendant. The [explicit lease](https://git-scm.com/docs/git-push)
   also requires the expected remote tip at the update. Never skip the parent
   check, drop the expected ID or rewrite history.

   ```bash
   set -euo pipefail
   export GIT_NO_REPLACE_OBJECTS=1
   [[ "$PREVIOUS" =~ ^[0-9a-f]{40}$ && "$RELEASE" =~ ^[0-9a-f]{40}$ ]]
   [[ "$(git rev-parse HEAD)" == "$RELEASE" ]]
   [[ "$(git rev-list --parents -1 "$RELEASE")" == "$RELEASE $PREVIOUS" ]]
   ref=refs/heads/gh-pages
   git -c http.followRedirects=false push --no-follow-tags --recurse-submodules=no \
     --force-with-lease="$ref:$PREVIOUS" origin "$RELEASE:$ref"
   ```

5. Confirm that GitHub reports the reviewed commit on the branch and in the
   successful Pages build. Recheck permissions and Pages settings. Download
   [the site](https://xorex-lc.github.io/ioc-extractor/) over HTTPS and compare
   its byte count and digest with the approval. Check a record in the browser.

If a transfer is interrupted, inspect the remote tip, build and served bytes
before retrying. To restore an earlier approved page, repeat the delivery
with a new commit. For unintended disclosure, stop delivery and follow the
[security policy](../../.github/SECURITY.md). Restoring the site cannot recall
copies already obtained.

## Offline CI and browser checks

On an isolated public runner with a complete checkout, read-only contents and
the above dependencies, run the following without credentials or shared caches.
The [reference check](../workspace/README.md) requires its own Python dependency.
These checks do not deploy the site or upload artifacts.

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
