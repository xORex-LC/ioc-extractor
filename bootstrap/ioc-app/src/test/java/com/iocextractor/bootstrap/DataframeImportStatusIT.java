package com.iocextractor.bootstrap;

import com.iocextractor.adapter.in.cli.ImportStatusCommand;
import com.iocextractor.adapter.out.store.jdbc.JdbcImportDeliveryLedger;
import com.iocextractor.adapter.out.store.jdbc.JdbcImportStatusReader;
import com.iocextractor.adapter.out.store.jdbc.ServiceSchemaMigrations;
import com.iocextractor.adapter.out.store.jdbc.SqliteDataSourceFactory;
import com.iocextractor.adapter.out.store.jdbc.SqliteDataSourceSettings;
import com.iocextractor.adapter.out.store.jdbc.SqlitePragmaPolicy;
import com.iocextractor.adapter.out.store.jdbc.SqliteUserVersionSchemaMigrator;
import com.iocextractor.application.dataframeimport.DataframeImportStatusService;
import com.iocextractor.application.dataframeimport.model.ImportClaimReservation;
import com.iocextractor.application.dataframeimport.model.ImportContractFingerprint;
import com.iocextractor.application.dataframeimport.model.ImportContractId;
import com.iocextractor.application.dataframeimport.model.ImportContractPin;
import com.iocextractor.application.dataframeimport.model.ImportDelivery;
import com.iocextractor.application.dataframeimport.model.ImportDeliveryCheckpoint;
import com.iocextractor.application.dataframeimport.model.ImportDeliveryId;
import com.iocextractor.application.dataframeimport.model.ImportDeliveryState;
import com.iocextractor.application.dataframeimport.model.ImportDeliveryTransition;
import com.iocextractor.application.dataframeimport.model.ImportLedgerTransitionResult;
import com.iocextractor.application.dataframeimport.model.ImportRetrySchedule;
import com.iocextractor.application.dataframeimport.model.ImportSha256;
import com.iocextractor.application.dataframeimport.model.ImportSnapshot;
import com.iocextractor.application.dataframeimport.model.ImportSnapshotReference;
import com.iocextractor.application.dataframeimport.model.ImportSourceId;
import com.iocextractor.application.dataframeimport.model.ImportStage;
import com.iocextractor.application.dataframeimport.model.ImportStageReference;
import com.iocextractor.application.dataframeimport.model.ImportTerminalOutcome;
import com.iocextractor.application.port.in.dataframeimport.QueryDataframeImportStatusUseCase;
import com.iocextractor.application.tck.junit.IntegrationTest;
import com.iocextractor.platform.concurrent.BoundedKeyedSerialExecutor;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DelegatingDataSource;
import picocli.CommandLine;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.stream.Stream;

import static com.iocextractor.application.dataframeimport.model.ImportDeliveryState.CLAIMING;
import static com.iocextractor.application.dataframeimport.model.ImportDeliveryState.DETECTED;
import static com.iocextractor.application.dataframeimport.model.ImportDeliveryState.TERMINAL;
import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
@Timeout(20)
class DataframeImportStatusIT {

    private static final Instant NOW = Instant.parse("2026-12-20T09:00:00Z");
    private HikariDataSource pool;
    private JdbcImportDeliveryLedger ledger;
    private DataframeImportStatusService service;
    private int deliveries;
    private boolean unavailable;

    @BeforeEach
    void open(@TempDir Path directory) {
        pool = new SqliteDataSourceFactory(new SqlitePragmaPolicy()).create(new SqliteDataSourceSettings(
                "service", "jdbc:sqlite:" + directory.resolve("service.db"), "low-memory", 1, 1));
        new SqliteUserVersionSchemaMigrator(pool, ServiceSchemaMigrations.sqlite()).migrate();
        ledger = new JdbcImportDeliveryLedger(pool);
        var source = new DelegatingDataSource(pool) {
            @Override
            public Connection getConnection() throws SQLException {
                if (unavailable) {
                    throw new SQLException("private-marker");
                }
                return super.getConnection();
            }
        };
        service = new DataframeImportStatusService(new JdbcImportStatusReader(
                source, Clock.fixed(NOW, ZoneOffset.UTC), () -> true));
    }

    @AfterEach
    void close() {
        pool.close();
    }

