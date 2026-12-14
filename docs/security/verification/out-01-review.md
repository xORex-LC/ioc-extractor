# SD-OUT-01 · Mutable CSV projection

[Русская версия](../ru/verification/out-01-review.md) · [SD-OUT-01](../requirements/SD-OUT-01.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#out-01)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · CSV adapter and storage

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#out-01) · [THREAT-REGISTER](../THREAT-REGISTER.md#out-01) · [RISK-REGISTER](../RISK-REGISTER.md#out-01)

4–6 · [Design options](../requirements/SD-OUT-01.md#owners) · [Recovery](../requirements/SD-OUT-01.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

projectOwned serializes per artifact in-process. Installer returns actual snapshot generation after replacement. Positive generations require durable acknowledgment. Template uses quoted UTF-8 fields and CRLF.

[GenerationOwnedArtifactProjection](../../../core/ioc-application/src/main/java/com/iocextractor/application/artifact/lifecycle/GenerationOwnedArtifactProjection.java), [CsvArtifactProjection](../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/out/sink/csv/CsvArtifactProjection.java), [JdbcArtifactProjectionWorkStore](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcArtifactProjectionWorkStore.java), [LifecycleProjectionScheduler](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/LifecycleProjectionScheduler.java), [application.yml](../../../packaging/templates/application.yml)

Tests cover rename and acknowledgment loss, expiry-only empty CSV and encoding loss. Output owner to verify actual consumers.

[MutableProjectionOwnershipIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/MutableProjectionOwnershipIT.java), [CsvArtifactProjectionIT](../../../adapters/adapter-csv/src/test/java/com/iocextractor/adapter/out/sink/csv/CsvArtifactProjectionIT.java), [GenerationOwnedArtifactProjectionTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/artifact/lifecycle/GenerationOwnedArtifactProjectionTest.java)

**FIND-OUT-11** · Medium · CSV adapter and storage · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#out-01) · [Return criteria](../requirements/SD-OUT-01.md#acceptance)

[G03](csv-02-review.md#g03) checked two local projections against canonical fields. Machine parsing preserves permitted values. Reader access and spreadsheet interpretation remain open.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
