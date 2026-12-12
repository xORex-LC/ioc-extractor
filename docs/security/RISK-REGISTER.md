# Risk register

[Русская версия](ru/RISK-REGISTER.md)

<a id="smb-fetch"></a>
## SMB document fetch

Provisional estimates from the [review](verification/smb-fetch-review.md) on 2026-12-12.
Apply the [likelihood × impact matrix](../conventions/security-engineering-convention.md#risk).
These risks require mitigation. Measured residual risk is unknown. No project
owner approval or [exception](SECURITY-EXCEPTIONS.md) is recorded here.

| Risk and owner | [Threat](THREAT-REGISTER.md#b2) | Current estimate and reason | Mitigation and projected residual |
|---|---|---|---|
| RISK-SMB-01 · intake | THR-SMB-01 | Medium × High = High on a shared volume. A stall is plausible and competing sources can lose capacity. Transfer limits leave listing and inbox backlog under separate accounting. | Mitigate with admission, shared budgets, cancellation and host quotas. Low × High = Medium only after B-03/06 and C-01/02 support recovery on the target. Revisit volume or client changes. |
| RISK-SMB-02 · intake and storage | THR-SMB-02 | Low × Critical = High under private staging. A rejected transfer would have to become visible and pass admission before an unauthorized renewal. Critical assumes downstream decisions depend on that deadline. | Mitigate through publication checks and independent promotion. B-05 can confirm the invariant for its fixture. Low × Critical remains High under this impact assumption. Confirm downstream reliance with the owner before disposition. |
| RISK-SMB-03 · landing | THR-SMB-03 | Low × High = Medium with coordinated writers. A competing destination is unusual but loss of another input is serious. With independent writers use Medium × High = High pending review. | Coordinate writers now. Require [OPS-12](../KNOWN-ISSUES.md#ops-12) evidence before claiming exclusive publication. Reassess after atomic ownership and concurrency tests. Residual exposure depends on the target. |
| RISK-SMB-04 · intake | THR-SMB-04 | Low × High = Medium. Interruption must coincide with the move-to-ledger interval and later consumption. A repeat observation can affect freshness. | Reconcile from delivery and commit records. Retain Medium until a restart exercise shows the actual effect on validity. Reopen for ledger or identity changes. |
| RISK-SMB-05 · source owner | THR-SMB-05 | Low × High = Medium assuming restricted producers. A mistaken attribution can affect downstream confidence. Source labels are descriptive. | Check producer grants and closed-file handoff. Retain Medium under these assumptions. Reassess before using provenance for authorization or adding suppliers. |
| RISK-SMB-06 · operations | THR-SMB-06 | Low × High = Medium assuming protected paths and least privilege. Unintended access could expose sensitive inputs or service authority. | Validate service permissions and log access at deployment and after rotation. Medium is conditional on those checks. Unknown grants require reassessment. |
| RISK-SMB-07 · source owner and intake | THR-SMB-07 | Low × High = Medium if names are unique per delivery. Missing a time-sensitive correction can leave multiple consumers with stale data. Reuse with preserved metadata raises the estimate to Medium × High = High. | Assign a fresh name per correction and reconcile deliveries with the producer. Retain provisional Medium only with evidence of distinct keys. Reassess on changes to naming, timestamp precision or source mapping. |

The initial two estimates now state their deployment and impact assumptions.
The remaining entries cover adjacent contracts. Use the supported target's
actual writer set, storage layout and consumers to revisit these estimates.
A missing test affects confidence. Rate likelihood from exposure and prerequisites.

**Sensitivity of estimate 02.** If the owner establishes that a false renewal
causes serious but bounded, reversible data harm, Low × High yields Medium
under the same conditions. Distinguishing High from Critical impact requires
consumer behavior, duration and revocation evidence. Retain the original
rating pending that decision.

## Earlier assessments

These historical Low/Medium/High ratings retain their original scope.
Reassess assumptions before moving an entry to the new scale. Use the
[control register](../SECURITY-ENGINEERING.md) for current operation.
Release disposition follows the [release policy](../RELEASE-PROCESS.md).

| Original ID | Exposure | STRIDE | Rating | Treatment and limits |
|---|---|---|---|---|
| 1 | Parser resource limits | D | Medium | Historical gap addressed within the [SRC-2](../KNOWN-ISSUES.md#src-2) profile. Reassess other workloads separately. |
| 2 | CSV formulas after marker changes | T/E | Low for defaults | SEC-OUT-1 applies to the shipped profile. Revisit OUT-2 for changed text paths. |
| 3 | Independent Maven artifact verification | T/E | Medium | SEC-SCA-5 planned. Select the mechanism separately. |
| 4 | Incomplete negative and fuzz coverage of parsers, paths and manifests | T/D | Medium | SEC-VER-3 planned. |
| 5 | Scheduled security scan stops silently | D | Low | Candidate scan remains required. Monitoring planned. |
| 6 | Secret scanner pattern limits | I | Medium | SEC-CI-5 covers supported patterns. Maintainer handles alerts and revokes exposed credentials. |
| 7 | Manual remote, configuration and host protections | T/I/E | Low–Medium | Operator evidence, SEC-OPS-3 and deployment guides. |
| 8 | Release signature and provenance | S/T/R | Medium | Trusted release channel and SHA-256. Stronger assurance planned. |

<a id="queue"></a>
## Shared import queue

2026-12-12 · [SD-SMB-02](verification/smb-import-queue-review.md) · [STRIDE](THREAT-REGISTER.md#queue)

Provisional estimates for two enabled sources. Residuals are conditional projections after mitigation. Reassess if the stated condition changes. No acceptance or exception recorded.

| Risk and owner | Likelihood × impact | Treatment and projected residual |
|---|---|---|
| RISK-SMB-08 · import | Medium × High = High. An ordinary producer can exceed the limit. Persistent delay spans all CSV sources. | Low × High = Medium after finite rejection and measured escalation across two sources. Revisit with SD-SMB-03. |
| RISK-SMB-09 · SMB and operations | Low × Critical = High assuming protected roots. Accepting substituted bytes would break source authority. | Preserve holds on conflicts and qualify permissions per server. Even with proven isolation retain High for this impact pending owner review. |
| RISK-SMB-10 · import | Low × High = Medium. Current FIFO limits overtaking. An incorrect change to retry handling could lose ordered updates. | Retain Medium after outage and ordering tests. Reassess for new queue policies. |
| RISK-SMB-11 · storage | Low × Critical = High. A crash must coincide with a durable transition and defeat reconciliation. Reapplication compromises canonical integrity. | Require receipt and restart tests. Retain High until the owner reviews impact and treatment. |
| RISK-SMB-12 · operations and JDBC | Medium × Medium = Medium. A missing deadline can disrupt diagnosis under OPS-10. Assume restricted readers and independent monitoring. | Low × Medium = Low after status and redaction checks. Reassess if status is the sole alarm. |
| RISK-SMB-13 · replay and retention | Low × High = Medium. Requires operator action and missing evidence. Affected head can stall all imports. | Retain Medium after replay eligibility and cleanup tests. Reassess before admitting evidence without a snapshot. |

<a id="copy"></a>
## CSV copy budgets

2026-12-12 · [SD-SMB-03](verification/smb-import-copy-review.md) · [STRIDE](THREAT-REGISTER.md#copy)

Provisional for enabled SMB import. Reassess on changes to the stated conditions. Residuals are projections pending verification and owner decisions.

| Risk and owner | Current exposure | Mitigation and projected residual |
|---|---|---|
| RISK-SMB-14 · detection | Medium × High = High. Routine backlog can affect the shared JVM. | Low × High = Medium after scan bounds and recovery tests on the configured heap. |
| RISK-SMB-15 · SMB | Medium × Medium = Medium. Overlap is plausible with several sources. Assume detection recovers on next scan. | Low × Medium = Low after isolation and concurrent reconciliation tests. Raise impact if failures persist. |
| RISK-SMB-16 · SMB | Low × High = Medium. Private processing limits changes, but excess writes could affect other workloads. | Keep Medium until streaming enforcement and volume isolation are proven. |
| RISK-SMB-17 · transport | Medium × High = High. Network delays are credible and one endpoint may serve several flows. | Low × High = Medium after measured cancellation and independent service recovery. |
| RISK-SMB-18 · storage | Medium × High = High. Normal copies can accumulate behind a held head and affect shared databases. | Low × High = Medium after aggregate admission, quotas and orphan recovery. |
| RISK-SMB-19 · operations and import | Low × Critical = High. Protected roots constrain access. Substitution affecting canonical data breaks source authority. | Enforce ownership and verify adoption. Retain High under this impact pending owner review. |
