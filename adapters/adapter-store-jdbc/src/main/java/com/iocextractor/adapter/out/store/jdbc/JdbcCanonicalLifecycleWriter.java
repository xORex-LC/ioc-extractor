package com.iocextractor.adapter.out.store.jdbc;

import com.iocextractor.application.port.out.artifact.RowSource;
import com.iocextractor.application.artifact.ArtifactIdReservation;
import com.iocextractor.application.artifact.ArtifactIdentityDefinition;
import com.iocextractor.application.artifact.CanonicalRecordMutationKind;
import com.iocextractor.application.artifact.lifecycle.CanonicalArtifactConfirmation;
import com.iocextractor.application.artifact.lifecycle.CanonicalRecordConfirmation;
import com.iocextractor.application.artifact.lifecycle.EffectiveTime;
import com.iocextractor.application.artifact.lifecycle.LifecycleWriteResult;
import com.iocextractor.application.artifact.lifecycle.ProjectionGeneration;
import com.iocextractor.application.artifact.lifecycle.RecordValidityPolicy;
import com.iocextractor.application.artifact.lifecycle.ValidityDecision;
import com.iocextractor.application.artifact.lifecycle.LifecycleTimeSource;
import com.iocextractor.application.port.out.artifact.lifecycle.CanonicalArtifactWriter;
import com.iocextractor.common.IocExtractorException;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * SQLite canonical confirmation transaction for active record lifecycles.
 *
 * <p>Never-reusable public and lifecycle identities are reserved before the
 * canonical transaction. The transaction then serializes with expiration,
 * samples one effective time, and atomically commits rows, provenance,
 * receipt staging, observation idempotency, revision and projection work.
 */
public final class JdbcCanonicalLifecycleWriter implements CanonicalArtifactWriter {

    private final DataSource dataSource;
    private final Map<String, DataframeArtifactSchema> schemas;
    private final Map<String, JdbcArtifactIdAllocator> publicIdAllocators;
    private final JdbcLifecycleIdAllocator lifecycleIdAllocator;
    private final JdbcCanonicalMutationEngine mutationEngine;
    private final JdbcConfirmationReceiptWriter receiptWriter;
    private final ConnectionTimeSource timeSource;
    private final RecordValidityPolicy validityPolicy;
    private final JdbcLifecycleTransactionObserver transactionObserver;
    private final JdbcWriterAdmission writerAdmission;

    /**
     * Creates durable ID allocators for a standalone caller. Production passes
     * its shared admission and lifecycle clock through the corresponding overload.
     */
    public JdbcCanonicalLifecycleWriter(DataSource dataSource,
                                        List<DataframeArtifactSchema> schemas,
                                        List<ArtifactIdAllocatorDefinition> publicIdDefinitions,
                                        LifecycleTimeSource timeSource,
                                        RecordValidityPolicy validityPolicy,
                                        java.time.Clock allocatorClock) {
        this(dataSource, schemas, publicIdDefinitions,
                (ConnectionTimeSource) ignored -> Objects.requireNonNull(timeSource, "timeSource").now(),
                validityPolicy, allocatorClock, JdbcLifecycleTransactionObserver.NOOP, List.of(),
                new JdbcWriterAdmission());
    }

    /** Creates a testable writer with an explicit lifecycle time source and key catalog. */
    public JdbcCanonicalLifecycleWriter(DataSource dataSource,
                                        List<DataframeArtifactSchema> schemas,
                                        List<ArtifactIdAllocatorDefinition> publicIdDefinitions,
                                        LifecycleTimeSource timeSource,
                                        RecordValidityPolicy validityPolicy,
                                        java.time.Clock allocatorClock,
                                        List<ArtifactIdentityDefinition> identityDefinitions) {
        this(dataSource, schemas, publicIdDefinitions,
                (ConnectionTimeSource) ignored -> Objects.requireNonNull(timeSource, "timeSource").now(),
                validityPolicy, allocatorClock, JdbcLifecycleTransactionObserver.NOOP,
                identityDefinitions, new JdbcWriterAdmission());
    }

