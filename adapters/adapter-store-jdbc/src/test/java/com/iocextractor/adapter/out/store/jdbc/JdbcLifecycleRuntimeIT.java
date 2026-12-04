package com.iocextractor.adapter.out.store.jdbc;

import com.iocextractor.application.tck.junit.IntegrationTest;
import com.iocextractor.application.artifact.lifecycle.EffectiveTime;
import com.iocextractor.application.artifact.lifecycle.LifecycleClockPolicy;
import com.iocextractor.application.artifact.lifecycle.LifecycleClockStatus;
import com.iocextractor.application.artifact.lifecycle.LifecycleClockUnsafeException;
import com.iocextractor.application.artifact.lifecycle.LifecycleTimeDeferredException;
import com.iocextractor.application.artifact.lifecycle.ProjectionGeneration;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.LockSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
class JdbcLifecycleRuntimeIT {

    private static final Instant NOW = Instant.parse("2026-08-16T02:00:00Z");

    @TempDir
    Path tempDir;

    private HikariDataSource dataSource;

    @AfterEach
    void close() {
        if (dataSource != null) {
            dataSource.close();
        }
    }

    @Test
    void safeClockSamplesAfterWriteOwnershipEvenWhenUtcAdvancesDuringAcquisition() throws Exception {
        initialize("ownership-clock.db");
        MutableClock wall = new MutableClock(NOW);
        var policy = new LifecycleClockPolicy(Duration.ofSeconds(2), Duration.ofSeconds(30));
        var clock = new JdbcLifecycleClock(dataSource, wall, policy);
        clock.now();
        try (var connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            var acquired = new java.util.concurrent.atomic.AtomicBoolean();
            Connection delayed = jdbcProxy(Connection.class, (method, arguments) -> {
                Object result = invokeJdbc(connection, method, arguments);
                if (method.getName().equals("prepareStatement") && ((String) arguments[0]).contains(
                        "SET safe_time_high_water_ms = safe_time_high_water_ms")) {
                    var statement = (java.sql.PreparedStatement) result;
                    return jdbcProxy(java.sql.PreparedStatement.class, (call, values) -> {
                        if (call.getName().equals("executeUpdate") && acquired.compareAndSet(false, true)) {
                            wall.set(NOW.plusSeconds(3));
                            // Another writer advanced the durable authority before this writer obtained ownership.
                            try (var advance = connection.createStatement()) {
                                advance.executeUpdate("UPDATE canonical_lifecycle_control SET safe_time_high_water_ms="
                                        + NOW.plusSeconds(3).toEpochMilli());
                            }
                        }
                        return invokeJdbc(statement, call, values);
                    });
                }
                return result;
            });

            assertThat(clock.now(delayed).value()).isEqualTo(NOW.plusSeconds(3));
            connection.commit();
        }
        assertThat(clock.inspect().status()).isEqualTo(LifecycleClockStatus.SAFE);
        assertThat(queryNullableLong("SELECT clamp_started_at_ms FROM canonical_lifecycle_control")).isNull();
    }

    @Test
    void readOnlyClockInspectionSamplesAfterAcquiringItsHighWaterSnapshot() throws Exception {
        initialize("inspect-clock.db");
        MutableClock wall = new MutableClock(NOW);
        var policy = new LifecycleClockPolicy(Duration.ofSeconds(2), Duration.ofSeconds(30));
        new JdbcLifecycleClock(dataSource, wall, policy).now();
        var delayed = new org.springframework.jdbc.datasource.DelegatingDataSource(dataSource) {
            @Override public Connection getConnection() throws SQLException {
                wall.set(NOW.plusSeconds(3));
                execute("UPDATE canonical_lifecycle_control SET safe_time_high_water_ms=" + wall.millis());
                return super.getConnection();
            }
        };

        var inspected = new JdbcLifecycleClock(delayed, wall, policy).inspect();

        assertThat(inspected.status()).isEqualTo(LifecycleClockStatus.SAFE);
        assertThat(inspected.rawTime()).isEqualTo(NOW.plusSeconds(3));
        assertThat(queryNullableLong("SELECT clamp_started_at_ms FROM canonical_lifecycle_control")).isNull();
    }

