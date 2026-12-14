# SD-OPS-01 · Effective configuration

[Русская версия](../ru/verification/ops-01-review.md) · [SD-OPS-01](../requirements/SD-OPS-01.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-01)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Bootstrap and operators

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#ops-01) · [THREAT-REGISTER](../THREAT-REGISTER.md#ops-01) · [RISK-REGISTER](../RISK-REGISTER.md#ops-01)

4–6 · [Design options](../requirements/SD-OPS-01.md#owners) · [Recovery](../requirements/SD-OPS-01.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

SEC-CFG-1 checks enumerable ioc.* names, including shadowed declarations before binding. validate checks parser and sync policies. CLI outranks JVM, environment and YAML in ordinary loading. Boot JSON also outranks JVM. reportOverrides omits values.

[IocUnknownConfigurationPreflight](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocUnknownConfigurationPreflight.java), [IocConfigPreflight](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocConfigPreflight.java), [IocSemanticConfigurationCheck](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocSemanticConfigurationCheck.java), [IocConfigurationOverrideReporter](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocConfigurationOverrideReporter.java)

IocConfigurationContextIT checks exit 78 for incomplete lists and indexed bean sources before instantiation. Operations must compare host overrides separately.

[IocConfigurationContextIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/IocConfigurationContextIT.java)

**FIND-OPS-11** · Medium · Bootstrap and operators · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#ops-01) · [Return criteria](../requirements/SD-OPS-01.md#acceptance)

<a id="g08"></a>
### G08 · Coverage of the override report

2026-12-14 · `440b1d51` · SI-2. In an isolated Spring environment a non-enumerable test source preceded a map with a different value for the same known key. [PropertyInspector](../requirements/SD-LIB-03.md#acceptance) reported incomplete coverage. Binding selected the first value. The report identified the enumerable map. A separate unknown enumerable name was rejected. This exercise used a custom source. Its presence in the installation was not established.

`IocUnknownConfigurationPreflight` 54–74 and `IocConfigurationOverrideReporter` 55–73 consume declarations. Treat the reported source as provisional whenever enumeration is incomplete. Have bootstrap report coverage separately and compare effective inputs for validation and startup without recording their values. Keep source authorization with operations. The existing library contract already exposes uncertainty.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · RISK-OPS-12**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
