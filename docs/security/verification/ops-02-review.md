# SD-OPS-02 · Configuration activation

[Русская версия](../ru/verification/ops-02-review.md) · [SD-OPS-02](../requirements/SD-OPS-02.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-02)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Installation maintainer and operations

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#ops-02) · [THREAT-REGISTER](../THREAT-REGISTER.md#ops-02) · [RISK-REGISTER](../RISK-REGISTER.md#ops-02)

4–6 · [Design options](../requirements/SD-OPS-02.md#owners) · [Recovery](../requirements/SD-OPS-02.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

stage_candidate sets root ownership and mode 0640. systemd-run loads the service environment. Only apply takes a nonblocking flock, validates a separate candidate, backs up, renames and restarts.

[ioc-config](../../../packaging/templates/ioc-config), [IocSemanticConfigurationCheck](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocSemanticConfigurationCheck.java)

Shell tests check rendered staging, health and restore markers. JVM tests cover binding. Operations owns live restart and interruption proof.

[packaging-contract-test.sh](../../../packaging/tests/packaging-contract-test.sh), [IocConfigurationContextIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/IocConfigurationContextIT.java)

**FIND-OPS-21** · Medium · Installation maintainer and operations · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#ops-02) · [Return criteria](../requirements/SD-OPS-02.md#acceptance)

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
