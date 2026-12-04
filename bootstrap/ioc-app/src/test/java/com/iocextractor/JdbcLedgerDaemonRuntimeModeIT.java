package com.iocextractor;

import com.iocextractor.application.tck.junit.IntegrationTest;
import com.iocextractor.adapter.in.cli.CliRunner;
import com.iocextractor.adapter.out.store.jdbc.JdbcIngestionLedger;
import com.iocextractor.adapter.out.store.jdbc.ServiceSchemaMigrations;
import com.iocextractor.application.port.in.ingest.IngestSourceUseCase;
import com.iocextractor.application.port.out.ingest.IngestionLedger;
import com.iocextractor.bootstrap.IngestionLedgerHealthIndicator;
import com.iocextractor.bootstrap.IngestionLifecycleHealthIndicator;
import com.iocextractor.bootstrap.JdbcStorageHealthIndicator;
import com.iocextractor.bootstrap.DaemonExportScheduler;
import com.iocextractor.bootstrap.DaemonSliceRetentionScheduler;
import com.iocextractor.bootstrap.ExportHealthIndicator;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.boot.health.contributor.Status;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.Lifecycle;
import org.springframework.integration.dsl.IntegrationFlow;

import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runtime-mode smoke test for daemon ingestion backed by the service JDBC
 * ledger. The datasource must be explicitly selected; oneshot and file-ledger
 * daemon contexts stay storage-free.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "ioc.runtime.mode=daemon",
        "ioc.ingestion.ledger.type=jdbc",
        "ioc.ingestion.ledger.path=target/test-daemon-jdbc/legacy-ledger",
        "ioc.storage.service.url=jdbc:sqlite:target/test-daemon-jdbc/ioc-service.db",
        "ioc.storage.dataframe.url=jdbc:sqlite:target/test-daemon-jdbc/ioc-dataframe.db",
        "ioc.ingestion.dirs.inbox=target/test-daemon-jdbc/inbox",
        "ioc.processing.workspace.directory=target/test-daemon-jdbc/document-workspaces",
        "ioc.ingestion.dirs.processing=target/test-daemon-jdbc/processing",
        "ioc.ingestion.dirs.done=target/test-daemon-jdbc/done",
        "ioc.ingestion.dirs.failed=target/test-daemon-jdbc/failed",
        "spring.main.banner-mode=off"
})
@IntegrationTest
class JdbcLedgerDaemonRuntimeModeIT {

    @Autowired
    ApplicationContext context;

    @Autowired
    IngestSourceUseCase ingestSourceUseCase;

    @Autowired
    @Qualifier("serviceStorageDataSource")
    HikariDataSource serviceStorageDataSource;

    @Test
    void daemon_context_can_select_jdbc_ingestion_ledger() throws SQLException {
        assertThat(ingestSourceUseCase).isNotNull();
        assertThat(context.getBeansOfType(CliRunner.class)).isEmpty();
        assertThat(context.getBeansOfType(IntegrationFlow.class))
                .containsKey("iocIngestionFlow");
        assertThat(context.getBean("iocIngestionFlow", Lifecycle.class).isRunning()).isTrue();
        assertThat(context.getBean(IngestionLedger.class)).isInstanceOf(JdbcIngestionLedger.class);
        assertThat(context.getBeansOfType(HikariDataSource.class))
                .containsOnlyKeys("serviceStorageDataSource", "dataframeStorageDataSource");
        assertThat(context.getBeansOfType(IngestionLedgerHealthIndicator.class)).isEmpty();
        assertThat(context.getBeansOfType(IngestionLifecycleHealthIndicator.class))
                .containsOnlyKeys("ingestionLifecycleHealthIndicator");
        assertThat(context.getBean(IngestionLifecycleHealthIndicator.class).health().getStatus())
                .isEqualTo(Status.UP);
        assertThat(context.getBeansOfType(JdbcStorageHealthIndicator.class))
                .containsOnlyKeys("jdbcStorageHealthIndicator", "dataframeStorageHealthIndicator");
        assertThat(context.getBean("jdbcStorageHealthIndicator", JdbcStorageHealthIndicator.class)
                .health().getStatus())
                .isEqualTo(Status.UP);
        assertThat(context.getBean("dataframeStorageHealthIndicator", JdbcStorageHealthIndicator.class)
                .health().getStatus()).isEqualTo(Status.UP);
        assertThat(context.getBeansOfType(DaemonExportScheduler.class))
                .containsOnlyKeys("daemonExportScheduler");
        assertThat(context.getBeansOfType(DaemonSliceRetentionScheduler.class))
                .containsOnlyKeys("daemonSliceRetentionScheduler");
        assertThat(context.getBeansOfType(ExportHealthIndicator.class))
                .containsOnlyKeys("exportHealthIndicator");

        try (var connection = serviceStorageDataSource.getConnection();
             var statement = connection.createStatement();
            var resultSet = statement.executeQuery("PRAGMA user_version")) {
            assertThat(resultSet.next()).isTrue();
            assertThat(resultSet.getInt(1)).isEqualTo(currentServiceSchemaVersion());
        }
    }

    private int currentServiceSchemaVersion() {
        return ServiceSchemaMigrations.sqlite().stream()
                .mapToInt(migration -> migration.version())
                .max()
                .orElseThrow();
    }
}
