package com.iocextractor;

import com.iocextractor.application.tck.junit.IntegrationTest;
import com.iocextractor.bootstrap.JdbcStorageHealthIndicator;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.Comparator;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runtime-mode smoke test for the opt-in dataframe schema foundation. It must
 * not imply switching the ingestion ledger to JDBC.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "ioc.runtime.mode=daemon",
        "ioc.ingestion.dirs.inbox=target/test-dataframe-storage/inbox",
        "ioc.processing.workspace.directory=target/test-dataframe-storage/document-workspaces",
        "ioc.ingestion.dirs.processing=target/test-dataframe-storage/processing",
        "ioc.ingestion.dirs.done=target/test-dataframe-storage/done",
        "ioc.ingestion.dirs.failed=target/test-dataframe-storage/failed",
        "ioc.ingestion.ledger.path=target/test-dataframe-storage/ledger",
        "ioc.storage.dataframe.type=jdbc",
        "ioc.storage.dataframe.url=jdbc:sqlite:target/test-dataframe-storage/ioc-dataframe.db",
        "spring.main.banner-mode=off"
})
@IntegrationTest
class DataframeStorageDaemonRuntimeModeIT {

    /**
     * Reconciliation runs against whatever schema the dataframe DB already has,
     * so the test must start from a pristine file; otherwise a left-over table
     * from an earlier run (with different column types) is flagged as drift.
     * Runs before the application context is refreshed.
     */
    @DynamicPropertySource
    static void pristineDataframeDatabase(DynamicPropertyRegistry registry) {
        Path dir = Path.of("target/test-dataframe-storage");
        if (Files.notExists(dir)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(dir)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.delete(path);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Autowired
    ApplicationContext context;

    @Autowired
    @Qualifier("dataframeStorageDataSource")
    HikariDataSource dataframeStorageDataSource;

    @Test
    void daemon_context_can_opt_into_dataframe_schema_foundation() throws Exception {
        assertThat(context.getBeansOfType(HikariDataSource.class))
                .containsOnlyKeys("dataframeStorageDataSource", "serviceStorageDataSource");
        assertThat(context.getBeansOfType(JdbcStorageHealthIndicator.class))
                .containsOnlyKeys("jdbcStorageHealthIndicator", "dataframeStorageHealthIndicator");
        assertThat(context.containsBean("ingestRunRecoveryService")).isTrue();

        assertThat(userVersion()).isEqualTo(14);
        assertThat(tableExists("masks")).isTrue();
        assertThat(tableExists("masks_sources")).isTrue();
        assertThat(tableExists("masks_history")).isTrue();
        assertThat(tableExists("masks_receipt_rows")).isTrue();
        assertThat(viewExists("masks_last_seen")).isTrue();
        assertThat(tableExists("hashes")).isTrue();
        assertThat(tableExists("canonical_lifecycle_control")).isTrue();
        assertThat(tableExists("export_slot_assignment")).isTrue();
        assertThat(tableExists("export_slot_free_range")).isTrue();
        assertThat(tableExists("export_slot_state")).isTrue();
        assertThat(tableExists("import_commit")).isTrue();
        assertThat(tableExists("import_commit_artifact")).isTrue();
        assertThat(tableExists("import_row_rejection")).isTrue();
        assertThat(tableExists("import_slot_resolution")).isTrue();
        assertThat(lifecycleState()).isEqualTo("DISABLED_COMPATIBLE");
    }

    private int userVersion() throws Exception {
        try (Connection connection = dataframeStorageDataSource.getConnection();
             var statement = connection.createStatement();
             var resultSet = statement.executeQuery("PRAGMA user_version")) {
            assertThat(resultSet.next()).isTrue();
            return resultSet.getInt(1);
        }
    }

    private boolean tableExists(String name) throws Exception {
        return objectExists("table", name);
    }

    private String lifecycleState() throws Exception {
        try (Connection connection = dataframeStorageDataSource.getConnection();
             var statement = connection.createStatement();
             var resultSet = statement.executeQuery("""
                     SELECT state FROM canonical_lifecycle_control WHERE singleton_id = 1
                     """)) {
            assertThat(resultSet.next()).isTrue();
            return resultSet.getString(1);
        }
    }

    private boolean viewExists(String name) throws Exception {
        return objectExists("view", name);
    }

    private boolean objectExists(String type, String name) throws Exception {
        try (Connection connection = dataframeStorageDataSource.getConnection();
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
