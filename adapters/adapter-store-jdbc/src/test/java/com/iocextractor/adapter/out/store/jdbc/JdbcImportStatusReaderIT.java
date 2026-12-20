package com.iocextractor.adapter.out.store.jdbc;

import com.iocextractor.application.dataframeimport.ImportStatusUnavailableException;
import com.iocextractor.application.dataframeimport.model.ImportClaimReservation;
import com.iocextractor.application.dataframeimport.model.ImportDeliveryId;
import com.iocextractor.application.dataframeimport.model.ImportDeliveryState;
import com.iocextractor.application.dataframeimport.model.ImportLedgerTransitionResult;
import com.iocextractor.application.dataframeimport.model.ImportRetrySchedule;
import com.iocextractor.application.dataframeimport.model.ImportSourceId;
import com.iocextractor.application.tck.junit.IntegrationTest;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DelegatingDataSource;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
@Timeout(15)
class JdbcImportStatusReaderIT {

    private static final Instant NOW = Instant.parse("2026-12-20T09:00:00Z");
    private final ImportDeliveryId id = new ImportDeliveryId("status");
    private HikariDataSource pool;
    private JdbcImportDeliveryLedger ledger;
    private JdbcImportStatusReader reader;

    @BeforeEach
    void open(@TempDir Path directory) {
        pool = new SqliteDataSourceFactory(new SqlitePragmaPolicy()).create(new SqliteDataSourceSettings(
                "service", "jdbc:sqlite:" + directory.resolve("service.db"), "low-memory", 1, 1));
        new SqliteUserVersionSchemaMigrator(pool, ServiceSchemaMigrations.sqlite()).migrate();
        ledger = new JdbcImportDeliveryLedger(pool);
        reader = new JdbcImportStatusReader(pool, Clock.fixed(NOW, ZoneOffset.UTC), () -> false);
        ledger.reserveClaim(new ImportClaimReservation(id, new ImportSourceId("local"), "candidate", Instant.EPOCH));
    }

    @AfterEach
    void close() {
        try (var source = pool) {
            assertThat(source.getHikariPoolMXBean().getActiveConnections()).isZero();
        }
    }

    @Test
    void reservedHeadHasNoRetryDeadline() {
        var status = reader.readStatus();
        assertThat(status.headState()).contains(ImportDeliveryState.DETECTED);
        assertThat(status.headRetryDelay()).isEmpty();
        assertThat(status.headRetryCount()).isZero();
        assertThat(status.recoveryComplete()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(longs = {0, 1797757200000L, 1797757200001L, Long.MAX_VALUE})
    void preservesPresentDeadlineAndLegacyCode(long milliseconds) {
        var deadline = Instant.ofEpochMilli(milliseconds);
        assertThat(ledger.scheduleRetry(new ImportRetrySchedule(id, ImportDeliveryState.DETECTED,
                0, deadline, "IMPORT.RETRY", true, Instant.EPOCH))).isEqualTo(ImportLedgerTransitionResult.APPLIED);

        var status = reader.readStatus();

        assertThat(status.headRetryDelay()).contains(Duration.ofMillis(Math.max(0, milliseconds - NOW.toEpochMilli())));
        assertThat(status.headRetryCount()).isOne();
        assertThat(status.headCode()).contains("IMPORT.RETRY");
    }

    @Test
    void signedMinimumDeadlineAndClockBeforeCreationClampAtZero() {
        new JdbcTemplate(pool).update("UPDATE import_delivery SET next_attempt_at_ms = ?, created_at_ms = ?, updated_at_ms = ?",
                Long.MIN_VALUE, NOW.toEpochMilli() + 1, NOW.toEpochMilli() + 1);
        var status = reader.readStatus();
        assertThat(status.headAge()).contains(Duration.ZERO);
        assertThat(status.headRetryDelay()).contains(Duration.ZERO);
    }

    static Stream<Object> invalidDeadlines() {
        return Stream.of("not-a-time", 1.25, new byte[]{1}, "9223372036854775808");
    }

    @ParameterizedTest
    @MethodSource("invalidDeadlines")
    void rejectsLossyDeadlineCoercions(Object value) {
        var jdbc = new JdbcTemplate(pool);
        jdbc.update("UPDATE import_delivery SET next_attempt_at_ms = ?", value);
        assertInvalidData();
        jdbc.update("UPDATE import_delivery SET next_attempt_at_ms = NULL");
        assertThat(reader.readStatus().headRetryDelay()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"IMPORT.RETRY\r\nprivate-marker", "IMPORT.UNRECOGNIZED",
            "IMPORT.STATUS_UNAVAILABLE", "IMPORT.RETRY\u0000extra", " "})
    void refusesUntrustedOrQueryOnlyDeliveryCodes(String code) {
        new JdbcTemplate(pool).update("UPDATE import_delivery SET last_error_code = ?", code);
        assertInvalidData();
    }

    @ParameterizedTest
    @ValueSource(strings = {"IMPORT.CLAIM_FAILED", "IMPORT.PROCESSING_FAILED",
            "IMPORT.FINALIZATION_FAILED", "IMPORT.CAPACITY_PAUSED"})
    void preservesCodesScheduledByAdmissionAndProcessing(String code) {
        assertThat(ledger.scheduleRetry(new ImportRetrySchedule(id, ImportDeliveryState.DETECTED,
                0, NOW, code, !"IMPORT.CAPACITY_PAUSED".equals(code), NOW)))
                .isEqualTo(ImportLedgerTransitionResult.APPLIED);
        assertThat(reader.readStatus().headCode()).contains(code);
    }

    @Test
    void rejectsOverflowAndOversizedDiagnostics() {
        var jdbc = new JdbcTemplate(pool);
        jdbc.update("UPDATE import_delivery SET attempt_count = ?", 1L + Integer.MAX_VALUE);
        assertInvalidData();
        jdbc.update("UPDATE import_delivery SET attempt_count = 0, last_error_code = ?", "X".repeat(100000));
        assertInvalidData();
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void failureOnEitherReadDiscardsPartialResultsAndReleasesThePool(int failAt) {
        var broken = new DelegatingDataSource(pool) {
            private int calls;

            @Override
            public Connection getConnection() throws SQLException {
                if (++calls == failAt) {
                    var failure = new SQLException("private-marker", new SQLException("private-cause"));
                    failure.addSuppressed(new SQLException("private-suppressed"));
                    throw failure;
                }
                return super.getConnection();
            }
        };
        var subject = new JdbcImportStatusReader(broken, Clock.fixed(NOW, ZoneOffset.UTC), () -> true);
        assertThatThrownBy(subject::readStatus).isInstanceOfSatisfying(ImportStatusUnavailableException.class,
                failure -> assertThat(failure.reason()).isEqualTo(ImportStatusUnavailableException.Reason.ACCESS))
                .hasNoCause().hasNoSuppressedExceptions().hasMessage("Managed import status is unavailable");
        assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isZero();
        assertThat(subject.readStatus().headState()).contains(ImportDeliveryState.DETECTED);
    }

    private void assertInvalidData() {
        assertThatThrownBy(reader::readStatus).isInstanceOfSatisfying(ImportStatusUnavailableException.class,
                failure -> assertThat(failure.reason()).isEqualTo(ImportStatusUnavailableException.Reason.INVALID_DATA))
                .hasNoCause().hasNoSuppressedExceptions().hasMessage("Managed import status is unavailable");
    }
}
