package com.iocextractor.adapter.out.store.jdbc;

import com.iocextractor.application.artifact.lifecycle.EffectiveTime;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;

/** JDBC-local time source preserving the proof throughout a canonical transaction. */
@FunctionalInterface
interface ConnectionTimeSource {
    EffectiveTime now(Connection connection) throws SQLException;

    default void requireAvailable() {
        // Compatibility callers do not require proof before reserving IDs.
    }

    default LifecycleTimeWindow window(Connection connection) throws SQLException {
        return LifecycleTimeWindow.exact(now(connection));
    }

    default void recheck(Connection connection, LifecycleTimeWindow window) throws SQLException {
        // Exact-time callers do not attach durable proof.
    }

    static ConnectionTimeSource trusted(JdbcLifecycleClock clock) {
        Objects.requireNonNull(clock, "clock");
        return new ConnectionTimeSource() {
            @Override
            public void requireAvailable() {
                if (clock.trustedTimeEnabled()) {
                    clock.conservativeTime();
                }
            }

            @Override
            public EffectiveTime now(Connection connection) throws SQLException {
                return clock.now(connection);
            }

            @Override
            public LifecycleTimeWindow window(Connection connection) throws SQLException {
                return clock.authorize(connection);
            }

            @Override
            public void recheck(Connection connection, LifecycleTimeWindow window) throws SQLException {
                clock.validateProof(connection, window);
            }
        };
    }
}