    static Stream<Arguments> deadlines() {
        var cases = Stream.<Arguments>builder();
        for (var state : ImportDeliveryState.values()) {
            if (state == TERMINAL) {
                continue;
            }
            for (boolean failed : List.of(false, true)) {
                if (!failed || state != DETECTED) {
                    cases.add(Arguments.of(state, failed, null));
                }
                for (long delta : List.of(-2500L, -1L, 0L, 1L, 999L, 1000L, 1001L, 42750L)) {
                    cases.add(Arguments.of(state, failed, delta));
                }
            }
        }
        return cases.build();
    }

    @ParameterizedTest
    @MethodSource("deadlines")
    void bothConsumersDistinguishAbsentDueAndFuture(ImportDeliveryState state, boolean failed, Long delta) {
        prepare(state, failed, delta);
        verify(Map.of(state, 1L), 1, state, failed, delta);
    }

    @Test
    void emptyAndTerminalOnlyQueuesHaveNoHead() {
        verify(Map.of(), 0, null, false, null);
        for (var outcome : ImportTerminalOutcome.values()) {
            var delivery = prepare(outcome == ImportTerminalOutcome.REJECTED
                    ? DETECTED : ImportDeliveryState.FINALIZING, false, null);
            assertThat(ledger.transition(new ImportDeliveryTransition(
                    delivery.id(), delivery.state(), delivery.version(), TERMINAL, Optional.of(outcome), NOW)))
                    .isEqualTo(ImportLedgerTransitionResult.APPLIED);
        }
        verify(Map.of(), 0, null, false, null);
    }

    @Test
    void deferredHeadPrecedesDueWorkAndTerminalRowsAreExcluded() {
        var first = prepare(DETECTED, false, null);
        assertThat(ledger.transition(new ImportDeliveryTransition(first.id(), DETECTED, first.version(),
                TERMINAL, Optional.of(ImportTerminalOutcome.REJECTED), NOW)))
                .isEqualTo(ImportLedgerTransitionResult.APPLIED);
        prepare(CLAIMING, true, 42750L);
        prepare(CLAIMING, false, null);
        prepare(DETECTED, false, null);
        verify(Map.of(CLAIMING, 2L, DETECTED, 1L), 2, CLAIMING, true, 42750L);
    }

    @Test
    void tailRetryDoesNotDegradeAnOrdinaryHead() {
        prepare(DETECTED, false, null);
        prepare(CLAIMING, true, 1001L);
        verify(Map.of(DETECTED, 1L, CLAIMING, 1L), 1, DETECTED, false, null);
    }

    @Test
    void inaccessibleLedgerIsDistinctFromBacklogAndRecovers() {
        prepare(CLAIMING, true, 1000L);
        unavailable = true;
        checkConsumers(1, "", "IMPORT.STATUS_UNAVAILABLE Managed import status is unavailable%n".formatted(),
                "OUT_OF_SERVICE", Map.of("code", "IMPORT.STATUS_UNAVAILABLE"));
        unavailable = false;
        verify(Map.of(CLAIMING, 1L), 1, CLAIMING, true, 1000L);
    }

    // A failed attempt without a deadline requires a completed transition.
    // Schedule on the preceding state and advance only after its retry becomes due.
    private ImportDelivery prepare(ImportDeliveryState target, boolean failed, Long delta) {
        var id = new ImportDeliveryId("delivery-" + ++deliveries);
        var current = ledger.reserveClaim(new ImportClaimReservation(id,
                new ImportSourceId("local"), "candidate-" + deliveries, NOW.minusSeconds(120)));
        while (current.state() != target) {
            var next = ImportDeliveryState.values()[current.state().ordinal() + 1];
            if (next == target && failed && delta == null) {
                current = schedule(current, true, -90000L);
            }
            assertThat(ledger.transition(new ImportDeliveryTransition(id, current.state(), current.version(), next,
                    Optional.empty(), checkpoint(next), Optional.empty(),
                    NOW.minusSeconds(next == target ? 60 : 100))))
                    .isEqualTo(ImportLedgerTransitionResult.APPLIED);
            current = ledger.find(id).orElseThrow();
        }
        return delta == null ? current : schedule(current, failed, delta);
    }

