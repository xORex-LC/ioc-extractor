package com.iocextractor.adapter.out.store.jdbc;

import com.iocextractor.application.dataframeimport.ImportStatusUnavailableException;
import com.iocextractor.application.dataframeimport.ImportStatusUnavailableException.Reason;
import com.iocextractor.application.dataframeimport.model.ImportDeliverySequence;
import com.iocextractor.application.dataframeimport.model.ImportDeliveryState;
import com.iocextractor.application.dataframeimport.model.ImportDeliveryStatus;
import com.iocextractor.application.port.out.dataframeimport.ImportStatusReader;
import com.iocextractor.diagnostics.codes.ImportDiagnosticCodes;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.TypeMismatchDataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/**
 * Observes the service ledger without taking ownership of a delivery. The grouped counts
 * and FIFO head use separate reads and can see different commits. JDBC resources are
 * released before sampling the clock and process-local recovery barrier.
 */
public final class JdbcImportStatusReader implements ImportStatusReader {

    private final JdbcClient jdbc;
    private final Clock clock;
    private final BooleanSupplier recoveryComplete;

    /** Creates a status reader with externally owned startup-barrier state. */
    public JdbcImportStatusReader(DataSource dataSource,
                                  Clock clock,
                                  BooleanSupplier recoveryComplete) {
        this.jdbc = JdbcClient.create(Objects.requireNonNull(dataSource, "dataSource"));
        this.clock = Objects.requireNonNull(clock, "clock");
        this.recoveryComplete = Objects.requireNonNull(recoveryComplete, "recoveryComplete");
    }

    @Override
    public ImportDeliveryStatus readStatus() {
        Map<ImportDeliveryState, Long> counts;
        Optional<Head> head;
        try {
            counts = readCounts();
            head = readHead();
        } catch (TypeMismatchDataAccessException invalid) {
            throw new ImportStatusUnavailableException(Reason.INVALID_DATA);
        } catch (DataAccessException failure) {
            throw new ImportStatusUnavailableException(Reason.ACCESS);
        }

        Instant now = clock.instant();
        return new ImportDeliveryStatus(
                counts,
                head.map(Head::sequence),
                head.map(Head::state),
                head.map(value -> nonNegative(Duration.between(value.createdAt(), now))),
                head.map(Head::attemptCount).orElse(0),
                head.flatMap(Head::nextAttemptAt)
                        .map(value -> nonNegative(Duration.between(now, value))),
                head.flatMap(Head::lastErrorCode),
                recoveryComplete.getAsBoolean());
    }

    private Map<ImportDeliveryState, Long> readCounts() {
        Map<ImportDeliveryState, Long> counts = new EnumMap<>(ImportDeliveryState.class);
        jdbc.sql("""
                        SELECT state, COUNT(*) AS state_count
                        FROM import_delivery
                        WHERE state <> 'TERMINAL'
                        GROUP BY state
                        """)
                .query((row, ignored) -> Map.entry(
                        state(row),
                        row.getLong("state_count")))
                .list()
                .forEach(entry -> counts.put(entry.getKey(), entry.getValue()));
        return counts;
    }

    private Optional<Head> readHead() {
        return jdbc.sql("""
                        SELECT sequence_no, state, typeof(attempt_count) AS attempt_type, attempt_count,
                               typeof(next_attempt_at_ms) AS deadline_type, next_attempt_at_ms,
                               CASE WHEN last_error_code IS NULL THEN NULL
                                    WHEN typeof(last_error_code) = 'text' AND octet_length(last_error_code) <= 64
                                    THEN last_error_code ELSE '' END AS safe_code,
                               typeof(created_at_ms) AS created_type, created_at_ms
                        FROM import_delivery
                        WHERE state <> 'TERMINAL'
                        ORDER BY sequence_no
                        LIMIT 1
                        """)
                .query((row, ignored) -> readDelivery(row))
                .optional();
    }

    private static Head readDelivery(ResultSet row) throws SQLException {
        long sequence = row.getLong("sequence_no");
        long attempts = row.getLong("attempt_count");
        long created = row.getLong("created_at_ms");
        if (sequence <= 0 || !"integer".equals(row.getString("attempt_type"))
                || attempts < 0 || attempts > Integer.MAX_VALUE
                || !"integer".equals(row.getString("created_type")) || created < 0) {
            throw invalidData();
        }
        return new Head(new ImportDeliverySequence(sequence), state(row), (int) attempts,
                deadline(row), deliveryCode(row.getString("safe_code")), Instant.ofEpochMilli(created));
    }

    private static ImportDeliveryState state(ResultSet row) throws SQLException {
        String name = row.getString("state");
        if (name == null) {
            throw invalidData();
        }
        try {
            return ImportDeliveryState.valueOf(name);
        } catch (IllegalArgumentException invalid) {
            throw invalidData();
        }
    }

    /** Reject SQLite coercion and check wasNull immediately after reading signed epoch milliseconds. */
    private static Optional<Instant> deadline(ResultSet row) throws SQLException {
        String type = row.getString("deadline_type");
        if (!"integer".equals(type) && !"null".equals(type)) {
            throw invalidData();
        }
        long milliseconds = row.getLong("next_attempt_at_ms");
        boolean absent = row.wasNull();
        if (absent != "null".equals(type)) {
            throw invalidData();
        }
        return absent ? Optional.empty() : Optional.of(Instant.ofEpochMilli(milliseconds));
    }

    private static Optional<String> deliveryCode(String code) {
        if (code == null || "IMPORT.RETRY".equals(code)) {
            return Optional.ofNullable(code);
        }
        var known = ImportDiagnosticCodes.findById(code)
                .filter(value -> value != ImportDiagnosticCodes.STATUS_UNAVAILABLE)
                .orElseThrow(JdbcImportStatusReader::invalidData);
        return Optional.of(known.id());
    }

    private static TypeMismatchDataAccessException invalidData() {
        return new TypeMismatchDataAccessException("Invalid import status data");
    }

    private Duration nonNegative(Duration duration) {
        return duration.isNegative() ? Duration.ZERO : duration;
    }

    private record Head(ImportDeliverySequence sequence,
                        ImportDeliveryState state,
                        int attemptCount,
                        Optional<Instant> nextAttemptAt,
                        Optional<String> lastErrorCode,
                        Instant createdAt) {
    }
}
