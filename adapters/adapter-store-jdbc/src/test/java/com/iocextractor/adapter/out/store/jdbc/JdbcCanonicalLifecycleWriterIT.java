package com.iocextractor.adapter.out.store.jdbc;

import com.iocextractor.application.tck.junit.IntegrationTest;
import com.iocextractor.application.artifact.ArtifactIdStrategy;
import com.iocextractor.application.artifact.ArtifactIdentityDefinition;
import com.iocextractor.application.artifact.CanonicalArtifactIdentityResolver;
import com.iocextractor.application.artifact.CanonicalKeyDefinition;
import com.iocextractor.application.artifact.CanonicalKeyMode;
import com.iocextractor.application.artifact.ArtifactRow;
import com.iocextractor.application.artifact.ArtifactRowKey;
import com.iocextractor.application.artifact.DocumentArtifactCommit;
import com.iocextractor.application.artifact.DocumentWriteIdentity;
import com.iocextractor.application.artifact.PreparedArtifactRow;
import com.iocextractor.application.artifact.lifecycle.CanonicalArtifactConfirmation;
import com.iocextractor.application.artifact.lifecycle.CanonicalRecordConfirmation;
import com.iocextractor.application.artifact.lifecycle.ConfirmationReceiptContext;
import com.iocextractor.application.artifact.lifecycle.ConfirmationReceiptId;
import com.iocextractor.application.artifact.lifecycle.EffectiveTime;
import com.iocextractor.application.artifact.lifecycle.FixedRecordValidityPolicy;
import com.iocextractor.application.artifact.lifecycle.LifecycleTimeSource;
import com.iocextractor.application.artifact.lifecycle.ObservationId;
import com.iocextractor.application.artifact.lifecycle.ProjectionGeneration;
import com.iocextractor.application.observation.ObservationOrigin;
import com.iocextractor.application.observation.OccurrencePosition;
import com.iocextractor.application.observation.RegisteredObservation;
import com.iocextractor.application.port.out.artifact.RowSource;
import com.iocextractor.common.IocExtractorException;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
class JdbcCanonicalLifecycleWriterIT {

    private static final Instant START = Instant.parse("2026-08-16T00:00:00Z");
    private static final Duration TTL = Duration.ofHours(1);
    private static final Clock ALLOCATOR_CLOCK = Clock.fixed(START, ZoneOffset.UTC);

    @TempDir
    Path tempDir;

