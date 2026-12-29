# Public review lookup

Run from a trusted checkout with Git and Python 3.11 or later. Run
`make github-bootstrap` once for the [existing card reader](../ci/github/README.md).
The commands below do not need a GitHub account or a network connection.

```bash
.dev/github-venv/bin/python -B tools/security-debt/test_public.py
set -o pipefail
.dev/github-venv/bin/python -B tools/security-debt/public.py --project "$(git rev-parse HEAD)" |
  python3 -c 'import json,sys; p=json.load(sys.stdin); print([r["id"] for r in p["records"] if "SD-SMB-01" in r["operations"]])'
```

The exporter reads only the committed [issue cards](../../docs/known-issues/README.md),
their label definitions, the [queue](../../docs/security/verification/remediation-queue.md)
and [inventory](../../docs/security/verification/baseline-findings.md) from the
expected HEAD. Use a clean, complete checkout. The script and reader execute
from the working tree. Local edits to data do not enter the snapshot. No
publication plan, service call or automatic closure is involved. Exclusion from
issue publication does not restrict visibility in Git.

## Version 1

Consume a single UTF-8 JSON object after successful exit. Require integer
`version=1`, `audience=public`, `access=ok`, `complete=true`, both `project`
and `revision` equal to the expected full commit ID, and `count` equal to the
number of distinct records. Reject unsupported versions, partial results and
errors. Do not reuse stale output.

Each record carries an ID, title, owner, status, condition and source relative
to the project root. Issue status and completion criteria come from the English
card. An active finding without a card is open by queue membership. For a queue
entry, `priority` and `queueCondition` describe the group and `operations`
lists design IDs from the original inventory. An operation match does not assert
that every clause failed. The export does not infer a review date or an
evidence revision from HEAD. Read the source and its Git history for those facts.
Empty mapping lists only describe the available public index. Follow the
[review workflow](../../docs/conventions/security-engineering-convention.md)
for changes without an indexed operation. Render all strings as untrusted text.
