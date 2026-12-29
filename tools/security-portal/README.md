# Offline Security Engineering portal

Start with a module, an operation, a requirement or a finding. Open its evidence,
follow a link in either direction and check the original document at the displayed
revision. The Russian interface preserves source wording and offers the paired
document where one exists. Use a current browser with JavaScript enabled.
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

Open the file locally. Choose `adapters/adapter-transport-smb` and search for
`SD-SMB-01.1`. Its accepted design and its planned cases are distinct. Open
`OPS-10` to read the published history and the bounded verification result.
Try `К04.2`, `K04.2` and `k04-2` to reach the same rule. Search terms are
matched together, including translated excerpts and evidence. Exact identifiers
rank first. Planned cases index their own translated acceptance row. Rule checks
index the corresponding C6 criterion. Try `заявлено 1023` for `SD-SMB-01.A-01`
or `подменить цель` for `CHECK-K01-1`. Filter values within a record come
from the selected snapshot.

Use the record ID after the fragment sign, for example `#SD-SMB-01.1`.
Append `/source`, `/translation` or `/evidence` to open a view. Share only
authorized addresses. Back navigation preserves filters in the open page.
Reloading restores the address and clears the in-memory selection. Browser
history can retain IDs. Links inside raw source text are intentionally inert.
Use the displayed repository path, revision and anchor to inspect the Git object.

## Interpret the result

- [Catalog](catalog.py) reads the [explicit document list](sources.txt) as
  regular UTF-8 blobs at the requested HEAD. The committed exporter supplies
  the other allowed sources, English issue cards with their Russian pairs and
  the bilingual remediation queue. Local notes, untracked data and changes to
  the data in the checkout cannot change that snapshot.
- [Wire validation](wire.py) checks one complete version 1 packet per audience.
  The source owner maintains status and priority. A proposed priority does not
  set the current one. Where the source provides no applicability mapping, the
  portal leaves it unknown. An empty result cannot establish compliance.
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
- Preserve canonical IDs and add old names as explicit aliases at the source.
  Never reuse a retired address. A removed record has no link target unless its
  owner retains a historical entry. Case, rule and section changes require
  updating readers, language pairs and tests together. Recheck the supported
  Markdown table shapes when changing a source. The build checks structure,
  while translation meaning and release decisions require human review.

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
verification record. The registry narrative alone cannot substantiate a run.
A denied, incomplete or stale export stops the build. A successful complete
zero-count selection is valid.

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
