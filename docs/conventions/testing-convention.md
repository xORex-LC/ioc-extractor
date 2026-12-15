# Test design convention

[Русская версия](ru/testing-convention.md) · [Lifecycle and gates](../TESTING.md)

## Test design and failure policy

### Choose cases from the contract

Before adding tests, identify the observable guarantee, its risk and the outcomes
that would distinguish a correct implementation from a plausible defect. Use the
public API, port contract, documented format or invariant as the oracle. Derive
expected values independently of the algorithm under test.

| Concern | Useful evidence |
|---|---|
| Normal operation | Exact result, ordering or durable state that the caller relies on |
| Boundary | Immediately before, at and after a meaningful threshold; empty/absent/distinct values where supported |
| Rejection | Exception/result category and the protected state or effect that must remain unchanged |
| Partial failure | Which effects occurred, which did not, and the reported primary/secondary failure |
| Recovery/idempotency | Retry/restart reaches the supported state without repeating a committed effect |
| Ownership/concurrency | Copy or alias behavior, ordering/exclusion scope, bounded cancellation and released resources |

Select relevant cases; this is not a requirement for six tests per method.
A fixed defect receives a regression that fails for the defect and asserts the
supported outcome. Keep each test focused on one coherent behavior; several
related assertions may be needed to establish that behavior.

### Fixtures, assertions and isolation

- Use JUnit Jupiter and AssertJ. Separate arrange, act and assert clearly; a short
  test does not need ceremonial comments. Name the behavior and condition in the
  method name or `@DisplayName`.
- Use minimal synthetic fixtures owned by the test in `src/test/resources` or
  `@TempDir`. Write outputs to temporary locations. Unit/domain tests do not
  read operator documents, runtime CSVs or production YAML. A contract test may
  intentionally read production resources when their configuration/format is the
  contract, and must make that purpose clear.
- Assert exact public values, diagnostic/result categories and meaningful state
  transitions. For rejection, check absence of forbidden side effects when that
  is the guarantee. An assertion that a call returned, a result is non-null or a
  mock was invoked is insufficient when value/state correctness matters.
- Use parameterized tests for independent cases of the same rule. Do not derive
  expected output through the same production helper or regenerate a golden
  fixture from the producer being tested.
- Use mocks/stubs at a dependency boundary when they isolate the behavior.
  Interaction assertions are appropriate for a contractual effect or ordering;
  asserting every private call couples the test to implementation.
- Prefer a small unit/component test for pure decisions, a shared TCK for an
  interchangeable port, and a deterministic integration test for real adapter,
  transaction, serialization or framework behavior. E2E tests connect important
  flows; they do not replace focused negative and boundary cases.

For example, this method from
[RecordLifecycleTest](../../core/ioc-application/src/test/java/com/iocextractor/application/artifact/lifecycle/RecordLifecycleTest.java)
uses that class's `FIRST` and `POLICY` fixtures. It checks the meaning of an
expiry boundary with explicit times, without waiting for wall-clock time:

```java
@Test
void uses_a_half_open_active_interval() {
    RecordLifecycle lifecycle = RecordLifecycle.start(
            new LifecycleId(1), FIRST, POLICY.decide(FIRST));

    assertThat(lifecycle.isActiveAt(
            EffectiveTime.at(Instant.parse("2026-08-16T00:59:59.999Z")))).isTrue();
    assertThat(lifecycle.isDueAt(
            EffectiveTime.at(Instant.parse("2026-08-16T01:00:00Z")))).isTrue();
    assertThat(lifecycle.isDueAt(
            EffectiveTime.at(Instant.parse("2026-08-16T01:00:00.001Z")))).isTrue();
}
```

The neighboring tests check renewal identity and rejection of a due lifecycle.
Together these cases explain the contract; repeatedly calling a constructor or
asserting getters would not establish it.

Do not add automatic retries or hide intermittent failures. A flaky test needs
an owner, retained seed/failure evidence and a fix or explicit disposition.
Deterministic database, filesystem and framework integrations belong to ordinary
verification; provision only genuinely external dependencies explicitly.
