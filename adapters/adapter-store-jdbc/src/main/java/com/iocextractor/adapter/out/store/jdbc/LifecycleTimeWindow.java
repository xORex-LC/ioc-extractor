package com.iocextractor.adapter.out.store.jdbc;

import com.iocextractor.application.artifact.lifecycle.EffectiveTime;
import com.iocextractor.application.artifact.lifecycle.LifecycleTimeDeferredException;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

import static com.iocextractor.adapter.out.store.jdbc.JdbcSql.quote;

/** One authorized SQLite time window, with a nullable proof for legacy exact-time callers. */
record LifecycleTimeWindow(EffectiveTime asOf, long lowerMs, long upperMs, UUID proof) {
    static LifecycleTimeWindow exact(EffectiveTime time) {
        long millis = time.value().toEpochMilli();
        return new LifecycleTimeWindow(time, millis, millis, null);
    }

    boolean ambiguous(long deadline) {
        return deadline > lowerMs && deadline <= upperMs;
    }

    void requireUnambiguous(long deadline) {
        if (ambiguous(deadline)) {
            throw new LifecycleTimeDeferredException("A canonical deadline is within the UTC uncertainty window");
        }
    }

    void requireUnambiguous(Connection connection, String artifact) throws SQLException {
        if (proof == null || lowerMs == upperMs) {
            return;
        }
        String deadline = quote("_valid_until_epoch_ms");
        String sql = "SELECT 1 FROM " + quote(artifact) + " WHERE "
                + deadline + " > ? AND " + deadline + " <= ? LIMIT 1";
        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, lowerMs);
            statement.setLong(2, upperMs);
            try (var result = statement.executeQuery()) {
                if (result.next()) {
                    throw new LifecycleTimeDeferredException("A canonical deadline is within the UTC uncertainty window");
                }
            }
        }
    }
}
