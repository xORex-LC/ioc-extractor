# SD-LIB-03 · Configuration inspection API

[Русская версия](../ru/verification/lib-03-review.md) · [SD-LIB-03](../requirements/SD-LIB-03.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-03)

1 · Retrospective review of existing controls · SI-2 · 2026-12-14 · 398bdba1 · Config library and caller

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

<a id="binding"></a>
### B-01 · Coverage and effective settings

2026-12-14 · `398bdba1` · A separate JVM used a local `ioc-config-spring-boot` 0.3.0 JAR and Spring Boot 4.0.8 without the IOC application. The configuration consumer and guide example ran. In a separate focused Maven run, 92 Surefire and 27 Failsafe tests across L3 and O1 passed without skips.

- [PropertyInspector](../../../adapters/adapter-config-spring-boot/src/main/java/com/iocextractor/config/boot/PropertyInspector.java#L41) expanded a composite. Its first child was opaque and received zero value reads during inspection. The second exposed declarations at ordinal 2. Coverage was incomplete. Spring Binder still obtained the scalar from the opaque child.
- Two enumerable sources yielded seven declarations including the same scalar at ordinals 0 and 1. Binder chose the first scalar and replaced the lower list with one rule. The omitted label and second rule disappeared under [Spring list binding](https://docs.spring.io/spring-boot/reference/features/external-config.html). The [IOC override report](ops-01-review.md#g08) describes declarations. Verify effective fields after binding.
- [PropertyInspection](../../../adapters/adapter-config-spring-boot/src/main/java/com/iocextractor/config/boot/PropertyInspection.java#L34) returned `complete()` alongside both `AMBIGUOUS` and `UNKNOWN`. One environment key could describe `fooBar` or nested `foo.bar`. An enumeration exception propagated to the caller. Stop validation on that failure. Resolve name status and coverage separately before admission.

<a id="names"></a>
### B-02 · Reporting and C-01 limits

The inspection string contained a synthetic dynamic map key. Source labels and value markers were absent. Rendering only ordinals and statuses removed the key as well. The caller must filter names before diagnostics. This sample leaves [IOC reporting](ops-01-review.md#residual) and other clients responsible for their own output.

With a synthetic file property source, inspection recognised a `recognition.aliases` name as `KNOWN`. Calling `IocConfigurationOverrideReporter` directly logged the map key at INFO without the value marker. Full startup and the sensitivity of deployed aliases remain unverified. Define which names may be logged before admission.

FIND-LIB-31 remains open. Repeat on the published artifact with each supported caller, profile and source order. Compare actual bound fields, migration guidance and captured output on success and failure. The library owns declaration evidence. Admission and reporting policy stay with each caller.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
