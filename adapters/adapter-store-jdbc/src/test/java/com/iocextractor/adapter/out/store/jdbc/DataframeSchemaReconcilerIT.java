package com.iocextractor.adapter.out.store.jdbc;

import com.iocextractor.application.tck.junit.IntegrationTest;
import com.iocextractor.common.IocExtractorException;
import com.iocextractor.platform.diagnostics.DiagnosticFactory;
import com.iocextractor.diagnostics.codes.SchemaDiagnosticCodes;
import com.iocextractor.platform.diagnostics.sink.CollectingDiagnosticSink;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
class DataframeSchemaReconcilerIT {

    @TempDir
    Path tempDir;

    private HikariDataSource dataSource;

    @AfterEach
    void close() {
        if (dataSource != null) {
            dataSource.close();
        }
    }

    @Test
    void creates_active_sources_history_receipt_and_indexed_lifecycle_schema() throws Exception {
        DataframeSchemaPlan plan = reconciler().reconcile(List.of(schema(
                "masks",
                column("id"),
                column("mask"),
                column("url_match"))));

        assertThat(plan.changes())
                .extracting(change -> change.kind())
                .containsExactly(
                        DataframeSchemaChange.Kind.CREATE_TABLE,
                        DataframeSchemaChange.Kind.CREATE_TABLE,
                        DataframeSchemaChange.Kind.CREATE_VIEW,
                        DataframeSchemaChange.Kind.CREATE_INDEX,
                        DataframeSchemaChange.Kind.CREATE_INDEX,
                        DataframeSchemaChange.Kind.CREATE_TABLE,
                        DataframeSchemaChange.Kind.CREATE_TABLE,
                        DataframeSchemaChange.Kind.CREATE_INDEX,
                        DataframeSchemaChange.Kind.CREATE_TABLE);
        assertThat(columnNames("masks"))
                .containsExactly(
                        "id", "mask", "url_match", "row_key", "_created_at", "_first_source_key",
                        "_lifecycle_id", "_first_confirmed_at_epoch_ms",
                        "_last_confirmed_at_epoch_ms", "_valid_until_epoch_ms");
        assertThat(columnNames("masks_sources"))
                .containsExactly("row_id", "source_key", "first_seen_at", "last_seen_at", "occurrences");
        assertThat(columnNames("masks_history"))
                .containsExactly(
                        "history_id", "former_row_id", "row_key", "_lifecycle_id",
                        "_first_confirmed_at_epoch_ms", "_last_confirmed_at_epoch_ms",
                        "_valid_until_epoch_ms", "closed_at_epoch_ms", "close_reason",
                        "id", "mask", "url_match");
        assertThat(columnNames("masks_history_sources"))
                .containsExactly("history_id", "source_key", "first_seen_at", "last_seen_at", "occurrences");
        assertThat(columnNames("masks_receipt_rows"))
                .containsExactly("receipt_id", "ordinal", "row_key", "source_key", "observed_at_ms",
                        "mask", "url_match");
        assertThat(viewExists("masks_last_seen")).isTrue();
        assertThat(indexExists("ux_masks_lifecycle_id")).isTrue();
        assertThat(indexExists("ix_masks_lifecycle_due")).isTrue();
        assertThat(indexExists("ix_masks_history_retention")).isTrue();
    }

    @Test
    void adds_missing_business_column_without_recreating_table() throws Exception {
        DataframeSchemaReconciler reconciler = reconciler();
        reconciler.reconcile(List.of(schema("masks", column("mask"))));
        insertMaskRow("example.com");

        DataframeSchemaPlan plan = reconciler.reconcile(List.of(schema("masks", column("mask"), column("score"))));

        assertThat(plan.changes())
                .extracting(change -> change.kind())
                .containsExactly(
                        DataframeSchemaChange.Kind.ADD_COLUMN,
                        DataframeSchemaChange.Kind.ADD_COLUMN,
                        DataframeSchemaChange.Kind.ADD_COLUMN);
        assertThat(columnNames("masks")).contains("score");
        assertThat(columnNames("masks_history")).contains("score");
        assertThat(columnNames("masks_receipt_rows")).contains("score");
        assertThat(rowCount("masks")).isOne();
    }

