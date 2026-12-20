# Known issue cards

The [catalog](../KNOWN-ISSUES.md) and its [translation](../ru/KNOWN-ISSUES.md)
are generated. Each English card owns one stable ID, its status, engineering
record, completion conditions and publication settings. The file in `ru/`
has the same name and just the ID in its front matter. Edit both narratives.
Keep dated evidence and closed IDs. Never reuse an ID or move a closed card
to a different path. [OPS-10](OPS-10.md) shows a bilingual pair.

## Card contract

Use UTF-8 Markdown, a single title and level-two sections. English metadata
requires `id`, `owner`, `status`, `type`, `area` and `github`. Choose area, optional
priority and optional SI from the [label catalog](../../.github/repository-controls/issue-labels.yml)
without the prefix. Keep priority separate from the security assessment.
Each ID must match its filename. Do not copy a classification from an example.

Use `open`, `partial`, `qualification`, `deferred`, `closed` or `out-of-scope`.
Open work needs Problem and Completion criteria. Archive entries need
Verification evidence including the outcome or reason for exclusion.
Preserve existing case and historical anchors. Check decisions against the
[contribution convention](../conventions/github-contribution-convention.md).

| Setting | Meaning |
|---|---|
| `github.publication: exclude` | No automatic publication. All migrated entries start here. |
| `github.publication: auto` | Propose bugs, documentation corrections and compatibility defects for review. |
| `github.publication: include` | Explicit proposal for other classified work, including technical-debt, enhancement, dependencies and refactoring. |
| `github.management: linked` | Supply a positive integer `github.number` for a user report. Compare only. |
| `github.management: managed` | The publisher can create the initial issue. Bind the verified number in a follow-up PR. Existing issues are read-only for automation. |

Never put confidential information in a card. A security disclosure needs
separate owner approval and the URL of a public advisory in `github.disclosure`. An approved plan for the
specific change is still required. Removing a card or opting out cannot close
a remote issue.

## Public summary

Use Problem, Impact and Completion criteria for publishable work. Include
Reproduction and Workaround only when known. All other sections stay out of
the issue summary but remain public in Git. Use self-contained text and absolute
links in published sections. The registry links both languages to the issue.
For the Russian equivalents see the [translated example](ru/OPS-10.md).

## Updating the registry

1. Check the catalog for an existing ID. Confirm with the owner that the
   finding can enter public Git. Route suspected vulnerabilities through the
   [private reporting process](../../.github/SECURITY.md). Excluding a card
   from issue publication still leaves its contents public in Git.
2. Edit `docs/known-issues/<ID>.md` and `docs/known-issues/ru/<ID>.md`.
   To associate a user report, set `github.management` to `linked` and
   `github.number` to the verified issue number. The maintainer closes the
   report separately. Closing a card keeps both files and their evidence.
3. From the repository root, run `make github-bootstrap` once to install
   the [tool dependencies](../../tools/ci/github/README.md#local-entry-points).
   Run `make known-issues-generate` and inspect the diff for both catalogs.
   Include the cards and any regenerated changes in the same PR.
4. Run `make known-issues-check` and `make docs`. To compare with live issues,
   run `make known-issues-preview` with authenticated GitHub CLI access.
   This only reads GitHub. Publishing requires a separate
   [reviewed plan](../../tools/ci/github/README.md#preparing-a-plan).

For changes to shared catalog text, edit the [English](../../tools/ci/github/introduction.txt)
and [Russian](../../tools/ci/github/introduction-ru.txt) introductions and regenerate.
The [generator](../../tools/ci/github/registry.py) owns compatibility anchors.
