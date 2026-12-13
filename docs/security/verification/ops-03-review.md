# SD-OPS-03 · Shared SMB policy

[Русская версия](../ru/verification/ops-03-review.md) · [SD-OPS-03](../requirements/SD-OPS-03.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-03)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Transport and operations

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#ops-03) · [THREAT-REGISTER](../THREAT-REGISTER.md#ops-03) · [RISK-REGISTER](../RISK-REGISTER.md#ops-03)

4–6 · [Design options](../requirements/SD-OPS-03.md#owners) · [Recovery](../requirements/SD-OPS-03.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Both factories use authenticate before connectShare. SEC-DATA-4 defaults to required, checking SMB3 and shouldEncryptData. preferred and disabled permit weaker transport.

[SmbjShareClientFactory](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbjShareClientFactory.java), [SmbjChangeNotifySessionFactory](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbjChangeNotifySessionFactory.java), [SmbSessionPool](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbSessionPool.java), [remote-storage-sync.md](../../../docs/guides/remote-storage-sync.md)

Factory tests cover unencrypted rejection and notification timeout mapping. SmbEncryptionContractIT needs a server. Operations must prove endpoint identity and ACLs separately.

[SmbjShareClientFactoryTest](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbjShareClientFactoryTest.java), [SmbjChangeNotifySessionFactoryTest](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbjChangeNotifySessionFactoryTest.java), [SmbEncryptionContractIT](../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbEncryptionContractIT.java)

**FIND-OPS-31** · Medium · Transport and operations · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#ops-03) · [Return criteria](../requirements/SD-OPS-03.md#acceptance)

**FIND-OPS-33** · Medium · Transport and operations · Encryption checks alone do not qualify resolver policy, firewall rules, peer binding or credential turnover. [G05](coverage-review.md#g05) · [B-03, C-01](../requirements/SD-OPS-03.md#acceptance)

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · RISK-OPS-32**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
