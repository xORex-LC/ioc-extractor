---
id: ARCH-6
status: deferred
type: technical-debt
area: processing
owner: bootstrap/composition architecture
github:
  publication: exclude
  management: managed
---
# Bootstrap capability boundaries and assembly coupling

[Русская версия](ru/ARCH-6.md) · [Catalog](../KNOWN-ISSUES.md#arch-6)

## Problem

**Deferred · owner: bootstrap/composition architecture.** On 2026-11-18 the
maintainer moved `QUAL-BOOT-1` and its structural refactoring outside 0.3.0.
The remaining debt is recorded here independently of temporary release plans;
no implementation version or completion date is promised.

The flat composition package combines configuration inspection, processing,
storage, lifecycle, import, sync/export and health. More significantly,
`IocRouterConfiguration` calls `AppConfig.artifactDefinitions/artifactPreparers`,
while `DataframeImportRuntimeConfiguration` calls its identity/schema/allocator
factories. Preflight, compilers and router consumers share package-private types.
These couplings make capability changes harder to isolate; moving files alone
would retain the coupling or require broader public visibility.

`ProcessingPolicyFingerprint.addValue` includes record class names and component
identity. Relocating configuration records can therefore change durable policy
identity without changing YAML. Preserve existing model FQCN and fingerprint
bytes until a deliberate compatibility decision. This is a maintainability and
relocation constraint, not proof of a new runtime failure.

## Completion criteria

Return when a dedicated bootstrap maintenance slice is selected or capability
changes require these boundaries. Close through separately verified changes:

- Characterize current fingerprint bytes, restart/admission behavior, Spring
  conditions/bean names and package-private collaborators before relocation.
- Reuse existing catalogs/factories to isolate cohesive artifact
  schema/identity/preparation assembly from neighboring configuration objects.
- Organize cohesive capabilities with minimal visibility and matching tests;
  keep health indicators with their capability. Separate moves from algorithm,
  public API, Maven boundary and fingerprint-version changes.
- Check resource/reflection/Spring FQCN, lifecycle/recovery behavior, affected
  documentation and normal reactor/analyzer gates.

See [AppConfig](../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/AppConfig.java),
[router composition](../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocRouterConfiguration.java),
[import composition](../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportRuntimeConfiguration.java),
[fingerprint](../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/ProcessingPolicyFingerprint.java)
and the [bootstrap reading map](../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/README.md).
