# SD-STATE-03 · Database upgrade and restore

[Русская версия](../ru/verification/state-03-review.md) · [SD-STATE-03](../requirements/SD-STATE-03.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-03)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Storage and operations

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#state-03) · [THREAT-REGISTER](../THREAT-REGISTER.md#state-03) · [RISK-REGISTER](../RISK-REGISTER.md#state-03)

4–6 · [Design options](../requirements/SD-STATE-03.md#owners) · [Recovery](../requirements/SD-STATE-03.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

migrate reads user_version and applies missing versions in order. Targets are service 19 and dataframe 15. Template places both databases and WAL sidecars in var/db. The production installer delegates backup to operations.

[SqliteUserVersionSchemaMigrator](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/SqliteUserVersionSchemaMigrator.java), [ServiceSchemaMigrations](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/ServiceSchemaMigrations.java), [DataframeFormatMigrations](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/DataframeFormatMigrations.java), [DataframeSchemaReconciler](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/DataframeSchemaReconciler.java), [deployment.md](../../../docs/guides/deployment.md), [application.yml](../../../packaging/templates/application.yml)

Tests cover downgrade refusal, rollback preserving version and destructive schema drift. Operations owes a paired restore rehearsal.

[SqliteUserVersionSchemaMigratorIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/SqliteUserVersionSchemaMigratorIT.java), [DataframeSchemaReconcilerIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/DataframeSchemaReconcilerIT.java)

**FIND-STATE-31** · Medium · Storage and operations · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#state-03) · [Return criteria](../requirements/SD-STATE-03.md#acceptance)

**FIND-STATE-33** · Medium · Storage and operations · SQLite migration checks cannot establish file permissions, media confidentiality or backup authenticity. [G07](coverage-review.md#g07) · [B-03, C-01](../requirements/SD-STATE-03.md#acceptance)

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
