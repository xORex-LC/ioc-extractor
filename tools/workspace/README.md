# Local workspace lifecycle

Use these commands at the root of a trusted Linux checkout. They require Git and
Python 3.11 or later. For references and tests, install the development dependency
in an isolated environment with `python3 -m pip install -r tools/workspace/requirements.txt`.
These commands are independent of Maven, the installed service and CI.

## Keep the result readable

Before starting, record the owner, task, exact paths, purpose, access restrictions,
revision, review event and intended disposal in the task log. Keep experiments
separate from shared caches, service state and release or recovery records.
When handing off, record remaining writers and consumers. Preserve the method,
revision, material result and limitations in a tracked record for the intended
audience. Check it from a clean checkout. Route confidential evidence to its
authorized owner. Keep public conclusions understandable without private access.

A command may explain where it will create a file. Never use an untracked path
as navigation or as the only support for a conclusion. Fix a generator at its
source. Add a dated clarification for immutable records. Keep originals if a
replacement is missing or unverified. Report release by the author, permission
from the owner and actual removal separately.

## Check references

Run `make docs` for the established offline lychee check. Run
`make docs-references-check` for the **index**, including hidden directories.
Unstaged edits are invisible. Use a full checkout with historical objects and
release tags. No URLs are fetched. Shallow history can prevent verification.

The checker parses Markdown, tables, reference links, images and HTML, including
literal Markdown and HTML templates ending in `.in` or `.j2`. It checks decoded
paths, explicit IDs, common heading slugs and source line ranges. It checks
project GitHub blob links pinned to full revisions or numeric release tags
against local Git. Main and HEAD destinations are checked against the index.
Every other external address is outside the availability check. Unsupported
index entries including symlinks, conflicts, files above 64 MiB, missing local
destinations and invalid fragments fail the command. Source lines in Markdown may
not navigate in rendered pages. Prefer a named section.

Inspect review messages and read the changed prose and templates. Evidence
wording detection is a bilingual heuristic. It cannot determine whether a
statement depends on a path. Check generated output independently. Dynamic URLs,
HTML base resolution, data URLs in image sets, unusual Unicode slugs, raw
source templates and renderer-specific extensions need manual review.

## Account for disposable files

`make workspace-report` prints available bytes and a tab-separated breakdown
by top-level entry and direct child of `.dev`. The `.dev` row covers the
directory itself. The header accounts for the checkout directory separately.
Allocated bytes use 512-byte blocks, apparent bytes include directory and link
sizes. Each inode is charged once. The scan does not follow symlinks or
descend into other mounts. Check skipped mounts and the exit code. The result
is a live observation. Shared extents and open files can change actual savings.

Only use the following procedure for **new, disposable, reproducible files**.
Keep credentials, SQLite, archives, service files, worktrees, shared caches,
evidence and unfinished work outside this area. For a fresh task, create
`.dev/workspace` and its task directory with mode 0700 under an owned,
non-group-writable and non-world-writable `.dev`. Use a unique task name.
The example assumes the author has finished writing the single file named below.

```bash
python3 -B tools/workspace/workspace.py register --task demo-01 \
  --owner build-team --purpose 'Synthetic output' --review 'At handoff' \
  --replacement 'Regenerate from the documented fixture' result.txt
make workspace-audit TASK=demo-01
make workspace-clean-preview TASK=demo-01
```

Registration seals the exact list once in a private receipt. List all files
individually, at most 256 regular files of up to 1 GiB each. Use ASCII letters
and digits first, then letters, digits, dot, underscore or hyphen, up to 120
characters. No subdirectories, hard links, links across mounts or extra entries.
The receipt binds the named branch, HEAD, root, owner statement, filenames,
identity, file metadata and SHA-256. Fields and paths appear in the report.
Keep sensitive information out of them. A changed receipt, revision, owner,
selection or file requires fresh review. Never edit a receipt to force a match.

## Apply a decision

Only the designated coordinator may run `make workspace-clean`. Supply `TASK`,
`EXCLUSIVE_TASK` equal to that task and `APPROVED_SHA256` equal to the exact
plan digest separately approved by the owner. Do not pipe preview into clean.
The digest binds the selection. It cannot authenticate the decision maker.
If permission covers fewer files, retain the whole group until a new explicit
plan is reviewed. There is no recursive cleanup or automatic worktree removal.

Before each use, verify the record and replacement independently, confirm the
owner and path, stop other users of the files and prevent writers from restarting
through completion. Check processes from a context that can see them. If
exclusive access cannot be established, stop. The directory lock coordinates
participating tools. Linux read leases reject existing writers and signal new
write requests. They do not prevent another process with directory access from
renaming a file between the final check and unlink. Unsupported leases stop
the operation. There is no automatic rollback.

A private journal records pending and completed names. On failure retain the
directory and both records. A pending name without confirmation has an unknown
outcome. Inspect actual state and reconcile the remaining files with the owner.
A second invocation cannot reuse the journal. Record actual free space, remaining
paths, modes and evidence checks after completion. For separately authorized
worktree retirement, verify ignored files, branch reachability, active processes
and local edits first. Use ordinary Git worktree removal without force and
preserve branches.

Run `make workspace-test` to exercise temporary repositories only.
