package com.iocextractor.adapter.out.store.jdbc;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static com.iocextractor.adapter.out.store.jdbc.JdbcSql.quote;

/** Rebuilds existing typed receipt tables, including tables for disabled artifacts. */
final class JdbcReceiptRowMigration {
    private static final String LEGACY_UNIQUE = "UNIQUE (\"receipt_id\", \"row_key\"),";

    private JdbcReceiptRowMigration() {
    }

    static void apply(Connection connection) throws SQLException {
        var tables = new ArrayList<Table>();
        try (var query = connection.createStatement();
             var rows = query.executeQuery("""
                     SELECT s.name, s.sql
                     FROM main.sqlite_schema s
                     WHERE s.type = 'table' AND s.name GLOB '*_receipt_rows'
                       AND EXISTS (
                           SELECT 1 FROM pragma_foreign_key_list(s.name, 'main') fk
                           WHERE fk."table" = 'confirmation_receipt' AND fk."from" = 'receipt_id'
                       )
                     ORDER BY s.name
                     """)) {
            while (rows.next()) {
                tables.add(new Table(rows.getString(1), rows.getString(2)));
            }
        }
        for (var table : tables) {
            rebuild(connection, table);
        }
    }

    private static void rebuild(Connection connection, Table table) throws SQLException {
        String name = quote(table.name());
        String replacement = quote(table.name() + "_v14");
        String prefix = "CREATE TABLE " + name + " (";
        // The old reconciler generated this constraint verbatim. Keep the installed column
        // definitions, including columns from configurations that are no longer in use.
        if (!table.ddl().contains(LEGACY_UNIQUE)) {
            return;
        }
        if (!table.ddl().startsWith(prefix)) {
            throw new SQLException("Unrecognized typed receipt schema for " + table.name());
        }
        String ddl = "CREATE TABLE main." + replacement + " ("
                + table.ddl().substring(prefix.length()).replace(LEGACY_UNIQUE, "");

        List<String> columns = new ArrayList<>();
        try (var query = connection.createStatement();
             var rows = query.executeQuery("PRAGMA main.table_info(" + name + ")")) {
            while (rows.next()) {
                columns.add(quote(rows.getString("name")));
            }
        }
        List<String> dependentSql = new ArrayList<>();
        try (var query = connection.prepareStatement("""
                SELECT sql FROM main.sqlite_schema
                WHERE tbl_name = ? AND type IN ('index', 'trigger') AND sql IS NOT NULL
                ORDER BY type, name
                """)) {
            query.setString(1, table.name());
            try (var rows = query.executeQuery()) {
                while (rows.next()) {
                    dependentSql.add(rows.getString(1));
                }
            }
        }

        String fields = String.join(", ", columns);
        try (var statement = connection.createStatement()) {
            statement.execute(ddl);
            statement.executeUpdate("INSERT INTO main." + replacement + " (" + fields + ") SELECT "
                    + fields + " FROM main." + name);
            try (var counts = statement.executeQuery("SELECT (SELECT COUNT(*) FROM main." + name
                    + ") = (SELECT COUNT(*) FROM main." + replacement + ")")) {
                counts.next(); // The scalar comparison always returns one row.
                if (!counts.getBoolean(1)) {
                    throw new SQLException("Typed receipt copy count mismatch for " + table.name());
                }
            }
            statement.execute("DROP TABLE main." + name);
            statement.execute("ALTER TABLE main." + replacement + " RENAME TO " + name);
            for (String sql : dependentSql) {
                statement.execute(sql);
            }
            try (var violations = statement.executeQuery("PRAGMA main.foreign_key_check(" + name + ")")) {
                if (violations.next()) {
                    throw new SQLException("Invalid typed receipt foreign key for " + table.name());
                }
            }
        }
    }

    private record Table(String name, String ddl) {
    }
}
