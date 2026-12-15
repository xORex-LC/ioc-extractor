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

<a id="g05"></a>
### G05 · Initial connection, reuse and revocation

2026-12-13 · `440b1d51` · SI-2. Data and notification factories connect to the configured host and port. Both use `SmbjShareClientFactory.authenticate` 63–89 before share access. Under `required` it checks the SMB3 dialect and effective encryption. Local factory and reconnect tests do not establish the identity of a deployed peer.

`SmbSessionPool` 61–115, 129–146 reuses a data client and refreshes its idle timestamp on success. `SmbChangeNotifyWatcher` 26–28, 148–164 opens a dedicated session with a default 30-minute age limit. Neither interval establishes how soon a revoked credential stops working.

For B-03 and C-01, operations should verify the expected peer and an approved negative case for both sessions. Keep traffic active through rotation. Record last successful access with old authority, first denial, reconnection and recovery with new authority. Confirm file access and notification rights separately against the agreed deadline. Verify role-restricted diagnostics under [O5](../requirements/SD-OPS-05.md#acceptance). No live access, revocation deadline or receiver [freshness](out-03-review.md#g05) was qualified.

<a id="residual"></a>
### O3 · What does an encrypted session prove?

2026-12-14 · `440b1d51` · SI-2 · B-01 and preparation for B-02, B-03 and C-01. [Binding](ops-01-review.md#residual) selected `required` by default and `disabled` for the compatibility alias `encrypt: false`. Declaring both selectors failed validation. [SyncConfig](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/SyncConfig.java#L404) supplies the policy to both routes. It clears the temporary password array. Reconnection still requires credentials in memory. Change the protected environment file and restart for rotation.

With mocked SMBJ 0.14.0 connections, each of the data and notification factories made four fresh opens under `required`. Confirmed encryption on SMB 3.1.1 permitted share access. A negative result and a transport error while checking encryption both produced `SECURITY_POLICY_UNMET` before any share open. A new confirmed session succeeded. All eight clients closed. This checks call order and failure handling without packets, a live peer or cached-session revocation.

**RISK-OPS-32.** [SMB encryption](https://learn.microsoft.com/en-us/windows-server/storage/file-server/smb-security) protects traffic. A valid account with excessive rights can still change another route’s data or evidence. The [managed import probe](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportSourceLifecycle.java#L115) checks four directories and exercises creation, two moves and deletion under service authority. It does not test a producer’s denied operations or exercise a quarantine move. Ordinary sync has separate [role requirements](../../../docs/guides/remote-storage-sync.md#permissions-and-credentials).

Retain Low × Critical = High assuming protected account assignment. Prefer `required` and separate grants per route. Before admission, operations should demonstrate fetch read access without modification, publication confined to its target, managed disposition including quarantine and denied producer changes in private directories. Verify notification rights separately and repeat after [rotation](#g05). Record peer identity, permissions and cleanup without credentials. A successful probe alone cannot close FIND-OPS-31 or FIND-OPS-33.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · RISK-OPS-32**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
