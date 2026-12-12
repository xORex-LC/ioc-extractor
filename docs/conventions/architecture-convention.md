# Architecture change convention

[Русская версия](ru/architecture-convention.md)

Start from the [runtime map](../ARCHITECTURE.md) and [module graph](../MODULARIZATION.md).

1. Trace entry points to external effects and recovery. Identify the owner of each durable state change and which component may retry it.
2. Keep dependencies pointing inward. Put use cases and ports in the application, technology behind adapters and runtime wiring in bootstrap. Check [enforced boundaries](../BOUNDARIES.md).
3. Inspect [existing libraries](../guides/libraries/README.md) before introducing a mechanism. State consumer, compatibility, migration and publication effects. Keep business policy in its owning module.
4. Review changed trust and privileges under the [security convention](security-engineering-convention.md#impact). Record significant trade-offs in the [ADR series](../ADR/README.md).
5. Update affected maps, capability documents, local contracts and [tests](testing-convention.md) together. Identify the assertions that exercise the changed boundary.
