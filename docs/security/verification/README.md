# Security verification

[Security baseline assessment · 2026-12-14](security-baseline-assessment-report.md) · [Findings and remediation](baseline-findings.md) · [Coverage and evidence](baseline-coverage.md)

[Reconciled remediation queue](remediation-queue.md) · [RU](../ru/verification/remediation-queue.md) · 38 designs, 76 open records and closure criteria.

Use the [review template](review-template.md) ([RU](../ru/verification/review-template.md))
for a proposal or pull request. Keep reusable reviews here. Link the
[requirements](../requirements/README.md), [matrix](../TRACEABILITY-MATRIX.md)
and [release evidence](../../../.github/release-evidence/README.md) where applicable.

| Review | Russian | Basis | Outstanding decision |
|---|---|---|---|
| [SMB document fetch](smb-fetch-review.md) | [RU](../ru/verification/smb-fetch-review.md) | SD-SMB-01 revision 3 | [Evidence and residual risk](smb-fetch-review.md#decision) |
| [Source-scoped import queues](smb-import-queue-review.md) | [RU](../ru/verification/smb-import-queue-review.md) | SD-SMB-02 draft | [Early rejection, escalation and replay](smb-import-queue-review.md#decision) |
| [Managed CSV snapshots](smb-import-copy-review.md) | [RU](../ru/verification/smb-import-copy-review.md) | SD-SMB-03 draft | [Limits and cancellation](smb-import-copy-review.md#decision) |
| [SMB pilot review](smb-pilot-review.md) | [RU](../ru/verification/smb-pilot-review.md) | SD-SMB-01–03 | [Decisions](smb-pilot-review.md#decision) · [Implementation order](smb-pilot-review.md#plan) |
| [Document intake](document-intake-review.md) | [RU](../ru/verification/document-intake-review.md) | SD-DOC-01 draft | [Commit evidence and target](document-intake-review.md#decision) |
| [Inspect and resume document admissions](doc-02-review.md) | [RU](../ru/verification/doc-02-review.md) | SD-DOC-02 | [Decision](doc-02-review.md#decision) |
| [Inbox ownership and disposition](doc-03-review.md) | [RU](../ru/verification/doc-03-review.md) | SD-DOC-03 | [Decision](doc-03-review.md#decision) |
| [IOC extraction and attribution](doc-04-review.md) | [RU](../ru/verification/doc-04-review.md) | SD-DOC-04 | [Decision](doc-04-review.md#decision) |
| [Plan execution and write eligibility](doc-05-review.md) | [RU](../ru/verification/doc-05-review.md) | SD-DOC-05 | [Decision](doc-05-review.md#decision) |
| [Local CSV ownership and snapshot](csv-01-review.md) | [RU](../ru/verification/csv-01-review.md) | SD-CSV-01 | [Decision](csv-01-review.md#decision) |
| [CSV recognition and preview](csv-02-review.md) | [RU](../ru/verification/csv-02-review.md) | SD-CSV-02 | [Decision](csv-02-review.md#decision) |
| [Import authority and canonical commit](csv-03-review.md) | [RU](../ru/verification/csv-03-review.md) | SD-CSV-03 | [Decision](csv-03-review.md#decision) |
| [Import status and operator replay](csv-04-review.md) | [RU](../ru/verification/csv-04-review.md) | SD-CSV-04 | [Decision](csv-04-review.md#decision) |
| [Canonical writes](state-01-review.md) | [RU](../ru/verification/state-01-review.md) | SD-STATE-01 | [Decision](state-01-review.md#decision) |
| [Recovering durable admissions](state-02-review.md) | [RU](../ru/verification/state-02-review.md) | SD-STATE-02 | [Decision](state-02-review.md#decision) |
| [Database upgrade and restore](state-03-review.md) | [RU](../ru/verification/state-03-review.md) | SD-STATE-03 | [Decision](state-03-review.md#decision) |
| [Validity and time admission](state-04-review.md) | [RU](../ru/verification/state-04-review.md) | SD-STATE-04 | [Decision](state-04-review.md#decision) |
| [Evidence retention and cleanup](state-05-review.md) | [RU](../ru/verification/state-05-review.md) | SD-STATE-05 | [Decision](state-05-review.md#decision) |
| [Control events and reconciliation](state-06-review.md) | [RU](../ru/verification/state-06-review.md) | SD-STATE-06 | [Decision](state-06-review.md#decision) |
| [Mutable CSV projection](out-01-review.md) | [RU](../ru/verification/out-01-review.md) | SD-OUT-01 | [Decision](out-01-review.md#decision) |
| [Immutable export and identity](out-02-review.md) | [RU](../ru/verification/out-02-review.md) | SD-OUT-02 | [Decision](out-02-review.md#decision) |
| [SMB publication and receiver trust](out-03-review.md) | [RU](../ru/verification/out-03-review.md) | SD-OUT-03 | [Decision](out-03-review.md#decision) |
| [IOC eligibility by purpose](out-04-review.md) | [RU](../ru/verification/out-04-review.md) | SD-OUT-04 | [Decision](out-04-review.md#decision) |
| [Effective configuration](ops-01-review.md) | [RU](../ru/verification/ops-01-review.md) | SD-OPS-01 | [Decision](ops-01-review.md#decision) |
| [Configuration activation](ops-02-review.md) | [RU](../ru/verification/ops-02-review.md) | SD-OPS-02 | [Decision](ops-02-review.md#decision) |
| [Shared SMB policy](ops-03-review.md) | [RU](../ru/verification/ops-03-review.md) | SD-OPS-03 | [Decision](ops-03-review.md#decision) |
| [Operational health signals](ops-04-review.md) | [RU](../ru/verification/ops-04-review.md) | SD-OPS-04 | [Decision](ops-04-review.md#decision) |
| [Diagnostic disclosure](ops-05-review.md) | [RU](../ru/verification/ops-05-review.md) | SD-OPS-05 | [Decision](ops-05-review.md#decision) |
| [Installed execution boundary](ops-06-review.md) | [RU](../ru/verification/ops-06-review.md) | SD-OPS-06 | [Decision](ops-06-review.md#decision) |
| [Upgrade, recovery and removal](ops-07-review.md) | [RU](../ru/verification/ops-07-review.md) | SD-OPS-07 | [Decision](ops-07-review.md#decision) |
| [Keyed execution and event callbacks](lib-01-review.md) | [RU](../ru/verification/lib-01-review.md) | SD-LIB-01 | [Decision](lib-01-review.md#decision) |
| [Diagnostic and logging contracts](lib-02-review.md) | [RU](../ru/verification/lib-02-review.md) | SD-LIB-02 | [Decision](lib-02-review.md#decision) |
| [Configuration inspection API](lib-03-review.md) | [RU](../ru/verification/lib-03-review.md) | SD-LIB-03 | [Decision](lib-03-review.md#decision) |
| [Time evidence and recovery API](lib-04-review.md) | [RU](../ru/verification/lib-04-review.md) | SD-LIB-04 | [Decision](lib-04-review.md#decision) |
| [Build inputs and executable dependencies](build-01-review.md) | [RU](../ru/verification/build-01-review.md) | SD-BUILD-01 | [Decision](build-01-review.md#decision) |
| [CI authority and report handoff](build-02-review.md) | [RU](../ru/verification/build-02-review.md) | SD-BUILD-02 | [Decision](build-02-review.md#decision) |
| [GitHub issue intake and publication](github-issues-review.md) | [RU](../ru/verification/github-issues-review.md) | SD-BUILD-02 | [Activation](github-issues-review.md#decision) |
| [Dependency assessment](build-03-review.md) | [RU](../ru/verification/build-03-review.md) | SD-BUILD-03 | [Decision](build-03-review.md#decision) |
| [Application release identity](build-04-review.md) | [RU](../ru/verification/build-04-review.md) | SD-BUILD-04 | [Decision](build-04-review.md#decision) |
| [Library publication and recovery](build-05-review.md) | [RU](../ru/verification/build-05-review.md) | SD-BUILD-05 | [Decision](build-05-review.md#decision) |
| [Service review](service-review.md) | [RU](../ru/verification/service-review.md) | 38 scenarios · 2026-12-13 | [Evidence and gates](service-review.md#gates) |
| [Coverage review](coverage-review.md) | [RU](../ru/verification/coverage-review.md) | G01–G09 · 2026-12-13 | [Baseline](coverage-review.md#baseline) |
