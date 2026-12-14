# SD-OUT-01 · Mutable CSV projection

[Русская версия](../ru/verification/out-01-review.md) · [SD-OUT-01](../requirements/SD-OUT-01.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#out-01)

1 · Retrospective review of existing controls · SI-2 · 2026-12-14 · `440b1d51` · CSV adapter and storage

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

<a id="generation"></a>
### B-01 · One file and three generations

2026-12-14 · `440b1d51` · One owner, one artifact, SQLite, fixed clock and local ext4. [GenerationOwnedArtifactProjection](../../../core/ioc-application/src/main/java/com/iocextractor/application/artifact/lifecycle/GenerationOwnedArtifactProjection.java#L65) holds the artifact lock across installation and acknowledgement. [CsvArtifactProjection](../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/out/sink/csv/CsvArtifactProjection.java#L182) creates the temporary file beside the destination. [JdbcArtifactProjectionWorkStore](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcArtifactProjectionWorkStore.java#L60) takes the installed generation.

| Observation | Required | Installed rows | Acknowledged |
| --- | --- | --- | --- |
| First complete projection | 1 | 1 | 1 |
| A third confirmation arrived during the second snapshot. An injected exception interrupted acknowledgement after rename | 3 | 2 | 1 |
| Fresh JVM before reconciliation | 3 | 2 | 1 |
| Reconciliation without further confirmation | 3 | 3 | 3 |

Each confirmation added one distinct row here. The independent check compared exact records and bytes at each boundary. Row count alone cannot identify a generation. During a separate 128 replacements of a 256-row file, a concurrent reader saw 1234 complete copies of either version. The installed file had owner read and write permissions. C-01 still needs target grants, mount behavior and actual reader access. No cross-process writers, multi-file atomicity or power-loss durability were tested.

<a id="dialect"></a>
### B-02 · Reader contract

An unquoted write with an incompatible source field failed before replacement. The previous bytes and acknowledgement at 3 survived, generation 4 remained pending and no temporary file remained. The quoted retry converged. The final six rows matched SQLite in an independent byte comparison with UTF-8, semicolons and CRLF, including Cyrillic, embedded quotes, a line break and formula-like text.

[CsvRecordFormat](../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/out/sink/csv/CsvRecordFormat.java#L48) distinguishes literal `"NULL"` from missing `NULL` on the wire. A generic Python CSV reader returned the same string for both. Require a reader that retains this distinction where it matters. Quoting also leaves formula-like content intact. Keep this profile for machine use and review [spreadsheet interpretation](https://owasp.org/www-community/attacks/CSV_Injection) separately. No spreadsheet executed the fixture.

**Shared scope for E1 and E3** · JDK 21.0.11, offline Maven selection, 39 classes, 195 Surefire and 146 Failsafe tests passed without skips. Temporary probes used synthetic files and isolated databases. No full reactor or deployment qualification.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
