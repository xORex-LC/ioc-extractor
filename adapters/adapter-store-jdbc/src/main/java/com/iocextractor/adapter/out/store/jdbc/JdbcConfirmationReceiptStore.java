package com.iocextractor.adapter.out.store.jdbc;

import com.iocextractor.application.artifact.lifecycle.CanonicalArtifactConfirmation.RowSelection;
import com.iocextractor.application.artifact.lifecycle.ConfirmationReceiptArtifact;
import com.iocextractor.application.artifact.lifecycle.ConfirmationReceiptId;
import com.iocextractor.application.artifact.lifecycle.ConfirmationReceiptSnapshot;
import com.iocextractor.application.artifact.lifecycle.EffectiveTime;
import com.iocextractor.application.artifact.lifecycle.ObservationId;
import com.iocextractor.application.port.out.artifact.lifecycle.CanonicalObservationStore;
import com.iocextractor.application.port.out.artifact.lifecycle.ConfirmationReceiptStore;
import com.iocextractor.application.port.out.artifact.lifecycle.DocumentReceiptPlans;
import com.iocextractor.common.IocExtractorException;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** SQLite complete-receipt reader, retention reaper and observation acknowledgement. */
public final class JdbcConfirmationReceiptStore
        implements ConfirmationReceiptStore, CanonicalObservationStore, DocumentReceiptPlans {

    private final DataSource dataSource;
    private final JdbcLifecycleClock clock;
    private final JdbcWriterAdmission writerAdmission;
    private final Map<String, DataframeArtifactSchema> schemas;
    private final Duration stagingRetention;

    public JdbcConfirmationReceiptStore(DataSource dataSource, List<DataframeArtifactSchema> schemas) {
        this(dataSource, schemas, Duration.ofDays(30));
    }

    public JdbcConfirmationReceiptStore(DataSource dataSource,
                                        List<DataframeArtifactSchema> schemas,
                                        Duration stagingRetention) {
        this(dataSource, schemas, stagingRetention, new JdbcWriterAdmission());
    }

    public JdbcConfirmationReceiptStore(DataSource dataSource, List<DataframeArtifactSchema> schemas,
            Duration stagingRetention, JdbcWriterAdmission writerAdmission) {
        this(dataSource, schemas, stagingRetention, writerAdmission, null);
    }

    /** Creates a receipt store that checks UTC evidence for reuse and deletion. */
    public JdbcConfirmationReceiptStore(DataSource dataSource, List<DataframeArtifactSchema> schemas,
            Duration stagingRetention, JdbcWriterAdmission writerAdmission, JdbcLifecycleClock clock) {
        this.clock = clock;
        this.writerAdmission = Objects.requireNonNull(writerAdmission, "writerAdmission");
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
        this.stagingRetention = Objects.requireNonNull(stagingRetention, "stagingRetention");
        if (stagingRetention.isZero() || stagingRetention.isNegative()) {
            throw new IllegalArgumentException("Staging receipt retention must be positive");
        }
        Objects.requireNonNull(schemas, "schemas");
        var byName = new LinkedHashMap<String, DataframeArtifactSchema>();
        schemas.stream().sorted(Comparator.comparing(DataframeArtifactSchema::artifactName))
                .forEach(schema -> {
                    if (byName.put(schema.artifactName(), schema) != null) {
                        throw new IllegalArgumentException(
                                "Duplicate dataframe artifact schema: " + schema.artifactName());
                    }
                });
        this.schemas = Map.copyOf(byName);
    }

    @Override
    public Optional<ConfirmationReceiptSnapshot> findComplete(
            String sourceKey, String processingPolicyFingerprint, EffectiveTime asOf) {
        Objects.requireNonNull(sourceKey, "sourceKey");
        Objects.requireNonNull(processingPolicyFingerprint, "processingPolicyFingerprint");
        Objects.requireNonNull(asOf, "asOf");
        try (Connection connection = dataSource.getConnection()) {
            Optional<ReceiptHeader> header = findHeader(
                    connection, sourceKey, processingPolicyFingerprint,
                    clock == null ? asOf : EffectiveTime.at(java.time.Instant.ofEpochMilli(
                            clock.authorizeRead(connection, asOf).upperMs())));
            if (header.isEmpty()) {
                return Optional.empty();
            }
            ReceiptHeader selected = header.orElseThrow();
            List<ConfirmationReceiptArtifact> artifacts = loadArtifacts(connection, selected);
            return Optional.of(new ConfirmationReceiptSnapshot(
                    selected.id(), sourceKey, processingPolicyFingerprint, artifacts));
        } catch (IocExtractorException e) {
            throw e;
        } catch (SQLException | RuntimeException e) {
            throw new IocExtractorException("Failed to load a complete confirmation receipt", e);
        }
    }

    @Override
    public Optional<ConfirmationReceiptSnapshot> pin(
            ObservationId id, String sourceKey, String policy, EffectiveTime asOf) {
        writerAdmission.execute(JdbcWriterAdmission.OperationClass.CONTROL, () -> {
            try (Connection connection = dataSource.getConnection()) {
                boolean previousAutoCommit = connection.getAutoCommit();
                connection.setAutoCommit(false);
                Throwable failure = null;
                try {
                    var window = clock != null && clock.trustedTimeEnabled()
                            ? clock.authorize(connection) : LifecycleTimeWindow.exact(asOf);
                    insertPin(connection, id, sourceKey, policy, window.upperMs());
                    if (clock != null) {
                        clock.validateProof(connection, window);
                    }
                    connection.commit();
                    return null;
                } catch (SQLException | RuntimeException | Error cause) {
                    failure = cause;
                    JdbcLifecycleTransactions.rollback(connection, cause);
                    throw cause;
                } finally {
                    JdbcLifecycleTransactions.restoreAutoCommit(connection, previousAutoCommit, failure);
                }
            } catch (SQLException cause) {
                throw new IocExtractorException("Failed to pin document receipt", cause);
            }
        });
        return pinned(id, sourceKey, policy);
    }

    private void insertPin(Connection connection, ObservationId id, String sourceKey, String policy, long upperMs)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO document_confirmation_receipt_pin(observation_id, receipt_id)
                SELECT ?, receipt_id
                FROM confirmation_receipt
                WHERE source_key = ? AND processing_policy_fingerprint = ?
                  AND payload_version = 2 AND state = 'COMPLETE' AND purge_after_ms > ?
                ORDER BY completed_at_ms DESC, receipt_id DESC LIMIT 1
                ON CONFLICT(observation_id) DO NOTHING
                """)) {
            statement.setString(1, id.value());
            statement.setString(2, sourceKey);
            statement.setString(3, policy);
            statement.setLong(4, upperMs);
            statement.executeUpdate();
        }
    }

    @Override
    public Optional<ConfirmationReceiptSnapshot> pinned(ObservationId id, String sourceKey, String policy) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT r.receipt_id, r.source_key, r.processing_policy_fingerprint, r.expected_artifacts,
                            r.row_count, r.state, r.payload_version
                     FROM document_confirmation_receipt_pin p
                     JOIN confirmation_receipt r ON r.receipt_id = p.receipt_id
                     WHERE p.observation_id = ?
                     """)) {
            statement.setString(1, id.value());
            try (ResultSet row = statement.executeQuery()) {
                if (!row.next()) {
                    return Optional.empty();
                }
                if (!sourceKey.equals(row.getString("source_key"))
                        || !policy.equals(row.getString("processing_policy_fingerprint"))
                        || !"COMPLETE".equals(row.getString("state")) || row.getInt("payload_version") != 2) {
                    throw new IocExtractorException("Pinned document receipt identity conflict");
                }
                ReceiptHeader header = readHeader(row);
                return Optional.of(new ConfirmationReceiptSnapshot(
                        header.id(), sourceKey, policy, loadArtifacts(connection, header)));
            }
        } catch (SQLException e) {
            throw new IocExtractorException("Failed to load pinned document receipt", e);
        }
    }

    @Override
    public void release(ObservationId id) {
        writerAdmission.execute(JdbcWriterAdmission.OperationClass.CONTROL, () -> {
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(
                         "DELETE FROM document_confirmation_receipt_pin WHERE observation_id = ?")) {
                statement.setString(1, id.value());
                statement.executeUpdate();
                return null;
            } catch (SQLException e) {
                throw new IocExtractorException("Failed to release pinned document receipt", e);
            }
        });
    }

    @Override
    public PurgeResult purgeExpired(EffectiveTime asOf, int batchSize) {
        return writerAdmission.execute(JdbcWriterAdmission.OperationClass.MAINTENANCE,
                () -> purgeAdmitted(asOf, batchSize));
    }

    private PurgeResult purgeAdmitted(EffectiveTime asOf, int batchSize) {
        Objects.requireNonNull(asOf, "asOf");
        if (batchSize <= 0) {
            throw new IllegalArgumentException("Receipt purge batch size must be positive");
        }
        try (Connection connection = dataSource.getConnection()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            Throwable failure = null;
            try {
                var admitted = clock == null ? JdbcLifecycleClock.AuthorizedCutoff.legacy(asOf)
                        : clock.authorizeCutoff(connection, asOf, Duration.ZERO);
                int purged = purgeReceipts(connection, admitted.value(), batchSize);
                purgeObservations(connection, admitted.value(), batchSize);
                boolean more = hasExpiredReceipts(connection, admitted.value());
                if (clock != null) {
                    clock.validateProof(connection, admitted.window());
                }
                connection.commit();
                return new PurgeResult(purged, more);
            } catch (SQLException | RuntimeException | Error e) {
                failure = e;
                JdbcLifecycleTransactions.rollback(connection, e);
                throw e;
            } finally {
                JdbcLifecycleTransactions.restoreAutoCommit(connection, previousAutoCommit, failure);
            }
        } catch (IocExtractorException e) {
            throw e;
        } catch (SQLException | RuntimeException e) {
            throw new IocExtractorException("Failed to purge confirmation receipts", e);
        }
    }

    @Override
    public void markTerminal(ObservationId observationId,
                             EffectiveTime completedAt,
                             Duration retention) {
        writerAdmission.execute(JdbcWriterAdmission.OperationClass.CONTROL, () -> {
            markTerminalAdmitted(observationId, completedAt, retention);
            return null;
        });
    }

    private void markTerminalAdmitted(ObservationId observationId, EffectiveTime completedAt, Duration retention) {
        Objects.requireNonNull(observationId, "observationId");
        Objects.requireNonNull(completedAt, "completedAt");
        Objects.requireNonNull(retention, "retention");
        if (retention.isZero() || retention.isNegative()) {
            throw new IllegalArgumentException("Observation retention must be positive");
        }
        long completedAtMs = completedAt.value().toEpochMilli();
        long purgeAfterMs = completedAt.value().plus(retention).toEpochMilli();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     UPDATE canonical_observation
                     SET state = 'TERMINAL', terminal_at_ms = ?, purge_after_ms = ?
                     WHERE observation_id = ? AND state = 'OPEN'
                     """)) {
            statement.setLong(1, completedAtMs);
            statement.setLong(2, purgeAfterMs);
            statement.setString(3, observationId.value());
            if (statement.executeUpdate() == 1 || isTerminal(connection, observationId)) {
                return;
            }
            // The attempt may have failed before its first canonical artifact commit.
        } catch (IocExtractorException e) {
            throw e;
        } catch (SQLException | RuntimeException e) {
            throw new IocExtractorException("Failed to mark canonical observation terminal", e);
        }
    }

    private Optional<ReceiptHeader> findHeader(Connection connection,
                                               String sourceKey,
                                               String fingerprint,
                                               EffectiveTime asOf) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT receipt_id, expected_artifacts, row_count
                FROM confirmation_receipt
                WHERE source_key = ?
                  AND processing_policy_fingerprint = ?
                  AND payload_version = 2
                  AND state = 'COMPLETE'
                  AND purge_after_ms > ?
                ORDER BY completed_at_ms DESC, receipt_id DESC
                LIMIT 1
                """)) {
            statement.setString(1, sourceKey);
            statement.setString(2, fingerprint);
            statement.setLong(3, asOf.value().toEpochMilli());
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(readHeader(resultSet));
            }
        }
    }

    private static ReceiptHeader readHeader(ResultSet row) throws SQLException {
        return new ReceiptHeader(new ConfirmationReceiptId(row.getString("receipt_id")),
                row.getInt("expected_artifacts"), row.getLong("row_count"));
    }

    private List<ConfirmationReceiptArtifact> loadArtifacts(Connection connection,
                                                            ReceiptHeader header) throws SQLException {
        var artifacts = new ArrayList<ConfirmationReceiptArtifact>();
        long totalRows = 0;
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT artifact, row_count, row_selection
                FROM confirmation_receipt_artifact
                WHERE receipt_id = ?
                ORDER BY artifact
                """)) {
            statement.setString(1, header.id().value());
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    String artifact = resultSet.getString("artifact");
                    DataframeArtifactSchema schema = schemas.get(artifact);
                    if (schema == null) {
                        throw new IocExtractorException(
                                "Complete receipt references unknown artifact: " + artifact);
                    }
                    var rows = new JdbcReceiptRowSource(dataSource, schema, header.id(), resultSet.getInt("row_count"));
                    rows.validateCount(connection);
                    if (rows.size() != resultSet.getInt("row_count")) {
                        throw new IocExtractorException(
                                "Complete receipt row count mismatch for artifact: " + artifact);
                    }
                    totalRows = Math.addExact(totalRows, rows.size());
                    artifacts.add(new ConfirmationReceiptArtifact(
                            artifact, publicHeader(schema), rows,
                            RowSelection.valueOf(resultSet.getString("row_selection"))));
                }
            }
        }
        if (artifacts.size() != header.expectedArtifacts() || totalRows != header.rowCount()) {
            throw new IocExtractorException("Complete receipt structural totals do not match its header");
        }
        return List.copyOf(artifacts);
    }

    private int purgeReceipts(Connection connection,
                              EffectiveTime asOf,
                              int batchSize) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                DELETE FROM confirmation_receipt
                WHERE receipt_id IN (
                    SELECT r.receipt_id
                    FROM confirmation_receipt r
                    LEFT JOIN confirmation_receipt_artifact a ON a.receipt_id = r.receipt_id
                    WHERE NOT EXISTS (SELECT 1 FROM document_confirmation_receipt_pin p WHERE p.receipt_id = r.receipt_id)
                      AND NOT EXISTS (
                          SELECT 1 FROM canonical_observation o
                          WHERE o.observation_id = substr(r.receipt_id, 9)
                            AND ('receipt:' || o.observation_id) = r.receipt_id
                            AND o.document_lifecycle = 1 AND o.state = 'OPEN')
                      AND ((r.state = 'COMPLETE' AND r.purge_after_ms <= ?)
                        OR (r.state = 'STAGING' AND a.staged_at_ms <= ?))
                    GROUP BY r.receipt_id
                    ORDER BY COALESCE(r.purge_after_ms, MIN(a.staged_at_ms)), r.receipt_id
                    LIMIT ?
                )
                """)) {
            statement.setLong(1, asOf.value().toEpochMilli());
            statement.setLong(2, asOf.value().minus(stagingRetention).toEpochMilli());
            statement.setInt(3, batchSize);
            return statement.executeUpdate();
        }
    }

    private void purgeObservations(Connection connection,
                                   EffectiveTime asOf,
                                   int batchSize) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                DELETE FROM canonical_observation
                WHERE observation_id IN (
                    SELECT observation_id
                    FROM canonical_observation
                    WHERE state = 'TERMINAL' AND purge_after_ms <= ?
                    ORDER BY purge_after_ms, observation_id
                    LIMIT ?
                )
                """)) {
            statement.setLong(1, asOf.value().toEpochMilli());
            statement.setInt(2, batchSize);
            statement.executeUpdate();
        }
    }

    private boolean hasExpiredReceipts(Connection connection, EffectiveTime asOf) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT 1
                FROM confirmation_receipt r
                LEFT JOIN confirmation_receipt_artifact a ON a.receipt_id = r.receipt_id
                WHERE NOT EXISTS (SELECT 1 FROM document_confirmation_receipt_pin p WHERE p.receipt_id = r.receipt_id)
                  AND NOT EXISTS (
                      SELECT 1 FROM canonical_observation o
                      WHERE o.observation_id = substr(r.receipt_id, 9)
                        AND ('receipt:' || o.observation_id) = r.receipt_id
                        AND o.document_lifecycle = 1 AND o.state = 'OPEN')
                  AND ((r.state = 'COMPLETE' AND r.purge_after_ms <= ?)
                    OR (r.state = 'STAGING' AND a.staged_at_ms <= ?))
                LIMIT 1
                """)) {
            statement.setLong(1, asOf.value().toEpochMilli());
            statement.setLong(2, asOf.value().minus(stagingRetention).toEpochMilli());
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private boolean isTerminal(Connection connection, ObservationId observationId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT state FROM canonical_observation WHERE observation_id = ?")) {
            statement.setString(1, observationId.value());
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() && "TERMINAL".equals(resultSet.getString(1));
            }
        }
    }

    private List<String> publicHeader(DataframeArtifactSchema schema) {
        return schema.columns().stream().map(DataframeColumn::name).toList();
    }

    private record ReceiptHeader(ConfirmationReceiptId id, int expectedArtifacts, long rowCount) {
    }
}