    /** Creates a writer that advances clock high-water in the canonical transaction. */
    public JdbcCanonicalLifecycleWriter(DataSource dataSource,
                                        List<DataframeArtifactSchema> schemas,
                                        List<ArtifactIdAllocatorDefinition> publicIdDefinitions,
                                        JdbcLifecycleClock timeSource,
                                        RecordValidityPolicy validityPolicy,
                                        java.time.Clock allocatorClock) {
        this(dataSource, schemas, publicIdDefinitions,
                (ConnectionTimeSource) Objects.requireNonNull(timeSource, "timeSource")::now,
                validityPolicy, allocatorClock, JdbcLifecycleTransactionObserver.NOOP, List.of(),
                new JdbcWriterAdmission());
    }

    /** Creates a writer backed by the shared versioned match and mutation kernel. */
    public JdbcCanonicalLifecycleWriter(DataSource dataSource,
                                        List<DataframeArtifactSchema> schemas,
                                        List<ArtifactIdAllocatorDefinition> publicIdDefinitions,
                                        JdbcLifecycleClock timeSource,
                                        RecordValidityPolicy validityPolicy,
                                        java.time.Clock allocatorClock,
                                        List<ArtifactIdentityDefinition> identityDefinitions) {
        this(dataSource, schemas, publicIdDefinitions,
                (ConnectionTimeSource) Objects.requireNonNull(timeSource, "timeSource")::now,
                validityPolicy, allocatorClock, JdbcLifecycleTransactionObserver.NOOP,
                identityDefinitions, new JdbcWriterAdmission());
    }

    /** Creates a writer participating in one composition-root writer admission. */
    public JdbcCanonicalLifecycleWriter(DataSource dataSource,
                                        List<DataframeArtifactSchema> schemas,
                                        List<ArtifactIdAllocatorDefinition> publicIdDefinitions,
                                        JdbcLifecycleClock timeSource,
                                        RecordValidityPolicy validityPolicy,
                                        java.time.Clock allocatorClock,
                                        List<ArtifactIdentityDefinition> identityDefinitions,
                                        JdbcWriterAdmission writerAdmission) {
        this(dataSource, schemas, publicIdDefinitions,
                (ConnectionTimeSource) Objects.requireNonNull(timeSource, "timeSource")::now,
                validityPolicy, allocatorClock, JdbcLifecycleTransactionObserver.NOOP,
                identityDefinitions, writerAdmission);
    }

    JdbcCanonicalLifecycleWriter(DataSource dataSource,
                                 List<DataframeArtifactSchema> schemas,
                                 List<ArtifactIdAllocatorDefinition> publicIdDefinitions,
                                 LifecycleTimeSource timeSource,
                                 RecordValidityPolicy validityPolicy,
                                 java.time.Clock allocatorClock,
                                 JdbcLifecycleTransactionObserver transactionObserver) {
        this(dataSource, schemas, publicIdDefinitions,
                (ConnectionTimeSource) ignored -> Objects.requireNonNull(timeSource, "timeSource").now(),
                validityPolicy, allocatorClock, transactionObserver, List.of(),
                new JdbcWriterAdmission());
    }

