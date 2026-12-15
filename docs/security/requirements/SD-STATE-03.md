# SD-STATE-03 · Database upgrade and restore

[Русская версия](../ru/requirements/SD-STATE-03.md) · [Review](../verification/state-03-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-03)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-14 · SI-2 · `440b1d51` |
| Owner for all clauses | Storage and operations |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#state-03) · [RISK-REGISTER](../RISK-REGISTER.md#state-03) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B5 B6 · Operator selects local DB paths → startup opens SQLite → migration and artifact reconciliation → runtime writers. Assume exclusive upgrade access.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-STATE-03.1 | REC · MUST · Critical | RISK-STATE-31 | Migration rejects newer schemas and rolls back a failed transactional step without advancing its version. |
| SD-STATE-03.2 | TRUST · MUST · High | RISK-STATE-32 | Operations protects both DBs, sidecars and copies and withholds intake until restore consistency is demonstrated. |
| SD-STATE-03.3 | DATA · MUST · High | RISK-STATE-33 | Classify both DBs, WAL and sidecars, snapshots, workspaces, quarantine, reports, exports and backups. Record permitted readers and writers, retention, integrity reference and media protection decision per location. |

<a id="owners"></a>
## 3. Responsibilities and options

Operations to require a verified consistent restore set for O7 rollback. Binary-only rollback is cheaper where both formats remain compatible and P2 agrees.

The data owner classifies fields and sets retention. Operations maps actual paths to permissions and media controls. Storage checks logical consistency independently of file access. Encryption adds key recovery obligations.

<a id="failure"></a>
## 4. Failure and recovery

A failed step stops startup. Inspect already committed steps in both files before retry. Fence concurrent services.

Runtime → temporary or durable copy → restore or disposal. Assume trusted host administration. Isolate suspect copies, retain required evidence and block restore until independently reconciled.

Before restart compare retained publication pairs, target bindings and pending files against the same recovery point. A successful per-file SQLite check cannot release intake.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [SqliteUserVersionSchemaMigrator](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/SqliteUserVersionSchemaMigrator.java), [ServiceSchemaMigrations](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/ServiceSchemaMigrations.java), [DataframeFormatMigrations](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/DataframeFormatMigrations.java), [DataframeSchemaReconciler](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/DataframeSchemaReconciler.java) | [SqliteUserVersionSchemaMigratorIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/SqliteUserVersionSchemaMigratorIT.java), [DataframeSchemaReconcilerIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/DataframeSchemaReconcilerIT.java) | B-01, C-01 |
| .2 | [deployment.md](../../../docs/guides/deployment.md), [application.yml](../../../packaging/templates/application.yml) | [G04](../verification/state-03-review.md#g04) · Local subset only. Target evidence needed. | B-02, C-01 |
| .3 | [G07](../verification/state-03-review.md#g07) · Proposed control | SQLite migration checks cannot establish file permissions, media confidentiality or backup authenticity. | B-03, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-03) · [Controls, tests and limits](../verification/state-03-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Run previous, current and future fixtures and interrupt one step. Inspect versions, schema and rows after reopening. Stop a child process before the final version update for each role. Require the previous committed step to survive and only the interrupted step to run again. |
| B-02 | .2 | Restore a matched set then a mismatched set offline. Require matching registration and receipt counts and identities for admission. Also withhold readiness for a consistent but stale set, missing referenced snapshot or pinned slice, foreign origin and mixed instants. Reconcile active rows, lineage, holds and next pending action. Identify the independent reference point and record who blocks intake before restart. Distinguish offline checks from runtime enforcement. Include committed work still in WAL and compare the queue and effective destination before resuming the exact outstanding action. |
| B-03 | .3 | Track files through creation, failure, rotation, expiry and restore. Verify access by role and detect substitution against an independently protected inventory. Cleanup must retain pinned data. Include a same-length change to a held file with the marker intact. |
| C-01 | All | Operations verifies denied unrelated-account access and successful recovery on an isolated local volume with SQLite locking. Justify encryption or equivalent isolation against media loss. Where keys are required, test recovery separately from the backup and refusal without keys. Use the [complete backup set](../../guides/daemon-operations.md#backup-and-recovery). Record approved RPO and RTO in seconds before the exercise. Require data loss interval and time to reconciled readiness respectively at or below these limits. Test equality and excess. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/state-03-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-13 · Proposed .3 and B-03. Extend C-01. Approval pending.

2026-12-14 · [Interrupted final steps and pending publication](../verification/state-03-review.md#restore-set).
