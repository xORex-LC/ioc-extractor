# SD-STATE-03 · Database upgrade and restore

[Русская версия](../ru/verification/state-03-review.md) · [SD-STATE-03](../requirements/SD-STATE-03.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-03)

1 · Retrospective review of existing controls · SI-2 · 2026-12-14 · `440b1d51` · Storage and operations

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#state-03) · [THREAT-REGISTER](../THREAT-REGISTER.md#state-03) · [RISK-REGISTER](../RISK-REGISTER.md#state-03)

4–6 · [Design options](../requirements/SD-STATE-03.md#owners) · [Recovery](../requirements/SD-STATE-03.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

migrate reads user_version and applies missing versions in order. Targets are service 19 and dataframe 15. Template places both databases and WAL sidecars in var/db. The production installer delegates backup to operations.

[SqliteUserVersionSchemaMigrator](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/SqliteUserVersionSchemaMigrator.java), [ServiceSchemaMigrations](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/ServiceSchemaMigrations.java), [DataframeFormatMigrations](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/DataframeFormatMigrations.java), [DataframeSchemaReconciler](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/DataframeSchemaReconciler.java), [deployment.md](../../../docs/guides/deployment.md), [application.yml](../../../packaging/templates/application.yml)

Tests cover downgrade refusal, rollback preserving version and destructive schema drift. Operations still owes a complete restore on the target profile.

[SqliteUserVersionSchemaMigratorIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/SqliteUserVersionSchemaMigratorIT.java), [DataframeSchemaReconcilerIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/DataframeSchemaReconcilerIT.java)

**FIND-STATE-31** · Medium · Storage and operations · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#state-03) · [Return criteria](../requirements/SD-STATE-03.md#acceptance)

**FIND-STATE-33** · Medium · Storage and operations · SQLite migration checks cannot establish file permissions, media confidentiality or backup authenticity. [G07](coverage-review.md#g07) · [B-03, C-01](../requirements/SD-STATE-03.md#acceptance)

<a id="g04"></a>
### G04 · Restoring an interrupted delivery

2026-12-13 · `440b1d51` · SI-2 · Isolated local exercise with the [G03](csv-02-review.md#g03) `reject` and `accept-valid` profile. We stopped the JVM at `STAGED` before any canonical receipt or mask existed. We copied the entire test root with both databases (service 19, dataframe 15), sidecars present, claimed input, snapshot and sealed workspace. Before restarting we compared the copy with the stopped original, checked namespace, occurrence, admission order and file hashes. A new JVM used the same classes, settings and paths.

Recovery reached `TERMINAL` with `COMPLETED_WITH_ERRORS`. The single receipt matched delivery, sequence, source, contract version and fingerprint, snapshot and stage. Registration was final. Each of the two accepted masks had one source occurrence and a 12-hour validity interval. Five rows were rejected. We then requested projection and export and checked both against SQLite. This covers one pre-commit restart. [G01](state-02-review.md#g01) distinguishes a delayed acknowledgement after commit.

**Counterexamples.** One matched set and all five unsuitable copies passed `quick_check`, `integrity_check` and `foreign_key_check` on each database. A separate offline comparison distinguished the following cases. We did not start the service on these copies.

| Copy | Reason to withhold admission |
| --- | --- |
| Earlier coherent pair | `STAGED` is valid for the chosen interruption but stale when the expected point is terminal. |
| Foreign dataframe with the same delivery ID | The registration namespace differs. |
| Terminal service DB with an earlier dataframe from the same namespace | Final registration and receipt are missing from the dataframe. |
| Pending delivery without its snapshot | The required input is unavailable. |
| Missing export directory | The recorded slice lacks its expected manifest. This fixture had no live publication hold. |

[Local activation](../../../packaging/deploy-local-root.sh) archives stopped databases under the installation prefix. Reverting that archive cannot undo moved inputs, published files or remote effects. The installer and configuration rollback have different scopes. Packaging and local activation fixtures passed with simulated service management. [Removal](ops-07-review.md#evidence) remains blocked for automated purge under FIND-OPS-71.

**Recommendation.** Before intake, operations should compare the [complete set](../../../docs/guides/daemon-operations.md#backup-and-recovery) with an independently protected inventory and expected recovery point. Keep mismatches isolated. The exercise proves neither automatic refusal nor target readiness. Still open are installed binaries and external paths, document journals, held slices, live WAL recovery, permissions, keys, independent backup survival and measured RPO/RTO. No live rollback or deletion was attempted.

<a id="g07"></a>
### G07 · Copies and access

2026-12-14 · `440b1d51` · SI-2. In separate local runs the [G07 JDBC fixture](state-01-review.md#g07) opened both databases, WAL and SHM with mode `0644` under umask `0022` and `0640` under `0027`. A private `0700` ancestor enclosed both runs. The [unit template](../../../packaging/templates/ioc-extractor.service) sets `0027`. These observations do not establish another account's access or the CLI environment.

| Location | Local evidence | Proposed access and verification |
| --- | --- | --- |
| Service and dataframe DBs, WAL, SHM, document journals | New local files under the two masks above. File and JDBC journals exercised in [G08](ops-05-review.md#g08). | Service writers and coordinated recovery only. Include sidecars, paths outside the prefix and recovery point in the protected [G04 inventory](#g04). |
| Import snapshots, stage, terminal source and report | Under `0027`, two snapshots, terminal originals and reports were `0400`, sealed staging DBs `0640`. Both source and stage hashes matched their ledger and receipt. | Restrict raw and rejected fields to service and approved incident roles. Include quarantine and failed cleanup. Verify retention and holds under [P5](state-05-review.md#evidence) before removal. |
| Projection, export and backups | Mutable masks file `0600`. This run did not exercise backup rotation or immutable export. | Separate projection readers, authorized export recipients and restore operators. Preserve held slices. Compare backup and manifest with independently protected references. |
| ECS log and rolled archive | Both `0640` in the [rotation exercise](ops-05-review.md#g08). | Separate log readers from writers and audit custodians. Verify journal access, expiry and independent loss detection. |

The file modes describe new fixtures. Verify inherited permissions, ACLs, ownership after rotation and restore, access denial by role, retention and media protection with key recovery on the installed profile. The matching local hashes share a trust boundary.

<a id="interruption"></a>
### B-01 · Restart during the last migration step

2026-12-14 · `440b1d51` · [SqliteUserVersionSchemaMigrator](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/SqliteUserVersionSchemaMigrator.java#L85) applies one transaction per version. A temporary hook stopped a child JVM after the final step's SQL and a test insert, before updating `user_version` and committing. Reopening the file independently gave these results.

| Database | Starting version | After interruption | After retry | Future version refused |
| --- | --- | --- | --- | --- |
| Service | 17 | 18, no parser attempt columns | 19 | 20 |
| Dataframe | 13 | 14, no time checkpoint table | 15 | 16 |

The prior test row survived and the uncommitted row was absent. Only the interrupted step ran on retry. Another migration applied nothing. The preceding migration plan refused the upgraded file. The current plan refused a synthetic higher version without changing schema or the retained test row. Integrity and foreign key checks passed. This covers the actual SQL on sparse local fixtures. It does not establish a transaction across both files, complete historical data conversion or power-loss durability.

<a id="restore-set"></a>
### B-02 and B-03 · What the next worker will do

After a synthetic terminal import, an isolated publisher registered two slices and completed one against a file double. The child JVM stopped without normal connection close. The stopped inventory contained a nonempty service WAL, both databases, import files, slice trees and a separate target descriptor. A local comparison used the original hashes recorded before copying.

| Copy | Offline result |
| --- | --- |
| Matched set | The next JVM sent only the pending slice. A further pass attempted nothing. |
| Service database without WAL and SHM | Both publication records disappeared. The terminal import and its receipt still agreed. |
| Missing held slice | Pending pair remained without its files. |
| Changed destination | The target descriptor differed from the saved path despite intact slices. |
| Changed CSV of equal length | Marker and manifest still agreed. The payload digest differed. |

Both databases in all five sets passed `quick_check`, `integrity_check` and `foreign_key_check`. The namespace, registration, admission order, receipt, snapshot and stage also matched. Only the complete copy was admitted to the publication probe. The offline comparison is a proposed operator control. It does not run at daemon startup. The local inventory shared the fixture's trust boundary.

[SQLite WAL](https://www.sqlite.org/wal.html) can contain committed changes. Before intake, operations should compare the stopped set against a separately protected recovery point, including [destination bindings](out-03-review.md#binding), pending actions and held bytes. Preserve the suspect copy on disagreement. FIND-STATE-31 and FIND-STATE-33 remain open for target access, media protection and measured recovery against approved RPO and RTO.

**Shared P3 and O2 evidence** · Offline Maven selection on JDK 21.0.11, 31 classes, 150 Surefire and 129 Failsafe tests passed without skips. The packaging contract passed. Temporary probes are additional. No full reactor or deployment qualification.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