    private static <T> T jdbcProxy(Class<T> type, JdbcInvocation invocation) {
        return type.cast(java.lang.reflect.Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (proxy, method, arguments) -> invocation.call(method, arguments)));
    }

    private static Object invokeJdbc(Object delegate, java.lang.reflect.Method method, Object[] arguments) throws Throwable {
        try { return method.invoke(delegate, arguments); }
        catch (java.lang.reflect.InvocationTargetException failure) { throw failure.getCause(); }
    }

    @FunctionalInterface private interface JdbcInvocation {
        Object call(java.lang.reflect.Method method, Object[] arguments) throws Throwable;
    }

    @Test
    void safe_clock_advances_high_water_clamps_small_rollback_and_recovers() throws Exception {
        initialize("clock.db");
        MutableClock wall = new MutableClock(NOW);
        AtomicLong monotonic = new AtomicLong();
        var clock = new JdbcLifecycleClock(dataSource, wall,
                new LifecycleClockPolicy(Duration.ofSeconds(2), Duration.ofSeconds(30)),
                monotonic::get);

        assertThat(clock.now().value()).isEqualTo(NOW);
        wall.set(NOW.minusSeconds(1));

        assertThat(clock.now().value()).isEqualTo(NOW);
        assertThat(clock.inspect().status()).isEqualTo(LifecycleClockStatus.CLAMPED);
        assertThat(queryLong("SELECT safe_time_high_water_ms FROM canonical_lifecycle_control"))
                .isEqualTo(NOW.toEpochMilli());
        assertThat(queryLong("SELECT clamp_started_at_ms FROM canonical_lifecycle_control"))
                .isEqualTo(NOW.minusSeconds(1).toEpochMilli());

        wall.set(NOW.plusSeconds(1));
        assertThat(clock.now().value()).isEqualTo(NOW.plusSeconds(1));
        assertThat(clock.inspect().status()).isEqualTo(LifecycleClockStatus.SAFE);
        assertThat(queryNullableLong("SELECT clamp_started_at_ms FROM canonical_lifecycle_control"))
                .isNull();
    }

    @Test
    void safe_clock_fails_closed_for_material_or_prolonged_rollback() throws Exception {
        initialize("unsafe-clock.db");
        MutableClock wall = new MutableClock(NOW);
        AtomicLong monotonic = new AtomicLong();
        var clock = new JdbcLifecycleClock(dataSource, wall,
                new LifecycleClockPolicy(Duration.ofSeconds(2), Duration.ofSeconds(30)),
                monotonic::get);
        clock.now();

        wall.set(NOW.minusSeconds(3));
        assertThatThrownBy(clock::now).isInstanceOf(LifecycleClockUnsafeException.class);
        assertThat(queryLong("SELECT safe_time_high_water_ms FROM canonical_lifecycle_control"))
                .isEqualTo(NOW.toEpochMilli());

        wall.set(NOW.minusSeconds(1));
        clock.now();
        monotonic.set(Duration.ofSeconds(31).toNanos());
        assertThatThrownBy(clock::now).isInstanceOf(LifecycleClockUnsafeException.class);
        assertThat(clock.inspect().status()).isEqualTo(LifecycleClockStatus.UNSAFE);
    }

    @Test
    void restartedClockUsesPersistedClampAgeBeforeItsNewLocalMonotonicSample() throws Exception {
        initialize("restart-clamp.db");
        MutableClock wall = new MutableClock(NOW);
        var policy = new LifecycleClockPolicy(Duration.ofSeconds(2), Duration.ofSeconds(30));
        var first = new JdbcLifecycleClock(dataSource, wall, policy, () -> 0L);
        first.now(); wall.set(NOW.minusSeconds(2)); first.now();
        wall.set(NOW.minusSeconds(1));
        var restarted = new JdbcLifecycleClock(dataSource, wall, policy, () -> 0L);
        assertThat(restarted.inspect().clampAge()).isEqualTo(Duration.ofSeconds(1));
        assertThat(restarted.now().value()).isEqualTo(NOW);
        assertThat(restarted.inspect().clampAge()).isEqualTo(Duration.ofSeconds(1));
        wall.set(NOW.minusSeconds(3));
        assertThat(restarted.inspect().status()).isEqualTo(LifecycleClockStatus.UNSAFE);
        assertThatThrownBy(restarted::now).isInstanceOf(LifecycleClockUnsafeException.class);
        assertThat(queryLong("SELECT safe_time_high_water_ms FROM canonical_lifecycle_control")).isEqualTo(NOW.toEpochMilli());
    }

    @Test
    void missingOrUnwritableSafeClockAuthorityFailsClosedWithoutInventingUtc() throws Exception {
        initialize("missing-clock.db");
        var clock = new JdbcLifecycleClock(dataSource, Clock.fixed(NOW, ZoneOffset.UTC),
                new LifecycleClockPolicy(Duration.ofSeconds(2), Duration.ofSeconds(30)));
        try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
            statement.execute("CREATE TRIGGER suppress_clock BEFORE UPDATE ON canonical_lifecycle_control"
                    + " WHEN NEW.safe_time_high_water_ms IS NOT OLD.safe_time_high_water_ms BEGIN SELECT RAISE(IGNORE); END");
            assertThatThrownBy(clock::now).hasMessage("Lifecycle clock control row is missing");
            assertThat(queryNullableLong("SELECT safe_time_high_water_ms FROM canonical_lifecycle_control")).isNull();
            statement.execute("DROP TRIGGER suppress_clock");
            statement.execute("DELETE FROM canonical_lifecycle_control");
            assertThatThrownBy(clock::inspect).hasRootCauseMessage("Lifecycle clock control row is missing");
            assertThatThrownBy(clock::now).hasMessage("Lifecycle clock control row is missing");
            statement.execute("DROP TABLE canonical_lifecycle_control");
            assertThatThrownBy(clock::now).hasMessage("Failed to establish safe lifecycle time").hasRootCauseInstanceOf(SQLException.class);
            assertThatThrownBy(clock::inspect).hasMessage("Failed to inspect lifecycle clock").hasRootCauseInstanceOf(SQLException.class);
        }
    }

    @Test
    @Timeout(15)
    void safe_clock_waits_for_shared_writer_admission() throws Exception {
        initialize("clock-admission.db");
        var admission = new JdbcWriterAdmission();
        var clock = new JdbcLifecycleClock(dataSource, Clock.fixed(NOW, ZoneOffset.UTC),
                new LifecycleClockPolicy(Duration.ofSeconds(2), Duration.ofSeconds(30)), admission);
        CountDownLatch holderEntered = new CountDownLatch(1);
        CountDownLatch releaseHolder = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(2)) {
            Future<?> holder = executor.submit(() -> admission.execute(() -> {
                holderEntered.countDown();
                await(releaseHolder);
                return null;
            }));
            assertThat(holderEntered.await(5, TimeUnit.SECONDS)).isTrue();

            Future<EffectiveTime> sample = executor.submit(() -> clock.now());
            awaitQueuedWriter(admission);
            assertThat(sample).isNotDone();

            releaseHolder.countDown();
            holder.get(5, TimeUnit.SECONDS);
            assertThat(sample.get(5, TimeUnit.SECONDS)).isEqualTo(EffectiveTime.at(NOW));
        } finally {
            releaseHolder.countDown();
        }
    }

    @Test
    void history_retention_is_bounded_and_cascades_compact_sources() throws Exception {
        initialize("retention.db");
        insertHistory(1, 100);
        insertHistory(2, 200);
        var history = new JdbcLifecycleHistoryStore(dataSource, List.of(masksSchema()));

        var first = history.purge("masks", EffectiveTime.at(Instant.ofEpochMilli(1_000)), 1);

        assertThat(first.purged()).isOne();
        assertThat(first.moreEligible()).isTrue();
        assertThat(queryLong("SELECT COUNT(*) FROM masks_history")).isOne();
        assertThat(queryLong("SELECT COUNT(*) FROM masks_history_sources")).isOne();
        assertThat(history.purge("masks", EffectiveTime.at(Instant.ofEpochMilli(1_000)), 1).purged())
                .isOne();
    }

    @Test
    void reconciliation_checkpoint_recovers_interrupted_cycle_and_keeps_constant_cardinality() throws Exception {
        initialize("cycles.db");
        var store = new JdbcLifecycleReconciliationStore(dataSource);
        var interrupted = store.start(EffectiveTime.at(NOW));
        store.recordBatch(interrupted, 4);

        assertThat(store.failInterrupted(EffectiveTime.at(NOW.plusSeconds(1)),
                "LIFECYCLE.RECONCILIATION_INTERRUPTED")).isOne();
        assertThat(queryString("SELECT state FROM lifecycle_reconcile_state WHERE singleton_id = 1"))
                .isEqualTo("FAILED");

        var completed = store.start(EffectiveTime.at(NOW.plusSeconds(2)));
        store.recordBatch(completed, 7);
        store.complete(completed, EffectiveTime.at(NOW.plusSeconds(3)), 7, 1);
        assertThat(completed.value()).isEqualTo(2);
        assertThat(queryString("SELECT state FROM lifecycle_reconcile_state WHERE singleton_id = 1"))
                .isEqualTo("COMPLETED");
        assertThat(queryLong("SELECT expired_count FROM lifecycle_reconcile_state WHERE singleton_id = 1"))
                .isEqualTo(7);
        assertThat(queryLong("""
                SELECT affected_artifact_count FROM lifecycle_reconcile_state WHERE singleton_id = 1
                """))
                .isOne();
        assertThat(queryLong("SELECT COUNT(*) FROM lifecycle_reconcile_state")).isOne();
        assertThat(queryLong("SELECT COUNT(*) FROM lifecycle_reconcile_cycle")).isZero();
    }

    @Test
    void status_is_read_only_and_projection_failure_is_generation_guarded() throws Exception {
        initialize("status.db");
        MutableClock wall = new MutableClock(NOW);
        var clock = new JdbcLifecycleClock(dataSource, wall,
                new LifecycleClockPolicy(Duration.ofSeconds(2), Duration.ofSeconds(30)));
        clock.now();
        execute("""
                INSERT INTO artifact_projection_state(
                    artifact, required_generation, projected_generation, requested_at_ms)
                VALUES ('masks', 2, 1, 100)
                """);
        var projections = new JdbcArtifactProjectionWorkStore(dataSource, wall);
        assertThat(projections.recordFailure("masks", new ProjectionGeneration(2),
                "LIFECYCLE.PROJECTION_FAILED")).isTrue();
        assertThat(projections.recordFailure("masks", new ProjectionGeneration(1),
                "LIFECYCLE.PROJECTION_FAILED")).isFalse();
        Long beforeHighWater = queryNullableLong(
                "SELECT safe_time_high_water_ms FROM canonical_lifecycle_control");
        Long beforeClamp = queryNullableLong(
                "SELECT clamp_started_at_ms FROM canonical_lifecycle_control");

        var status = new JdbcLifecycleStatusReader(dataSource, List.of(masksSchema()), clock).read();

        assertThat(status.pendingProjections()).isOne();
        assertThat(status.artifacts()).singleElement().satisfies(artifact -> {
            assertThat(artifact.artifactName()).isEqualTo("masks");
            assertThat(artifact.stored()).isZero();
            assertThat(artifact.history()).isZero();
        });
        assertThat(queryNullableLong("SELECT safe_time_high_water_ms FROM canonical_lifecycle_control"))
                .isEqualTo(beforeHighWater);
        assertThat(queryNullableLong("SELECT clamp_started_at_ms FROM canonical_lifecycle_control"))
                .isEqualTo(beforeClamp);
    }

    @Test
    void trustedClockRejectsMissingRevokedAndBehindFloorEvidenceAndResumesWithNewProof() throws Exception {
        initialize("trusted-clock.db");
        var wall = new MutableClock(NOW.plus(Duration.ofDays(30)));
        var admission = new JdbcWriterAdmission();
        var checkpoint = new JdbcTrustedTimeCheckpoint(dataSource, admission);
        var evidence = new AtomicReference<Optional<TrustedLifecycleObservation>>(Optional.empty());
        var clock = new JdbcLifecycleClock(dataSource, wall,
                new LifecycleClockPolicy(Duration.ofSeconds(2), Duration.ofSeconds(30)), admission, evidence::get);
        UUID firstProof = UUID.randomUUID();
        evidence.set(Optional.of(new TrustedLifecycleObservation(firstProof, NOW, NOW.minusMillis(2), NOW.plusMillis(2))));

        assertThatThrownBy(clock::now).isInstanceOf(LifecycleTimeDeferredException.class);
        assertThat(clock.inspect().status()).isEqualTo(LifecycleClockStatus.UNSAFE);
        assertThat(clock.conservativeNow()).isEmpty();
        assertThat(queryNullableLong("SELECT safe_time_high_water_ms FROM canonical_lifecycle_control")).isNull();
        assertThat(checkpoint.coversLifecycleFloor(NOW.minusSeconds(1))).isTrue();

        checkpoint.save(new byte[] {1}, Optional.of(firstProof));
        assertThat(checkpoint.load().orElseThrow()).containsExactly(1);
        assertThat(clock.now().value()).isEqualTo(NOW);
        assertThat(clock.conservativeNow()).contains(NOW.minusMillis(2));

        checkpoint.save(new byte[] {2}, Optional.empty());
        assertThatThrownBy(clock::now).isInstanceOf(LifecycleTimeDeferredException.class);
        assertThat(checkpoint.coversLifecycleFloor(NOW.minusNanos(1))).isFalse();
        assertThat(checkpoint.coversLifecycleFloor(NOW)).isTrue();
        UUID secondProof = UUID.randomUUID();
        checkpoint.save(new byte[] {3}, Optional.of(secondProof));
        evidence.set(Optional.of(new TrustedLifecycleObservation(
                secondProof, NOW.minusSeconds(1), NOW.minusSeconds(2), NOW.minusMillis(1))));
        assertThatThrownBy(clock::now).isInstanceOf(LifecycleTimeDeferredException.class)
                .hasMessageContaining("durable lifecycle floor");
        assertThat(queryNullableLong("SELECT safe_time_high_water_ms FROM canonical_lifecycle_control"))
                .isEqualTo(NOW.toEpochMilli());

        evidence.set(Optional.of(new TrustedLifecycleObservation(secondProof, NOW.plusMillis(1),
                NOW.minusMillis(1), NOW.plusMillis(3))));
        wall.set(NOW.minus(Duration.ofDays(30)));
        assertThat(clock.now().value()).isEqualTo(NOW.plusMillis(1));
    }

    @Test
    void historyPurgeUsesCurrentConservativeBoundAfterWriterAdmission() throws Exception {
        initialize("trusted-history.db");
        var admission = new JdbcWriterAdmission();
        var proof = UUID.randomUUID();
        var sample = new AtomicReference<>(Optional.of(new TrustedLifecycleObservation(
                proof, NOW, NOW.minusMillis(10), NOW.plusMillis(10))));
        var clock = new JdbcLifecycleClock(dataSource, Clock.systemUTC(),
                new LifecycleClockPolicy(Duration.ofSeconds(2), Duration.ofSeconds(30)), admission, sample::get);
        var checkpoint = new JdbcTrustedTimeCheckpoint(dataSource, admission);
        Duration retention = Duration.ofDays(1);
        var store = new JdbcLifecycleHistoryStore(dataSource, List.of(masksSchema()), admission, clock, retention);
        EffectiveTime requested = EffectiveTime.at(NOW.minus(retention));
        insertHistory(1, requested.value().minusMillis(10).toEpochMilli());
        insertHistory(2, requested.value().minusMillis(9).toEpochMilli());

        assertThatThrownBy(() -> store.purge("masks", requested, 10))
                .isInstanceOf(LifecycleTimeDeferredException.class);
        checkpoint.save(new byte[] {1}, Optional.of(proof));
        assertThat(store.purge("masks", requested, 10).purged()).isOne();
        assertThat(queryNullableLong("SELECT _lifecycle_id FROM masks_history")).isEqualTo(2);
    }

    @Test
    void ambiguousReadAndRevokedExpiryKeepRowsUntilFreshProof() throws Exception {
        initialize("trusted-expiry.db");
        var admission = new JdbcWriterAdmission();
        var checkpoint = new JdbcTrustedTimeCheckpoint(dataSource, admission);
        UUID initialProof = UUID.randomUUID();
        var sample = new AtomicReference<>(Optional.of(new TrustedLifecycleObservation(
                initialProof, NOW, NOW.minusMillis(1), NOW.plusMillis(1))));
        var wall = new MutableClock(NOW.plus(Duration.ofDays(30)));
        var clock = new JdbcLifecycleClock(dataSource, wall,
                new LifecycleClockPolicy(Duration.ofSeconds(2), Duration.ofSeconds(30)), admission, sample::get);
        var control = new JdbcLifecycleControlStore(dataSource, List.of(masksSchema()));
        var pending = control.load();
        var activating = pending.beginActivation("fixed-v1");
        assertThat(control.compareAndSet(pending, activating)).isTrue();
        assertThat(control.compareAndSet(activating, activating.completeActivation(EffectiveTime.at(NOW)))).isTrue();
        insertActive(1, NOW.minusMillis(2));
        insertActive(2, NOW);
        checkpoint.save(new byte[] {1}, Optional.of(initialProof));
        var expiry = new JdbcExpiredArtifactStore(dataSource, List.of(masksSchema()), admission, clock);
        var rows = new JdbcCanonicalArtifactRepository(dataSource, List.of(masksSchema()),
                (artifact, row) -> Optional.empty(), wall, clock, admission);
        var cutoff = EffectiveTime.at(NOW.plusSeconds(5));

        assertThatThrownBy(() -> rows.load("masks")).isInstanceOf(LifecycleTimeDeferredException.class);
        assertThat(expiry.expireDue("masks", cutoff, 1).expired()).isOne();
        checkpoint.save(new byte[] {2}, Optional.empty());
        assertThatThrownBy(() -> expiry.expireDue("masks", cutoff, 1))
                .isInstanceOf(LifecycleTimeDeferredException.class);
        assertThat(queryNullableLong("SELECT id FROM masks")).isEqualTo(2);

        UUID resumed = UUID.randomUUID();
        checkpoint.save(new byte[] {3}, Optional.of(resumed));
        sample.set(Optional.of(new TrustedLifecycleObservation(resumed, NOW.plusMillis(3),
                NOW.plusMillis(2), NOW.plusMillis(4))));
        assertThat(expiry.expireDue("masks", cutoff, 1).expired()).isOne();
        Instant exact = NOW.plusMillis(5);
        sample.set(Optional.of(new TrustedLifecycleObservation(resumed, exact, exact, exact)));
        assertThat(rows.load("masks").rows()).isEmpty();
        var status = new JdbcLifecycleStatusReader(dataSource, List.of(masksSchema()), clock).read();
        assertThat(status.nearestDeadline()).isEmpty();
        assertThat(status.oldestDueAt()).isEmpty();
    }

    @Test
    void readLeaseRejectsAnOlderFloorAndAProofRotatedAfterAdmission() throws Exception {
        initialize("stale-read-proof.db");
        var admission = new JdbcWriterAdmission();
        var checkpoint = new JdbcTrustedTimeCheckpoint(dataSource, admission);
        assertThat(checkpoint.load()).isEmpty();
        UUID firstProof = UUID.randomUUID();
        var sample = new AtomicReference<>(Optional.of(new TrustedLifecycleObservation(
                firstProof, NOW, NOW.minusNanos(10), NOW.plusNanos(10))));
        var clock = new JdbcLifecycleClock(dataSource, Clock.systemUTC(),
                new LifecycleClockPolicy(Duration.ofSeconds(2), Duration.ofSeconds(30)), admission, sample::get);
        checkpoint.save(new byte[] {1}, Optional.of(firstProof));
        var admitted = clock.authorizeNow();
        try (var connection = dataSource.getConnection()) {
            clock.validateRead(connection, admitted);
        }

        Instant later = NOW.plusSeconds(5);
        sample.set(Optional.of(new TrustedLifecycleObservation(firstProof, later, later, later)));
        var newer = clock.authorizeNow();
        try (var connection = dataSource.getConnection()) {
            assertThatThrownBy(() -> clock.validateRead(connection, admitted))
                    .isInstanceOf(LifecycleTimeDeferredException.class);
        }
        UUID secondProof = UUID.randomUUID();
        checkpoint.save(new byte[] {2}, Optional.of(secondProof));
        sample.set(Optional.of(new TrustedLifecycleObservation(secondProof, later, later, later)));
        try (var connection = dataSource.getConnection()) {
            assertThatThrownBy(() -> clock.validateProof(connection, newer))
                    .isInstanceOf(LifecycleTimeDeferredException.class);
        }

        sample.set(Optional.empty());
        var status = new JdbcLifecycleStatusReader(dataSource, List.of(masksSchema()), clock).read();
        assertThat(status.clock().status()).isEqualTo(LifecycleClockStatus.UNSAFE);
        assertThat(status.oldestDueAt()).isEmpty();

        var inspector = clock.inspect();
        var reader = new JdbcLifecycleStatusReader(dataSource, List.of(masksSchema()), () -> inspector);
        var absent = new DataframeArtifactSchema("missing", masksSchema().columns());
        assertThatThrownBy(() -> new JdbcLifecycleStatusReader(dataSource, List.of(absent), () -> inspector).read())
                .hasMessage("Failed to read aggregate lifecycle status");
        execute("DELETE FROM lifecycle_reconcile_state WHERE singleton_id=1");
        assertThatThrownBy(reader::read).hasMessage("Lifecycle reconciliation state row is missing");
        execute("DELETE FROM canonical_lifecycle_control WHERE singleton_id=1");
        assertThatThrownBy(reader::read).hasMessage("Lifecycle control row is missing");
    }

    @Test
    void compatibilityReadRemainsAvailableWhileFixedActivationIsWaiting() throws Exception {
        initialize("legacy-read-while-waiting.db");
        var wall = new MutableClock(NOW);
        var admission = new JdbcWriterAdmission();
        var clock = new JdbcLifecycleClock(dataSource, wall,
                new LifecycleClockPolicy(Duration.ofSeconds(2), Duration.ofSeconds(30)), admission, Optional::empty);
        execute("""
                INSERT INTO masks(id, mask, row_key, _created_at)
                VALUES (1, 'legacy.example', 'legacy', '2026-08-16T00:00:00Z')
                """);
        var rows = new JdbcCanonicalArtifactRepository(dataSource, List.of(masksSchema()),
                (artifact, row) -> Optional.empty(), wall, clock, admission);
        assertThat(rows.load("masks").rows()).hasSize(1);

        var control = new JdbcLifecycleControlStore(dataSource, List.of(masksSchema()));
        var pending = control.load();
        assertThat(control.compareAndSet(pending, pending.beginActivation("fixed-v1"))).isTrue();
        assertThatThrownBy(() -> rows.load("masks")).isInstanceOf(LifecycleTimeDeferredException.class);
    }

    @Test
    void legacyActivationCanResumeAtTheSameCutoffAfterEvidenceIsRestored() throws Exception {
        initialize("trusted-activation.db");
        var admission = new JdbcWriterAdmission();
        var checkpoint = new JdbcTrustedTimeCheckpoint(dataSource, admission);
        UUID proof = UUID.randomUUID();
        var clock = new JdbcLifecycleClock(dataSource, Clock.systemUTC(),
                new LifecycleClockPolicy(Duration.ofSeconds(2), Duration.ofSeconds(30)), admission,
                () -> Optional.of(new TrustedLifecycleObservation(proof, NOW, NOW.minusMillis(1), NOW.plusMillis(1))));
        var schemas = List.of(masksSchema());
        var control = new JdbcLifecycleControlStore(dataSource, schemas);
        var before = control.load();
        assertThat(control.compareAndSet(before, before.beginActivation("fixed-v1"))).isTrue();
        execute("""
                INSERT INTO masks(id, mask, row_key, _created_at)
                VALUES (1, 'legacy.example', 'legacy-1', '2026-08-16T00:00:00Z'),
                       (2, 'legacy.example', 'legacy-2', '2026-08-16T00:00:00Z')
                """);
        var store = new JdbcLifecycleActivationStore(dataSource, schemas, Clock.systemUTC(), clock);
        var cutoff = EffectiveTime.at(NOW);
        checkpoint.save(new byte[] {1}, Optional.of(proof));
        assertThat(store.expireLegacyBatch("masks", cutoff, 1).moreLegacyRows()).isTrue();

        checkpoint.save(new byte[] {2}, Optional.empty());
        assertThatThrownBy(() -> store.expireLegacyBatch("masks", cutoff, 1))
                .isInstanceOf(LifecycleTimeDeferredException.class);
        assertThat(queryLong("SELECT COUNT(*) FROM masks")).isOne();

        checkpoint.save(new byte[] {3}, Optional.of(proof));
        assertThat(store.expireLegacyBatch("masks", cutoff, 1).moreLegacyRows()).isFalse();
        assertThat(queryLong("SELECT COUNT(*) FROM masks_history")).isEqualTo(2);
    }

    private void insertActive(long id, Instant deadline) throws SQLException {
        execute("""
                INSERT INTO masks(id, mask, row_key, _created_at, _lifecycle_id,
                    _first_confirmed_at_epoch_ms, _last_confirmed_at_epoch_ms, _valid_until_epoch_ms)
                VALUES (%1$d, 'trusted.example', 'trusted-%1$d', '%2$s', %1$d, 10, 20, %3$d)
                """.formatted(id, NOW, deadline.toEpochMilli()));
    }

    private void initialize(String fileName) {
        dataSource = new SqliteDataSourceFactory(new SqlitePragmaPolicy()).create(
                new SqliteDataSourceSettings("dataframe",
                        "jdbc:sqlite:" + tempDir.resolve(fileName), "low-memory", 1, 1));
        new SqliteUserVersionSchemaMigrator(dataSource, DataframeFormatMigrations.sqlite()).migrate();
        new DataframeSchemaReconciler(dataSource).reconcile(List.of(masksSchema()));
    }

    private DataframeArtifactSchema masksSchema() {
        return new DataframeArtifactSchema("masks", List.of(
                new DataframeColumn("id", "INTEGER"),
                new DataframeColumn("mask", "TEXT")));
    }

    private void insertHistory(long lifecycleId, long closedAt) throws SQLException {
        execute("""
                INSERT INTO masks_history(
                    former_row_id, row_key, _lifecycle_id,
                    _first_confirmed_at_epoch_ms, _last_confirmed_at_epoch_ms,
                    _valid_until_epoch_ms, closed_at_epoch_ms, close_reason, id, mask)
                VALUES (%1$d, 'row-%1$d', %1$d, 10, 20, 30, %2$d, 'EXPIRED', %1$d, 'example')
                """.formatted(lifecycleId, closedAt));
        execute("""
                INSERT INTO masks_history_sources(
                    history_id, source_key, first_seen_at, last_seen_at, occurrences)
                VALUES (%1$d, 'source-%1$d', '2026-08-16T00:00:00Z',
                        '2026-08-16T00:00:00Z', 1)
                """.formatted(lifecycleId));
    }

    private void await(CountDownLatch latch) {
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) {
                throw new AssertionError("Timed out waiting for writer test release");
            }
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new AssertionError(failure);
        }
    }

    private void awaitQueuedWriter(JdbcWriterAdmission admission) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (admission.queuedWriters() < 1 && System.nanoTime() < deadline) {
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(1));
        }
        assertThat(admission.queuedWriters()).isGreaterThanOrEqualTo(1);
    }

    private void execute(String sql) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             var statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private long queryLong(String sql) throws SQLException {
        return queryNullableLong(sql);
    }

    private Long queryNullableLong(String sql) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             var statement = connection.createStatement();
             var resultSet = statement.executeQuery(sql)) {
            assertThat(resultSet.next()).isTrue();
            long value = resultSet.getLong(1);
            return resultSet.wasNull() ? null : value;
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

    private static final class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        private void set(Instant value) {
            instant = value;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
