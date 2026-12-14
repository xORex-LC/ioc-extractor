# SD-OPS-07 · Upgrade, recovery and removal

[Русская версия](../ru/verification/ops-07-review.md) · [SD-OPS-07](../requirements/SD-OPS-07.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-07)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Release maintainer and operations

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#ops-07) · [THREAT-REGISTER](../THREAT-REGISTER.md#ops-07) · [RISK-REGISTER](../RISK-REGISTER.md#ops-07)

4–6 · [Design options](../requirements/SD-OPS-07.md#owners) · [Recovery](../requirements/SD-OPS-07.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Local deployment locks activation and configuration, archives stopped databases and retains five completed backups by default. Installer recovery lacks equivalent DB rollback. Uninstall preserves data unless purge is explicit.

[install.sh](../../../packaging/install.sh), [deploy-local-root.sh](../../../packaging/deploy-local-root.sh), [uninstall.sh](../../../packaging/uninstall.sh), [README.md](../../../packaging/README.md)

Activation fixtures check recovery order and retention of interrupted sets. Marker tests reject user mismatch. Operations lacks proof of failed-stop protection for purge.

[deploy-local-activation-test.sh](../../../packaging/tests/deploy-local-activation-test.sh), [packaging-contract-test.sh](../../../packaging/tests/packaging-contract-test.sh)

Static review on 2026-12-13 · `deploy-local-root.sh` (353–358, 384–386) stores rollback sets under `${PREFIX}/backups`. Even a successful stop leaves those sets inside the tree removed by `uninstall.sh` (77–81). The script does not check for a recoverable copy outside it. No live removal or restore was performed.

**FIND-OPS-71** · High · Release maintainer and operations · Confirmed design gap for .2 at uninstall.sh lines 67–81. The script tolerates a failed stop and can still purge with a valid marker. Live state could be lost. Require independent shutdown and backup evidence before purge. Keep automated purge out of use pending remediation and B-02 and C-01. [Execution record](service-review.md#ops-07) · [Return criteria](../requirements/SD-OPS-07.md#acceptance)

[G04](state-03-review.md#g04) recovered one local import from a stopped copy. The exercise did not verify installation rollback, stop enforcement or survival of an external backup.

<a id="decision"></a>
## 6 and 9. Partial design agreement

2026-12-13 · The project owner [agreed to .2](../requirements/SD-OPS-07.md#history) (MUST · High). Clause .1 remains open.

Design Gate · **FAIL · SD-OPS-07.2**. FIND-OPS-71 remains open for SSDLC remediation and [B-02 and C-01](../requirements/SD-OPS-07.md#acceptance). The owner has not accepted [RISK-OPS-72](../RISK-REGISTER.md#ops-07). No exception, merge or release approval.
