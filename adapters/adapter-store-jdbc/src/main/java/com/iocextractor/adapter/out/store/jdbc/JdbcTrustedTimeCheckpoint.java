package com.iocextractor.adapter.out.store.jdbc;

import com.iocextractor.common.IocExtractorException;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Stores the clock checkpoint and its usable proof atomically in the canonical database. */
public final class JdbcTrustedTimeCheckpoint {
    private final DataSource dataSource;
    private final JdbcWriterAdmission writerAdmission;

    /** Uses canonical writer admission and the same database as the durable lifecycle floor. */
    public JdbcTrustedTimeCheckpoint(DataSource dataSource, JdbcWriterAdmission writerAdmission) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
        this.writerAdmission = Objects.requireNonNull(writerAdmission, "writerAdmission");
    }

    /** Reads the complete opaque record in a short standalone SQLite read. */
    public Optional<byte[]> load() throws SQLException {
        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement(
                     "SELECT checkpoint FROM canonical_time_checkpoint WHERE singleton_id = 1");
             var row = statement.executeQuery()) {
            return row.next() ? Optional.of(row.getBytes(1)) : Optional.empty();
        }
    }

    /**
     * Checks whether a replacement UTC interval reaches durable lifecycle progress.
     * Canonical reads and writes recheck the floor and proof within their own transactions.
     */
    public boolean coversLifecycleFloor(Instant latest) throws SQLException {
        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement("""
                     SELECT safe_time_high_water_ms FROM canonical_lifecycle_control WHERE singleton_id = 1
                     """);
             var row = statement.executeQuery()) {
            if (!row.next()) {
                throw new SQLException("Lifecycle clock control row is missing");
            }
            long floor = row.getLong(1);
            return row.wasNull() || !latest.isBefore(Instant.ofEpochMilli(floor));
        }
    }

    /** Commits the opaque bytes and admission identity together. */
    public void save(byte[] contents, Optional<UUID> proof) {
        writerAdmission.execute(JdbcWriterAdmission.OperationClass.CONTROL, () -> {
            try (var connection = dataSource.getConnection(); var statement = connection.prepareStatement("""
                    INSERT INTO canonical_time_checkpoint (singleton_id, checkpoint, usable_proof)
                    VALUES (1, ?, ?)
                    ON CONFLICT(singleton_id) DO UPDATE SET
                        checkpoint = excluded.checkpoint, usable_proof = excluded.usable_proof
                    """)) {
                statement.setBytes(1, contents);
                statement.setString(2, proof.map(UUID::toString).orElse(null));
                statement.executeUpdate();
                return null;
            } catch (SQLException failure) {
                throw new IocExtractorException("Failed to persist the canonical time checkpoint", failure);
            }
        });
    }

    static boolean accepts(Connection connection, UUID proof) throws SQLException {
        try (var statement = connection.prepareStatement("""
                SELECT 1 FROM canonical_time_checkpoint WHERE singleton_id = 1 AND usable_proof = ?
                """)) {
            statement.setString(1, proof.toString());
            try (var result = statement.executeQuery()) {
                return result.next();
            }
        }
    }
}