    private JdbcCanonicalLifecycleWriter(DataSource dataSource,
                                         List<DataframeArtifactSchema> schemas,
                                         List<ArtifactIdAllocatorDefinition> publicIdDefinitions,
                                         ConnectionTimeSource timeSource,
                                         RecordValidityPolicy validityPolicy,
                                         java.time.Clock allocatorClock,
                                         JdbcLifecycleTransactionObserver transactionObserver,
                                         List<ArtifactIdentityDefinition> identityDefinitions,
                                         JdbcWriterAdmission writerAdmission) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
        this.schemas = schemasByName(schemas);
        this.timeSource = Objects.requireNonNull(timeSource, "timeSource");
        this.validityPolicy = Objects.requireNonNull(validityPolicy, "validityPolicy");
        this.transactionObserver = Objects.requireNonNull(transactionObserver, "transactionObserver");
        this.writerAdmission = Objects.requireNonNull(writerAdmission, "writerAdmission");
        this.lifecycleIdAllocator = new JdbcLifecycleIdAllocator(dataSource, allocatorClock);
        this.mutationEngine = new JdbcCanonicalMutationEngine(dataSource, schemas, identityDefinitions);
        this.receiptWriter = new JdbcConfirmationReceiptWriter(this.schemas);
        this.publicIdAllocators = initializePublicIdAllocators(publicIdDefinitions, allocatorClock, dataSource);
    }

    @Override
    public LifecycleWriteResult confirm(CanonicalArtifactConfirmation confirmation) {
        Objects.requireNonNull(confirmation, "confirmation");
        DataframeArtifactSchema schema = requireCommand(confirmation);
        Optional<LifecycleWriteResult> prior = loadCommitted(confirmation);
        if (prior.isPresent()) {
            return prior.orElseThrow();
        }
        boolean repeatedKeys = validateRows(confirmation, schema);
        ReservedIds ids = reserveWorstCase(schema, confirmation.records());
        return writerAdmission.execute(() -> confirmAdmitted(schema, confirmation, ids, repeatedKeys));
    }

    private LifecycleWriteResult confirmAdmitted(DataframeArtifactSchema schema,
                                                  CanonicalArtifactConfirmation confirmation,
                                                  ReservedIds ids, boolean repeatedKeys) {
        try (Connection connection = dataSource.getConnection()) {
            if (!repeatedKeys) {
                return confirm(connection, schema, confirmation, ids, false);
            }
            int tempStore = useDiskTemp(connection);
            Throwable primary = null;
            try {
                return confirm(connection, schema, confirmation, ids, true);
            } catch (SQLException | RuntimeException | Error failure) {
                primary = failure;
                throw failure;
            } finally {
                restoreTempStore(connection, tempStore, primary);
            }
        } catch (IocExtractorException e) {
            throw e;
        } catch (SQLException | RuntimeException e) {
            throw new IocExtractorException(
                    "Failed lifecycle confirmation for artifact: " + confirmation.artifactName(), e);
        }
    }

    private LifecycleWriteResult confirm(Connection connection,
                                         DataframeArtifactSchema schema,
                                         CanonicalArtifactConfirmation confirmation,
                                         ReservedIds ids, boolean repeatedKeys) throws SQLException {
        boolean previousAutoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        Throwable failure = null;
        try {
            JdbcLifecycleTransactions.acquireActiveWriteOwnership(
                    connection,
                    confirmation.artifactName(),
                    JdbcLifecycleTransactionObserver.Operation.CONFIRM,
                    transactionObserver);
            Optional<LifecycleWriteResult> raced = loadCommitted(connection, confirmation);
            if (raced.isPresent()) {
                connection.commit();
                return raced.orElseThrow();
            }

            EffectiveTime asOf = Objects.requireNonNull(
                    timeSource.now(connection), "lifecycle effective time");
            ValidityDecision validity = validityPolicy.decide(asOf).requireValidAt(asOf);
            var document = confirmation.documentWrite();
            JdbcDocumentCommitMarkers.ensureWritableObservation(connection,
                    confirmation.observationId(), confirmation.sourceKey(), epochMillis(asOf), document);
            var records = JdbcRowSources.onConnection(confirmation.records(), connection);
            boolean hasOrderedFields = records.anyMatch(record -> !record.preparedRow().orderedFieldPositions().isEmpty());
            if (hasOrderedFields && document == null) {
                mutationEngine.validateRegistration(connection,
                        Objects.requireNonNull(confirmation.registration(),
                                "ordered confirmation registration"));
            }

            var counts = applyRows(connection, schema, confirmation, ids, records, asOf, validity, repeatedKeys);
            int changedPublicRows = Math.addExact(Math.addExact(counts.created, counts.restarted), counts.updated);
            long revision = changedPublicRows == 0
                    ? currentRevision(connection, schema.artifactName())
                    : bumpRevision(connection, schema.artifactName(), asOf.value().toString());
            ProjectionGeneration generation = projectionGeneration(connection, schema.artifactName(), asOf,
                    changedPublicRows > 0, document != null);

            insertCommitMarker(connection, confirmation, asOf, counts.created, counts.renewed, counts.restarted,
                    counts.updated, counts.metadataOnly, revision, generation);
            receiptWriter.stageAndPublishIfComplete(connection, schema, confirmation, asOf);
            connection.commit();
            return new LifecycleWriteResult(
                    confirmation.observationId(), confirmation.artifactName(), asOf,
                    counts.created, counts.renewed, counts.restarted, counts.updated, counts.metadataOnly,
                    revision, generation, false);
        } catch (SQLException | RuntimeException | Error e) {
            failure = e;
            JdbcLifecycleTransactions.rollback(connection, e);
            throw e;
        } finally {
            JdbcLifecycleTransactions.restoreAutoCommit(connection, previousAutoCommit, failure);
        }
    }

    private ConfirmationCounts applyRows(Connection connection, DataframeArtifactSchema schema,
            CanonicalArtifactConfirmation confirmation, ReservedIds ids, RowSource<CanonicalRecordConfirmation> records,
            EffectiveTime asOf, ValidityDecision validity, boolean repeatedKeys) throws SQLException {
        var counts = new ConfirmationCounts();
        int publicOffset = 0;
        int lifecycleOffset = 0;
        try (var groups = repeatedKeys ? new JdbcRetainedConfirmationGroups(connection) : null;
             var session = mutationEngine.openSession(connection, schema, asOf, validity);
             var cursor = records.open()) {
            while (cursor.next()) {
                var record = cursor.value();
                String key = record.rowKey().value();
                var target = groups == null ? null : groups.target(key);
                if (target != null) {
                    var outcome = session.repeat(confirmation.sourceKey(), record, target, confirmation.registration());
                    groups.repeated(key, outcome);
                    continue;
                }
                var outcome = session.confirm(confirmation.sourceKey(), record, ids.publicId(publicOffset, record),
                        ids.lifecycleIds().idAt(lifecycleOffset), confirmation.registration());
                if (outcome.kind() == CanonicalRecordMutationKind.INSERTED
                        || outcome.kind() == CanonicalRecordMutationKind.RESTARTED) {
                    publicOffset += publicIdIncrement(record);
                    lifecycleOffset++;
                }
                if (groups == null) {
                    counts.add(outcome.kind(), outcome.metadataMutation() && !outcome.publicMutation(), 1);
                } else {
                    groups.first(key, outcome);
                }
            }
            if (groups != null) {
                groups.addCounts(counts);
            }
        }
        return counts;
    }

    /** Aggregates mutually exclusive canonical dispositions, independent of receipt row counts. */
    static final class ConfirmationCounts {
        private int created;
        private int renewed;
        private int restarted;
        private int updated;
        private int metadataOnly;

        void add(CanonicalRecordMutationKind kind, boolean metadataChange, int count) {
            switch (kind) {
                case INSERTED -> created = Math.addExact(created, count);
                case TTL_CONFIRMED -> renewed = Math.addExact(renewed, count);
                case RESTARTED -> restarted = Math.addExact(restarted, count);
                case UPDATED -> updated = Math.addExact(updated, count);
                default -> throw new IocExtractorException("Unexpected ordinary-ingest mutation outcome: " + kind);
            }
            if (metadataChange) {
                metadataOnly = Math.addExact(metadataOnly, count);
            }
        }
    }

    private DataframeArtifactSchema requireCommand(CanonicalArtifactConfirmation confirmation) {
        DataframeArtifactSchema schema = schemas.get(confirmation.artifactName());
        if (schema == null) {
            throw new IocExtractorException("Unknown dataframe artifact: " + confirmation.artifactName());
        }
        List<String> expectedHeader = publicHeader(schema);
        if (!expectedHeader.equals(confirmation.header())) {
            throw new IllegalArgumentException("Canonical confirmation header does not match artifact schema: "
                    + confirmation.artifactName());
        }
        return schema;
    }

    private boolean validateRows(CanonicalArtifactConfirmation confirmation, DataframeArtifactSchema schema) {
        try (var connection = dataSource.getConnection()) {
            int tempStore = useDiskTemp(connection);
            boolean autoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            Throwable validationFailure = null;
            try {
                boolean repeated = JdbcConfirmationValidator.validate(connection, confirmation,
                        publicHeader(schema).contains("id"), mutationEngine.keyResolver());
                connection.commit();
                return repeated;
            } catch (SQLException | RuntimeException | Error failure) {
                validationFailure = failure;
                JdbcLifecycleTransactions.rollback(connection, failure);
                throw failure;
            } finally {
                restoreValidationConnection(connection, autoCommit, tempStore, validationFailure);
            }
        } catch (SQLException failure) {
            throw new IocExtractorException("Cannot validate streamed confirmation", failure);
        }
    }

    // This pool lease is exclusive. Switching temp_store discards all operation-owned TEMP objects.
    private static int useDiskTemp(Connection connection) throws SQLException {
        int prior;
        try (var pragma = connection.createStatement(); var result = pragma.executeQuery("PRAGMA temp_store")) {
            result.next();
            prior = result.getInt(1);
        }
        try (var pragma = connection.createStatement()) {
            pragma.execute("PRAGMA temp_store=FILE");
        }
        return prior;
    }

    private static void restoreTempStore(Connection connection, int tempStore, Throwable primary) throws SQLException {
        try (var pragma = connection.createStatement()) {
            pragma.execute("PRAGMA temp_store=" + tempStore);
        } catch (SQLException failure) {
            if (primary == null) {
                throw failure;
            }
            primary.addSuppressed(failure);
        }
    }

    private void restoreValidationConnection(Connection connection, boolean autoCommit,
            int tempStore, Throwable original) throws SQLException {
        SQLException failure = null;
        try { JdbcLifecycleTransactions.restoreAutoCommit(connection, autoCommit, null); }
        catch (SQLException restoreFailure) { failure = restoreFailure; }
        try { restoreTempStore(connection, tempStore, null); }
        catch (SQLException restoreFailure) {
            if (failure == null) { failure = restoreFailure; }
            else { failure.addSuppressed(restoreFailure); }
        }
        if (failure != null) {
            if (original == null) { throw failure; }
            original.addSuppressed(failure);
        }
    }

    private ReservedIds reserveWorstCase(DataframeArtifactSchema schema,
                                         RowSource<CanonicalRecordConfirmation> records) {
        int[] publicRows = {0};
        records.forEach(record -> { if (record.preparedRow().idColumn().isPresent()) { publicRows[0]++; } });
        int publicCount = publicRows[0];
        ArtifactIdReservation publicIds = null;
        if (publicCount > 0) {
            JdbcArtifactIdAllocator allocator = publicIdAllocators.get(schema.artifactName());
            if (allocator == null) {
                throw new IocExtractorException(
                        "Public id allocator is not configured for artifact: " + schema.artifactName());
            }
            publicIds = writerAdmission.execute(JdbcWriterAdmission.OperationClass.CONTROL,
                    () -> allocator.reserve(schema.artifactName(), publicCount));
        }
        return new ReservedIds(publicIds, writerAdmission.execute(JdbcWriterAdmission.OperationClass.CONTROL,
                () -> lifecycleIdAllocator.reserve(records.size())));
    }

    Optional<LifecycleWriteResult> loadCommitted(CanonicalArtifactConfirmation confirmation) {
        try (Connection connection = dataSource.getConnection()) {
            return loadCommitted(connection, confirmation);
        } catch (SQLException e) {
            throw new IocExtractorException("Failed to inspect canonical observation commit", e);
        }
    }

    private Optional<LifecycleWriteResult> loadCommitted(Connection connection,
                                                         CanonicalArtifactConfirmation confirmation)
            throws SQLException {
        if (confirmation.documentWrite() != null) {
            mutationEngine.validateRegistration(connection, confirmation.documentWrite().registration());
        }
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT c.artifact, c.effective_as_of_ms, c.inserted, c.renewed, c.restarted,
                       c.updated, c.metadata_only,
                       c.artifact_revision, c.projection_generation, o.source_key, o.state,
                       o.document_plan_id, o.document_lifecycle
                FROM canonical_observation o
                LEFT JOIN canonical_observation_commit c ON o.observation_id = c.observation_id AND c.artifact = ?
                WHERE o.observation_id = ?
                """)) {
            statement.setString(1, confirmation.artifactName());
            statement.setString(2, confirmation.observationId().value());
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                JdbcDocumentCommitMarkers.verifyIdentity(
                        resultSet, confirmation.sourceKey(), confirmation.documentWrite());
                if (resultSet.getString("artifact") == null) {
                    if (!"OPEN".equals(resultSet.getString("state"))) {
                        throw new IocExtractorException("Canonical observation identity is not writable");
                    }
                    return Optional.empty();
                }
                return Optional.of(new LifecycleWriteResult(
                        confirmation.observationId(),
                        confirmation.artifactName(),
                        EffectiveTime.at(Instant.ofEpochMilli(resultSet.getLong("effective_as_of_ms"))),
                        resultSet.getInt("inserted"),
                        resultSet.getInt("renewed"),
                        resultSet.getInt("restarted"),
                        resultSet.getInt("updated"),
                        resultSet.getInt("metadata_only"),
                        resultSet.getLong("artifact_revision"),
                        new ProjectionGeneration(resultSet.getLong("projection_generation")),
                        true));
            }
        }
    }

    private void insertCommitMarker(Connection connection,
                                    CanonicalArtifactConfirmation confirmation,
                                    EffectiveTime asOf,
                                    int created,
                                    int renewed,
                                    int restarted,
                                    int updated,
                                    int metadataOnly,
                                    long revision,
                                    ProjectionGeneration generation) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO canonical_observation_commit(
                    observation_id, artifact, committed_at_ms, effective_as_of_ms,
                    inserted, renewed, restarted, updated, metadata_only,
                    artifact_revision, projection_generation)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, confirmation.observationId().value());
            statement.setString(2, confirmation.artifactName());
            statement.setLong(3, epochMillis(asOf));
            statement.setLong(4, epochMillis(asOf));
            statement.setInt(5, created);
            statement.setInt(6, renewed);
            statement.setInt(7, restarted);
            statement.setInt(8, updated);
            statement.setInt(9, metadataOnly);
            statement.setLong(10, revision);
            statement.setLong(11, generation.value());
            statement.executeUpdate();
        }
    }

    private long bumpRevision(Connection connection, String artifact, String changedAt) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO artifact_revision(artifact, revision, changed_at)
                VALUES (?, 1, ?)
                ON CONFLICT(artifact) DO UPDATE SET
                    revision = artifact_revision.revision + 1,
                    changed_at = excluded.changed_at
                """)) {
            statement.setString(1, artifact);
            statement.setString(2, changedAt);
            statement.executeUpdate();
        }
        return currentRevision(connection, artifact);
    }

    private long currentRevision(Connection connection, String artifact) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT revision FROM artifact_revision WHERE artifact = ?")) {
            statement.setString(1, artifact);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getLong(1) : 0L;
            }
        }
    }

    private ProjectionGeneration projectionGeneration(Connection connection, String artifact, EffectiveTime asOf,
                                                       boolean publicRowsChanged, boolean managed) throws SQLException {
        if (!publicRowsChanged) {
            var current = currentProjectionGeneration(connection, artifact);
            if (!managed || current.value() > 0) {
                return current;
            }
        }
        return JdbcDocumentCommitMarkers.advanceProjectionGeneration(connection, artifact, epochMillis(asOf));
    }

    private ProjectionGeneration currentProjectionGeneration(Connection connection, String artifact)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT required_generation FROM artifact_projection_state WHERE artifact = ?")) {
            statement.setString(1, artifact);
            try (ResultSet resultSet = statement.executeQuery()) {
                return new ProjectionGeneration(resultSet.next() ? resultSet.getLong(1) : 0L);
            }
        }
    }

    // Construct writers before intake: initialization writes allocator epochs.
    // Runtime reservations use shared admission; dynamic construction is not a scheduling path.
    private Map<String, JdbcArtifactIdAllocator> initializePublicIdAllocators(
            List<ArtifactIdAllocatorDefinition> definitions,
            java.time.Clock allocatorClock,
            DataSource reservationDataSource) {
        Objects.requireNonNull(definitions, "publicIdDefinitions");
        Map<String, JdbcArtifactIdAllocator> allocators = new LinkedHashMap<>();
        for (ArtifactIdAllocatorDefinition definition : definitions) {
            Objects.requireNonNull(definition, "publicIdDefinitions element");
            DataframeArtifactSchema schema = schemas.get(definition.artifact());
            if (schema == null || !publicHeader(schema).contains("id")) {
                throw new IllegalArgumentException(
                        "Public id allocator does not match an id-bearing artifact: " + definition.artifact());
            }
            JdbcArtifactIdAllocator allocator = new JdbcArtifactIdAllocator(reservationDataSource, allocatorClock);
            allocator.ensureInitialized(definition);
            if (allocators.put(definition.artifact(), allocator) != null) {
                throw new IllegalArgumentException(
                        "Duplicate public id allocator definition: " + definition.artifact());
            }
        }
        return Map.copyOf(allocators);
    }

    private Map<String, DataframeArtifactSchema> schemasByName(List<DataframeArtifactSchema> source) {
        Objects.requireNonNull(source, "schemas");
        Map<String, DataframeArtifactSchema> result = new LinkedHashMap<>();
        for (DataframeArtifactSchema schema : source) {
            if (result.put(schema.artifactName(), schema) != null) {
                throw new IllegalArgumentException("Duplicate dataframe artifact schema: " + schema.artifactName());
            }
        }
        return Map.copyOf(result);
    }

    private List<String> publicHeader(DataframeArtifactSchema schema) {
        return schema.columns().stream().map(DataframeColumn::name).toList();
    }

    private int publicIdIncrement(CanonicalRecordConfirmation record) {
        return record.preparedRow().idColumn().isPresent() ? 1 : 0;
    }

    private long epochMillis(EffectiveTime time) {
        return time.value().toEpochMilli();
    }

    @FunctionalInterface
    interface ConnectionTimeSource {
        EffectiveTime now(Connection connection) throws SQLException;
    }

    private record ReservedIds(ArtifactIdReservation publicIds, LifecycleIdReservation lifecycleIds) {

        private ReservedIds {
            Objects.requireNonNull(lifecycleIds, "lifecycleIds");
        }

        private Long publicId(int offset, CanonicalRecordConfirmation record) {
            if (record.preparedRow().idColumn().isEmpty()) {
                return null;
            }
            if (publicIds == null) {
                throw new IllegalStateException("Public id reservation is missing");
            }
            return publicIds.idAt(offset);
        }
    }
}
