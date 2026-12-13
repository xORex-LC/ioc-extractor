---
id: TOOL-7
status: partial
type: technical-debt
area: ci
owner: publication tooling
github:
  publication: exclude
  management: managed
---
# Unexplained historical temporary GPG-key failure

[Русская версия](ru/TOOL-7.md) · [Catalog](../KNOWN-ISSUES.md#tool-7)

## Problem

**Partial · owner: publication tooling.** During E4 on 2026-10-25, the logging signing
fixture's `--quick-generate-key` returned 2 and its stderr was lost. The retained
176-test failure confirms the operation and exit code, not the cause. The helper
now reports stderr for nonzero exits and tests omission of stdin/private stdout.

Rechecked 2026-12-02 at `1093ffe2`: the unchanged offline suite passed all 231
tests in 28.789s, including six real disposable-key signing scenarios, on WSL2,
Python 3.12.3 and GnuPG 2.4.4/libgcrypt 1.10.3. No retry or exclusion was used;
the original generation failure did not recur. This does not establish its cause
or show a defect in published signatures.

The diagnostic/cleanup gaps found by failure injection were subsequently fixed:
fixture and release signer share bounded operation reports and checked agent
cleanup. Timeout stderr, operation/outcome, elapsed time, tool versions and
allowlisted context are retained without stdout/complete stdin or known secrets.
Cleanup failure alone fails; alongside a primary failure it adds a visible note
without replacing that exception. Regressions cover both paths and CLI rendering;
real disposable-key signing remains in the full offline suite. No retry or release
artifact change was introduced. See the dated evidence for final counts/hashes.

## Completion criteria

On 2026-12-03 the owner accepted deferring the investigation for the
application-only 0.3.0 release. The historical cause stays open and investigation
resumes when temporary-key generation fails again. See the
[release disposition](../../.github/release-evidence/0.3.0.md#library-tooling-disposition-2026-12-03)
and [offline tests](../../tools/tests/library-publication-test.py).
