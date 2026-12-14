# SD-LIB-03 · Configuration inspection API

[Русская версия](../ru/verification/lib-03-review.md) · [SD-LIB-03](../requirements/SD-LIB-03.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-03)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Config library and caller

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#lib-03) · [THREAT-REGISTER](../THREAT-REGISTER.md#lib-03) · [RISK-REGISTER](../RISK-REGISTER.md#lib-03)

4–6 · [Design options](../requirements/SD-LIB-03.md#owners) · [Recovery](../requirements/SD-LIB-03.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

PropertyInspector inspects names. PropertyInspection copies lists and reports gaps. MigrationInspector identifies legacy names. IOC uses inspection in preflight and override reporting. Binding and semantic validation belong to callers.

[PropertyInspector](../../../adapters/adapter-config-spring-boot/src/main/java/com/iocextractor/config/boot/PropertyInspector.java), [PropertyInspection](../../../adapters/adapter-config-spring-boot/src/main/java/com/iocextractor/config/boot/PropertyInspection.java), [MigrationInspector](../../../adapters/adapter-config-spring-boot/src/main/java/com/iocextractor/config/boot/MigrationInspector.java), [IocUnknownConfigurationPreflight](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocUnknownConfigurationPreflight.java), [IocConfigurationOverrideReporter](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocConfigurationOverrideReporter.java)

Tests cover recursive schemas, shadowed null declarations and indexed migrations. Consumers must verify actual Spring profiles and diagnostic output.

[PropertyInspectionTest](../../../adapters/adapter-config-spring-boot/src/test/java/com/iocextractor/config/boot/PropertyInspectionTest.java), [PropertySchemaTest](../../../adapters/adapter-config-spring-boot/src/test/java/com/iocextractor/config/boot/PropertySchemaTest.java), [MigrationInspectionTest](../../../adapters/adapter-config-spring-boot/src/test/java/com/iocextractor/config/boot/MigrationInspectionTest.java)

**FIND-LIB-31** · Medium · Config library and caller · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#lib-03) · [Return criteria](../requirements/SD-LIB-03.md#acceptance)

[G08](ops-01-review.md#g08) compared the library coverage result with Spring binding and the IOC override report. Verify each supported source at the caller.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