    @Test
    void reorder_of_business_columns_is_noop() {
        DataframeSchemaReconciler reconciler = reconciler();
        reconciler.reconcile(List.of(schema("masks", column("mask"), column("score"))));

        DataframeSchemaPlan plan = reconciler.reconcile(List.of(schema("masks", column("score"), column("mask"))));

        assertThat(plan.empty()).isTrue();
    }

    @Test
    void drop_or_rename_drift_halts_before_mutation() throws Exception {
        DataframeSchemaReconciler reconciler = reconciler();
        reconciler.reconcile(List.of(schema("masks", column("mask"), column("score"))));

        assertThatThrownBy(() -> reconciler.reconcile(List.of(schema("masks", column("mask")))))
                .isInstanceOf(IocExtractorException.class)
                .hasMessageContaining("unexpected column score");
        assertThat(columnNames("masks")).contains("score");
    }

    @Test
    void type_change_drift_halts_before_mutation() {
        DataframeSchemaReconciler reconciler = reconciler();
        reconciler.reconcile(List.of(schema("masks", column("mask", "TEXT"))));

        assertThatThrownBy(() -> reconciler.reconcile(List.of(schema("masks", column("mask", "INTEGER")))))
                .isInstanceOf(IocExtractorException.class)
                .hasMessageContaining("type TEXT -> INTEGER");
    }

    @Test
    void lifecycle_index_definition_drift_is_not_silently_accepted() throws Exception {
        DataframeSchemaReconciler reconciler = reconciler();
        reconciler.reconcile(List.of(schema("masks", column("mask"))));
        try (Connection connection = dataSource.getConnection();
             var statement = connection.createStatement()) {
            statement.execute("DROP INDEX ix_masks_lifecycle_due");
            statement.execute("CREATE INDEX ix_masks_lifecycle_due ON masks(row_key)");
        }

        assertThatThrownBy(() -> reconciler.reconcile(List.of(schema("masks", column("mask")))))
                .isInstanceOf(IocExtractorException.class)
                .hasMessageContaining("Lifecycle index definition drift");
    }

    @Test
    void reserved_prefix_columns_are_excluded_from_destructive_drift() throws Exception {
        DataframeSchemaReconciler reconciler = reconciler();
        reconciler.reconcile(List.of(schema("masks", column("mask"))));
        try (Connection connection = dataSource.getConnection();
             var statement = connection.createStatement()) {
            statement.execute("ALTER TABLE masks ADD COLUMN _legacy_note TEXT");
        }

        DataframeSchemaPlan plan = reconciler.reconcile(List.of(schema("masks", column("mask"))));

        assertThat(plan.empty()).isTrue();
    }

    @Test
    void dry_run_reports_additive_changes_without_mutating_database() throws Exception {
        DataframeSchemaPlan plan = reconciler().dryRun(List.of(schema("hashes", column("hash_sha256"))));

        assertThat(plan.empty()).isFalse();
        assertThat(tableExists("hashes")).isFalse();
        assertThat(tableExists("hashes_sources")).isFalse();
    }

