package com.iocextractor.adapter.out.store.jdbc;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Objects;

import javax.sql.DataSource;

/**
 * Probes JDBC availability and connection policy without depending on Actuator.
 * Bootstrap maps the returned value to a health contributor.
 *
 * <p>This reads connection metadata, not table contents. Full SQLite integrity
 * checks belong to explicit diagnostics and deployment qualification, not each
 * availability request.
 */
public final class JdbcStorageHealthProbe {

    private static final String EXPECTED_JOURNAL_MODE = "wal";

    private final DataSource dataSource;
    private final String dbRole;

    public JdbcStorageHealthProbe(DataSource dataSource, String dbRole) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
        if (dbRole == null || dbRole.isBlank()) {
            throw new IllegalArgumentException("dbRole is required");
        }
        this.dbRole = dbRole;
    }

    /**
     * Reads availability metadata and closes the borrowed connection before returning.
     * SQL and runtime failures produce an unhealthy result; table integrity is not checked.
     *
     * @return connection/policy status and any unavailable metadata or failure detail
     */
    public JdbcStorageHealth probe() {
        try (Connection connection = dataSource.getConnection()) {
            Integer userVersion = intPragma(connection, IntegerPragma.USER_VERSION);
            boolean foreignKeys = intPragma(connection, IntegerPragma.FOREIGN_KEYS) == 1;
            String journalMode = journalMode(connection);
            boolean healthy = foreignKeys
                    && EXPECTED_JOURNAL_MODE.equals(normalize(journalMode));
            return new JdbcStorageHealth(healthy, dbRole, userVersion, foreignKeys, journalMode, null);
        } catch (SQLException | RuntimeException e) {
            return new JdbcStorageHealth(false, dbRole, null, null, null, e.getMessage());
        }
    }

    private int intPragma(Connection connection, IntegerPragma pragma) throws SQLException {
        try (var statement = connection.createStatement()) {
            try (var resultSet = switch (pragma) {
                case USER_VERSION -> statement.executeQuery("PRAGMA user_version");
                case FOREIGN_KEYS -> statement.executeQuery("PRAGMA foreign_keys");
            }) {
                if (!resultSet.next()) {
                    throw new SQLException(pragma + " returned no rows");
                }
                return resultSet.getInt(1);
            }
        }
    }

    private String journalMode(Connection connection) throws SQLException {
        try (var statement = connection.createStatement();
             var resultSet = statement.executeQuery("PRAGMA journal_mode")) {
            if (!resultSet.next()) {
                throw new SQLException("journal_mode returned no rows");
            }
            return resultSet.getString(1);
        }
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private enum IntegerPragma {
        USER_VERSION,
        FOREIGN_KEYS
    }
}
