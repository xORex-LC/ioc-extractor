# SD-OPS-02 · Configuration activation

[Русская версия](../ru/verification/ops-02-review.md) · [SD-OPS-02](../requirements/SD-OPS-02.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-02)

1 · Retrospective review of existing controls · SI-2 · 2026-12-14 · `440b1d51` · Installation maintainer and operations

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#ops-02) · [THREAT-REGISTER](../THREAT-REGISTER.md#ops-02) · [RISK-REGISTER](../RISK-REGISTER.md#ops-02)

4–6 · [Design options](../requirements/SD-OPS-02.md#owners) · [Recovery](../requirements/SD-OPS-02.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

stage_candidate sets root ownership and mode 0640. systemd-run loads the service environment. Only apply takes a nonblocking flock, validates a separate candidate, backs up, renames and restarts.

[ioc-config](../../../packaging/templates/ioc-config), [IocSemanticConfigurationCheck](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocSemanticConfigurationCheck.java)

Shell tests check rendered staging, health and restore markers. JVM tests cover binding. Operations owns live restart and interruption proof.

[packaging-contract-test.sh](../../../packaging/tests/packaging-contract-test.sh), [IocConfigurationContextIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/IocConfigurationContextIT.java)

**FIND-OPS-21** · Medium · Installation maintainer and operations · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#ops-02) · [Return criteria](../requirements/SD-OPS-02.md#acceptance)

<a id="profile"></a>
### B-01 · The filename selects effective inputs

**FIND-OPS-22 · High · RISK-OPS-21 · SD-OPS-02.1 · FAIL** · Installation and bootstrap · High confidence for the local configuration path.

2026-12-14 · `440b1d51` · [ioc-config](../../../packaging/templates/ioc-config#L61) checks a randomly named staged file. [ExecCondition](../../../packaging/templates/ioc-extractor.service#L19) checks the installed name. [IocSemanticConfigurationCheck](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocSemanticConfigurationCheck.java#L140) gives Spring the explicit file location. [Spring Boot](https://docs.spring.io/spring-boot/reference/features/external-config.html) also resolves profile-specific files from that name. Exclusive access and identical main YAML bytes did not give equivalent inputs.

| Stable active profile | Staged name | Installed name |
| --- | --- | --- |
| No sibling file | Baseline checked at the installed name only | Packaged checker returned 0 |
| Sibling with an unknown IOC key | Packaged checker returned 0 | Same checker returned 78 and `CONFIG.UNKNOWN_PROPERTY` |
| Sibling choosing a different supported engine | RE2/J | JDK under both the check and startup location settings |

The last row used minimal Spring contexts without runtime adapters. The invalid case was caught at the installed name. The valid case shows that a successful check can cover a different execution policy. This adds a filename dependency to [O1](ops-01-review.md#residual) even with unchanged files. No live systemd activation was performed.

Prefer validating a protected candidate set under its final logical names with the same location rules, profiles, imports and overrides as startup. Reject unexpected sources or a changed set before replacement. If operators permit only a single file, enforce that restriction at both entry points. Compare effective origins without exposing values. A location change alone cannot validate [outstanding delivery bindings](out-03-review.md#binding).

<a id="rollback"></a>
### B-01 and B-02 · Activation and failed recovery

In 12 local shell cases we used a private prefix and lock, real file operations and flock, simulated validation, service and health, no privilege changes and zero polling delay. Check left the live digest unchanged. Applying the live path, a symbolic link, a competing lock or a rejected candidate caused no activation. Changing the source after staging did not alter the installed bytes. The staged, installed, backup and rejected files checked had mode `0640`.

The first UP on poll 40 succeeded. Forty failures, an inactive service or restart failure restored the previous digest and returned failure. Failure of both health windows produced a separate recovery warning.

**FIND-OPS-23 · Medium · RISK-OPS-22 · SD-OPS-02.2** · Installation and operations

[ioc-config](../../../packaging/templates/ioc-config#L134) moves the candidate away before [ioc-config](../../../packaging/templates/ioc-config#L86) prepares the replacement. With an injected restore-copy failure the command exited nonzero with no live YAML and no second restart. Both the prior backup and rejected candidate survived. The fault was visible but recovery requires operator action. Preserve rejected bytes separately and prepare and verify the replacement before a single rename over the live path. On failure report which file remains and block automatic continuation until [state compatibility](state-03-review.md#restore-set) is checked. Restoring YAML cannot undo committed data changes.

FIND-OPS-21 remains open for service identity, actual permissions, systemd restart and aggregate health on the target. [Shared test scope](state-03-review.md#restore-set).

2026-12-14 · [O4](ops-04-review.md#aggregate) replayed CLI exits through the activation loop, including UP on the final attempt and rollback after persistent degradation. Service control was simulated.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · FIND-OPS-22**. Require equivalent inputs, recoverable replacement and target evidence before approval.

Project owner retains risk decisions. No merge or release decision.