    private ImportDelivery schedule(ImportDelivery delivery, boolean failed, long delta) {
        var at = NOW.plusMillis(Math.min(delta, -10000L));
        assertThat(ledger.scheduleRetry(new ImportRetrySchedule(delivery.id(), delivery.state(), delivery.version(),
                NOW.plusMillis(delta), failed ? "IMPORT.PROCESSING_FAILED" : "IMPORT.CAPACITY_PAUSED", failed, at)))
                .isEqualTo(ImportLedgerTransitionResult.APPLIED);
        return ledger.find(delivery.id()).orElseThrow();
    }

    private static ImportDeliveryCheckpoint checkpoint(ImportDeliveryState next) {
        return switch (next) {
            case SNAPSHOT_PINNED -> ImportDeliveryCheckpoint.snapshot(new ImportSnapshot(
                    new ImportSnapshotReference("snapshot:status"), new ImportSha256("a".repeat(64)), 10));
            case CONTRACT_PINNED -> ImportDeliveryCheckpoint.contract(new ImportContractPin(
                    new ImportContractId("host-masks-v1"), 1, new ImportContractFingerprint("b".repeat(64))));
            case STAGED -> ImportDeliveryCheckpoint.stage(new ImportStage(
                    new ImportStageReference("stage:status"), new ImportSha256("c".repeat(64)), 1, 1, 0));
            default -> ImportDeliveryCheckpoint.none();
        };
    }

    private void verify(Map<ImportDeliveryState, Long> counts, long sequence, ImportDeliveryState head,
                        boolean failed, Long delta) {
        var output = new StringBuilder("Recovery complete: true%n".formatted());
        counts.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(entry -> output.append("  %-20s %d%n".formatted(entry.getKey(), entry.getValue())));
        var details = new LinkedHashMap<String, Object>();
        details.put("phase", "RUNNING");
        details.put("recoveryComplete", true);
        details.put("queuedWork", 0);
        details.put("runningLanes", 0L);
        details.put("nonterminal", counts.values().stream().mapToLong(Long::longValue).sum());
        if (head != null) {
            output.append("Head sequence: %d%nHead state: %s%nHead age: 120s%n".formatted(sequence, head));
            details.put("headSequence", sequence);
            details.put("headState", head.name());
            details.put("headAgeSeconds", 120L);
        }
        if (failed) {
            output.append("Head retry count: 1%n".formatted());
            details.put("headRetryCount", 1);
        }
        if (delta != null) {
            long seconds = Math.max(0, delta) / 1000;
            String code = failed ? "IMPORT.PROCESSING_FAILED" : "IMPORT.CAPACITY_PAUSED";
            output.append("Head retry delay: %ds%nHead code: %s%n".formatted(seconds, code));
            details.put("headRetryDelaySeconds", seconds);
            details.put("code", code);
        }
        checkConsumers(0, output.toString(), "", failed || delta != null ? "DEGRADED" : "UP", details);
    }

    private void checkConsumers(int exit, String output, String error, String status, Map<String, Object> details) {
        var before = snapshot();
        var beans = new DefaultListableBeanFactory();
        beans.registerSingleton("status", service);
        var out = new StringWriter();
        var err = new StringWriter();
        var command = new ImportStatusCommand(beans.getBeanProvider(QueryDataframeImportStatusUseCase.class));
        int result = new CommandLine(command).setOut(new PrintWriter(out)).setErr(new PrintWriter(err)).execute();
        assertThat(snapshot()).isEqualTo(before);
        var runtime = new DataframeImportRuntimeState();
        runtime.running(NOW);
        try (var lanes = new BoundedKeyedSerialExecutor(Executors.newSingleThreadExecutor(), 1)) {
            var health = new DataframeImportHealthIndicator(service, runtime, lanes).health();
            assertThat(snapshot()).isEqualTo(before);
            assertThat(health.getStatus().getCode()).isEqualTo(status);
            assertThat(health.getDetails()).containsExactlyInAnyOrderEntriesOf(details);
        }
        assertThat(result).isEqualTo(exit);
        assertThat(out.toString()).isEqualTo(output);
        assertThat(err.toString()).isEqualTo(error);
    }

    private List<Map<String, Object>> snapshot() {
        var jdbc = new JdbcTemplate(pool);
        var rows = new ArrayList<>(jdbc.queryForList("SELECT * FROM import_delivery ORDER BY sequence_no"));
        rows.addAll(jdbc.queryForList("SELECT * FROM import_delivery_transition ORDER BY 1"));
        rows.addAll(jdbc.queryForList("SELECT * FROM observation_admission_reference ORDER BY 1"));
        return rows;
    }
}
