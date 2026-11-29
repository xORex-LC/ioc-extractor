package com.iocextractor.adapter.out.store.jdbc;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;

/**
 * One monotonic SQLite schema migration with SQL and an optional catalog-dependent step.
 */
public record SqliteSchemaMigration(int version, String name, String sql, CatalogStep catalogStep) {

    /** Creates a migration that executes only static SQL. */
    public SqliteSchemaMigration(int version, String name, String sql) {
        this(version, name, sql, connection -> { });
    }

    /** Uses the migration transaction to inspect and change installed schema objects. */
    @FunctionalInterface
    public interface CatalogStep {
        /** Applies changes on the borrowed connection without committing or closing it. */
        void apply(Connection connection) throws SQLException;
    }

    public SqliteSchemaMigration {
        Objects.requireNonNull(catalogStep, "catalogStep");
        if (version < 1) {
            throw new IllegalArgumentException("Schema migration version must be positive");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Schema migration name is required");
        }
        if (sql == null || sql.isBlank()) {
            throw new IllegalArgumentException("Schema migration SQL is required");
        }
    }
}
