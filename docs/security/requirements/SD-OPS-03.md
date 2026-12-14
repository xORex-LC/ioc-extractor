# SD-OPS-03 · Shared SMB policy

[Русская версия](../ru/requirements/SD-OPS-03.md) · [Review](../verification/ops-03-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-03)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-13 · SI-2 · 6899d35d |
| Owner for all clauses | Transport and operations |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#ops-03) · [RISK-REGISTER](../RISK-REGISTER.md#ops-03) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B2 B5 B6 · CLI and daemon → configured SMBJ endpoint → share or separate CHANGE_NOTIFY session. Operators control host resolution, firewall, account and ACLs.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-OPS-03.1 | TRUST · MUST · High | RISK-OPS-31 | Under required reject missing encryption evidence before any share access, including reconnect and notifications. |
| SD-OPS-03.2 | TRUST · MUST · High | RISK-OPS-32 | Bind approved destinations and least privilege to each route. Refuse admission if required permissions are missing. |
| SD-OPS-03.3 | TRUST · MUST · High | RISK-OPS-33 | Document approved name resolution, peer identity evidence, allowed network directions and least roles per endpoint. Revalidate both data and notification sessions on reconnect and end revoked access by the agreed deadline. |

<a id="owners"></a>
## 3. Responsibilities and options

Operations must decide whether legacy compatibility warrants weaker transport for S1–S3 and E3. Prefer required to retain confidentiality.

Operations controls name resolution, egress and server roles. Transport verifies peer evidence under the selected profile. Agree on a maximum revocation delay in seconds from the operator decision and document how to terminate existing sessions.

<a id="failure"></a>
## 4. Failure and recovery

Keep endpoint sessions isolated. Rotate credentials by restart. Reapply policy on reconnect, preserve polling after notification failure.

Resolver → network policy → peer → share. If peer identity is uncertain, suspend affected I/O and notify operations. Restore only after revalidation. Polling still requires a trusted data session.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [SmbjShareClientFactory](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbjShareClientFactory.java), [SmbjChangeNotifySessionFactory](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbjChangeNotifySessionFactory.java) | [SmbjShareClientFactoryTest](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbjShareClientFactoryTest.java), [SmbjChangeNotifySessionFactoryTest](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbjChangeNotifySessionFactoryTest.java), [SmbEncryptionContractIT](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbEncryptionContractIT.java) | B-01, C-01 |
| .2 | [SmbSessionPool](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbSessionPool.java), [remote-storage-sync.md](../../../docs/guides/remote-storage-sync.md) | [SmbEncryptionContractIT](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbEncryptionContractIT.java) | B-02, C-01 |
| .3 | [G05](../verification/coverage-review.md#g05) · Proposed control | Encryption checks alone do not qualify resolver policy, firewall rules, peer binding or credential turnover. | B-03, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-03) · [Controls, tests and limits](../verification/ops-03-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Compare encrypted success and unconfirmed sessions for each factory. Only success reaches share open. Include failure to read encryption status. Verify no share open, client cleanup and a fresh successful session. |
| B-02 | .2 | Verify permitted service operations and denied producer writes to private folders before and after rotation. Separate fetch, publication, managed quarantine and notification rights. Include a denied cross-route change. |
| B-03 | .3 | Simulate expected and mismatched peers, rotation and reconnect for data and notifications. Require no file operation on mismatch and no old authorization at the revocation deadline. Keep both sessions busy during rotation. Compare last old access and first denial with fresh connections. [G05](../verification/ops-03-review.md#g05) |
| C-01 | All | Operations records endpoint, negotiated policy, ACL results and cleanup on each supported test share without secrets. Verify allow and deny network paths, producer close before handoff, distinct producer and service roles and revocation latency on both session types. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/ops-03-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-13 · Proposed .3 and B-03. Extend C-01. Approval pending.

2026-12-14 · Refined proposed checks after the [local review](../verification/ops-03-review.md#residual).
