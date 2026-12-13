---
id: ING-15
status: deferred
type: technical-debt
area: ingestion
owner: source/ingestion/private reducer/canonical storage and performance CI tooling
github:
  publication: exclude
  management: managed
---
# Large-document end-to-end resource acceptance

[Русская версия](ru/ING-15.md) · [Catalog](../KNOWN-ISSUES.md#ing-15)

## Problem

**Deferred by the maintainer on 2026-12-03 · owner: source/ingestion/private reducer/canonical storage and performance CI tooling.** Streaming
removed the historical million-IOC source OOM for HTML/DOCX; fatal dispatcher
failure is visible and recoverable. On the old 512-MiB profile, million-IOC runs
then exhausted the private SQLite quota before canonical commit; 100k runs
exceeded time/writer budgets. Later million-DOCX/100-document Native runs completed
on an explicitly expanded profile (2-GiB heap, 8-GiB workspace, 6-GiB cgroup).

On 2026-12-02 the [SRC-2 engineering candidate](../../.github/release-evidence/0.3.0.md#src-2-candidate-f661de51)
delivered all five documents with one million occurrences each to Windows SMB.
The accepted finite batch used two preparation workers, batches of 1024 rows,
a 2 GiB heap, cgroup memory limits of 5/6 GiB and workspace quotas of 8/32 GiB.
Delivery took 119.10–881.25 seconds per document. Broader acceptance still
requires agreed complete-cycle resource and latency limits and evidence for the
workloads and concurrency claimed. Historical profile failures retain their
original results.
See [capacity measurements](../dev/native-capacity.md) and [sizing](../guides/bulk-resource-sizing.md).

## Completion criteria

The owner moved the remaining ING-15 investigation beyond 0.3.0 to a dedicated
load-testing CI effort under [TOOL-3](../KNOWN-ISSUES.md#tool-3), with its
[performance backlog](../KNOWN-ISSUES.md#performance-ci-backlog). That effort will compare SQLite
presets under equal conditions and establish minimum and recommended resource
profiles, sustainable intake and processing and delivery latency. Retained
SRC-2 results provide its starting measurements. Return when that CI work is
scheduled. Completion requires reproducible runs tied to binary, configuration,
corpus and host identities, agreed workload limits, correctness and recovery
checks, and retained performance reports. The current release retains the
measured finite-batch scope.