    private HikariDataSource dataSource;
    private List<DataframeArtifactSchema> schemas;
    private MutableTimeSource timeSource;

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(ints = {2048, 262144})
    void opaqueReceiptIdentitiesPreservePositionsAcrossByteBoundedBatchFlushes(int identityLength) {
        var id = "r".repeat(identityLength);
        var context = receipt(id, 1);
        var records = new ArrayList<CanonicalRecordConfirmation>();
        int count = identityLength > 65536 ? 1 : 130;
        for (int ordinal = 0; ordinal < count; ordinal++) {
            var original = row("wide-" + ordinal, "wide-" + ordinal + ".example");
            records.add(new CanonicalRecordConfirmation(original.rowKey(), new PreparedArtifactRow(
                    original.preparedRow().template(), Optional.of("id"), Map.of("value", new OccurrencePosition(ordinal)))));
        }

        var registration = new JdbcObservationRegistrationStore(dataSource, ALLOCATOR_CLOCK)
                .registerNew(new ObservationId("wide-receipt"), ObservationOrigin.DOCUMENT);
        writer(JdbcLifecycleTransactionObserver.NOOP).confirm(new CanonicalArtifactConfirmation(registration.observationId(),
                "source-key", context, "masks", List.of("id", "value", "source", "time_first_seen", "time_last_seen"),
                records, registration));

        var recovered = new JdbcConfirmationReceiptStore(dataSource, schemas, Duration.ofDays(30))
                .findComplete("source-key", "policy-v1", EffectiveTime.at(START)).orElseThrow();
        assertThat(recovered.id().value()).isEqualTo(id);
        try (var rows = recovered.artifacts().getFirst().records().open()) {
            for (int ordinal = 0; ordinal < count; ordinal++) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.value().preparedRow().orderedFieldPositions()).containsEntry("value", new OccurrencePosition(ordinal));
                assertThat(rows.value().preparedRow().template().value("value")).isEqualTo("wide-" + ordinal + ".example");
            }
            assertThat(rows.next()).isFalse();
        }
    }

    @Test
    void alteredSharedReceiptIdentityCannotCommitTheRemainingArtifact() throws Exception {
        var writer = writer(JdbcLifecycleTransactionObserver.NOOP);
        var receipt = receipt("altered-header", 2);
        writer.confirm(command("header-first", "masks", receipt, row("a", "a")));
        for (String alteration : List.of("source_key='other'", "processing_policy_fingerprint='other'",
                "expected_artifacts=3", "payload_version=1", "state='COMPLETE',completed_at_ms=1,purge_after_ms=2")) {
            execute("UPDATE confirmation_receipt SET " + alteration + " WHERE receipt_id='altered-header'");
            assertThatThrownBy(() -> writer.confirm(command("header-second", "hashes", receipt, row("b", "b"))))
                    .hasMessage("Confirmation receipt identity is not writable");
            assertThat(queryLong("SELECT COUNT(*) FROM hashes")).isZero();
            assertThat(queryLong("SELECT COUNT(*) FROM confirmation_receipt_artifact WHERE receipt_id='altered-header'")).isOne();
            execute("UPDATE confirmation_receipt SET source_key='source-key', processing_policy_fingerprint='policy-v1',"
                    + " expected_artifacts=2, payload_version=2, state='STAGING',completed_at_ms=NULL,purge_after_ms=NULL WHERE receipt_id='altered-header'");
        }
        assertThat(writer.confirm(command("header-second", "hashes", receipt, row("b", "b"))).created()).isOne();
    }

    @Test
    void corruptedMarkersAndTypedRowsPreventReceiptPublicationAndRollBackTheLastArtifact() throws Exception {
        var writer = writer(JdbcLifecycleTransactionObserver.NOOP);
        String[] failures = {"Confirmation receipt has too many artifact markers",
                "Confirmation receipt row total does not match markers",
                "Receipt references an unknown artifact: ghost",
                "Typed confirmation receipt row count does not match marker: masks"};
        for (int scenario = 0; scenario < failures.length; scenario++) {
            String id = "corrupt-markers-" + scenario;
            writer.confirm(command(id + "-first", "masks", receipt(id, 2), row("a-" + scenario, "a")));
            int expected = scenario == 0 ? 1 : scenario == 2 ? 3 : 2;
            if (scenario == 0) { execute("UPDATE confirmation_receipt SET expected_artifacts=1 WHERE receipt_id='" + id + "'"); }
            if (scenario == 1) { execute("UPDATE confirmation_receipt SET row_count=2 WHERE receipt_id='" + id + "'"); }
            if (scenario == 2) {
                execute("UPDATE confirmation_receipt SET expected_artifacts=3 WHERE receipt_id='" + id + "'");
                execute("INSERT INTO confirmation_receipt_artifact(receipt_id,artifact,row_count,staged_at_ms) VALUES ('" + id + "','ghost',0,0)");
            }
            if (scenario == 3) { execute("DELETE FROM masks_receipt_rows WHERE receipt_id='" + id + "'"); }
            var completing = command(id + "-last", "hashes", receipt(id, expected), row("b-" + scenario, "b"));
            String reason = failures[scenario];
            assertThatThrownBy(() -> writer.confirm(completing)).hasMessage(reason);
            assertThat(queryLong("SELECT COUNT(*) FROM hashes")).isZero();
            assertThat(queryLong("SELECT COUNT(*) FROM hashes_receipt_rows")).isZero();
            assertThat(queryString("SELECT state FROM confirmation_receipt WHERE receipt_id='" + id + "'")).isEqualTo("STAGING");
        }
    }

    @Test
    void completeReceiptReaderRejectsUnknownArtifactsAndContradictoryTotals() throws Exception {
        writer(JdbcLifecycleTransactionObserver.NOOP).confirm(command("read-corrupt", "masks", receipt("read-corrupt", 1), row("a", "a")));
        var store = new JdbcConfirmationReceiptStore(dataSource, schemas);
        for (String alteration : List.of("expected_artifacts=2", "row_count=2")) {
            execute("UPDATE confirmation_receipt SET " + alteration + " WHERE receipt_id='read-corrupt'");
            assertThatThrownBy(() -> store.findComplete("source-key", "policy-v1", EffectiveTime.at(START)))
                    .hasMessage("Complete receipt structural totals do not match its header");
            execute("UPDATE confirmation_receipt SET expected_artifacts=1,row_count=1 WHERE receipt_id='read-corrupt'");
        }
        execute("UPDATE confirmation_receipt_artifact SET artifact='unknown' WHERE receipt_id='read-corrupt'");
        assertThatThrownBy(() -> store.findComplete("source-key", "policy-v1", EffectiveTime.at(START)))
                .hasMessage("Complete receipt references unknown artifact: unknown");
        assertThat(dataSource.getHikariPoolMXBean().getActiveConnections()).isZero();
    }

    @Test
    void receiptRetentionRejectsInvalidBudgetsAndPreservesStateAfterSqlFailure() throws Exception {
        for (Duration invalid : List.of(Duration.ZERO, Duration.ofSeconds(-1))) {
            assertThatThrownBy(() -> new JdbcConfirmationReceiptStore(dataSource, schemas, invalid))
                    .hasMessage("Staging receipt retention must be positive");
        }
        assertThatThrownBy(() -> new JdbcConfirmationReceiptStore(dataSource, List.of(schemas.getFirst(), schemas.getFirst())))
                .hasMessageContaining("Duplicate dataframe artifact schema");
        var store = new JdbcConfirmationReceiptStore(dataSource, schemas);
        for (Duration invalid : List.of(Duration.ZERO, Duration.ofSeconds(-1))) {
            assertThatThrownBy(() -> store.markTerminal(new ObservationId("none"), EffectiveTime.at(START), invalid))
                    .hasMessage("Observation retention must be positive");
        }
        assertThatThrownBy(() -> store.purgeExpired(EffectiveTime.at(START), 0)).hasMessage("Receipt purge batch size must be positive");
        store.markTerminal(new ObservationId("not-committed"), EffectiveTime.at(START), Duration.ofDays(1));
        writer(JdbcLifecycleTransactionObserver.NOOP).confirm(command("retained", "masks", receipt("retained", 1), row("a", "a")));
        execute("CREATE TRIGGER reject_terminal BEFORE UPDATE ON canonical_observation BEGIN SELECT RAISE(ABORT,'terminal fault'); END");
        assertThatThrownBy(() -> store.markTerminal(new ObservationId("retained"), EffectiveTime.at(START), Duration.ofDays(1)))
                .hasMessage("Failed to mark canonical observation terminal");
        execute("DROP TRIGGER reject_terminal");
        store.markTerminal(new ObservationId("retained"), EffectiveTime.at(START), Duration.ofDays(1));
        store.markTerminal(new ObservationId("retained"), EffectiveTime.at(START), Duration.ofDays(1));
        execute("CREATE TRIGGER reject_purge BEFORE DELETE ON confirmation_receipt BEGIN SELECT RAISE(ABORT,'purge fault'); END");
        assertThatThrownBy(() -> store.purgeExpired(EffectiveTime.at(START.plus(Duration.ofDays(31))), 1))
                .hasMessage("Failed to purge confirmation receipts");
        assertThat(queryLong("SELECT COUNT(*) FROM confirmation_receipt")).isOne();
        assertThat(queryLong("SELECT COUNT(*) FROM canonical_observation")).isOne();
        execute("DROP TRIGGER reject_purge");
        assertThat(store.purgeExpired(EffectiveTime.at(START.plus(Duration.ofDays(31))), 1).purged()).isOne();
        assertThat(dataSource.getHikariPoolMXBean().getActiveConnections()).isZero();
        var unavailable = new JdbcConfirmationReceiptStore(new org.springframework.jdbc.datasource.AbstractDataSource() {
            public Connection getConnection() throws SQLException { throw new SQLException("database unavailable"); }
            public Connection getConnection(String username, String password) throws SQLException { return getConnection(); }
        }, schemas);
        assertThatThrownBy(() -> unavailable.findComplete("source-key", "policy-v1", EffectiveTime.at(START)))
                .hasMessage("Failed to load a complete confirmation receipt").hasRootCauseMessage("database unavailable");
    }

    @Test
    void boundedReceiptBatchesPreserveAllRowsAcrossByteAndCountFlushes() {
        var rows = new java.util.ArrayList<CanonicalRecordConfirmation>();
        for (int index = 0; index < 129; index++) { rows.add(row("key-" + index, "value-" + index)); }
        rows.add(row("large-a", "я".repeat(140000)));
        rows.add(row("large-b", "b".repeat(140000)));
        rows.add(row("large-c", "c".repeat(300000)));
        var confirmation = new CanonicalArtifactConfirmation(new ObservationId("receipt-batches"), "source-key",
                receipt("receipt-batches", 1), "masks", publicHeader(), rows);
        assertThat(writer(JdbcLifecycleTransactionObserver.NOOP).confirm(confirmation).created()).isEqualTo(rows.size());
        var replay = new JdbcConfirmationReceiptStore(dataSource, schemas, Duration.ofDays(30))
                .findComplete("source-key", "policy-v1", EffectiveTime.at(START)).orElseThrow().artifacts().getFirst();
        assertThat(replay.records().snapshot()).containsExactlyElementsOf(rows);
    }

    @Test
    void receiptCursorCancellationAndCountDriftFailWithoutLeakingItsReadConnection() throws Exception {
        writer(JdbcLifecycleTransactionObserver.NOOP).confirm(command("cursor-contract", "masks", receipt("cursor-contract", 1), row("a", "a")));
        var source = new JdbcReceiptRowSource(dataSource, schemas.getFirst(), new ConfirmationReceiptId("cursor-contract"), 1);
        assertThatThrownBy(() -> new JdbcReceiptRowSource(dataSource, schemas.getFirst(), new ConfirmationReceiptId("cursor-contract"), -1))
                .hasMessageContaining("Negative complete receipt row count");
        try (var cursor = source.open()) {
            assertThatThrownBy(cursor::value).hasMessage("current receipt row");
            Thread.currentThread().interrupt();
            try { assertThatThrownBy(cursor::next).hasMessage("Receipt read interrupted"); }
            finally { Thread.interrupted(); }
            assertThat(cursor.next()).isTrue();
            assertThat(cursor.value().rowKey().value()).isEqualTo("a");
            assertThat(cursor.next()).isFalse();
            assertThatThrownBy(cursor::value).hasMessage("current receipt row");
            cursor.close(); cursor.close();
            assertThatThrownBy(cursor::next).hasMessage("Receipt cursor is closed");
        }
        execute("DELETE FROM masks_receipt_rows WHERE receipt_id='cursor-contract'");
        assertThatThrownBy(source::open).hasRootCauseMessage("Complete receipt row count mismatch for artifact: masks");
        assertThat(dataSource.getHikariPoolMXBean().getActiveConnections()).isZero();
    }

    @Test
    void receiptCursorReportsAllCloseFailuresAndStillAttemptsRollbackAndConnectionClose() throws Exception {
        writer(JdbcLifecycleTransactionObserver.NOOP).confirm(command("close-fault", "masks", receipt("close-fault", 1), row("a", "a")));
        for (boolean positionFailure : new boolean[]{false, true}) {
            try (var realConnection = dataSource.getConnection()) {
                var statements = new java.util.ArrayList<java.sql.PreparedStatement>();
                var closed = new java.util.ArrayList<String>();
                var connection = jdbcProxy(Connection.class, realConnection, (method, arguments) -> {
                    if (method.getName().equals("prepareStatement")) {
                        String sql = (String) arguments[0];
                        var real = realConnection.prepareStatement(sql); statements.add(real);
                        return jdbcProxy(java.sql.PreparedStatement.class, real, (operation, values) -> {
                            if (operation.getName().equals("close")) {
                                if (sql.contains("FROM confirmation_receipt_field_position")) {
                                    if (positionFailure) { throw new SQLException("position close"); }
                                } else if (sql.startsWith("SELECT ordinal")) {
                                    throw new SQLException("row close");
                                }
                            }
                            return invokeJdbc(real, operation, values);
                        });
                    }
                    if (method.getName().equals("rollback")) { closed.add("rollback"); throw new SQLException("rollback close"); }
                    if (method.getName().equals("close")) { closed.add("connection"); throw new SQLException("connection close"); }
                    return invokeJdbc(realConnection, method, arguments);
                });
                var source = new JdbcReceiptRowSource(connectionSource(connection), schemas.getFirst(), new ConfirmationReceiptId("close-fault"), 1);
                try {
                    var cursor = source.open();
                    assertThat(cursor.next()).isTrue();
                    assertThatThrownBy(cursor::close).hasMessage("Cannot close typed receipt cursor").cause()
                            .satisfies(cause -> {
                                assertThat(cause).hasMessage(positionFailure ? "position close" : "row close");
                                assertThat(cause.getSuppressed()).extracting(Throwable::getMessage)
                                        .contains("rollback close", "connection close");
                                if (positionFailure) {
                                    assertThat(cause.getSuppressed()).extracting(Throwable::getMessage)
                                            .contains("row close");
                                }
                            });
                    assertThat(closed).containsExactly("rollback", "connection");
                } finally {
                    for (var statement : statements) { statement.close(); }
                    realConnection.rollback();
                }
            }
        }
        assertThat(dataSource.getHikariPoolMXBean().getActiveConnections()).isZero();
    }

    @Test
    void openManagedDocumentKeepsItsProofAndStagedReceiptUntilTheMissingArtifactCommits() throws Exception {
        var id = new ObservationId("managed-fixed");
        var registration = new JdbcObservationRegistrationStore(dataSource, ALLOCATOR_CLOCK)
                .registerNew(id, ObservationOrigin.DOCUMENT);
        var identity = new DocumentWriteIdentity(registration, "source-key", "workspace:seal", true);
        var receipt = receipt("receipt:" + id.value(), 2);
        var first = new CanonicalArtifactConfirmation(id, identity.sourceKey(), receipt, "masks", publicHeader(),
                RowSource.of(List.of(row("managed", "managed.example"))), registration, identity);
        var empty = new CanonicalArtifactConfirmation(id, identity.sourceKey(), receipt, "hashes", publicHeader(),
                RowSource.of(List.of()), registration, identity);
        var store = new JdbcConfirmationReceiptStore(dataSource, schemas, Duration.ofDays(30));

        writer(JdbcLifecycleTransactionObserver.NOOP).confirm(first);
        var resumedAt = START.plus(Duration.ofDays(31));
        assertThat(store.purgeExpired(EffectiveTime.at(resumedAt), 10))
                .satisfies(outcome -> {
                    assertThat(outcome.purged()).isZero();
                    assertThat(outcome.moreEligible()).isFalse();
                });
        var proof = new JdbcCanonicalDocumentCommits(dataSource);
        assertThat(proof.find(identity)).containsExactlyEntriesOf(Map.of(
                "masks", new DocumentArtifactCommit(1, 0, 0, 1, new ProjectionGeneration(1))));
        assertThatThrownBy(() -> proof.find(
                new DocumentWriteIdentity(registration, identity.sourceKey(), "workspace:different", true)))
                .hasMessage("Canonical observation plan or lifecycle mode differs");
        assertThatThrownBy(() -> writer(JdbcLifecycleTransactionObserver.NOOP).confirm(
                new CanonicalArtifactConfirmation(id, identity.sourceKey(), receipt, "masks", publicHeader(),
                        first.records(), registration,
                        new DocumentWriteIdentity(registration, identity.sourceKey(), "workspace:different", true))))
                .hasMessage("Canonical observation plan or lifecycle mode differs");

        timeSource.set(resumedAt);
        var restarted = writer(JdbcLifecycleTransactionObserver.NOOP);
        assertThat(restarted.confirm(first).replayed()).isTrue();
        assertThat(restarted.confirm(empty).publicRowsChanged()).isZero();
        assertThat(proof.find(identity)).containsExactlyInAnyOrderEntriesOf(Map.of(
                "masks", new DocumentArtifactCommit(1, 0, 0, 1, new ProjectionGeneration(1)),
                "hashes", new DocumentArtifactCommit(0, 0, 0, 0, new ProjectionGeneration(1))));
        assertThat(queryLong("SELECT _valid_until_epoch_ms FROM masks"))
                .isEqualTo(START.plus(TTL).toEpochMilli());
        assertThat(store.findComplete(identity.sourceKey(), "policy-v1", EffectiveTime.at(resumedAt)))
                .get().satisfies(snapshot -> assertThat(snapshot.artifacts()).hasSize(2));

        var afterRetention = EffectiveTime.at(resumedAt.plus(Duration.ofDays(31)));
        assertThat(store.purgeExpired(afterRetention, 10).purged()).isZero();
        store.markTerminal(id, EffectiveTime.at(resumedAt), Duration.ofDays(30));
        assertThat(store.purgeExpired(afterRetention, 10).purged()).isOne();
        assertThat(proof.find(identity)).isEmpty();
    }

    @Test
    void openReceiptCursorPinsRowsAndPositionsAcrossPhysicalRetirement() {
        var original = row("pinned", "pinned.example");
        var record = new CanonicalRecordConfirmation(original.rowKey(), new PreparedArtifactRow(
                original.preparedRow().template(), Optional.of("id"),
                Map.of("value", new com.iocextractor.application.observation.OccurrencePosition(42))));
        var registration = new JdbcObservationRegistrationStore(dataSource, ALLOCATOR_CLOCK)
                .registerNew(new ObservationId("pinned-receipt"), ObservationOrigin.DOCUMENT);
        writer(JdbcLifecycleTransactionObserver.NOOP).confirm(new CanonicalArtifactConfirmation(
                registration.observationId(), "source-key", receipt("pinned-receipt", 1), "masks",
                publicHeader(), List.of(record), registration));
        var store = new JdbcConfirmationReceiptStore(dataSource, schemas, Duration.ofDays(30));
        var source = store.findComplete("source-key", "policy-v1", EffectiveTime.at(START)).orElseThrow()
                .artifacts().getFirst().records();

        try (var cursor = source.open()) {
            store.markTerminal(new ObservationId("pinned-receipt"), EffectiveTime.at(START), Duration.ofDays(30));
            assertThat(store.purgeExpired(EffectiveTime.at(START.plus(Duration.ofDays(31))), 16).purged()).isOne();
            assertThat(store.findComplete("source-key", "policy-v1", EffectiveTime.at(START))).isEmpty();
            assertThat(cursor.next()).isTrue();
            assertThat(cursor.value().preparedRow().template().value("value")).isEqualTo("pinned.example");
            assertThat(cursor.value().preparedRow().orderedFieldPositions())
                    .containsEntry("value", new com.iocextractor.application.observation.OccurrencePosition(42));
            assertThat(cursor.next()).isFalse();
        }
        assertThatThrownBy(source::open).hasRootCauseMessage("Complete receipt disappeared before replay");
        assertThat(dataSource.getHikariPoolMXBean().getActiveConnections()).isZero();
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(ints = {0, 2})
    void receiptCursorRejectsPositionsWithoutACorrespondingRow(int orphanOrdinal) throws Exception {
        writer(JdbcLifecycleTransactionObserver.NOOP).confirm(command("orphan-position", "masks",
                receipt("orphan-position", 1), row("row", "row.example")));
        if (orphanOrdinal == 0) {
            execute("UPDATE masks_receipt_rows SET ordinal=1 WHERE receipt_id='orphan-position'");
        }
        execute("INSERT INTO confirmation_receipt_field_position(receipt_id,artifact,ordinal,field_name,occurrence_position)"
                + " VALUES('orphan-position','masks'," + orphanOrdinal + ",'value',42)");
        var source = new JdbcReceiptRowSource(dataSource, schemas.getFirst(), new ConfirmationReceiptId("orphan-position"), 1);

        try (var cursor = source.open()) {
            if (orphanOrdinal > 0) { assertThat(cursor.next()).isTrue(); }
            assertThatThrownBy(cursor::next).hasMessage("Receipt positions have no matching row");
        }
        assertThat(dataSource.getHikariPoolMXBean().getActiveConnections()).isZero();
    }

    @Test
    void rollbackFailureNeverEnablesAutoCommitOrReplacesThePrimaryFatalError() throws Exception {
        try (Connection real = dataSource.getConnection()) {
            real.setAutoCommit(false);
            var enabledAutoCommit = new java.util.concurrent.atomic.AtomicBoolean();
            SQLException rollbackFailure = new SQLException("rollback failed");
            Connection failing = jdbcProxy(Connection.class, real, (method, arguments) -> {
                if (method.getName().equals("rollback")) { throw rollbackFailure; }
                if (method.getName().equals("setAutoCommit")) { enabledAutoCommit.set(true); }
                return invokeJdbc(real, method, arguments);
            });
            AssertionError primary = new AssertionError("mutation failed");

            JdbcLifecycleTransactions.restoreAutoCommit(failing, true, primary);

            assertThat(primary.getSuppressed()).containsExactly(rollbackFailure);
            assertThat(enabledAutoCommit).isFalse();
            assertThat(real.getAutoCommit()).isFalse();
            assertThatThrownBy(() -> JdbcLifecycleTransactions.restoreAutoCommit(failing, true, null))
                    .isSameAs(rollbackFailure);
            assertThat(enabledAutoCommit).isFalse();
            real.rollback();
        }
    }

    @Test
    void validationRestorationFailuresDoNotMaskTheOriginalRejectionOrReserveIds() throws Exception {
        for (int scenario = 0; scenario < 3; scenario++) {
            boolean invalid = scenario == 2;
            boolean autoCommitFailure = scenario != 0;
            var enabled = new java.util.concurrent.atomic.AtomicBoolean();
            var source = new org.springframework.jdbc.datasource.AbstractDataSource() {
                public Connection getConnection() throws SQLException {
                    var real = dataSource.getConnection();
                    if (!enabled.get()) { return real; }
                    return jdbcProxy(Connection.class, real, (method, arguments) -> {
                        if (autoCommitFailure && method.getName().equals("setAutoCommit") && Boolean.TRUE.equals(arguments[0])) {
                            throw new SQLException("restore auto commit");
                        }
                        if (method.getName().equals("createStatement")) {
                            var statement = real.createStatement();
                            return jdbcProxy(java.sql.Statement.class, statement, (operation, values) -> {
                                if (operation.getName().equals("execute") && ((String) values[0]).matches("PRAGMA temp_store=[0-9]+")) {
                                    throw new SQLException("restore temp store");
                                }
                                return invokeJdbc(statement, operation, values);
                            });
                        }
                        return invokeJdbc(real, method, arguments);
                    });
                }
                public Connection getConnection(String username, String password) throws SQLException { return getConnection(); }
            };
            var writer = new JdbcCanonicalLifecycleWriter(source, schemas,
                    List.of(new ArtifactIdAllocatorDefinition("masks", ArtifactIdStrategy.ASCENDING, 1, 1),
                            new ArtifactIdAllocatorDefinition("hashes", ArtifactIdStrategy.ASCENDING, 1, 1)),
                    timeSource, new FixedRecordValidityPolicy(TTL), ALLOCATOR_CLOCK, JdbcLifecycleTransactionObserver.NOOP);
            enabled.set(true);
            var first = row("same", "a");
            var confirmation = invalid
                    ? new CanonicalArtifactConfirmation(new ObservationId("restore-invalid"), "source-key", receipt("restore-invalid", 1),
                            "masks", publicHeader(), com.iocextractor.application.port.out.artifact.RowSource.of(List.of(first, first)), null)
                    : command("restore-valid-" + scenario, "masks", receipt("restore-valid-" + scenario, 1), first);
            if (invalid) {
                assertThatThrownBy(() -> writer.confirm(confirmation)).hasMessageContaining("duplicate row key")
                        .satisfies(failure -> assertThat(failure.getSuppressed()).singleElement()
                                .satisfies(restore -> assertThat(restore.getSuppressed()).extracting(Throwable::getMessage).contains("restore temp store")));
            } else {
                assertThatThrownBy(() -> writer.confirm(confirmation)).hasMessage("Cannot validate streamed confirmation")
                        .cause().hasMessage(autoCommitFailure ? "restore auto commit" : "restore temp store");
            }
            assertThat(queryLong("SELECT next_value FROM artifact_id_allocator WHERE artifact='masks'")).isOne();
            assertThat(queryLong("SELECT COUNT(*) FROM masks")).isZero();
            assertThat(dataSource.getHikariPoolMXBean().getActiveConnections()).isZero();
        }
    }

    private static javax.sql.DataSource connectionSource(Connection connection) {
        return new org.springframework.jdbc.datasource.AbstractDataSource() {
            public Connection getConnection() { return connection; }
            public Connection getConnection(String username, String password) { return connection; }
        };
    }

    private static <T> T jdbcProxy(Class<T> type, T delegate, JdbcCall call) {
        return type.cast(java.lang.reflect.Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (proxy, method, arguments) -> call.invoke(method, arguments)));
    }

    private static Object invokeJdbc(Object delegate, java.lang.reflect.Method method, Object[] arguments) throws Throwable {
        try { return method.invoke(delegate, arguments); }
        catch (java.lang.reflect.InvocationTargetException failure) { throw failure.getCause(); }
    }

    @FunctionalInterface private interface JdbcCall {
        Object invoke(java.lang.reflect.Method method, Object[] arguments) throws Throwable;
    }

    @Test
    @Timeout(15)
    void receiptReplayUsesTheWriterConnectionWhenPoolHasOnlyOneSlot() {
        dataSource.setMinimumIdle(1);
        dataSource.setMaximumPoolSize(1);
        dataSource.setConnectionTimeout(1000);
        dataSource.getHikariPoolMXBean().softEvictConnections();
        var writer = writer(JdbcLifecycleTransactionObserver.NOOP);
        writer.confirm(command("original", "masks", receipt("original-receipt", 1), row("a", "a.example")));
        var original = new JdbcConfirmationReceiptStore(dataSource, schemas, Duration.ofDays(30))
                .findComplete("source-key", "policy-v1", EffectiveTime.at(START)).orElseThrow().artifacts().getFirst();
        var replay = new CanonicalArtifactConfirmation(new ObservationId("new-observation"), "source-key",
                receipt("new-receipt", 1), original.artifactName(), original.header(), original.records(), null);
        assertThat(writer.confirm(replay).renewed()).isOne();
        assertThat(original.records().snapshot()).hasSize(1);
        assertThat(dataSource.getHikariPoolMXBean().getActiveConnections()).isZero();
    }

    @Test
    void retained_rows_create_renew_and_restart_one_lifecycle_and_replay_every_occurrence() throws Exception {
        var identity = retainedIdentity();
        var writer = retainedWriter(identity);
        var rows = RowSource.of(List.of(retainedRow(identity, "a", "first"),
                retainedRow(identity, "b", "another"), retainedRow(identity, "a", "second")));
        var first = retainedCommand("retained-first", rows);

        assertThat(writer.confirm(first).created()).isEqualTo(2);
        assertThat(writer.confirm(first).replayed()).isTrue();
        assertThat(queryLong("SELECT SUM(occurrences) FROM masks_sources")).isEqualTo(3);
        assertThat(queryString("SELECT source FROM masks WHERE value='a'")).isEqualTo("first");
        assertThat(queryLong("SELECT next_value FROM artifact_id_allocator WHERE artifact='masks'")).isEqualTo(4);

        var stored = new JdbcConfirmationReceiptStore(dataSource, schemas, Duration.ofDays(30))
                .findComplete("source-key", "policy-v1", EffectiveTime.at(START)).orElseThrow().artifacts().getFirst();
        assertThat(stored.rowSelection()).isEqualTo(CanonicalArtifactConfirmation.RowSelection.RETAINED_OBSERVATIONS);
        assertThat(stored.records().snapshot()).extracting(row -> row.preparedRow().template().value("source"))
                .containsExactly("first", "another", "second");

        dataSource.getHikariConfigMXBean().setMaximumPoolSize(1);
        dataSource.getHikariConfigMXBean().setMinimumIdle(1);
        timeSource.set(START.plusSeconds(1));
        var renewed = writer.confirm(retainedCommand("retained-replay", stored.records()));
        assertThat(renewed.renewed()).isEqualTo(2);
        assertThat(renewed.artifactRevision()).isEqualTo(1);
        assertThat(queryLong("SELECT occurrences FROM masks_sources WHERE row_id=1")).isEqualTo(4);
        assertThat(queryLong("SELECT _valid_until_epoch_ms FROM masks WHERE id=1"))
                .isEqualTo(START.plus(TTL).plusSeconds(1).toEpochMilli());

        timeSource.set(START.plus(TTL).plusSeconds(1));
        assertThat(writer.confirm(retainedCommand("retained-restart", stored.records())).restarted()).isEqualTo(2);
        assertThat(queryLong("SELECT COUNT(*) FROM masks_history")).isEqualTo(2);
        assertThat(queryLong("SELECT SUM(occurrences) FROM masks_history_sources")).isEqualTo(6);
        assertThat(queryLong("SELECT SUM(occurrences) FROM masks_sources")).isEqualTo(3);
        assertThat(queryLong("SELECT id FROM masks WHERE value='a'")).isEqualTo(7);
    }

    @Test
    void retained_rows_matching_another_active_lifecycle_roll_back_the_artifact() throws Exception {
        var identity = retainedIdentity();
        var writer = retainedWriter(identity);
        writer.confirm(retainedCommand("seed", RowSource.of(List.of(
                retainedRow(identity, "a", "first"), retainedRow(identity, "b", "second")))));
        timeSource.set(START.plusSeconds(1));

        var conflict = retainedCommand("conflict", RowSource.of(List.of(
                retainedRow(identity, "a", "first"), retainedRow(identity, "a", "second"))));
        assertThatThrownBy(() -> writer.confirm(conflict))
                .hasMessage("Retained confirmation matches another active record for artifact: masks");
        assertThat(queryLong("SELECT SUM(occurrences) FROM masks_sources")).isEqualTo(2);
        assertThat(queryLong("SELECT MAX(_valid_until_epoch_ms) FROM masks"))
                .isEqualTo(START.plus(TTL).toEpochMilli());
        assertThat(queryLong("SELECT COUNT(*) FROM canonical_observation_commit")).isOne();
        assertThat(queryLong("SELECT COUNT(*) FROM masks_receipt_rows")).isEqualTo(2);
        assertThat(queryLong("SELECT next_value FROM artifact_id_allocator WHERE artifact='masks'")).isEqualTo(5);
    }

    @Test
    void retained_rows_carry_ordered_fields_for_an_artifact_without_a_public_id() throws Exception {
        var schema = new DataframeArtifactSchema("labels", List.of(
                new DataframeColumn("value", "TEXT"), new DataframeColumn("name", "TEXT")));
        new DataframeSchemaReconciler(dataSource).reconcile(List.of(schema));
        var identity = new ArtifactIdentityDefinition("labels", List.of("value"), false, 1);
        var resolver = new CanonicalArtifactIdentityResolver(List.of(identity));
        var writer = new JdbcCanonicalLifecycleWriter(dataSource, List.of(schema), List.of(), timeSource,
                new FixedRecordValidityPolicy(TTL), ALLOCATOR_CLOCK, List.of(identity));
        var registrations = new JdbcObservationRegistrationStore(dataSource, ALLOCATOR_CLOCK);
        var registered = registrations.registerNew(new ObservationId("ordered-repeat"), ObservationOrigin.DOCUMENT);
        var firstRow = ArtifactRow.ordered(new LinkedHashMap<>(Map.of("value", "key", "name", "first")));
        var key = resolver.keyOf("labels", firstRow).orElseThrow();
        var outcome = writer.confirm(orderedRetainedCommand(registered, key, firstRow, "first", "later"));

        assertThat(outcome.created()).isOne();
        assertThat(outcome.publicRowsUpdated()).isZero();
        assertThat(queryString("SELECT name FROM labels")).isEqualTo("later");
        assertThat(queryLong("SELECT occurrences FROM labels_sources")).isEqualTo(2);
        assertThat(queryLong("SELECT occurrence_position FROM canonical_lifecycle_field_origin")).isEqualTo(10);
        assertThat(queryLong("SELECT COUNT(*) FROM artifact_id_allocator WHERE artifact='labels'")).isZero();

        var same = registrations.registerNew(new ObservationId("ordered-same"), ObservationOrigin.DOCUMENT);
        var renewed = writer.confirm(orderedRetainedCommand(same, key, firstRow, "later", "later"));
        assertThat(renewed.renewed()).isOne();
        assertThat(renewed.metadataOnlyRows()).isOne();
        assertThat(renewed.artifactRevision()).isEqualTo(outcome.artifactRevision());

        var changed = registrations.registerNew(new ObservationId("ordered-changed"), ObservationOrigin.DOCUMENT);
        var updated = writer.confirm(orderedRetainedCommand(changed, key, firstRow, "changed", "last"));
        assertThat(updated.publicRowsUpdated()).isOne();
        assertThat(updated.renewed()).isZero();
        assertThat(updated.artifactRevision()).isEqualTo(outcome.artifactRevision() + 1);
        assertThat(queryString("SELECT name FROM labels")).isEqualTo("last");
        assertThat(queryLong("SELECT occurrences FROM labels_sources")).isEqualTo(6);
    }

    private CanonicalArtifactConfirmation orderedRetainedCommand(RegisteredObservation registration, ArtifactRowKey key,
            ArtifactRow template, String first, String later) {
        var records = RowSource.of(List.of(
                new CanonicalRecordConfirmation(key, new PreparedArtifactRow(template.withValue("name", first),
                        Optional.empty(), Map.of("name", new OccurrencePosition(0)))),
                new CanonicalRecordConfirmation(key, new PreparedArtifactRow(template.withValue("name", later),
                        Optional.empty(), Map.of("name", new OccurrencePosition(10))))));
        return new CanonicalArtifactConfirmation(registration.observationId(), "source-key",
                receipt(registration.observationId().value(), 1), "labels", List.of("value", "name"), records, registration,
                null, CanonicalArtifactConfirmation.RowSelection.RETAINED_OBSERVATIONS);
    }

    @Test
    void retained_confirmation_rejects_missing_or_mismatched_key_material_before_reserving() throws Exception {
        var identity = retainedIdentity();
        var writer = retainedWriter(identity);
        var first = retainedRow(identity, "a", "source");
        var absent = new CanonicalRecordConfirmation(first.rowKey(), new PreparedArtifactRow(
                first.preparedRow().template().withValue("value", null), Optional.of("id")));
        var mismatched = new CanonicalRecordConfirmation(first.rowKey(), new PreparedArtifactRow(
                first.preparedRow().template().withValue("value", "b"), Optional.of("id")));

        assertThatThrownBy(() -> writer.confirm(retainedCommand("missing-key", RowSource.of(List.of(absent)))))
                .hasMessageContaining("Missing retained confirmation identity");
        assertThatThrownBy(() -> writer.confirm(retainedCommand("mismatched-key", RowSource.of(List.of(first, mismatched)))))
                .hasMessageContaining("row key does not match");
        assertThat(queryLong("SELECT next_value FROM artifact_id_allocator WHERE artifact='masks'")).isOne();
        assertThat(queryLong("SELECT COUNT(*) FROM masks")).isZero();
    }

    @Test
    void retained_confirmation_requires_the_public_id_allocator_before_mutation() throws Exception {
        var identity = retainedIdentity();
        var writer = new JdbcCanonicalLifecycleWriter(dataSource, schemas, List.of(), timeSource,
                new FixedRecordValidityPolicy(TTL), ALLOCATOR_CLOCK, List.of(identity));
        var row = retainedRow(identity, "a", "source");

        assertThatThrownBy(() -> writer.confirm(retainedCommand("missing-allocator", RowSource.of(List.of(row, row)))))
                .hasMessage("Public id allocator is not configured for artifact: masks");
        assertThat(queryLong("SELECT COUNT(*) FROM masks")).isZero();
        assertThat(queryLong("SELECT COUNT(*) FROM canonical_observation_commit")).isZero();
    }

    @Test
    void retained_rows_can_match_the_same_active_target_through_an_alternate_key() throws Exception {
        var identity = retainedIdentity();
        var writer = retainedWriter(identity);
        var row = retainedRow(identity, "a", "first");
        writer.confirm(retainedCommand("seed-same", RowSource.of(List.of(row))));

        var result = writer.confirm(retainedCommand("same-target", RowSource.of(List.of(row, row))));

        assertThat(result.renewed()).isOne();
        assertThat(queryLong("SELECT occurrences FROM masks_sources")).isEqualTo(3);
        assertThat(queryLong("SELECT COUNT(*) FROM masks")).isOne();
    }

    private ArtifactIdentityDefinition retainedIdentity() {
        return new ArtifactIdentityDefinition("masks",
                new CanonicalKeyDefinition("retained-value", CanonicalKeyMode.COMPOSITE, List.of("value")),
                List.of(new CanonicalKeyDefinition("retained-source", CanonicalKeyMode.COMPOSITE, List.of("source"))),
                1);
    }

    private JdbcCanonicalLifecycleWriter retainedWriter(ArtifactIdentityDefinition identity) {
        new JdbcArtifactIdentityStore(dataSource, ALLOCATOR_CLOCK).ensure(identity);
        return new JdbcCanonicalLifecycleWriter(dataSource, schemas, List.of(
                new ArtifactIdAllocatorDefinition("masks", ArtifactIdStrategy.ASCENDING, 1, 1)),
                timeSource, new FixedRecordValidityPolicy(TTL), ALLOCATOR_CLOCK, List.of(identity));
    }

    private CanonicalArtifactConfirmation retainedCommand(String id, RowSource<CanonicalRecordConfirmation> records) {
        return new CanonicalArtifactConfirmation(new ObservationId(id), "source-key", receipt(id, 1),
                "masks", publicHeader(), records, null, null, CanonicalArtifactConfirmation.RowSelection.RETAINED_OBSERVATIONS);
    }

    private CanonicalRecordConfirmation retainedRow(ArtifactIdentityDefinition identity, String value, String source) {
        var row = row("unused", value).preparedRow().template().withValue("source", source);
        var key = new CanonicalArtifactIdentityResolver(List.of(identity)).keyOf("masks", row).orElseThrow();
        return new CanonicalRecordConfirmation(key, new PreparedArtifactRow(row, Optional.of("id")));
    }

    @Test
    void streamedDuplicateAndCountMismatchFailBeforeIdReservations() throws Exception {
        var writer = writer(JdbcLifecycleTransactionObserver.NOOP);
        var source = com.iocextractor.application.port.out.artifact.RowSource.of(List.of(row("same", "a"), row("same", "b")));
        var confirmation = new CanonicalArtifactConfirmation(new ObservationId("invalid-stream"), "source-key",
                receipt("invalid-stream", 1), "masks", publicHeader(), source, null);
        assertThatThrownBy(() -> writer.confirm(confirmation)).hasMessageContaining("duplicate row key");
        var shortSource = new com.iocextractor.application.port.out.artifact.RowSource<CanonicalRecordConfirmation>() {
            public int size() { return 3; }
            public com.iocextractor.application.port.out.artifact.RowCursor<CanonicalRecordConfirmation> open() {
                return com.iocextractor.application.port.out.artifact.RowSource.of(List.of(row("a", "a"), row("b", "b"))).open();
            }
        };
        assertThatThrownBy(() -> writer.confirm(new CanonicalArtifactConfirmation(new ObservationId("short-stream"), "source-key",
                receipt("short-stream", 1), "masks", publicHeader(), shortSource, null)))
                .hasMessageContaining("row count mismatch");
        assertThat(queryLong("SELECT COUNT(*) FROM masks")).isZero();
        assertThat(queryLong("SELECT next_value FROM artifact_id_allocator WHERE artifact='masks'")).isOne();
    }

    @Test
    void committedArtifactCanResumeWithoutReadingAnUnavailablePreparationHandleWhileReceiptIsStaging() {
        var writer = writer(JdbcLifecycleTransactionObserver.NOOP);
        var receipt = receipt("partial", 2);
        writer.confirm(command("partial", "masks", receipt, row("a", "a")));
        var unavailable = new com.iocextractor.application.port.out.artifact.RowSource<CanonicalRecordConfirmation>() {
            public int size() { return 1; }
            public com.iocextractor.application.port.out.artifact.RowCursor<CanonicalRecordConfirmation> open() {
                throw new IllegalStateException("workspace already removed");
            }
        };
        assertThat(writer.confirm(new CanonicalArtifactConfirmation(new ObservationId("partial"), "source-key",
                receipt, "masks", publicHeader(), unavailable, null)).replayed()).isTrue();
        writer.confirm(command("partial", "hashes", receipt, row("b", "b")));
        assertThat(new JdbcConfirmationReceiptStore(dataSource, schemas, Duration.ofDays(30))
                .findComplete("source-key", "policy-v1", EffectiveTime.at(START))).isPresent();
    }

    @Test
    void receiptCursorFailureRollsBackArtifactAndClosesEveryReadWhileReservationsStayBurned() throws Exception {
        var opens = new AtomicInteger();
        var closes = new AtomicInteger();
        var source = failingRecords(5, new IllegalStateException("receipt cursor fault"), opens, closes);
        var writer = writer(JdbcLifecycleTransactionObserver.NOOP);
        var confirmation = new CanonicalArtifactConfirmation(new ObservationId("cursor-fault"), "source-key",
                receipt("cursor-fault", 1), "masks", publicHeader(), source, null);
        assertThatThrownBy(() -> writer.confirm(confirmation)).hasRootCauseMessage("receipt cursor fault");
        assertThat(opens).hasValue(5);
        assertThat(closes).hasValue(5);
        assertThat(queryLong("SELECT COUNT(*) FROM masks")).isZero();
        assertThat(queryLong("SELECT COUNT(*) FROM confirmation_receipt")).isZero();
        assertThat(queryLong("SELECT next_value FROM artifact_id_allocator WHERE artifact='masks'")).isEqualTo(3);
        assertThat(dataSource.getHikariPoolMXBean().getActiveConnections()).isZero();
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(ints = {1, 4, 5})
    void fatalCursorFailureNeverCommitsPartialRowsOrEvidence(int failedPass) throws Exception {
        var opens = new AtomicInteger();
        var closes = new AtomicInteger();
        var fatal = new AssertionError("fatal row read");
        var source = failingRecords(failedPass, fatal, opens, closes);
        var confirmation = new CanonicalArtifactConfirmation(new ObservationId("fatal"), "source-key",
                receipt("fatal", 1), "masks", publicHeader(), source, null);

        assertThatThrownBy(() -> writer(JdbcLifecycleTransactionObserver.NOOP).confirm(confirmation)).isSameAs(fatal);

        assertThat(opens).hasValue(failedPass);
        assertThat(closes).hasValue(failedPass);
        for (String table : List.of("masks", "masks_sources", "canonical_observation_commit", "confirmation_receipt")) {
            assertThat(queryLong("SELECT COUNT(*) FROM " + table)).as(table).isZero();
        }
        assertThat(queryLong("SELECT next_value FROM artifact_id_allocator WHERE artifact='masks'"))
                .isEqualTo(failedPass == 1 ? 1 : 3);
        assertThat(dataSource.getHikariPoolMXBean().getActiveConnections()).isZero();
    }

    private com.iocextractor.application.port.out.artifact.RowSource<CanonicalRecordConfirmation> failingRecords(
            int failedPass, Throwable fault, AtomicInteger opens, AtomicInteger closes) {
        var records = com.iocextractor.application.port.out.artifact.RowSource.of(List.of(row("a", "a"), row("b", "b")));
        return new com.iocextractor.application.port.out.artifact.RowSource<>() {
            public int size() { return records.size(); }
            public com.iocextractor.application.port.out.artifact.RowCursor<CanonicalRecordConfirmation> open() {
                int pass = opens.incrementAndGet();
                var delegate = records.open();
                return new com.iocextractor.application.port.out.artifact.RowCursor<>() {
                    private int reads;
                    public boolean next() {
                        // The mutation pass must write one row before the injected failure.
                        if (pass == failedPass && ++reads == 2) {
                            if (fault instanceof Error fatal) { throw fatal; }
                            throw (RuntimeException) fault;
                        }
                        return delegate.next();
                    }
                    public CanonicalRecordConfirmation value() { return delegate.value(); }
                    public void close() { delegate.close(); closes.incrementAndGet(); }
                };
            }
        };
    }

    @Test
    void removedEmptyReceiptCannotBeReplayedThroughAnAlreadyIssuedHandle() throws Exception {
        writer(JdbcLifecycleTransactionObserver.NOOP).confirm(command("empty", "masks", receipt("empty", 1)));
        var source = new JdbcConfirmationReceiptStore(dataSource, schemas, Duration.ofDays(30))
                .findComplete("source-key", "policy-v1", EffectiveTime.at(START)).orElseThrow().artifacts().getFirst().records();
        execute("DELETE FROM confirmation_receipt WHERE receipt_id='empty'");
        assertThatThrownBy(source::snapshot).hasRootCauseMessage("Complete receipt disappeared before replay");
    }

    private static List<String> publicHeader() {
        return List.of("id", "value", "source", "time_first_seen", "time_last_seen");
    }

    @BeforeEach
    void setUp() {
        dataSource = new SqliteDataSourceFactory(new SqlitePragmaPolicy()).create(
                new SqliteDataSourceSettings(
                        "dataframe", "jdbc:sqlite:" + tempDir.resolve("lifecycle.db"),
                        "low-memory", 6, 6));
        schemas = List.of(schema("masks"), schema("hashes"));
        new SqliteUserVersionSchemaMigrator(dataSource, DataframeFormatMigrations.sqlite()).migrate();
        new DataframeSchemaReconciler(dataSource).reconcile(schemas);
        activate();
        timeSource = new MutableTimeSource(START);
    }

    @AfterEach
    void close() {
        dataSource.close();
    }

    @Test
    void expiryUsesTheEarliestArtifactDeadlineAndLeavesEmptyChecksSilent() {
        var expiry = new JdbcExpiredArtifactStore(dataSource, schemas);
        assertThat(expiry.nearestDeadline()).isEmpty();
        var empty = expiry.expireDue("masks", EffectiveTime.at(START), 1);
        assertThat(empty.expired()).isZero();
        assertThat(empty.artifactRevision()).isZero();
        var writer = writer(JdbcLifecycleTransactionObserver.NOOP);
        writer.confirm(command("deadline-hash", "hashes", receipt("deadline-hash", 1), row("hash", "AABB")));
        timeSource.set(START.plusSeconds(60));
        writer.confirm(command("deadline-mask", "masks", receipt("deadline-mask", 1), row("mask", "example.test")));

        assertThat(expiry.nearestDeadline()).get()
                .satisfies(deadline -> assertThat(deadline.validUntil()).isEqualTo(START.plus(TTL)));
        assertThat(expiry.expireDue("hashes", EffectiveTime.at(START.plus(TTL)), 1).expired()).isOne();
        assertThat(expiry.nearestDeadline()).get()
                .satisfies(deadline -> assertThat(deadline.validUntil()).isEqualTo(START.plus(TTL).plusSeconds(60)));
    }

    @Test
    void expiryRejectsInactiveLifecycleAndInvalidRequestsWithoutChangingCanonicalRows() throws Exception {
        var expiry = new JdbcExpiredArtifactStore(dataSource, schemas);
        assertThatThrownBy(() -> expiry.expireDue("unknown", EffectiveTime.at(START), 1))
                .isInstanceOf(IocExtractorException.class).hasMessageContaining("Unknown dataframe artifact");
        assertThatThrownBy(() -> expiry.expireDue("masks", EffectiveTime.at(START), 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new JdbcExpiredArtifactStore(dataSource, List.of(schema("masks"), schema("masks"))))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Duplicate");
        execute("UPDATE canonical_lifecycle_control SET state='ACTIVATING', activated_at_ms=NULL");
        assertThatThrownBy(expiry::nearestDeadline).isInstanceOf(IocExtractorException.class)
                .hasMessageContaining("not active");
        assertThatThrownBy(() -> expiry.expireDue("masks", EffectiveTime.at(START), 1))
                .isInstanceOf(IocExtractorException.class).hasMessageContaining("not active");
        assertThat(queryLong("SELECT COUNT(*) FROM masks_history")).isZero();
        assertThat(dataSource.getHikariPoolMXBean().getActiveConnections()).isZero();
    }

    @Test
    void expiryArchiveFailureRollsBackMembershipHistoryAndProjectionGeneration() throws Exception {
        writer(JdbcLifecycleTransactionObserver.NOOP).confirm(command(
                "expiry-atomic", "masks", receipt("expiry-atomic", 1), row("expiry-row", "example.test")));
        long generation = queryLong("SELECT required_generation FROM artifact_projection_state WHERE artifact='masks'");
        execute("""
                CREATE TRIGGER reject_expiry_history BEFORE INSERT ON masks_history
                BEGIN SELECT RAISE(ABORT, 'expiry archive fixture'); END
                """);
        var expiry = new JdbcExpiredArtifactStore(dataSource, schemas);

        assertThatThrownBy(() -> expiry.expireDue("masks", EffectiveTime.at(START.plus(TTL)), 1))
                .isInstanceOf(IocExtractorException.class)
                .hasRootCauseMessage("[SQLITE_CONSTRAINT_TRIGGER] A RAISE function within a trigger fired, causing the SQL statement to abort (expiry archive fixture)");

        assertThat(queryLong("SELECT COUNT(*) FROM masks")).isOne();
        assertThat(queryLong("SELECT COUNT(*) FROM masks_history")).isZero();
        assertThat(queryLong("SELECT required_generation FROM artifact_projection_state WHERE artifact='masks'"))
                .isEqualTo(generation);
        execute("DROP TRIGGER reject_expiry_history");
        assertThat(expiry.expireDue("masks", EffectiveTime.at(START.plus(TTL)), 1).expired()).isOne();
        assertThat(dataSource.getHikariPoolMXBean().getActiveConnections()).isZero();
    }

    @Test
    void last_artifact_atomically_publishes_only_a_complete_count_validated_receipt() throws Exception {
        JdbcCanonicalLifecycleWriter writer = writer(JdbcLifecycleTransactionObserver.NOOP);
        ConfirmationReceiptContext receipt = receipt("receipt-two-artifacts", 2);

        writer.confirm(command("observation-two-artifacts", "masks", receipt,
                row("mask-a", "a.example")));

        assertThat(queryString("SELECT state FROM confirmation_receipt WHERE receipt_id = 'receipt-two-artifacts'"))
                .isEqualTo("STAGING");
        assertThat(queryLong("SELECT COUNT(*) FROM confirmation_receipt_artifact "
                + "WHERE receipt_id = 'receipt-two-artifacts'"))
                .isOne();

        writer.confirm(command("observation-two-artifacts", "hashes", receipt,
                row("hash-a", "AABB")));

        assertThat(queryString("SELECT state FROM confirmation_receipt WHERE receipt_id = 'receipt-two-artifacts'"))
                .isEqualTo("COMPLETE");
        assertThat(queryLong("SELECT row_count FROM confirmation_receipt "
                + "WHERE receipt_id = 'receipt-two-artifacts'"))
                .isEqualTo(2);
        assertThat(queryLong("SELECT COUNT(*) FROM masks_receipt_rows "
                + "WHERE receipt_id = 'receipt-two-artifacts'"))
                .isOne();
        assertThat(queryLong("SELECT COUNT(*) FROM hashes_receipt_rows "
                + "WHERE receipt_id = 'receipt-two-artifacts'"))
                .isOne();
    }

    @Test
    void zero_row_artifact_still_publishes_its_complete_receipt_marker() throws Exception {
        JdbcCanonicalLifecycleWriter writer = writer(JdbcLifecycleTransactionObserver.NOOP);

        var result = writer.confirm(command(
                "observation-empty", "masks", receipt("receipt-empty", 1)));

        assertThat(result.confirmedRecords()).isZero();
        assertThat(result.artifactRevision()).isZero();
        assertThat(queryString("SELECT state FROM confirmation_receipt WHERE receipt_id = 'receipt-empty'"))
                .isEqualTo("COMPLETE");
        assertThat(queryLong("SELECT row_count FROM confirmation_receipt_artifact "
                + "WHERE receipt_id = 'receipt-empty' AND artifact = 'masks'"))
                .isZero();
        assertThat(queryLong("SELECT COUNT(*) FROM masks_receipt_rows "
                + "WHERE receipt_id = 'receipt-empty'"))
                .isZero();
    }

    @Test
    void complete_receipt_is_typed_policy_scoped_and_removed_with_terminal_observation() throws Exception {
        JdbcCanonicalLifecycleWriter writer = writer(JdbcLifecycleTransactionObserver.NOOP);
        ConfirmationReceiptContext receipt = receipt("receipt-replayable", 2);
        writer.confirm(command(
                "observation-replayable", "masks", receipt, row("mask-a", "a.example")));
        writer.confirm(command(
                "observation-replayable", "hashes", receipt, row("hash-a", "AABB")));
        var store = new JdbcConfirmationReceiptStore(dataSource, schemas, Duration.ofDays(30));

        var snapshot = store.findComplete(
                "source-key", "policy-v1", EffectiveTime.at(START)).orElseThrow();

        assertThat(snapshot.artifacts()).extracting(artifact -> artifact.artifactName())
                .containsExactly("hashes", "masks");
        assertThat(snapshot.artifacts()).allSatisfy(artifact -> {
            assertThat(artifact.header())
                    .containsExactly("id", "value", "source", "time_first_seen", "time_last_seen");
            assertThat(artifact.records().snapshot()).singleElement().satisfies(record -> {
                assertThat(record.preparedRow().template().value("id")).isNull();
                assertThat(record.preparedRow().template().value("source")).isEqualTo("feed-name");
                assertThat(record.preparedRow().template().value("time_first_seen")).isNull();
            });
        });
        assertThat(store.findComplete(
                "source-key", "policy-v2", EffectiveTime.at(START))).isEmpty();

        execute("UPDATE confirmation_receipt SET payload_version = 1 "
                + "WHERE receipt_id = 'receipt-replayable'");
        assertThat(store.findComplete(
                "source-key", "policy-v1", EffectiveTime.at(START))).isEmpty();

        store.markTerminal(
                new ObservationId("observation-replayable"),
                EffectiveTime.at(START),
                Duration.ofDays(30));
        var purged = store.purgeExpired(EffectiveTime.at(START.plus(Duration.ofDays(31))), 10);

        assertThat(purged.purged()).isOne();
        assertThat(purged.moreEligible()).isFalse();
        assertThat(queryLong("SELECT COUNT(*) FROM confirmation_receipt")).isZero();
        assertThat(queryLong("SELECT COUNT(*) FROM canonical_observation")).isZero();

        store.markTerminal(
                new ObservationId("attempt-without-canonical-commit"),
                EffectiveTime.at(START),
                Duration.ofDays(30));
    }

    @Test
    void failed_canonical_transaction_rolls_back_confirmation_and_receipt_but_burns_reserved_ids()
            throws Exception {
        execute("""
                CREATE TRIGGER reject_boom BEFORE INSERT ON masks
                WHEN NEW.value = 'boom'
                BEGIN
                    SELECT RAISE(ABORT, 'forced canonical failure');
                END
                """);
        JdbcCanonicalLifecycleWriter writer = writer(JdbcLifecycleTransactionObserver.NOOP);

        assertThatThrownBy(() -> writer.confirm(command(
                "observation-failed", "masks", receipt("receipt-failed", 1), row("failed", "boom"))))
                .isInstanceOf(IocExtractorException.class)
                .hasMessageContaining("Failed lifecycle confirmation");

        assertThat(queryLong("SELECT COUNT(*) FROM masks")).isZero();
        assertThat(queryLong("SELECT COUNT(*) FROM masks_sources")).isZero();
        assertThat(queryLong("SELECT COUNT(*) FROM canonical_observation_commit")).isZero();
        assertThat(queryLong("SELECT COUNT(*) FROM confirmation_receipt")).isZero();
        assertThat(queryLong("SELECT next_value FROM artifact_id_allocator WHERE artifact = 'masks'"))
                .isEqualTo(2);
        assertThat(queryLong("SELECT next_value FROM lifecycle_id_allocator WHERE singleton_id = 1"))
                .isEqualTo(2);

        execute("DROP TRIGGER reject_boom");
        writer.confirm(command(
                "observation-success", "masks", receipt("receipt-success", 1), row("success", "ok")));

        assertThat(queryLong("SELECT id FROM masks WHERE row_key = 'success'"))
                .isEqualTo(2);
        assertThat(queryLong("SELECT _lifecycle_id FROM masks WHERE row_key = 'success'"))
                .isEqualTo(2);
        assertThat(queryString("SELECT state FROM confirmation_receipt WHERE receipt_id = 'receipt-success'"))
                .isEqualTo("COMPLETE");
    }

    @Test
    void confirmation_winning_write_ownership_is_not_lost_to_concurrent_expiry() throws Exception {
        JdbcCanonicalLifecycleWriter setupWriter = writer(JdbcLifecycleTransactionObserver.NOOP);
        setupWriter.confirm(command(
                "observation-initial", "masks", receipt("receipt-initial", 1), row("race", "old")));
        long oldLifecycle = queryLong("SELECT _lifecycle_id FROM masks WHERE row_key = 'race'");
        timeSource.set(START.plus(TTL));

        CountDownLatch confirmationOwnsWrite = new CountDownLatch(1);
        CountDownLatch expiryAttempted = new CountDownLatch(1);
        CountDownLatch releaseConfirmation = new CountDownLatch(1);
        JdbcLifecycleTransactionObserver writerObserver = (phase, operation, artifact) -> {
            if (operation == JdbcLifecycleTransactionObserver.Operation.CONFIRM
                    && phase == JdbcLifecycleTransactionObserver.Phase.AFTER_WRITE_OWNERSHIP) {
                confirmationOwnsWrite.countDown();
                await(releaseConfirmation, "confirmation release");
            }
        };
        JdbcLifecycleTransactionObserver expiryObserver = (phase, operation, artifact) -> {
            if (operation == JdbcLifecycleTransactionObserver.Operation.EXPIRE
                    && phase == JdbcLifecycleTransactionObserver.Phase.BEFORE_WRITE_OWNERSHIP) {
                expiryAttempted.countDown();
            }
        };
        JdbcCanonicalLifecycleWriter racingWriter = writer(writerObserver);
        JdbcExpiredArtifactStore expiry = new JdbcExpiredArtifactStore(dataSource, schemas, expiryObserver);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var confirmation = executor.submit(() -> racingWriter.confirm(command(
                    "observation-race-confirm", "masks", receipt("receipt-race-confirm", 1),
                    row("race", "new"))));
            assertThat(confirmationOwnsWrite.await(5, TimeUnit.SECONDS)).isTrue();
            var expiration = executor.submit(() -> expiry.expireDue(
                    "masks", EffectiveTime.at(START.plus(TTL)), 10));
            assertThat(expiryAttempted.await(5, TimeUnit.SECONDS)).isTrue();
            releaseConfirmation.countDown();

            assertThat(confirmation.get(5, TimeUnit.SECONDS).restarted()).isOne();
            assertThat(expiration.get(5, TimeUnit.SECONDS).expired()).isZero();
        }
        assertThat(queryLong("SELECT COUNT(*) FROM masks")).isOne();
        assertThat(queryLong("SELECT COUNT(*) FROM masks_history")).isOne();
        assertThat(queryLong("SELECT _lifecycle_id FROM masks WHERE row_key = 'race'"))
                .isNotEqualTo(oldLifecycle);
    }

    @Test
    void expiry_winning_write_ownership_closes_old_lifecycle_before_confirmation_creates_new_one()
            throws Exception {
        JdbcCanonicalLifecycleWriter setupWriter = writer(JdbcLifecycleTransactionObserver.NOOP);
        long initialRevision = setupWriter.confirm(command(
                "observation-initial", "masks", receipt("receipt-initial", 1), row("race", "old")))
                .artifactRevision();
        long oldLifecycle = queryLong("SELECT _lifecycle_id FROM masks WHERE row_key = 'race'");
        timeSource.set(START.plus(TTL));

        CountDownLatch expiryOwnsWrite = new CountDownLatch(1);
        CountDownLatch confirmationAttempted = new CountDownLatch(1);
        CountDownLatch releaseExpiry = new CountDownLatch(1);
        JdbcLifecycleTransactionObserver expiryObserver = (phase, operation, artifact) -> {
            if (operation == JdbcLifecycleTransactionObserver.Operation.EXPIRE
                    && phase == JdbcLifecycleTransactionObserver.Phase.AFTER_WRITE_OWNERSHIP) {
                expiryOwnsWrite.countDown();
                await(releaseExpiry, "expiry release");
            }
        };
        JdbcExpiredArtifactStore expiry = new JdbcExpiredArtifactStore(dataSource, schemas, expiryObserver);
        JdbcCanonicalLifecycleWriter racingWriter = writer(JdbcLifecycleTransactionObserver.NOOP);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var expiration = executor.submit(() -> expiry.expireDue(
                    "masks", EffectiveTime.at(START.plus(TTL)), 10));
            assertThat(expiryOwnsWrite.await(5, TimeUnit.SECONDS)).isTrue();
            var confirmation = executor.submit(() -> {
                confirmationAttempted.countDown();
                return racingWriter.confirm(command(
                        "observation-race-confirm", "masks", receipt("receipt-race-confirm", 1),
                        row("race", "new")));
            });
            assertThat(confirmationAttempted.await(5, TimeUnit.SECONDS)).isTrue();
            releaseExpiry.countDown();

            assertThat(expiration.get(5, TimeUnit.SECONDS).expired()).isOne();
            var confirmed = confirmation.get(5, TimeUnit.SECONDS);
            assertThat(confirmed.created()).isOne();
            assertThat(confirmed.artifactRevision())
                    .isEqualTo(initialRevision + 1);
        }
        assertThat(queryLong("SELECT COUNT(*) FROM masks")).isOne();
        assertThat(queryLong("SELECT COUNT(*) FROM masks_history")).isOne();
        assertThat(queryLong("SELECT _lifecycle_id FROM masks WHERE row_key = 'race'"))
                .isNotEqualTo(oldLifecycle);
    }

    @Test
    void lifecycle_write_preserves_public_order_and_nullable_business_times() {
        JdbcCanonicalLifecycleWriter writer = writer(JdbcLifecycleTransactionObserver.NOOP);

        writer.confirm(command(
                "observation-null-times", "masks", receipt("receipt-null-times", 1),
                rowWithIdSlot("nullable-times", "example.test", Optional.of("id"), " ")));

        var snapshot = new JdbcActiveArtifactReader(dataSource, schemas)
                .loadActive("masks", EffectiveTime.at(START));
        assertThat(snapshot.header())
                .containsExactly("id", "value", "source", "time_first_seen", "time_last_seen");
        assertThat(snapshot.records()).singleElement().satisfies(record -> {
            assertThat(record.row().value("id")).isEqualTo("1");
            assertThat(record.row().value("time_first_seen")).isNull();
            assertThat(record.row().value("time_last_seen")).isNull();
        });
    }

    @Test
    void confirmation_fails_closed_on_invalid_persisted_lifecycle_order() throws Exception {
        JdbcCanonicalLifecycleWriter writer = writer(JdbcLifecycleTransactionObserver.NOOP);
        writer.confirm(command(
                "observation-valid", "masks", receipt("receipt-valid", 1),
                row("corrupt-order", "example.test")));
        execute("""
                UPDATE masks
                SET _last_confirmed_at_epoch_ms = _valid_until_epoch_ms
                WHERE row_key = 'corrupt-order'
                """);

        assertThatThrownBy(() -> writer.confirm(command(
                "observation-rejected", "masks", receipt("receipt-rejected", 1),
                row("corrupt-order", "example.test"))))
                .isInstanceOf(IocExtractorException.class)
                .hasMessageContaining("invalid ordered metadata");

        assertThat(queryLong("SELECT COUNT(*) FROM canonical_observation_commit "
                + "WHERE observation_id = 'observation-rejected'"))
                .isZero();
        assertThat(queryLong("SELECT COUNT(*) FROM confirmation_receipt "
                + "WHERE receipt_id = 'receipt-rejected'"))
                .isZero();
    }

    @Test
    void constructor_rejects_ambiguous_schema_and_public_id_allocator_catalogs() {
        assertThatThrownBy(() -> new JdbcCanonicalLifecycleWriter(
                dataSource,
                List.of(schema("masks"), schema("masks")),
                List.of(),
                timeSource,
                new FixedRecordValidityPolicy(TTL),
                ALLOCATOR_CLOCK))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Duplicate dataframe artifact schema: masks");

        assertThatThrownBy(() -> new JdbcCanonicalLifecycleWriter(
                dataSource,
                schemas,
                List.of(new ArtifactIdAllocatorDefinition(
                        "unknown", ArtifactIdStrategy.ASCENDING, 1, 1)),
                timeSource,
                new FixedRecordValidityPolicy(TTL),
                ALLOCATOR_CLOCK))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does not match an id-bearing artifact: unknown");

        var definition = new ArtifactIdAllocatorDefinition(
                "masks", ArtifactIdStrategy.ASCENDING, 1, 1);
        assertThatThrownBy(() -> new JdbcCanonicalLifecycleWriter(
                dataSource,
                schemas,
                List.of(definition, definition),
                timeSource,
                new FixedRecordValidityPolicy(TTL),
                ALLOCATOR_CLOCK))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Duplicate public id allocator definition: masks");
    }

    @Test
    void confirmation_rejects_commands_that_violate_the_artifact_schema_contract() {
        JdbcCanonicalLifecycleWriter writer = writer(JdbcLifecycleTransactionObserver.NOOP);

        assertThatThrownBy(() -> writer.confirm(command(
                "observation-unknown", "unknown", receipt("receipt-unknown", 1))))
                .isInstanceOf(IocExtractorException.class)
                .hasMessageContaining("Unknown dataframe artifact: unknown");

        CanonicalArtifactConfirmation wrongHeader = new CanonicalArtifactConfirmation(
                new ObservationId("observation-wrong-header"),
                "source-key",
                receipt("receipt-wrong-header", 1),
                "masks",
                List.of("id", "value"),
                List.of());
        assertThatThrownBy(() -> writer.confirm(wrongHeader))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("header does not match artifact schema: masks");

        assertThatThrownBy(() -> writer.confirm(command(
                "observation-missing-id-slot", "masks", receipt("receipt-missing-id-slot", 1),
                rowWithIdSlot("missing-id-slot", "value", Optional.empty(), null))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("public-id slot does not match artifact schema: masks");

        assertThatThrownBy(() -> writer.confirm(command(
                "observation-wrong-id-slot", "masks", receipt("receipt-wrong-id-slot", 1),
                rowWithIdSlot("wrong-id-slot", "value", Optional.of("value"), null))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("public-id slot does not match artifact schema: masks");

        assertThatThrownBy(() -> writer.confirm(command(
                "observation-supplied-id", "masks", receipt("receipt-supplied-id", 1),
                rowWithIdSlot("supplied-id", "value", Optional.of("id"), "7"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Service-owned public id must remain deferred");
    }

    @Test
    void observation_identity_cannot_cross_sources_or_resume_after_terminal_state() {
        JdbcCanonicalLifecycleWriter writer = writer(JdbcLifecycleTransactionObserver.NOOP);
        writer.confirm(command(
                "observation-owned", "masks", receipt("receipt-owned", 1), row("owned", "value")));

        assertThatThrownBy(() -> writer.confirm(commandForSource(
                "observation-owned", "another-source", "masks", receipt("receipt-owned-replay", 1),
                row("owned-replay", "value"))))
                .isInstanceOf(IocExtractorException.class)
                .hasMessageContaining("already used for another source");

        new JdbcConfirmationReceiptStore(dataSource, schemas, Duration.ofDays(30)).markTerminal(
                new ObservationId("observation-owned"),
                EffectiveTime.at(START),
                Duration.ofDays(30));

        assertThatThrownBy(() -> writer.confirm(command(
                "observation-owned", "hashes", receipt("receipt-terminal", 1),
                row("terminal", "AABB"))))
                .isInstanceOf(IocExtractorException.class)
                .hasMessageContaining("Canonical observation identity is not writable");
    }

    @Test
    void ordered_field_uses_admission_order_and_distinguishes_public_from_metadata_changes()
            throws Exception {
        JdbcCanonicalLifecycleWriter writer = writer(JdbcLifecycleTransactionObserver.NOOP);
        var registrations = new JdbcObservationRegistrationStore(dataSource, ALLOCATOR_CLOCK);
        RegisteredObservation older = registrations.registerNew(
                new ObservationId("ordered-older"), ObservationOrigin.DOCUMENT);
        RegisteredObservation newer = registrations.registerNew(
                new ObservationId("ordered-newer"), ObservationOrigin.DOCUMENT);

        var first = writer.confirm(orderedCommand(
                newer, receipt("ordered-newer-receipt", 1), "new-name", 20));
        var stale = writer.confirm(orderedCommand(
                older, receipt("ordered-older-receipt", 1), "old-name", 10));
        RegisteredObservation newest = registrations.registerNew(
                new ObservationId("ordered-newest"), ObservationOrigin.DOCUMENT);
        var sameValue = writer.confirm(orderedCommand(
                newest, receipt("ordered-newest-receipt", "ordered-policy-v2", 1), "new-name", 30));
        long newestOrder = newest.admissionOrder().value();
        RegisteredObservation empty = registrations.registerNew(
                new ObservationId("ordered-empty"), ObservationOrigin.DOCUMENT);
        var emptyValue = writer.confirm(orderedCommand(
                empty, receipt("ordered-empty-receipt", 1), "   ", 40));

        assertThat(first.created()).isOne();
        assertThat(stale.publicRowsUpdated()).isZero();
        assertThat(sameValue.publicRowsUpdated()).isZero();
        assertThat(sameValue.metadataOnlyRows()).isOne();
        assertThat(sameValue.artifactRevision()).isEqualTo(first.artifactRevision());
        assertThat(emptyValue.metadataOnlyRows()).isZero();
        assertThat(queryString("SELECT value FROM masks WHERE row_key = 'ordered-row'"))
                .isEqualTo("new-name");
        assertThat(queryLong("SELECT admission_order FROM canonical_lifecycle_field_origin "
                + "WHERE artifact = 'masks' AND field_name = 'value'"))
                .isEqualTo(newestOrder);
        var replayable = new JdbcConfirmationReceiptStore(dataSource, schemas, Duration.ofDays(30))
                .findComplete("source-key", "ordered-policy-v2", EffectiveTime.at(START))
                .orElseThrow();
        assertThat(replayable.artifacts()).singleElement().satisfies(artifact ->
                assertThat(artifact.records().snapshot()).singleElement().satisfies(record ->
                        assertThat(record.preparedRow().orderedFieldPositions())
                                .containsEntry("value", new OccurrencePosition(30))));
    }

    @Test
    @Timeout(20)
    void later_registered_observation_wins_when_it_commits_before_an_older_worker() throws Exception {
        var registrations = new JdbcObservationRegistrationStore(dataSource, ALLOCATOR_CLOCK);
        RegisteredObservation older = registrations.registerNew(
                new ObservationId("concurrent-older"), ObservationOrigin.DOCUMENT);
        RegisteredObservation newer = registrations.registerNew(
                new ObservationId("concurrent-newer"), ObservationOrigin.DOCUMENT);
        CountDownLatch olderReachedWrite = new CountDownLatch(1);
        CountDownLatch releaseOlder = new CountDownLatch(1);
        JdbcLifecycleTransactionObserver delayedOlder = (phase, operation, artifact) -> {
            if (operation == JdbcLifecycleTransactionObserver.Operation.CONFIRM
                    && phase == JdbcLifecycleTransactionObserver.Phase.BEFORE_WRITE_OWNERSHIP) {
                olderReachedWrite.countDown();
                await(releaseOlder, "older ordered confirmation release");
            }
        };
        JdbcCanonicalLifecycleWriter olderWriter = writer(delayedOlder);
        JdbcCanonicalLifecycleWriter newerWriter = writer(JdbcLifecycleTransactionObserver.NOOP);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var olderCompletion = executor.submit(() -> olderWriter.confirm(orderedCommand(
                    older, receipt("concurrent-older-receipt", 1), "older", 10)));
            assertThat(olderReachedWrite.await(5, TimeUnit.SECONDS)).isTrue();
            var newerCompletion = executor.submit(() -> newerWriter.confirm(orderedCommand(
                    newer, receipt("concurrent-newer-receipt", 1), "newer", 20)));
            try {
                assertThat(newerCompletion.get(5, TimeUnit.SECONDS).created()).isOne();
            } finally {
                releaseOlder.countDown();
            }
            assertThat(olderCompletion.get(5, TimeUnit.SECONDS).publicRowsUpdated()).isZero();
        }

        assertThat(queryString("SELECT value FROM masks WHERE row_key = 'ordered-row'"))
                .isEqualTo("newer");
        assertThat(queryLong("SELECT admission_order FROM canonical_lifecycle_field_origin "
                + "WHERE artifact = 'masks' AND field_name = 'value'"))
                .isEqualTo(newer.admissionOrder().value());
    }

    @Test
    void ordered_field_and_origin_rollback_together_when_public_update_fails() throws Exception {
        JdbcCanonicalLifecycleWriter writer = writer(JdbcLifecycleTransactionObserver.NOOP);
        var registrations = new JdbcObservationRegistrationStore(dataSource, ALLOCATOR_CLOCK);
        RegisteredObservation first = registrations.registerNew(
                new ObservationId("atomic-first"), ObservationOrigin.DOCUMENT);
        writer.confirm(orderedCommand(first, receipt("atomic-first-receipt", 1), "first", 1));
        long firstOrder = first.admissionOrder().value();
        execute("""
                CREATE TRIGGER reject_ordered_update BEFORE UPDATE OF value ON masks
                BEGIN
                    SELECT RAISE(ABORT, 'forced ordered update failure');
                END
                """);
        RegisteredObservation second = registrations.registerNew(
                new ObservationId("atomic-second"), ObservationOrigin.DOCUMENT);

        assertThatThrownBy(() -> writer.confirm(orderedCommand(
                second, receipt("atomic-second-receipt", 1), "second", 2)))
                .isInstanceOf(IocExtractorException.class)
                .hasMessageContaining("Failed lifecycle confirmation");

        assertThat(queryString("SELECT value FROM masks WHERE row_key = 'ordered-row'"))
                .isEqualTo("first");
        assertThat(queryLong("SELECT admission_order FROM canonical_lifecycle_field_origin "
                + "WHERE artifact = 'masks' AND field_name = 'value'"))
                .isEqualTo(firstOrder);
        assertThat(queryLong("SELECT COUNT(*) FROM canonical_observation_commit "
                + "WHERE observation_id = 'atomic-second'"))
                .isZero();
        assertThat(queryLong("SELECT COUNT(*) FROM confirmation_receipt "
                + "WHERE receipt_id = 'atomic-second-receipt'"))
                .isZero();
    }

    @Test
    void expiry_archives_field_origin_and_reappearance_starts_a_new_origin() throws Exception {
        JdbcCanonicalLifecycleWriter writer = writer(JdbcLifecycleTransactionObserver.NOOP);
        var registrations = new JdbcObservationRegistrationStore(dataSource, ALLOCATOR_CLOCK);
        RegisteredObservation first = registrations.registerNew(
                new ObservationId("expiry-first"), ObservationOrigin.DOCUMENT);
        writer.confirm(orderedCommand(first, receipt("expiry-first-receipt", 1), "first", 1));
        long oldLifecycle = queryLong("SELECT _lifecycle_id FROM masks WHERE row_key = 'ordered-row'");
        timeSource.set(START.plus(TTL));
        RegisteredObservation second = registrations.registerNew(
                new ObservationId("expiry-second"), ObservationOrigin.DOCUMENT);

        var restarted = writer.confirm(orderedCommand(
                second, receipt("expiry-second-receipt", 1), "second", 2));

        assertThat(restarted.restarted()).isOne();
        assertThat(queryLong("SELECT COUNT(*) FROM canonical_lifecycle_field_origin_history "
                + "WHERE artifact = 'masks' AND lifecycle_id = " + oldLifecycle))
                .isOne();
        assertThat(queryLong("SELECT admission_order FROM canonical_lifecycle_field_origin "
                + "WHERE artifact = 'masks' AND field_name = 'value'"))
                .isEqualTo(second.admissionOrder().value());

        registrations.markTerminal(first.observationId(), first.namespaceId());
        assertThat(registrations.purgeTerminal(first)).isFalse();
        assertThat(new JdbcLifecycleHistoryStore(dataSource, schemas)
                .purge("masks", EffectiveTime.at(START.plus(TTL)), 10).purged())
                .isOne();
        assertThat(registrations.purgeTerminal(first)).isFalse();
        var receipts = new JdbcConfirmationReceiptStore(dataSource, schemas, Duration.ofDays(30));
        receipts.markTerminal(first.observationId(), EffectiveTime.at(START.plus(TTL)), Duration.ofDays(30));
        assertThat(receipts.purgeExpired(
                EffectiveTime.at(START.plus(TTL).plus(Duration.ofDays(31))), 1).purged())
                .isOne();
        assertThat(registrations.purgeTerminal(first)).isTrue();
    }

    @Test
    void committedReceiptIsReplayableDuringPauseButNewObservationWaits() throws Exception {
        var admission = new JdbcWriterAdmission();
        var checkpoint = new JdbcTrustedTimeCheckpoint(dataSource, admission);
        var proof = java.util.UUID.randomUUID();
        checkpoint.save(new byte[] {1}, java.util.Optional.of(proof));
        var clock = new JdbcLifecycleClock(dataSource, ALLOCATOR_CLOCK,
                new com.iocextractor.application.artifact.lifecycle.LifecycleClockPolicy(
                        Duration.ofSeconds(2), Duration.ofSeconds(30)), admission,
                () -> java.util.Optional.of(new TrustedLifecycleObservation(
                        proof, START, START.minusMillis(1), START.plusMillis(1))));
        var writer = new JdbcCanonicalLifecycleWriter(dataSource, schemas,
                List.of(new ArtifactIdAllocatorDefinition("masks", ArtifactIdStrategy.ASCENDING, 1, 1)),
                clock, new FixedRecordValidityPolicy(TTL), ALLOCATOR_CLOCK, List.of(), admission);
        var committed = command("trusted-first", "masks", receipt("trusted-first-receipt", 1),
                row("trusted", "trusted.example"));
        var next = command("trusted-next", "masks", receipt("trusted-next-receipt", 1),
                row("trusted", "trusted.example"));

        assertThat(writer.confirm(committed).publicRowsChanged()).isOne();
        checkpoint.save(new byte[] {2}, java.util.Optional.empty());
        assertThat(writer.confirm(committed).replayed()).isTrue();
        assertThatThrownBy(() -> writer.confirm(next)).isInstanceOf(
                com.iocextractor.application.artifact.lifecycle.LifecycleTimeDeferredException.class);
        assertThat(queryLong("SELECT COUNT(*) FROM canonical_observation_commit")).isOne();

        checkpoint.save(new byte[] {3}, java.util.Optional.of(proof));
        assertThat(writer.confirm(next).renewed()).isOne();
        assertThat(queryLong("SELECT COUNT(*) FROM canonical_observation_commit")).isEqualTo(2);
    }

    @Test
    void receiptReuseChecksUpperBoundAndAnExistingPinSurvivesRevocation() throws Exception {
        writer(JdbcLifecycleTransactionObserver.NOOP).confirm(
                command("confirm-for-pin", "masks", receipt("pin-receipt", 1), row("pinned", "pinned.example")));
        long expiryMillis = queryLong("SELECT purge_after_ms FROM confirmation_receipt WHERE receipt_id='pin-receipt'");
        Instant expiry = Instant.ofEpochMilli(expiryMillis);
        var admission = new JdbcWriterAdmission();
        var checkpoint = new JdbcTrustedTimeCheckpoint(dataSource, admission);
        var proof = java.util.UUID.randomUUID();
        var sample = new AtomicReference<>(new TrustedLifecycleObservation(
                proof, expiry.minusMillis(2), expiry.minusMillis(5), expiry));
        checkpoint.save(new byte[] {1}, java.util.Optional.of(proof));
        var clock = new JdbcLifecycleClock(dataSource, ALLOCATOR_CLOCK,
                new com.iocextractor.application.artifact.lifecycle.LifecycleClockPolicy(
                        Duration.ofSeconds(2), Duration.ofSeconds(30)), admission,
                () -> java.util.Optional.of(sample.get()));
        var store = new JdbcConfirmationReceiptStore(dataSource, schemas, Duration.ofDays(30), admission, clock);
        var id = new ObservationId("reuse-pinned");
        new JdbcObservationRegistrationStore(dataSource, ALLOCATOR_CLOCK).registerNew(id, ObservationOrigin.DOCUMENT);
        var requested = EffectiveTime.at(expiry.minusMillis(4));

        assertThat(store.findComplete("source-key", "policy-v1", requested)).isEmpty();
        assertThat(store.pin(id, "source-key", "policy-v1", requested)).isEmpty();

        sample.set(new TrustedLifecycleObservation(proof, expiry.minusMillis(1),
                expiry.minusMillis(2), expiry.minusNanos(1_000_000)));
        var pinned = store.pin(id, "source-key", "policy-v1", requested);
        assertThat(pinned).isPresent();
        var legacy = new JdbcConfirmationReceiptStore(dataSource, schemas);
        assertThat(legacy.pin(id, "source-key", "policy-v1", requested)).isPresent();

        execute("UPDATE confirmation_receipt SET payload_version=1 WHERE receipt_id='pin-receipt'");
        assertThatThrownBy(() -> store.pinned(id, "source-key", "policy-v1"))
                .hasMessage("Pinned document receipt identity conflict");
        execute("UPDATE confirmation_receipt SET payload_version=2, state='STAGING', "
                + "completed_at_ms=NULL, purge_after_ms=NULL WHERE receipt_id='pin-receipt'");
        assertThatThrownBy(() -> store.pinned(id, "source-key", "policy-v1"))
                .hasMessage("Pinned document receipt identity conflict");
        execute("UPDATE confirmation_receipt SET state='COMPLETE', completed_at_ms="
                + START.toEpochMilli() + ", purge_after_ms=" + expiryMillis + " WHERE receipt_id='pin-receipt'");
        assertThatThrownBy(() -> store.pinned(id, "other-source", "policy-v1"))
                .hasMessage("Pinned document receipt identity conflict");
        assertThatThrownBy(() -> store.pinned(id, "source-key", "other-policy"))
                .hasMessage("Pinned document receipt identity conflict");

        checkpoint.save(new byte[] {2}, java.util.Optional.empty());
        assertThat(store.pinned(id, "source-key", "policy-v1"))
                .hasValueSatisfying(snapshot -> assertThat(snapshot.id()).isEqualTo(pinned.orElseThrow().id()));
        assertThatThrownBy(() -> store.findComplete("source-key", "policy-v1", requested))
                .isInstanceOf(com.iocextractor.application.artifact.lifecycle.LifecycleTimeDeferredException.class);
    }

    private JdbcCanonicalLifecycleWriter writer(JdbcLifecycleTransactionObserver observer) {
        return new JdbcCanonicalLifecycleWriter(
                dataSource,
                schemas,
                List.of(
                        new ArtifactIdAllocatorDefinition("masks", ArtifactIdStrategy.ASCENDING, 1, 1),
                        new ArtifactIdAllocatorDefinition("hashes", ArtifactIdStrategy.ASCENDING, 1, 1)),
                timeSource,
                new FixedRecordValidityPolicy(TTL),
                ALLOCATOR_CLOCK,
                observer);
    }

    private CanonicalArtifactConfirmation command(String observation,
                                                  String artifact,
                                                  ConfirmationReceiptContext receipt,
                                                  CanonicalRecordConfirmation... records) {
        return commandForSource(observation, "source-key", artifact, receipt, records);
    }

    private CanonicalArtifactConfirmation commandForSource(String observation,
                                                           String sourceKey,
                                                           String artifact,
                                                           ConfirmationReceiptContext receipt,
                                                           CanonicalRecordConfirmation... records) {
        return new CanonicalArtifactConfirmation(
                new ObservationId(observation),
                sourceKey,
                receipt,
                artifact,
                List.of("id", "value", "source", "time_first_seen", "time_last_seen"),
                List.of(records));
    }

    private CanonicalArtifactConfirmation orderedCommand(RegisteredObservation registration,
                                                          ConfirmationReceiptContext receipt,
                                                          String value,
                                                          long position) {
        LinkedHashMap<String, String> values = new LinkedHashMap<>();
        values.put("id", null);
        values.put("value", value);
        values.put("source", "feed-name");
        values.put("time_first_seen", null);
        values.put("time_last_seen", null);
        var record = new CanonicalRecordConfirmation(
                new ArtifactRowKey("ordered-row"),
                new PreparedArtifactRow(
                        ArtifactRow.ordered(values), Optional.of("id"),
                        Map.of("value", new OccurrencePosition(position))));
        return new CanonicalArtifactConfirmation(
                registration.observationId(), "source-key", receipt, "masks",
                List.of("id", "value", "source", "time_first_seen", "time_last_seen"),
                List.of(record), registration);
    }

    private CanonicalRecordConfirmation row(String rowKey, String value) {
        LinkedHashMap<String, String> values = new LinkedHashMap<>();
        values.put("id", null);
        values.put("value", value);
        values.put("source", "feed-name");
        values.put("time_first_seen", null);
        values.put("time_last_seen", null);
        return new CanonicalRecordConfirmation(
                new ArtifactRowKey(rowKey),
                new PreparedArtifactRow(ArtifactRow.ordered(values), Optional.of("id")));
    }

    private CanonicalRecordConfirmation rowWithIdSlot(String rowKey,
                                                      String value,
                                                      Optional<String> idColumn,
                                                      String id) {
        LinkedHashMap<String, String> values = new LinkedHashMap<>();
        values.put("id", id);
        values.put("value", value);
        values.put("source", "feed-name");
        values.put("time_first_seen", null);
        values.put("time_last_seen", null);
        return new CanonicalRecordConfirmation(
                new ArtifactRowKey(rowKey),
                new PreparedArtifactRow(ArtifactRow.ordered(values), idColumn));
    }

    private ConfirmationReceiptContext receipt(String id, int expectedArtifacts) {
        return receipt(id, "policy-v1", expectedArtifacts);
    }

    private ConfirmationReceiptContext receipt(String id, String policy, int expectedArtifacts) {
        return new ConfirmationReceiptContext(
                new ConfirmationReceiptId(id), policy, expectedArtifacts, Duration.ofDays(30));
    }

    private DataframeArtifactSchema schema(String artifact) {
        return new DataframeArtifactSchema(artifact, List.of(
                new DataframeColumn("id", "INTEGER"),
                new DataframeColumn("value", "TEXT"),
                new DataframeColumn("source", "TEXT"),
                new DataframeColumn("time_first_seen", "TEXT"),
                new DataframeColumn("time_last_seen", "TEXT")));
    }

    private void activate() {
        var control = new JdbcLifecycleControlStore(dataSource, schemas);
        var disabled = control.load();
        var activating = disabled.beginActivation("fixed-1h-v1");
        assertThat(control.compareAndSet(disabled, activating)).isTrue();
        assertThat(control.compareAndSet(
                activating, activating.completeActivation(EffectiveTime.at(START)))).isTrue();
    }

    private void execute(String sql) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             var statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private long queryLong(String sql) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             var statement = connection.createStatement();
             var resultSet = statement.executeQuery(sql)) {
            assertThat(resultSet.next()).isTrue();
            return resultSet.getLong(1);
        }
    }

    private String queryString(String sql) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             var statement = connection.createStatement();
             var resultSet = statement.executeQuery(sql)) {
            assertThat(resultSet.next()).isTrue();
            return resultSet.getString(1);
        }
    }

    private static void await(CountDownLatch latch, String description) {
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException(description + " barrier timed out");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(description + " barrier interrupted", e);
        }
    }

    private static final class MutableTimeSource implements LifecycleTimeSource {

        private final AtomicReference<Instant> instant;
        private final AtomicInteger samples;

        private MutableTimeSource(Instant instant) {
            this.instant = new AtomicReference<>(instant);
            this.samples = new AtomicInteger();
        }

        private void set(Instant value) {
            instant.set(value);
        }

        @Override
        public EffectiveTime now() {
            samples.incrementAndGet();
            return EffectiveTime.at(instant.get());
        }
    }
}
