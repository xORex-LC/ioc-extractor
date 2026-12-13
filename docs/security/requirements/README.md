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
| [SD-SMB-02 · Source-scoped import queues](SD-SMB-02.md) | [RU](../ru/requirements/SD-SMB-02.md) | Managed import in `ioc-application` | Draft · 2026-12-13 · [.2, .4 and .5 agreed](SD-SMB-02.md#history) | B2 and B1, per-source order and recovery |
| [SD-SMB-03 · Managed CSV snapshots](SD-SMB-03.md) | [RU](../ru/requirements/SD-SMB-03.md) | Managed import in `ioc-application` | Draft · 2026-12-12 | B2, B5, B6, resource limits and recovery |

This index tracks design decisions. Open a card's implementation and test
mapping for supporting controls, remaining work and limits of evidence.
The [control register](../../SECURITY-ENGINEERING.md) tracks enforcement.
Keep execution results with the reviewed change or release.
