# Risk register

[Русская версия](ru/RISK-REGISTER.md)

<a id="smb-fetch"></a>
## SMB document fetch

Provisional estimates from the [review](verification/smb-fetch-review.md) on 2026-12-12.
Apply the [likelihood × impact matrix](../conventions/security-engineering-convention.md#risk).
Both risks require mitigation. Measured residual risk is unknown. No project
owner approval or [exception](SECURITY-EXCEPTIONS.md) is recorded here.

| Risk and owner | [Threat](THREAT-REGISTER.md#b2) | Current estimate and reason | Mitigation and projected residual |
|---|---|---|---|
| RISK-SMB-01 · intake | THR-SMB-01 | Medium × High = High. Stalls are plausible despite byte checks. A shared full volume could interrupt several sources. Actual cancellation latency is unknown. | Bound work across attempts and reserve space before copying. Low × High = Medium if cancellation, capacity and recovery hold across endpoints. Revisit on storage or client changes. |
| RISK-SMB-02 · intake with storage | THR-SMB-02 | Low × Critical = High. Private staging makes exposure unlikely under the single-writer assumption. A false renewal would break the canonical integrity guarantee. | Check the file before atomic publication and isolate admission. Low × Critical = High remains conservative even with these controls. Revisit ownership and filesystem assumptions before accepting the residual risk. |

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
