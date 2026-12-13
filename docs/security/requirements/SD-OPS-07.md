# SD-OPS-07 · Upgrade, recovery and removal

[Русская версия](../ru/requirements/SD-OPS-07.md) · [Review](../verification/ops-07-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-07)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-13 · SI-2 · 6899d35d |
| Owner for all clauses | Release maintainer and operations |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#ops-07) · [RISK-REGISTER](../RISK-REGISTER.md#ops-07) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B5 B6 · Root operator → deployment scripts → unit, binary, configuration and databases. Operator serializes all maintenance and excludes other writers.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-OPS-07.1 | REC · MUST · High | RISK-OPS-71 | Verify binary, configuration and both databases as a compatible set before restarting. Preserve incomplete attempts. |
| SD-OPS-07.2 | DATA · MUST · High | RISK-OPS-72 | Preserve data by default. Allow full removal only when an authorized operator explicitly requests `--purge`, the installation marker matches, all writers are confirmed stopped and a verified recovery copy exists outside the deletion scope. If any condition is uncertain, refuse before irreversible changes. |

<a id="owners"></a>
## 3. Responsibilities and options

For .2 the release maintainer owns the removal checks and safe refusal. Operations prevents concurrent writes and restarts throughout removal, manages backup access and retention, and coordinates recovery with O2, P3 and P4. The administrator confirms the target and verifies that both SQLite databases and the required configuration can be restored together.

<a id="failure"></a>
## 4. Failure and recovery

Keep incomplete recovery sets. Do not retry activation after ambiguous restoration. If a purge check fails, preserve the data and recovery sets. Resolve the cause and repeat all checks before a new request. Local rollback sets under `${PREFIX}/backups` are deleted with the installation and cannot satisfy .2 on their own.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [install.sh](../../../packaging/install.sh), [deploy-local-root.sh](../../../packaging/deploy-local-root.sh) | [deploy-local-activation-test.sh](../../../packaging/tests/deploy-local-activation-test.sh) | B-01, C-01 |
| .2 | [deploy-local-root.sh](../../../packaging/deploy-local-root.sh), [uninstall.sh](../../../packaging/uninstall.sh), [README.md](../../../packaging/README.md) | [packaging-contract-test.sh](../../../packaging/tests/packaging-contract-test.sh) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-07) · [Controls, tests and limits](../verification/ops-07-review.md#evidence)

<a id="acceptance"></a>
## 6. Acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Compare successful and interrupted restore. Only the complete set restarts and matches prior DB observations. |
| B-02 | .2 | Use disposable installations. Default removal preserves data. Test each refusal independently with an unauthorized request, marker mismatch, failed or unconfirmed stop, an active writer, a missing or unverified copy, and a copy only inside the removal tree. Verify unchanged data on refusal. With all conditions met, explicit purge removes the intended installation and leaves the verified external copy intact. |
| C-01 | All | Before authorizing purge, operations restores a disposable installation from the copy outside the deletion scope. Verify consistency of both databases, required configuration, secret access and service identity. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/ops-07-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

Exclude automated purge until the removal checks are implemented and B-02 and C-01 confirm the guarantee.

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-13 · The project owner agreed to .2 only (MUST · High). A failed stop or loss of the only recovery copy could make data loss irreversible. Clause .1 remains open and the card remains a draft.
