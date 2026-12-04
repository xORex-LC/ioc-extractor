package com.iocextractor.adapter.out.store.jdbc;

import com.iocextractor.application.tck.junit.IntegrationTest;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
@Timeout(30)
class JdbcStorageHealthProbeIT {

    @TempDir
    Path tempDir;

    @Test
    void reports_healthy_service_database_after_migration() {
        Path db = tempDir.resolve("healthy.db");
        try (HikariDataSource dataSource = new SqliteDataSourceFactory(new SqlitePragmaPolicy()).create(
                new SqliteDataSourceSettings("service", "jdbc:sqlite:" + db, "low-memory", 1, 1))) {
            new SqliteUserVersionSchemaMigrator(dataSource, ServiceSchemaMigrations.sqlite()).migrate();

            JdbcStorageHealth health = new JdbcStorageHealthProbe(dataSource, "service").probe();

            assertThat(health.healthy()).isTrue();
            assertThat(health.dbRole()).isEqualTo("service");
            assertThat(health.userVersion()).isEqualTo(currentServiceSchemaVersion());
            assertThat(health.foreignKeys()).isTrue();
            assertThat(health.journalMode()).isEqualToIgnoringCase("wal");
            assertThat(health.error()).isNull();
        }
    }

    @Test
    void reports_down_when_sqlite_policy_is_not_applied() {
        Path db = tempDir.resolve("unmanaged.db");
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:sqlite:" + db);
        config.setMaximumPoolSize(1);
        config.setMinimumIdle(0);
        try (HikariDataSource dataSource = new HikariDataSource(config)) {
            JdbcStorageHealth health = new JdbcStorageHealthProbe(dataSource, "service").probe();

            assertThat(health.healthy()).isFalse();
            assertThat(health.foreignKeys()).isFalse();
            assertThat(health.journalMode()).isNotEqualToIgnoringCase("wal");
        }
    }

    @Test
    void availabilityDoesNotAttestTableIntegrity() throws Exception {
        Path db = tempDir.resolve("separate-integrity.db");
        try (HikariDataSource dataSource = new SqliteDataSourceFactory(new SqlitePragmaPolicy()).create(
                new SqliteDataSourceSettings("service", "jdbc:sqlite:" + db, "low-memory", 1, 1))) {
            new SqliteUserVersionSchemaMigrator(dataSource, ServiceSchemaMigrations.sqlite()).migrate();
            try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
                statement.execute("CREATE TABLE integrity_fixture (value INTEGER CHECK (value > 0))");
                statement.execute("PRAGMA ignore_check_constraints = ON");
                try {
                    statement.execute("INSERT INTO integrity_fixture VALUES (0)");
                } finally {
                    statement.execute("PRAGMA ignore_check_constraints = OFF");
                }
                try (var result = statement.executeQuery("PRAGMA quick_check")) {
                    assertThat(result.next()).isTrue();
                    assertThat(result.getString(1)).contains("CHECK constraint failed");
                }
            }

            JdbcStorageHealth health = new JdbcStorageHealthProbe(dataSource, "service").probe();

            assertThat(health.healthy()).as("availability does not run the failing integrity scan").isTrue();
            assertThat(health.error()).isNull();
        }
    }

    @Test
    void reportsDownWhenTheConnectionCannotBeOpened() {
        HikariDataSource dataSource = new SqliteDataSourceFactory(new SqlitePragmaPolicy()).create(
                new SqliteDataSourceSettings("service", "jdbc:sqlite:" + tempDir.resolve("closed.db"),
                        "low-memory", 1, 1));
        dataSource.close();

        JdbcStorageHealth health = new JdbcStorageHealthProbe(dataSource, "service").probe();

        assertThat(health.healthy()).isFalse();
        assertThat(health.error()).containsIgnoringCase("closed");
    }

    private int currentServiceSchemaVersion() {
        return ServiceSchemaMigrations.sqlite().stream()
                .mapToInt(migration -> migration.version())
                .max()
                .orElseThrow();
    }
}
