package com.iocextractor.adapter.out.store.jdbc;

import com.iocextractor.application.artifact.CanonicalRecordMutationKind;
import com.iocextractor.application.artifact.CanonicalRecordMutationOutcome;

import java.sql.Connection;
import java.sql.SQLException;

/** Tracks the target and resulting disposition of each final key during one artifact write. */
final class JdbcRetainedConfirmationGroups implements AutoCloseable {
    private final Connection connection;
    private final JdbcStatementScope statements;

    JdbcRetainedConfirmationGroups(Connection connection) throws SQLException {
        this.connection = connection;
        try (var ddl = connection.createStatement()) {
            ddl.execute("""
                    CREATE TEMP TABLE temp.cap_confirmation_groups(
                        row_key TEXT PRIMARY KEY, row_id INTEGER NOT NULL,
                        disposition TEXT NOT NULL, metadata_only INTEGER NOT NULL
                    ) WITHOUT ROWID
                    """);
        }
        JdbcConfirmationValidator.limitTemporaryStorage(connection);
        statements = new JdbcStatementScope(connection);
    }

    Long target(String key) throws SQLException {
        try (var lease = statements.borrow("""
                SELECT row_id FROM temp.cap_confirmation_groups WHERE row_key=?
                """)) {
            var statement = lease.statement();
            statement.setString(1, key);
            try (var row = statement.executeQuery()) {
                return row.next() ? row.getLong(1) : null;
            }
        }
    }

    void first(String key, CanonicalRecordMutationOutcome outcome) throws SQLException {
        try (var lease = statements.borrow("""
                INSERT INTO temp.cap_confirmation_groups(row_key, row_id, disposition, metadata_only)
                VALUES (?, ?, ?, ?)
                """)) {
            var statement = lease.statement();
            statement.setString(1, key);
            statement.setLong(2, outcome.canonicalRowId());
            statement.setString(3, outcome.kind().name());
            statement.setBoolean(4, outcome.metadataMutation() && !outcome.publicMutation());
            statement.executeUpdate();
        }
    }

    void repeated(String key, CanonicalRecordMutationOutcome outcome) throws SQLException {
        if (outcome.publicMutation() || outcome.metadataMutation()) {
            try (var lease = statements.borrow("""
                    UPDATE temp.cap_confirmation_groups
                    SET disposition=CASE WHEN ? THEN 'UPDATED' ELSE disposition END, metadata_only=?
                    WHERE row_key=? AND disposition='TTL_CONFIRMED'
                    """)) {
                var statement = lease.statement();
                statement.setBoolean(1, outcome.publicMutation());
                statement.setBoolean(2, !outcome.publicMutation());
                statement.setString(3, key);
                statement.executeUpdate();
            }
        }
    }

    void addCounts(JdbcCanonicalLifecycleWriter.ConfirmationCounts counts) throws SQLException {
        try (var statement = connection.createStatement();
             var rows = statement.executeQuery("""
                     SELECT disposition, metadata_only, COUNT(*)
                     FROM temp.cap_confirmation_groups GROUP BY disposition, metadata_only
                     """)) {
            while (rows.next()) {
                counts.add(CanonicalRecordMutationKind.valueOf(rows.getString(1)), rows.getBoolean(2), rows.getInt(3));
            }
        }
    }

    @Override
    public void close() throws SQLException {
        try (var ddl = connection.createStatement()) {
            statements.close();
            ddl.execute("DROP TABLE temp.cap_confirmation_groups");
        }
    }

}
