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
| `github.management: managed` | Automation owns its own designated summary and status. Bind the verified issue number after creation. |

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

Run `make known-issues-generate`, inspect both catalogs, then run
`make known-issues-check` and `make docs`. The catalog introduction and compatibility
anchors belong to the [generator](../../tools/ci/github/registry.py).
See [tool usage and recovery](../../tools/ci/github/README.md) for publication plans.
