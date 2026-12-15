# Secure Design requirements register

Use the [standard](../../conventions/security-engineering-convention.md) ([RU](../../conventions/ru/security-engineering-convention.md))
to classify the change. Keep the [review](../verification/review-template.md)
([RU](../ru/verification/review-template.md)) with the proposal or PR.
Index reusable reviews in [verification](../verification/README.md).

## Requirements

Cite existing clauses where possible. For a new guarantee copy the
[card template](TEMPLATE.md) and its [Russian pair](../ru/requirements/TEMPLATE.md).
Update the language links and this index in the same change.

| ID and scenario | Russian | Accountable owner | Design decision | Boundary |
|---|---|---|---|---|
| [SD-SMB-01 · Bounded document fetch](SD-SMB-01.md) | [RU](../ru/requirements/SD-SMB-01.md) | Document intake in `ioc-application` | Accepted · 3 · 2026-12-13 | B2 → B1, host storage and recovery |
| [SD-SMB-02 · Source-scoped import queues](SD-SMB-02.md) | [RU](../ru/requirements/SD-SMB-02.md) | Managed import in `ioc-application` | Draft · 2026-12-12 · decisions 2026-12-13 · [.1–.7 agreed](SD-SMB-02.md#history) · [.8 partially agreed](SD-SMB-02.md#requirements) | B2 and B1, per-source order and recovery |
| [SD-SMB-03 · Managed CSV snapshots](SD-SMB-03.md) | [RU](../ru/requirements/SD-SMB-03.md) | Managed import in `ioc-application` | Draft · 2026-12-12 | B2, B5, B6, resource limits and recovery |
| [SD-DOC-01 · Document intake](SD-DOC-01.md) | [RU](../ru/requirements/SD-DOC-01.md) | Document intake in `ioc-application` | Draft · 2026-12-13 | B1, B5, B6, parser and recovery |
| [SD-DOC-02 · Inspect and resume document admissions](SD-DOC-02.md) | [RU](../ru/requirements/SD-DOC-02.md) | CLI and intake owners | Draft · 2026-12-14 | B1 B5 B6 |
| [SD-DOC-03 · Inbox ownership and disposition](SD-DOC-03.md) | [RU](../ru/requirements/SD-DOC-03.md) | Daemon intake and operations | Draft · 2026-12-14 | B1 B6 |
| [SD-DOC-04 · IOC extraction and attribution](SD-DOC-04.md) | [RU](../ru/requirements/SD-DOC-04.md) | Domain, processing and adapter owners | Draft · 2026-12-14 | B1 B5 |
| [SD-DOC-05 · Plan execution and write eligibility](SD-DOC-05.md) | [RU](../ru/requirements/SD-DOC-05.md) | Application, Camel adapter and bootstrap | Draft · 2026-12-14 | B1 B5 B6 |
| [SD-CSV-01 · Local CSV ownership and snapshot](SD-CSV-01.md) | [RU](../ru/requirements/SD-CSV-01.md) | Import admission and filesystem adapter | Draft · 2026-12-14 | B1 B6 |
| [SD-CSV-02 · CSV recognition and preview](SD-CSV-02.md) | [RU](../ru/requirements/SD-CSV-02.md) | CSV adapter and import application | Draft · 2026-12-14 | B1 B5 |
| [SD-CSV-03 · Import authority and canonical commit](SD-CSV-03.md) | [RU](../ru/requirements/SD-CSV-03.md) | Import application and JDBC storage | Draft · 2026-12-13 | B1 B5 B6 |
| [SD-CSV-04 · Import status and operator replay](SD-CSV-04.md) | [RU](../ru/requirements/SD-CSV-04.md) | CLI, import and operations | Draft · 2026-12-14 · [.3 agreed](SD-CSV-04.md#history) | B1 B2 B5 B6 |
| [SD-STATE-01 · Canonical writes](SD-STATE-01.md) | [RU](../ru/requirements/SD-STATE-01.md) | Storage and processing | Draft · 2026-12-14 · [G01 agreed](SD-STATE-01.md#owners) | B1 B5 B6 |
| [SD-STATE-02 · Recovering durable admissions](SD-STATE-02.md) | [RU](../ru/requirements/SD-STATE-02.md) | Application and JDBC | Draft · 2026-12-13 · [G01 agreed](SD-STATE-02.md#g01) | B1 B2 B6 |
| [SD-STATE-03 · Database upgrade and restore](SD-STATE-03.md) | [RU](../ru/requirements/SD-STATE-03.md) | Storage and operations | Draft · 2026-12-14 | B5 B6 |
| [SD-STATE-04 · Validity and time admission](SD-STATE-04.md) | [RU](../ru/requirements/SD-STATE-04.md) | Lifecycle and host operations | Draft · 2026-12-13 | B5 B6 |
| [SD-STATE-05 · Evidence retention and cleanup](SD-STATE-05.md) | [RU](../ru/requirements/SD-STATE-05.md) | Maintenance and storage | Draft · 2026-12-14 | B1 B2 B6 |
| [SD-STATE-06 · Control events and reconciliation](SD-STATE-06.md) | [RU](../ru/requirements/SD-STATE-06.md) | Bootstrap and application | Draft · 2026-12-14 | B1 B2 B5 |
| [SD-OUT-01 · Mutable CSV projection](SD-OUT-01.md) | [RU](../ru/requirements/SD-OUT-01.md) | CSV adapter and storage | Draft · 2026-12-14 | B1 B6 |
| [SD-OUT-02 · Immutable export and identity](SD-OUT-02.md) | [RU](../ru/requirements/SD-OUT-02.md) | Export, JDBC and CSV | Draft · 2026-12-13 | B5 B6 |
| [SD-OUT-03 · SMB publication and receiver trust](SD-OUT-03.md) | [RU](../ru/requirements/SD-OUT-03.md) | Publication, transport and receiver | Draft · 2026-12-14 | B2 B5 B6 |
| [SD-OUT-04 · IOC eligibility by purpose](SD-OUT-04.md) | [RU](../ru/requirements/SD-OUT-04.md) | Data owner and receiving integration | Draft · 2026-12-14 | B1 B2 B5 B6 |
| [SD-OPS-01 · Effective configuration](SD-OPS-01.md) | [RU](../ru/requirements/SD-OPS-01.md) | Bootstrap and operators | Draft · 2026-12-13 | B5 B6 |
| [SD-OPS-02 · Configuration activation](SD-OPS-02.md) | [RU](../ru/requirements/SD-OPS-02.md) | Installation maintainer and operations | Draft · 2026-12-14 | B5 B6 |
| [SD-OPS-03 · Shared SMB policy](SD-OPS-03.md) | [RU](../ru/requirements/SD-OPS-03.md) | Transport and operations | Draft · 2026-12-13 | B2 B5 B6 |
| [SD-OPS-04 · Operational health signals](SD-OPS-04.md) | [RU](../ru/requirements/SD-OPS-04.md) | Bootstrap and operations | Draft · 2026-12-14 | B5 B6 |
| [SD-OPS-05 · Diagnostic disclosure](SD-OPS-05.md) | [RU](../ru/requirements/SD-OPS-05.md) | Observability, event producers and operations | Draft · 2026-12-14 | B1 B2 B5 B6 |
| [SD-OPS-06 · Installed execution boundary](SD-OPS-06.md) | [RU](../ru/requirements/SD-OPS-06.md) | Packaging and host operations | Draft · 2026-12-14 | B3 B5 B6 |
| [SD-OPS-07 · Upgrade, recovery and removal](SD-OPS-07.md) | [RU](../ru/requirements/SD-OPS-07.md) | Release maintainer and operations | Draft · 2026-12-14 · [.2 agreed](SD-OPS-07.md#history) | B5 B6 |
| [SD-LIB-01 · Keyed execution and event callbacks](SD-LIB-01.md) | [RU](../ru/requirements/SD-LIB-01.md) | Concurrency, events and Spring adapter maintainers | Draft · 2026-12-14 | B3 B6 |
| [SD-LIB-02 · Diagnostic and logging contracts](SD-LIB-02.md) | [RU](../ru/requirements/SD-LIB-02.md) | Diagnostics and logging library owners | Draft · 2026-12-14 | B3 B6 |
| [SD-LIB-03 · Configuration inspection API](SD-LIB-03.md) | [RU](../ru/requirements/SD-LIB-03.md) | Config library and caller | Draft · 2026-12-14 | B3 B6 |
| [SD-LIB-04 · Time evidence and recovery API](SD-LIB-04.md) | [RU](../ru/requirements/SD-LIB-04.md) | Trusted Time maintainers and consumer | Draft · 2026-12-13 | B3 B6 |
| [SD-BUILD-01 · Build inputs and executable dependencies](SD-BUILD-01.md) | [RU](../ru/requirements/SD-BUILD-01.md) | Build maintainers | Draft · 2026-12-14 | B3 B4 |
| [SD-BUILD-02 · CI authority and report handoff](SD-BUILD-02.md) | [RU](../ru/requirements/SD-BUILD-02.md) | Repository and CI owners | Draft · 2026-12-14 | B3 B4 |
| [SD-BUILD-03 · Dependency assessment](SD-BUILD-03.md) | [RU](../ru/requirements/SD-BUILD-03.md) | CI and security maintainers | Draft · 2026-12-14 | B3 B4 |
| [SD-BUILD-04 · Application release identity](SD-BUILD-04.md) | [RU](../ru/requirements/SD-BUILD-04.md) | Release owner | Draft · 2026-12-14 | B3 B4 B6 |
| [SD-BUILD-05 · Library publication and recovery](SD-BUILD-05.md) | [RU](../ru/requirements/SD-BUILD-05.md) | Library release owners | Draft · 2026-12-14 | B3 B4 B6 |

This index tracks design decisions. Open a card's implementation and test
mapping for supporting controls, remaining work and limits of evidence.
The [control register](../../SECURITY-ENGINEERING.md) tracks enforcement.
Keep execution results with the reviewed change or release.