    @Test
    void upgrades_typed_receipts_from_v13_including_disabled_artifacts() throws Exception {
        var migrations = legacyReceiptTables();
        var previous = migrations.subList(0, 13);
        new DataframeSchemaReconciler(dataSource).reconcile(List.of(schema("current", column("value"))));
        execute("CREATE INDEX former_lookup ON former_receipt_rows(former_column)");
        execute("CREATE TABLE receipt_insert_audit(ordinal INTEGER NOT NULL)");
        execute("""
                CREATE TRIGGER former_receipt_audit AFTER INSERT ON former_receipt_rows
                BEGIN INSERT INTO receipt_insert_audit VALUES (NEW.ordinal); END
                """);
        assertThatThrownBy(() -> execute("""
                INSERT INTO former_receipt_rows VALUES ('legacy', 1, 'key', 'source', 0, 'second')
                """)).isInstanceOf(SQLException.class);

        assertThat(new SqliteUserVersionSchemaMigrator(dataSource, migrations).migrate().appliedVersions())
                .containsExactly(14, 15);

        assertThat(columnNames("current_receipt_rows")).contains("value");
        assertThat(queryString("SELECT former_column FROM former_receipt_rows WHERE ordinal=0")).isEqualTo("kept");
        assertThat(queryString("SELECT row_selection FROM confirmation_receipt_artifact")).isEqualTo("UNIQUE_KEYS");
        assertThat(queryLong("SELECT occurrence_position FROM confirmation_receipt_field_position")).isEqualTo(37);
        execute("INSERT INTO former_receipt_rows VALUES ('legacy', 1, 'key', 'source', 0, 'second')");
        assertThat(rowCount("former_receipt_rows")).isEqualTo(2);
        assertThat(indexExists("former_lookup")).isTrue();
        assertThat(rowCount("receipt_insert_audit")).isOne();
        assertThat(queryLong("SELECT ordinal FROM receipt_insert_audit")).isOne();
        assertThatThrownBy(() -> new SqliteUserVersionSchemaMigrator(dataSource, previous).migrate())
                .hasMessageContaining("STORAGE.MIGRATION_DOWNGRADE");
        execute("DELETE FROM confirmation_receipt WHERE receipt_id='legacy'");
        assertThat(rowCount("former_receipt_rows")).isZero();
        assertThat(rowCount("confirmation_receipt_field_position")).isZero();
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"sql", "runtime", "error"})
    void rolls_back_receipt_table_rebuild_and_version_if_migration_is_interrupted(String failureType) throws Exception {
        var migrations = new java.util.ArrayList<>(legacyReceiptTables().subList(0, 14));
        var migration = migrations.removeLast();
        migrations.add(new SqliteSchemaMigration(migration.version(), migration.name(), migration.sql(), connection -> {
            migration.catalogStep().apply(connection);
            switch (failureType) {
                case "sql" -> throw new SQLException("interrupted rebuild");
                case "runtime" -> throw new IllegalStateException("interrupted rebuild");
                case "error" -> throw new AssertionError("interrupted rebuild");
                default -> throw new AssertionError(failureType);
            }
        }));

        assertThatThrownBy(() -> new SqliteUserVersionSchemaMigrator(dataSource, migrations).migrate())
                .hasMessageContaining("interrupted rebuild");
        assertThat(queryLong("PRAGMA user_version")).isEqualTo(13);
        assertThat(columnNames("confirmation_receipt_artifact")).doesNotContain("row_selection");
        assertThat(queryString("SELECT former_column FROM former_receipt_rows")).isEqualTo("kept");
        assertThatThrownBy(() -> execute("""
                INSERT INTO former_receipt_rows VALUES ('legacy', 1, 'key', 'source', 0, 'second')
                """)).isInstanceOf(SQLException.class);
    }

    @Test
    void refuses_to_publish_the_new_version_with_an_orphan_typed_receipt() throws Exception {
        var migrations = legacyReceiptTables();
        execute("PRAGMA foreign_keys=OFF");
        execute("INSERT INTO former_receipt_rows VALUES ('missing-header', 0, 'key', 'source', 0, 'old')");
        try {
            assertThatThrownBy(() -> new SqliteUserVersionSchemaMigrator(dataSource, migrations).migrate())
                    .hasMessageContaining("Invalid typed receipt foreign key");
            assertThat(queryLong("PRAGMA user_version")).isEqualTo(13);
            assertThat(rowCount("former_receipt_rows")).isEqualTo(2);
        } finally {
            execute("PRAGMA foreign_keys=ON");
        }
    }

    private List<SqliteSchemaMigration> legacyReceiptTables() throws Exception {
        dataSource = dataSource("legacy-receipts.db");
        var migrations = DataframeFormatMigrations.sqlite();
        new SqliteUserVersionSchemaMigrator(dataSource, migrations.subList(0, 13)).migrate();
        execute("""
                CREATE TABLE "former_receipt_rows" (
                    "receipt_id" TEXT NOT NULL,
                    "ordinal" INTEGER NOT NULL CHECK ("ordinal" >= 0),
                    "row_key" TEXT NOT NULL,
                    "source_key" TEXT NOT NULL,
                    "observed_at_ms" INTEGER NOT NULL,
                    "former_column" TEXT,
                    PRIMARY KEY ("receipt_id", "ordinal"),
                    UNIQUE ("receipt_id", "row_key"),
                    FOREIGN KEY ("receipt_id") REFERENCES "confirmation_receipt"("receipt_id") ON DELETE CASCADE
                )
                """);
        execute("""
                INSERT INTO confirmation_receipt(receipt_id, source_key, processing_policy_fingerprint,
                        state, expected_artifacts, row_count, completed_at_ms, purge_after_ms)
                VALUES ('legacy', 'source', 'policy', 'COMPLETE', 1, 1, 10, 20)
                """);
        execute("INSERT INTO confirmation_receipt_artifact VALUES ('legacy', 'former', 1, 10)");
        execute("INSERT INTO former_receipt_rows VALUES ('legacy', 0, 'key', 'source', 0, 'kept')");
        execute("INSERT INTO confirmation_receipt_field_position VALUES ('legacy', 'former', 0, 'former_column', 37)");
        return migrations;
    }

    @Test
    void format_migration_sets_dataframe_user_version() throws Exception {
        dataSource = dataSource("format.db");

        SchemaMigrationResult result = new SqliteUserVersionSchemaMigrator(
                dataSource,
                DataframeFormatMigrations.sqlite()).migrate();

        assertThat(result.currentVersion()).isEqualTo(15);
        assertThat(tableExists("dataframe_schema_format")).isTrue();
        assertThat(tableExists("artifact_identity")).isTrue();
        assertThat(tableExists("artifact_revision")).isTrue();
        assertThat(tableExists("canonical_lifecycle_control")).isTrue();
        assertThat(tableExists("lifecycle_id_allocator")).isTrue();
        assertThat(tableExists("artifact_id_allocator")).isTrue();
        assertThat(tableExists("artifact_projection_state")).isTrue();
        assertThat(tableExists("confirmation_receipt")).isTrue();
        assertThat(tableExists("confirmation_receipt_artifact")).isTrue();
        assertThat(tableExists("export_slot_assignment")).isTrue();
        assertThat(tableExists("export_slot_free_range")).isTrue();
        assertThat(tableExists("export_slot_free")).isFalse();
        assertThat(tableExists("export_slot_state")).isTrue();
        assertThat(tableExists("lifecycle_reconcile_state")).isTrue();
        assertThat(tableExists("canonical_match_definition")).isTrue();
        assertThat(tableExists("canonical_match_alias")).isTrue();
        assertThat(indexExists("ix_canonical_match_alias_lookup")).isTrue();
        assertThat(indexExists("ix_export_slot_assignment_slot")).isTrue();
        assertThat(tableExists("import_commit")).isTrue();
        assertThat(tableExists("import_commit_artifact")).isTrue();
        assertThat(tableExists("import_row_rejection")).isTrue();
        assertThat(tableExists("import_slot_resolution")).isTrue();
        assertThat(tableExists("observation_order_control")).isTrue();
        assertThat(tableExists("registered_observation")).isTrue();
        assertThat(tableExists("canonical_lifecycle_field_origin")).isTrue();
        assertThat(tableExists("canonical_compat_field_origin")).isTrue();
        assertThat(tableExists("confirmation_receipt_field_position")).isTrue();
        assertThat(tableExists("canonical_lifecycle_field_origin_history")).isTrue();
        try (Connection connection = dataSource.getConnection();
             var statement = connection.createStatement();
             var resultSet = statement.executeQuery("SELECT value FROM dataframe_schema_format WHERE name = 'format'")) {
            assertThat(resultSet.next()).isTrue();
            assertThat(resultSet.getString(1)).isEqualTo("dataframe-v1");
        }
    }

    @Test
    void format_migration_upgrades_v2_database_without_recreating_existing_tables() throws Exception {
        dataSource = dataSource("format-v2.db");
        List<SqliteSchemaMigration> migrations = DataframeFormatMigrations.sqlite();
        new SqliteUserVersionSchemaMigrator(dataSource, migrations.subList(0, 2)).migrate();
        try (Connection connection = dataSource.getConnection();
             var statement = connection.createStatement()) {
            statement.execute("INSERT INTO artifact_identity(artifact, identity_hash, epoch, applied_at) "
                    + "VALUES ('masks', 'hash', 1, '2026-06-28T00:00:00Z')");
        }

        SchemaMigrationResult result = new SqliteUserVersionSchemaMigrator(dataSource, migrations).migrate();

        assertThat(result.previousVersion()).isEqualTo(2);
        assertThat(result.currentVersion()).isEqualTo(15);
        assertThat(result.appliedVersions()).containsExactly(3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15);
        assertThat(tableExists("artifact_revision")).isTrue();
        assertThat(tableExists("canonical_lifecycle_control")).isTrue();
        try (Connection connection = dataSource.getConnection();
             var statement = connection.createStatement();
             var resultSet = statement.executeQuery("SELECT epoch FROM artifact_identity WHERE artifact = 'masks'")) {
            assertThat(resultSet.next()).isTrue();
            assertThat(resultSet.getInt(1)).isOne();
        }
    }

    @Test
    void format_migration_upgrades_v4_database_with_empty_export_slot_registry() throws Exception {
        dataSource = dataSource("format-v4.db");
        List<SqliteSchemaMigration> migrations = DataframeFormatMigrations.sqlite();
        new SqliteUserVersionSchemaMigrator(dataSource, migrations.subList(0, 4)).migrate();

        SchemaMigrationResult result = new SqliteUserVersionSchemaMigrator(dataSource, migrations).migrate();

        assertThat(result.previousVersion()).isEqualTo(4);
        assertThat(result.currentVersion()).isEqualTo(15);
        assertThat(result.appliedVersions()).containsExactly(5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15);
        assertThat(tableExists("export_slot_assignment")).isTrue();
        assertThat(tableExists("export_slot_free_range")).isTrue();
        assertThat(tableExists("export_slot_free")).isFalse();
        assertThat(tableExists("export_slot_state")).isTrue();
        assertThat(rowCount("export_slot_state")).isZero();
        assertThat(queryString("""
                SELECT state FROM lifecycle_reconcile_state WHERE singleton_id = 1
                """)).isEqualTo("NEVER_RUN");
    }

    @Test
    void format_migration_upgrades_v5_with_latest_legacy_cycle_checkpoint() throws Exception {
        dataSource = dataSource("format-v5.db");
        List<SqliteSchemaMigration> migrations = DataframeFormatMigrations.sqlite();
        new SqliteUserVersionSchemaMigrator(dataSource, migrations.subList(0, 5)).migrate();
        execute("""
                INSERT INTO lifecycle_reconcile_cycle(
                    cycle_as_of_ms, state, started_at_ms, completed_at_ms,
                    expired_count, affected_artifact_count)
                VALUES (100, 'COMPLETED', 100, 110, 2, 1),
                       (200, 'COMPLETED', 200, 210, 7, 3)
                """);

        SchemaMigrationResult result = new SqliteUserVersionSchemaMigrator(dataSource, migrations).migrate();

        assertThat(result.previousVersion()).isEqualTo(5);
        assertThat(result.currentVersion()).isEqualTo(15);
        assertThat(result.appliedVersions()).containsExactly(6, 7, 8, 9, 10, 11, 12, 13, 14, 15);
        assertThat(queryString("""
                SELECT state FROM lifecycle_reconcile_state WHERE singleton_id = 1
                """)).isEqualTo("COMPLETED");
        assertThat(queryLong("""
                SELECT cycle_sequence FROM lifecycle_reconcile_state WHERE singleton_id = 1
                """)).isEqualTo(2);
        assertThat(queryLong("""
                SELECT expired_count FROM lifecycle_reconcile_state WHERE singleton_id = 1
                """)).isEqualTo(7);
        assertThat(rowCount("lifecycle_reconcile_cycle")).isEqualTo(2);
    }

    @Test
    void format_migration_coalesces_legacy_free_slots_without_changing_assignments_or_state() throws Exception {
        dataSource = dataSource("format-v7-slots.db");
        List<SqliteSchemaMigration> migrations = DataframeFormatMigrations.sqlite();
        new SqliteUserVersionSchemaMigrator(dataSource, migrations.subList(0, 7)).migrate();
        execute("""
                INSERT INTO export_slot_assignment(
                    profile, artifact, lifecycle_id, slot, assigned_at_ms)
                VALUES ('reputation', 'masks', 101, 3, 10),
                       ('reputation', 'masks', 102, 10, 20)
                """);
        execute("""
                INSERT INTO export_slot_state(
                    profile, artifact, policy_version, next_slot,
                    source_generation, updated_at_ms)
                VALUES ('reputation', 'masks', 'stable-sparse-reusable-v1', 11, 7, 30)
                """);
        execute("""
                INSERT INTO export_slot_free(profile, artifact, slot, released_at_ms)
                VALUES ('reputation', 'masks', 1, 11),
                       ('reputation', 'masks', 2, 12),
                       ('reputation', 'masks', 4, 13),
                       ('reputation', 'masks', 5, 14),
                       ('reputation', 'masks', 7, 15)
                """);

        SchemaMigrationResult result = new SqliteUserVersionSchemaMigrator(dataSource, migrations).migrate();

        assertThat(result.previousVersion()).isEqualTo(7);
        assertThat(result.currentVersion()).isEqualTo(15);
        assertThat(result.appliedVersions()).containsExactly(8, 9, 10, 11, 12, 13, 14, 15);
        assertThat(tableExists("export_slot_free")).isFalse();
        assertThat(queryString("""
                SELECT group_concat(range_start || '-' || range_end, ',')
                FROM (
                    SELECT range_start, range_end
                    FROM export_slot_free_range
                    WHERE profile = 'reputation' AND artifact = 'masks'
                    ORDER BY range_start)
                """)).isEqualTo("1-2,4-5,7-7");
        assertThat(queryString("""
                SELECT group_concat(lifecycle_id || ':' || slot, ',')
                FROM (
                    SELECT lifecycle_id, slot
                    FROM export_slot_assignment
                    ORDER BY lifecycle_id)
                """)).isEqualTo("101:3,102:10");
        assertThat(queryString("""
                SELECT next_slot || ':' || source_generation
                FROM export_slot_state
                WHERE profile = 'reputation' AND artifact = 'masks'
                """)).isEqualTo("11:7");
    }

    @Test
    void emits_schema_added_diagnostic_when_column_added() {
        CollectingDiagnosticSink sink = new CollectingDiagnosticSink();
        DataframeSchemaReconciler reconciler = diagnosticReconciler(sink);
        reconciler.reconcile(List.of(schema("masks", column("mask"))));

        reconciler.reconcile(List.of(schema("masks", column("mask"), column("score"))));

        assertThat(sink.diagnostics())
                .extracting(diagnostic -> diagnostic.code().id())
                .contains(SchemaDiagnosticCodes.SCHEMA_ADDED.id());
    }

    @Test
    void emits_destructive_change_diagnostic_before_refusing_drift() {
        CollectingDiagnosticSink sink = new CollectingDiagnosticSink();
        DataframeSchemaReconciler reconciler = diagnosticReconciler(sink);
        reconciler.reconcile(List.of(schema("masks", column("mask"), column("score"))));

        assertThatThrownBy(() -> reconciler.reconcile(List.of(schema("masks", column("mask")))))
                .isInstanceOf(IocExtractorException.class);
        assertThat(sink.diagnostics())
                .extracting(diagnostic -> diagnostic.code().id())
                .contains(SchemaDiagnosticCodes.SCHEMA_DESTRUCTIVE_CHANGE.id());
    }

    private DataframeSchemaReconciler reconciler() {
        dataSource = dataSource("schema-" + System.nanoTime() + ".db");
        return new DataframeSchemaReconciler(dataSource);
    }

    private DataframeSchemaReconciler diagnosticReconciler(CollectingDiagnosticSink sink) {
        dataSource = dataSource("schema-" + System.nanoTime() + ".db");
        return new DataframeSchemaReconciler(
                dataSource, sink, new DiagnosticFactory(Clock.systemUTC()), "dataframe");
    }

    private DataframeArtifactSchema schema(String artifactName, DataframeColumn... columns) {
        return new DataframeArtifactSchema(artifactName, List.of(columns));
    }

    private DataframeColumn column(String name) {
        return column(name, "TEXT");
    }

    private DataframeColumn column(String name, String type) {
        return new DataframeColumn(name, type);
    }

    private HikariDataSource dataSource(String fileName) {
        Path db = tempDir.resolve(fileName);
        return new SqliteDataSourceFactory(new SqlitePragmaPolicy()).create(
                new SqliteDataSourceSettings("dataframe", "jdbc:sqlite:" + db, "low-memory", 1, 1));
    }

    private List<String> columnNames(String table) throws Exception {
        try (Connection connection = dataSource.getConnection();
             var statement = connection.createStatement();
             var resultSet = statement.executeQuery("PRAGMA table_info(\"" + table + "\")")) {
            var columns = new java.util.ArrayList<String>();
            while (resultSet.next()) {
                columns.add(resultSet.getString("name"));
            }
            return columns;
        }
    }

    private void insertMaskRow(String mask) throws Exception {
        try (Connection connection = dataSource.getConnection();
             var statement = connection.prepareStatement("""
                     INSERT INTO masks(mask, row_key, _created_at)
                     VALUES (?, ?, ?)
                     """)) {
            statement.setString(1, mask);
            statement.setString(2, "row:" + mask);
            statement.setString(3, "2026-06-24T00:00:00Z");
            statement.executeUpdate();
        }
    }

    private void execute(String sql) throws Exception {
        try (Connection connection = dataSource.getConnection();
             var statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private String queryString(String sql) throws Exception {
        try (Connection connection = dataSource.getConnection();
             var statement = connection.createStatement();
             var resultSet = statement.executeQuery(sql)) {
            assertThat(resultSet.next()).isTrue();
            return resultSet.getString(1);
        }
    }

    private long queryLong(String sql) throws Exception {
        try (Connection connection = dataSource.getConnection();
             var statement = connection.createStatement();
             var resultSet = statement.executeQuery(sql)) {
            assertThat(resultSet.next()).isTrue();
            return resultSet.getLong(1);
        }
    }

    private int rowCount(String table) throws Exception {
        try (Connection connection = dataSource.getConnection();
             var statement = connection.createStatement();
             var resultSet = statement.executeQuery("SELECT COUNT(*) FROM \"" + table + "\"")) {
            assertThat(resultSet.next()).isTrue();
            return resultSet.getInt(1);
        }
    }

    private boolean tableExists(String name) throws SQLException {
        return objectExists("table", name);
    }

    private boolean viewExists(String name) throws SQLException {
        return objectExists("view", name);
    }

    private boolean indexExists(String name) throws SQLException {
        return objectExists("index", name);
    }

    private boolean objectExists(String type, String name) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             var statement = connection.prepareStatement("""
                     SELECT 1
                     FROM sqlite_master
                     WHERE type = ? AND name = ?
                     """)) {
            statement.setString(1, type);
            statement.setString(2, name);
            try (var resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }
}
