# Coding convention

[Русская версия](ru/coding-convention.md) · [Javadoc contracts](../CONVENTIONS.md#javadoc)

## Implementation

- Prefer immutable values and records where appropriate. Copy owned collections
  and state whether nested values are shared. Use constructor injection.
- Keep ports focused and adapters behind their contracts. Framework composition
  belongs in bootstrap; exact layer rules belong to [BOUNDARIES.md](../BOUNDARIES.md).
- Keep source/sink/rule-specific declarations in validated configuration.
  Regex patterns remain RE2-compatible; avoid look-around and back-references.
- Keep a clearer method reference instead of rewriting it solely for Eclipse JDT
  `nullUncheckedConversion`. The shared
  [JDT preferences](../../tools/eclipse-jdt.prefs) retain real/potential null diagnostics.

## Before review

Check module boundaries and consumer compatibility against the
[architecture convention](architecture-convention.md). Record the
[security impact](security-engineering-convention.md#impact).
Document ownership, limits, failures and observable effects in the contract.
Check [tests](testing-convention.md) against it and update documentation
in the same change.
