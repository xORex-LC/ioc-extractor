---
id: TOOL-3
status: partial
type: technical-debt
area: ci
owner: Developer tooling and capability owners
github:
  publication: exclude
  management: managed
---
# Performance CI and capacity

[Русская версия](ru/TOOL-3.md) · [Catalog](../KNOWN-ISSUES.md#tool-3)

## Problem

seeded fixtures and isolated smoke/load tools exist. A reproducible load-testing CI process and common performance report remain future work, including the deferred ING-15 investigation

## Completion criteria

Schedule dedicated CI work with a controlled runner, versioned workloads, SQLite and resource-profile comparisons, correctness and recovery checks, and retained results tied to binary/configuration/corpus/host identity. Choose cadence and regression thresholds during that design

## Ownership and references

Developer tooling and capability owners; [performance backlog](../KNOWN-ISSUES.md#performance-ci-backlog), [ING-15](../KNOWN-ISSUES.md#ing-15), [tools](../../tools/dev/README.md)

## Detailed acceptance

### Performance Engineering and Capacity Planning — TOOL-3 backlog

**Planned / Backlog, accepted 2026-12-03 · owner: developer tooling and capability
maintainers.** Return when a dedicated performance CI iteration is selected.
The initiative covers the deferred ING-15 investigation. Design the harness for
local Linux, GitHub-hosted and dedicated/self-hosted runners, with GitHub Actions
orchestration and runs on demand and before releases. Select the applicable
pre-release suite, cadence and blocking policy during implementation planning.

The expected outputs are reproducible performance reports and comparisons,
minimum and recommended resource requirements, sustainable intake limits,
scaling limits, tuning guidance and documented bottlenecks. Preserve existing
capacity results with their binary, workload and host boundaries.

| Investigation | Planned scope |
|---|---|
| Baseline and regression | Fixed reference configuration and corpus, repeated comparisons with a selected release baseline |
| Configuration and scaling | SQLite presets, CPU quota, total memory, Java heap and worker concurrency, followed by validation of promising combinations |
| Load and capacity | Single documents, bursts and controlled continuous arrival rates, including spike and stress scenarios |
| Stability and resilience | Soak runs, target outage and delivery recovery, queue drainage, TTL, retention and database maintenance |

Use seeded, versioned corpora covering formats, sizes, IOC occurrence counts,
uniqueness and existing database sizes. Exercise processing, export, maintenance
and operator commands together. Define exact intake and delivery milestones.
Count completed, rejected, deferred and unfinished inputs and independently
verify canonical data, provenance, receipts and delivered artifacts.

Start with a fixed baseline, compare SQLite presets under equal conditions,
then explore CPU, memory and concurrency in bounded experiments. Determine
capacity by increasing arrivals and measuring queue growth and delivery latency.
Validate selected combinations under mixed workloads. Separate startup and
warmed operation, restore equivalent database state, alternate comparison order
and retain independent repetitions. Record the workload generator and harness
versions, exact binaries, configuration, dependencies, runner image and host.
Capture effective resource controls and SQLite PRAGMAs for each storage role.

Collect throughput, latency distributions, queue age and depth, JVM allocation
and GC, process and cgroup memory, CPU time and throttling, storage I/O and space,
SQLite transactions/BUSY/WAL, export and publication outcomes, and failures.
Candidate tools include Actuator/Micrometer, Prometheus/Grafana, JFR/JMC, NMT,
cgroups v2/systemd, sysstat, JMH and Python orchestration. Select tools by the
measurement needed and quantify collection overhead. Account for the parser
worker and native SQLite memory alongside the parent JVM.

Reuse the packaged application across test jobs and compare baseline/candidate
executions on the same runner where practical. Independent scenarios may use a
matrix. Keep scenario definitions and result analysis reusable outside Actions.
Retain machine-readable results, visual reports and diagnostic artifacts.
Runner provisioning, cleanup, host variability, disk capacity and job duration
need explicit treatment. Longer soak and larger configurations require suitable
dedicated infrastructure. Workflow names and their split remain design options.

Agree workload-specific delivery and resource limits before acceptance runs.
Select regression thresholds after baseline calibration. Sustainable capacity
requires correct output, bounded queue growth and memory, timely lifecycle work,
responsive operator commands and measured burst headroom. Resource requirements
apply to the tested workloads and hardware classes. Infrastructure failures or
insufficient evidence need a distinct outcome from accepted performance.

Review current architecture and existing tools before implementation. Keep the
harness in developer tooling and CI. Explicitly discuss and plan any required
extension in its owning reusable library. This backlog does not add a gate to
the current 0.3.0 release.
