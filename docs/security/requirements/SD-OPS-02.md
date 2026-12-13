# SD-OPS-02 · Configuration activation

[Русская версия](../ru/requirements/SD-OPS-02.md) · [Review](../verification/ops-02-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-02)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-13 · SI-2 · 6899d35d |
| Owner for all clauses | Installation maintainer and operations |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#ops-02) · [RISK-REGISTER](../RISK-REGISTER.md#ops-02) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B5 B6 · Root operator → ioc-config check/apply → staged YAML → service user validation → live file and daemon. Imports and environment must remain stable.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-OPS-02.1 | TRUST · MUST · High | RISK-OPS-21 | Apply only the checked bytes under exclusive ownership of all effective inputs. Reject conflicts. |
| SD-OPS-02.2 | REC · MUST · High | RISK-OPS-22 | Require active service and aggregate UP before success. On failed readiness restore the file and signal any failed recovery. |

<a id="owners"></a>
## 3. Responsibilities and options

Operations must choose coordinated changes to imports or a frozen bundle with migration cost. Review O1, O4 and P3 before rollback.

<a id="failure"></a>
## 4. Failure and recovery

After unhealthy activation restore YAML and retry restart. An interruption between moves requires inspection before retry. Committed DB effects can survive.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [ioc-config](../../../packaging/templates/ioc-config), [IocSemanticConfigurationCheck](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocSemanticConfigurationCheck.java) | [packaging-contract-test.sh](../../../packaging/tests/packaging-contract-test.sh), [IocConfigurationContextIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/IocConfigurationContextIT.java) | B-01, C-01 |
| .2 | [ioc-config](../../../packaging/templates/ioc-config) | [packaging-contract-test.sh](../../../packaging/tests/packaging-contract-test.sh) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-02) · [Controls, tests and limits](../verification/ops-02-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Check leaves live digest unchanged. Competing apply fails while lock held. Successful apply matches staged digest. |
| B-02 | .2 | Exercise success on attempt 40 and exhaustion after 40. Expect only exhaustion to restore previous digest and return failure. |
| C-01 | All | Operations confirms protected backups, rejected file and prior configuration health on a disposable systemd host. Compare all imported inputs at check and activation. On rollback verify compatibility with state mutated before failure. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/ops-02-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.
