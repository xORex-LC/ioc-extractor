package com.iocextractor.adapter.out.store.jdbc;

import com.iocextractor.application.tck.junit.ContractTest;
import com.iocextractor.application.tck.junit.IntegrationTest;
import com.iocextractor.application.artifact.ArtifactIdStrategy;
import com.iocextractor.application.artifact.ArtifactIdentityDefinition;
import com.iocextractor.application.artifact.ArtifactRow;
import com.iocextractor.application.artifact.CanonicalArtifactKeyResolver;
import com.iocextractor.application.artifact.CanonicalKeyDefinition;
import com.iocextractor.application.artifact.CanonicalKeyMaterial;
import com.iocextractor.application.artifact.CanonicalKeyMode;
import com.iocextractor.application.artifact.lifecycle.EffectiveTime;
import com.iocextractor.application.artifact.lifecycle.FixedRecordValidityPolicy;
import com.iocextractor.application.artifact.lifecycle.LifecycleClockPolicy;
import com.iocextractor.application.artifact.lifecycle.ObservationId;
import com.iocextractor.application.artifact.policy.ArtifactWritePolicy;
import com.iocextractor.application.dataframeimport.model.ImportArtifactBranch;
import com.iocextractor.application.dataframeimport.model.ImportArtifactRole;
import com.iocextractor.application.dataframeimport.model.ImportCell;
import com.iocextractor.application.dataframeimport.DataframeImportPromotionService;
import com.iocextractor.application.dataframeimport.model.ImportClaimReservation;
import com.iocextractor.application.dataframeimport.model.ImportContractFingerprint;
import com.iocextractor.application.dataframeimport.model.ImportContractId;
import com.iocextractor.application.dataframeimport.model.ImportContractPin;
import com.iocextractor.application.dataframeimport.model.ImportDeliveryId;
import com.iocextractor.application.dataframeimport.model.ImportDeliveryCheckpoint;
import com.iocextractor.application.dataframeimport.model.ImportDeliveryState;
import com.iocextractor.application.dataframeimport.model.ImportDeliveryTransition;
import com.iocextractor.application.dataframeimport.model.ImportDeliverySequence;
import com.iocextractor.application.dataframeimport.model.ImportDuplicatePolicy;
import com.iocextractor.application.dataframeimport.model.ImportExistingSlotPolicy;
import com.iocextractor.application.dataframeimport.model.ImportLogicalRow;
import com.iocextractor.application.dataframeimport.model.ImportMergePolicy;
import com.iocextractor.application.dataframeimport.model.ImportPromotionPolicy;
import com.iocextractor.application.dataframeimport.model.ImportRejectedLogicalRow;
import com.iocextractor.application.dataframeimport.model.ImportRequestedSlotPolicy;
import com.iocextractor.application.dataframeimport.model.ImportRowFailurePolicy;
import com.iocextractor.application.dataframeimport.model.ImportRowIssue;
import com.iocextractor.application.dataframeimport.model.ImportRowWarning;
import com.iocextractor.application.dataframeimport.model.ImportSha256;
import com.iocextractor.application.dataframeimport.model.ImportSnapshot;
import com.iocextractor.application.dataframeimport.model.ImportSnapshotReference;
import com.iocextractor.application.dataframeimport.model.ImportSourceId;
import com.iocextractor.application.dataframeimport.model.ImportStage;
import com.iocextractor.application.dataframeimport.model.ImportWorkspaceLimits;
import com.iocextractor.application.port.out.dataframeimport.CanonicalImportCommand;
import com.iocextractor.application.port.out.dataframeimport.CreateImportWorkspaceCommand;
import com.iocextractor.application.port.out.dataframeimport.ImportWorkspaceWriter;
import com.iocextractor.application.observation.ObservationOrigin;
import com.iocextractor.application.observation.RegisteredObservation;
import com.iocextractor.application.tck.dataframeimport.CanonicalImportWriterContractTest;
import com.iocextractor.common.IocExtractorException;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Runs the canonical import TCK and atomicity matrix against real SQLite files. */
@IntegrationTest
@ContractTest
class JdbcCanonicalImportWriterContractIT extends CanonicalImportWriterContractTest {

    private static final Instant NOW = Instant.parse("2026-08-24T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private static final Duration TTL = Duration.ofHours(12);
    private static final String DIGEST = "a".repeat(64);
    private static final String FINGERPRINT = "b".repeat(64);

    @TempDir
    Path tempDir;

    private final AtomicInteger databases = new AtomicInteger();
    private final List<HikariDataSource> dataSources = new ArrayList<>();

    @AfterEach
    void closeDataSources() {
        dataSources.forEach(HikariDataSource::close);
        dataSources.clear();
    }

    @Override
    protected Fixture createFixture() {
        Environment environment = environment("tck");
        CanonicalImportCommand command = environment.stage(
                "delivery-tck", ImportPromotionPolicy.defaults(),
                List.of(row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "evil.example", "source", "feed-a"), OptionalLong.empty()))),
                List.of());
        var writer = environment.writer(JdbcCanonicalImportObserver.NOOP);
        return new Fixture(writer, command, () -> {
            assertThat(environment.count("masks")).isOne();
            assertThat(environment.count("masks_sources")).isOne();
            assertThat(environment.count("canonical_match_alias")).isOne();
            assertThat(environment.count("import_commit")).isOne();
            assertThat(environment.queryLong(
                    "SELECT revision FROM artifact_revision WHERE artifact = 'masks'"))
                    .isOne();
        });
    }

    @Test
    void acceptedWarningSurvivesCanonicalCommitAndReceiptReplay() {
        Environment environment = environment("accepted-warning");
        ImportRowWarning warning = new ImportRowWarning(2, "masks", "IMPORT.VIEW_FALLBACK");
        CanonicalImportCommand command = environment.stage(
                "delivery-accepted-warning", ImportPromotionPolicy.defaults(),
                List.of(row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "evil.example"), OptionalLong.empty()))),
                List.of(), List.of(warning));

        environment.writer(JdbcCanonicalImportObserver.NOOP).promote(command);
        var evidence = new JdbcImportCommitEvidenceStore(environment.dataSource).find(command.deliveryId());

        assertThat(evidence).hasValueSatisfying(receipt -> {
            assertThat(receipt.acceptedRows()).isOne();
            assertThat(receipt.rejectedRows()).isZero();
            assertThat(receipt.issues()).isEmpty();
            assertThat(receipt.warnings()).containsExactly(warning);
        });
        assertThat(environment.count("import_row_rejection")).isZero();
        assertThat(environment.count("import_row_warning")).isOne();
    }

    @Test
    void coalescedMemberWarningSurvivesCanonicalCommitAndReceiptReplay() {
        Environment environment = environment("coalesced-warning");
        ImportRowWarning warning = new ImportRowWarning(3, "masks", "IMPORT.VIEW_FALLBACK");
        CanonicalImportCommand command = environment.stage(
                "delivery-coalesced-warning", ImportPromotionPolicy.defaults(),
                List.of(row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                                cells("mask", ImportCell.value("evil.example"),
                                        "source", ImportCell.absent()), OptionalLong.empty())),
                        row(3, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                                values("mask", "evil.example", "source", "second-feed"),
                                OptionalLong.empty()))),
                List.of(), List.of(warning));

        environment.writer(JdbcCanonicalImportObserver.NOOP).promote(command);
        environment.deleteStage(command);
        var evidence = new JdbcImportCommitEvidenceStore(environment.dataSource).find(command.deliveryId());

        assertThat(evidence).hasValueSatisfying(receipt -> {
            assertThat(receipt.acceptedRows()).isOne();
            assertThat(receipt.warnings()).containsExactly(warning);
        });
        assertThat(environment.queryLong("SELECT COUNT(*) FROM masks WHERE source = 'second-feed'"))
                .isOne();
        assertThat(environment.count("import_row_warning")).isOne();
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3})
    void adoptsPromotesAndReplaysPinnedStagesWithoutSelectionColumn(int schemaVersion) throws Exception {
        Environment environment = environment("prior-stage");
        ImportRowWarning warning = new ImportRowWarning(2, "masks", "IMPORT.VIEW_FALLBACK");
        CanonicalImportCommand command = environment.stage(
                "delivery-prior-stage", ImportPromotionPolicy.defaults(),
                List.of(row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "old.example"), OptionalLong.empty()))), List.of(), List.of(warning));
        Path sealed = environment.stagePath(command);
        try (Connection connection = java.sql.DriverManager.getConnection("jdbc:sqlite:" + sealed);
             var statement = connection.createStatement()) {
            statement.execute("ALTER TABLE stage_input_row DROP COLUMN selection_nonempty");
            if (schemaVersion == 2) {
                statement.execute("DROP TABLE stage_row_warning");
            }
            statement.execute("PRAGMA user_version=" + schemaVersion);
            try (PreparedStatement metadata = connection.prepareStatement(
                    "UPDATE stage_meta SET schema_version=?, plan_hash=?")) {
                metadata.setInt(1, schemaVersion);
                metadata.setString(2, schemaVersion == 2
                        ? "9ab1998b7e0d179935dfedf374f6011d609d6db6bafed535deee771626524d64"
                        : "287a556334d75797f7ab9c4f270a9b032f849c49594ed78dd569016c275dc8e3");
                metadata.executeUpdate();
            }
        }
        ImportStage oldStage = new ImportStage(command.stage().reference(),
                ImportFileDigests.sha256(sealed), command.stage().sourceRows(),
                command.stage().acceptedRows(), command.stage().rejectedRows());
        CanonicalImportCommand resumed = new CanonicalImportCommand(
                command.deliveryId(), command.sequence(), command.sourceId(),
                command.snapshot(), command.contract(), oldStage);

        var workspace = new JdbcImportWorkspace(environment.workspaceRoot, workspaceLimits(), CLOCK);
        assertThat(workspace.adoptSealed(command.deliveryId(), command.snapshot(), command.contract()))
                .contains(oldStage);
        CreateImportWorkspaceCommand originalPlan = new CreateImportWorkspaceCommand(command.deliveryId(),
                command.snapshot(), command.contract(), ImportDuplicatePolicy.COALESCE,
                ImportPromotionPolicy.defaults());
        assertThat(workspace.verifySealed(originalPlan, oldStage)).isEqualTo(oldStage);

        var writer = environment.writer(JdbcCanonicalImportObserver.NOOP);
        assertThat(writer.promote(resumed).acceptedRows()).isOne();
        environment.deleteStage(resumed);
        assertThat(writer.promote(resumed).outcome().name()).isEqualTo("ALREADY_COMMITTED");

        assertThat(environment.count("masks")).isOne();
        assertThat(environment.count("import_row_warning")).isEqualTo(schemaVersion == 2 ? 0 : 1);
    }

    @Test
    void everyPreCommitFailureRollsBackAllFanOutArtifactsAndReceiptEvidence() {
        EnumSet<JdbcCanonicalImportObserver.Phase> phases = EnumSet.allOf(
                JdbcCanonicalImportObserver.Phase.class);
        phases.remove(JdbcCanonicalImportObserver.Phase.AFTER_COMMIT);
        for (JdbcCanonicalImportObserver.Phase phase : phases) {
            Environment environment = environment("rollback-" + phase.name());
            CanonicalImportCommand command = environment.stage(
                    "delivery-" + phase.name(), ImportPromotionPolicy.defaults(),
                    List.of(row(2,
                            branch(environment, "masks", ImportArtifactRole.PRIMARY,
                                    values("mask", "evil.example"), OptionalLong.empty()),
                            branch(environment, "hashes", ImportArtifactRole.RELATED,
                                    values("hash", "ABCDEF"), OptionalLong.empty()))),
                    List.of());
            JdbcCanonicalImportWriter writer = environment.writer(observed -> {
                if (observed == phase) {
                    throw new InjectedFailure(phase);
                }
            });

            assertThatThrownBy(() -> writer.promote(command))
                    .hasRootCauseInstanceOf(InjectedFailure.class);
            assertThat(environment.count("masks")).as(phase.name()).isZero();
            assertThat(environment.count("hashes")).as(phase.name()).isZero();
            assertThat(environment.count("canonical_match_alias")).as(phase.name()).isZero();
            assertThat(environment.count("import_commit")).as(phase.name()).isZero();
            assertThat(environment.count("import_commit_artifact")).as(phase.name()).isZero();
        }
    }

    @Test
    void crashAfterCommitResumesFromReceiptWithoutReapplyingCanonicalEffects() {
        Environment environment = environment("after-commit");
        CanonicalImportCommand command = environment.stage(
                "delivery-after-commit", ImportPromotionPolicy.defaults(),
                List.of(row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "evil.example"), OptionalLong.empty()))), List.of());
        JdbcCanonicalImportWriter crashing = environment.writer(phase -> {
            if (phase == JdbcCanonicalImportObserver.Phase.AFTER_COMMIT) {
                throw new InjectedFailure(phase);
            }
        });

        assertThatThrownBy(() -> crashing.promote(command)).hasRootCauseInstanceOf(InjectedFailure.class);
        assertThat(environment.count("masks")).isOne();
        assertThat(environment.count("import_commit")).isOne();
        environment.deleteStage(command);

        var replay = environment.writer(JdbcCanonicalImportObserver.NOOP).promote(command);

        assertThat(replay.outcome().name()).isEqualTo("ALREADY_COMMITTED");
        assertThat(environment.count("masks")).isOne();
        assertThat(environment.count("masks_sources")).isOne();
        assertThat(environment.queryLong(
                "SELECT revision FROM artifact_revision WHERE artifact = 'masks'"))
                .isOne();
    }

    @Test
    void runtimeWriterSamplesLifecycleTimeInsideItsOwnedTransaction() {
        Environment environment = environment("runtime-clock");
        CanonicalImportCommand command = environment.stage(
                "delivery-runtime-clock", ImportPromotionPolicy.defaults(),
                List.of(row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "clock.example"), OptionalLong.empty()))), List.of());

        environment.runtimeWriter().promote(command);

        assertThat(environment.count("masks")).isOne();
        assertThat(environment.count("import_commit")).isOne();
    }

    @Test
    void ambiguousMatchDefersSealedImportAndCommittedReplaySurvivesProofLoss() {
        var environment = environment("trusted-import");
        var admission = new JdbcWriterAdmission();
        var checkpoint = new JdbcTrustedTimeCheckpoint(environment.dataSource, admission);
        var proof = java.util.UUID.randomUUID();
        var sample = new java.util.concurrent.atomic.AtomicReference<>(new TrustedLifecycleObservation(
                proof, NOW, NOW.minusNanos(100), NOW.plusNanos(100)));
        checkpoint.save(new byte[] {1}, Optional.of(proof));
        var clock = new JdbcLifecycleClock(environment.dataSource, CLOCK,
                new LifecycleClockPolicy(Duration.ofSeconds(2), Duration.ofSeconds(30)), admission,
                () -> Optional.of(sample.get()));
        var writer = new JdbcCanonicalImportWriter(environment.dataSource, environment.schemas,
                List.of(new ArtifactIdAllocatorDefinition("masks", ArtifactIdStrategy.ASCENDING, 1, 1)),
                environment.identities, environment.workspaceRoot, clock,
                new FixedRecordValidityPolicy(TTL), CLOCK, admission);
        var first = environment.stage("trusted-first", ImportPromotionPolicy.defaults(),
                List.of(row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "clock.example"), OptionalLong.empty()))), List.of());
        var next = environment.stage("trusted-next", ImportPromotionPolicy.defaults(),
                List.of(row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "clock.example"), OptionalLong.empty()))), List.of());

        writer.promote(first);
        Instant deadline = NOW.plus(TTL);
        sample.set(new TrustedLifecycleObservation(proof, deadline, deadline.minusMillis(1), deadline.plusMillis(1)));

        assertThatThrownBy(() -> writer.promote(next)).isInstanceOf(
                com.iocextractor.application.artifact.lifecycle.LifecycleTimeDeferredException.class);
        assertThat(environment.stagePath(next)).exists();
        assertThat(environment.count("import_commit")).isOne();

        Instant certain = deadline.minusMillis(1);
        sample.set(new TrustedLifecycleObservation(proof, certain, certain, certain));
        writer.promote(next);
        assertThat(environment.count("masks")).isOne();
        assertThat(environment.count("import_commit")).isEqualTo(2);
        checkpoint.save(new byte[] {2}, Optional.empty());
        environment.deleteStage(next);
        assertThat(writer.promote(next).outcome().name()).isEqualTo("ALREADY_COMMITTED");
    }

    @Test
    void orderedImportFieldUsesSharedRegistrationRankAcrossReverseCompletion() {
        Environment environment = environment("ordered-import");
        JdbcObservationRegistrationStore registrations =
                new JdbcObservationRegistrationStore(environment.dataSource, CLOCK);
        CanonicalImportCommand older = environment.stage(
                "ordered-older", ImportPromotionPolicy.defaults(),
                List.of(row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "ordered.example", "source", "older"),
                        OptionalLong.empty()))), List.of());
        CanonicalImportCommand newer = environment.stage(
                "ordered-newer", ImportPromotionPolicy.defaults(),
                List.of(row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "ordered.example", "source", "newer"),
                        OptionalLong.empty()))), List.of());
        RegisteredObservation olderRegistration = registrations.registerNew(
                new ObservationId(older.deliveryId().value()), ObservationOrigin.MANAGED_IMPORT);
        RegisteredObservation newerRegistration = registrations.registerNew(
                new ObservationId(newer.deliveryId().value()), ObservationOrigin.MANAGED_IMPORT);
        JdbcCanonicalImportWriter writer = environment.orderedWriter();

        writer.promote(withRegistration(newer, newerRegistration));
        writer.promote(withRegistration(older, olderRegistration));

        assertThat(environment.queryString("SELECT source FROM masks"))
                .isEqualTo("newer");
        assertThat(environment.queryLong("""
                SELECT admission_order FROM canonical_lifecycle_field_origin
                WHERE artifact = 'masks' AND field_name = 'source'
                """)).isEqualTo(newerRegistration.admissionOrder().value());
        assertThat(environment.queryLong(
                "SELECT revision FROM artifact_revision WHERE artifact = 'masks'"))
                .isOne();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void emptyOrderedCellsPreserveActiveValuesAndOrigins(boolean renewUnchanged) {
        Environment environment = environment("empty-ordered-update");
        CanonicalImportCommand seed = environment.stage(
                "empty-ordered-seed", ImportPromotionPolicy.defaults(), List.of(row(2,
                        branch(environment, "masks", ImportArtifactRole.PRIMARY,
                                values("mask", "ordered.example", "source", "Feed-A"), OptionalLong.empty()),
                        branch(environment, "hashes", ImportArtifactRole.RELATED,
                                values("hash", "HASH", "source", "Feed-B"), OptionalLong.empty()))), List.of());
        RegisteredObservation seedRegistration = environment.register(seed);
        environment.orderedWriter(NOW).promote(withRegistration(seed, seedRegistration));

        ImportPromotionPolicy policy = new ImportPromotionPolicy(
                ImportRowFailurePolicy.ACCEPT_VALID, renewUnchanged, Optional.empty());
        CanonicalImportCommand update = environment.stage("empty-ordered-update", policy, List.of(row(3,
                branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "ordered.example", "source", "   \t"),
                        Map.of("mask", ImportMergePolicy.AUTHORITATIVE, "source", ImportMergePolicy.REJECT_CONFLICT),
                        OptionalLong.empty()),
                branch(environment, "hashes", ImportArtifactRole.RELATED,
                        cells("hash", ImportCell.value("HASH"), "source", ImportCell.nullValue()), OptionalLong.empty()))),
                List.of());
        Instant updateAt = NOW.plus(Duration.ofHours(1));
        JdbcCanonicalImportWriter writer = environment.orderedWriter(updateAt);
        CanonicalImportCommand registeredUpdate = withRegistration(update, environment.register(update));

        var result = writer.promote(registeredUpdate);

        assertThat(result.acceptedRows()).isOne();
        assertThat(result.rejectedRows()).isZero();
        assertThat(result.publicMutations()).isZero();
        assertThat(result.affectedArtifacts()).isEmpty();
        assertThat(writer.promote(registeredUpdate).outcome().name()).isEqualTo("ALREADY_COMMITTED");
        assertThat(environment.queryString("SELECT source FROM masks")).isEqualTo("Feed-A");
        assertThat(environment.queryString("SELECT source FROM hashes")).isEqualTo("Feed-B");
        assertThat(environment.queryLong("SELECT COUNT(*) FROM canonical_lifecycle_field_origin"
                + " WHERE field_name = 'source' AND admission_order = " + seedRegistration.admissionOrder().value()))
                .isEqualTo(2);
        assertThat(environment.queryLong("SELECT COUNT(*) FROM artifact_revision WHERE revision = 1")).isEqualTo(2);
        long deadline = (renewUnchanged ? updateAt : NOW).plus(TTL).toEpochMilli();
        assertThat(environment.queryLong("SELECT _valid_until_epoch_ms FROM masks")).isEqualTo(deadline);
        assertThat(environment.queryLong("SELECT _valid_until_epoch_ms FROM hashes")).isEqualTo(deadline);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void emptyOrderedCellsLeaveNewLifecycleFieldsUnset(boolean replaceExpired) {
        Environment environment = environment("empty-ordered-insert");
        if (replaceExpired) {
            CanonicalImportCommand seed = environment.stage(
                    "expired-ordered-seed", ImportPromotionPolicy.defaults(), List.of(row(2,
                            branch(environment, "masks", ImportArtifactRole.PRIMARY,
                                    values("mask", "ordered.example", "source", "Feed-A"), OptionalLong.empty()))),
                    List.of());
            environment.orderedWriter(NOW).promote(withRegistration(seed, environment.register(seed)));
        }
        CanonicalImportCommand delivery = environment.stage(
                "empty-ordered-insert", ImportPromotionPolicy.defaults(), List.of(row(3,
                        branch(environment, "masks", ImportArtifactRole.PRIMARY,
                                values("mask", "ordered.example", "source", "   ", "description", "fresh"),
                                Map.of("mask", ImportMergePolicy.AUTHORITATIVE, "source", ImportMergePolicy.REPLACE_NON_NULL,
                                        "description", ImportMergePolicy.AUTHORITATIVE), OptionalLong.empty()),
                        branch(environment, "hashes", ImportArtifactRole.RELATED,
                                cells("hash", ImportCell.value("HASH"), "source", ImportCell.absent()),
                                OptionalLong.empty()))), List.of());
        Instant importAt = replaceExpired ? NOW.plus(TTL) : NOW;

        var result = environment.orderedWriter(importAt).promote(withRegistration(delivery, environment.register(delivery)));

        assertThat(result.acceptedRows()).isOne();
        assertThat(environment.queryString("SELECT source FROM masks")).isNull();
        assertThat(environment.queryLong("SELECT id FROM masks")).isEqualTo(replaceExpired ? 2 : 1);
        assertThat(environment.queryString("SELECT description FROM masks")).isEqualTo("fresh");
        assertThat(environment.queryString("SELECT source FROM hashes")).isNull();
        assertThat(environment.count("canonical_lifecycle_field_origin")).isZero();
    }

    @Test
    void serviceLedgerRemainsPromotingAcrossPostCommitCrashThenAdvancesFromReceipt() {
        Environment environment = environment("saga-resume");
        CanonicalImportCommand command = environment.stage(
                "delivery-saga", ImportPromotionPolicy.defaults(),
                List.of(row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "saga.example"), OptionalLong.empty()))), List.of());
        JdbcImportDeliveryLedger ledger = stagedLedger(command);
        JdbcCanonicalImportWriter crashing = environment.writer(phase -> {
            if (phase == JdbcCanonicalImportObserver.Phase.AFTER_COMMIT) {
                throw new InjectedFailure(phase);
            }
        });

        assertThatThrownBy(() -> new DataframeImportPromotionService(
                ledger, crashing, CLOCK).processNext())
                .hasRootCauseInstanceOf(InjectedFailure.class);
        assertThat(ledger.find(command.deliveryId()).orElseThrow().state())
                .isEqualTo(ImportDeliveryState.PROMOTING);
        assertThat(environment.count("masks")).isOne();

        var resumed = new DataframeImportPromotionService(
                ledger, environment.writer(JdbcCanonicalImportObserver.NOOP), CLOCK).processNext();

        assertThat(resumed.workPerformed()).isTrue();
        assertThat(ledger.find(command.deliveryId()).orElseThrow().state())
                .isEqualTo(ImportDeliveryState.CANONICAL_COMMITTED);
        assertThat(environment.count("masks")).isOne();
        assertThat(environment.count("import_commit")).isOne();
    }

    @Test
    void mergeConflictRejectsEveryFanOutBranchBeforeCanonicalMutation() {
        Environment environment = environment("fanout-reject");
        CanonicalImportCommand seed = environment.stage(
                "delivery-seed", ImportPromotionPolicy.defaults(),
                List.of(row(2, branch(environment, "hashes", ImportArtifactRole.PRIMARY,
                        values("hash", "ABCDEF", "description", "known"), OptionalLong.empty()))),
                List.of());
        environment.writer(JdbcCanonicalImportObserver.NOOP).promote(seed);

        Map<String, ImportMergePolicy> rejecting = Map.of(
                "hash", ImportMergePolicy.AUTHORITATIVE,
                "description", ImportMergePolicy.REJECT_CONFLICT);
        CanonicalImportCommand command = environment.stage(
                "delivery-conflict", ImportPromotionPolicy.defaults(),
                List.of(row(3,
                        branch(environment, "masks", ImportArtifactRole.PRIMARY,
                                values("mask", "new.example"), OptionalLong.empty()),
                        branch(environment, "hashes", ImportArtifactRole.RELATED,
                                values("hash", "ABCDEF", "description", "different"),
                                rejecting, OptionalLong.empty()))), List.of());

        var result = environment.writer(JdbcCanonicalImportObserver.NOOP).promote(command);

        assertThat(result.acceptedRows()).isZero();
        assertThat(result.rejectedRows()).isOne();
        assertThat(result.publicMutations()).isZero();
        assertThat(environment.count("masks")).isZero();
        assertThat(environment.count("hashes")).isOne();
        assertThat(environment.queryString("SELECT description FROM hashes"))
                .isEqualTo("known");
        assertThat(environment.queryString("""
                SELECT diagnostic_code FROM import_row_rejection
                WHERE delivery_id = 'delivery-conflict'
                """)).isEqualTo("IMPORT.MERGE_CONFLICT");
    }

    @Test
    void rejectDeliveryPolicyCommitsOnlyReceiptWhenAnyStagedRowIsInvalid() {
        Environment environment = environment("reject-delivery");
        ImportPromotionPolicy policy = new ImportPromotionPolicy(
                ImportRowFailurePolicy.REJECT_DELIVERY, false, Optional.empty());
        CanonicalImportCommand command = environment.stage(
                "delivery-rejected", policy,
                List.of(row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "would-not-commit.example"), OptionalLong.empty()))),
                List.of(new ImportRejectedLogicalRow(3, List.of(
                        new ImportRowIssue(3, "masks", "IMPORT.INVALID_VALUE")))));

        var result = environment.writer(JdbcCanonicalImportObserver.NOOP).promote(command);

        assertThat(result.acceptedRows()).isZero();
        assertThat(result.rejectedRows()).isEqualTo(2);
        assertThat(environment.count("masks")).isZero();
        assertThat(environment.count("import_commit")).isOne();
        assertThat(environment.count("import_row_rejection")).isEqualTo(2);
    }

    @Test
    void authoritativeClearMutatesPublicBytesOnceWhileNoOpRenewPolicyControlsTtlOnly() {
        Environment environment = environment("ttl-merge");
        CanonicalImportCommand seed = environment.stage(
                "delivery-ttl-seed", ImportPromotionPolicy.defaults(),
                List.of(row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "evil.example", "description", "old"), OptionalLong.empty()))),
                List.of());
        environment.writer(JdbcCanonicalImportObserver.NOOP).promote(seed);
        long firstDeadline = environment.queryLong("SELECT _valid_until_epoch_ms FROM masks");

        CanonicalImportCommand clear = environment.stage(
                "delivery-clear", new ImportPromotionPolicy(
                        ImportRowFailurePolicy.ACCEPT_VALID, true, Optional.empty()),
                List.of(row(3, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        cells("mask", ImportCell.value("evil.example"),
                                "description", ImportCell.nullValue()), OptionalLong.empty()))),
                List.of());
        Instant clearTime = NOW.plus(Duration.ofHours(1));
        var cleared = environment.writer(JdbcCanonicalImportObserver.NOOP, clearTime).promote(clear);

        assertThat(cleared.publicMutations()).isOne();
        assertThat(environment.queryString("SELECT description FROM masks")).isNull();
        assertThat(environment.queryLong(
                "SELECT revision FROM artifact_revision WHERE artifact = 'masks'"))
                .isEqualTo(2);
        long renewedDeadline = environment.queryLong("SELECT _valid_until_epoch_ms FROM masks");
        assertThat(renewedDeadline).isEqualTo(firstDeadline + Duration.ofHours(1).toMillis());

        CanonicalImportCommand noOp = environment.stage(
                "delivery-noop", ImportPromotionPolicy.defaults(),
                List.of(row(4, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "evil.example"), OptionalLong.empty()))), List.of());
        var unchanged = environment.writer(
                JdbcCanonicalImportObserver.NOOP, NOW.plus(Duration.ofHours(2))).promote(noOp);

        assertThat(unchanged.publicMutations()).isZero();
        assertThat(unchanged.affectedArtifacts()).isEmpty();
        assertThat(unchanged.observedArtifacts()).isEmpty();
        assertThat(environment.queryLong(
                "SELECT revision FROM artifact_revision WHERE artifact = 'masks'"))
                .isEqualTo(2);
        assertThat(environment.queryLong("SELECT _valid_until_epoch_ms FROM masks"))
                .isEqualTo(renewedDeadline);
    }

    @Test
    void requestedSlotUsesExactPreferenceThenLowestAvailableFallbackAtomically() {
        Environment environment = environment("preferred-slot");
        ImportPromotionPolicy slotPolicy = new ImportPromotionPolicy(
                ImportRowFailurePolicy.ACCEPT_VALID, false,
                Optional.of(new ImportRequestedSlotPolicy(
                        "reputation", ImportExistingSlotPolicy.PRESERVE_EXISTING)));
        CanonicalImportCommand first = environment.stage(
                "delivery-slot-1", slotPolicy,
                List.of(row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "one.example"), OptionalLong.of(7)))), List.of());
        environment.writer(JdbcCanonicalImportObserver.NOOP).promote(first);
        CanonicalImportCommand second = environment.stage(
                "delivery-slot-2", slotPolicy,
                List.of(row(3, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "two.example"), OptionalLong.of(7)))), List.of());

        environment.writer(JdbcCanonicalImportObserver.NOOP).promote(second);

        assertThat(environment.queryLong("""
                SELECT slot FROM export_slot_assignment
                WHERE profile = 'reputation' AND lifecycle_id = 1
                """)).isEqualTo(7);
        assertThat(environment.queryLong("""
                SELECT slot FROM export_slot_assignment
                WHERE profile = 'reputation' AND lifecycle_id = 2
                """)).isOne();
        assertThat(environment.count("export_slot_assignment")).isEqualTo(2);
        assertThat(environment.queryString("""
                SELECT outcome FROM import_slot_resolution
                WHERE delivery_id = 'delivery-slot-2'
                """)).isEqualTo("OCCUPIED_FALLBACK");
    }

    @Test
    void requestedSlotsAreScopedByProfileAndArtifact() {
        Environment environment = environment("preferred-slot-scope");
        ImportPromotionPolicy slotPolicy = new ImportPromotionPolicy(
                ImportRowFailurePolicy.ACCEPT_VALID, false,
                Optional.of(new ImportRequestedSlotPolicy(
                        "reputation", ImportExistingSlotPolicy.PRESERVE_EXISTING)));
        CanonicalImportCommand command = environment.stage(
                "delivery-slot-scope", slotPolicy,
                List.of(
                        row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                                values("mask", "one.example"), OptionalLong.of(7))),
                        row(3, branch(environment, "hashes", ImportArtifactRole.PRIMARY,
                                values("hash", "AABB"), OptionalLong.of(7)))),
                List.of());

        var result = environment.writer(JdbcCanonicalImportObserver.NOOP).promote(command);

        assertThat(result.acceptedRows()).isEqualTo(2);
        assertThat(environment.queryLong("""
                SELECT COUNT(*) FROM export_slot_assignment
                WHERE profile = 'reputation' AND slot = 7
                """)).isEqualTo(2);
    }

    @Test
    void preserveExistingSlotKeepsSurvivorAssignmentAndPersistsSafeMismatchEvidence() {
        Environment environment = environment("survivor-slot-preserve");
        ImportPromotionPolicy preserve = new ImportPromotionPolicy(
                ImportRowFailurePolicy.ACCEPT_VALID, false,
                Optional.of(new ImportRequestedSlotPolicy(
                        "reputation", ImportExistingSlotPolicy.PRESERVE_EXISTING)));
        environment.writer(JdbcCanonicalImportObserver.NOOP).promote(environment.stage(
                "delivery-survivor-seed", preserve,
                List.of(row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "survivor.example", "description", "old"),
                        OptionalLong.of(7)))), List.of()));
        CanonicalImportCommand update = environment.stage(
                "delivery-survivor-preserve", preserve,
                List.of(row(3, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "survivor.example", "description", "new"),
                        OptionalLong.of(8)))), List.of());

        var result = environment.writer(JdbcCanonicalImportObserver.NOOP).promote(update);

        assertThat(result.acceptedRows()).isOne();
        assertThat(environment.queryString("SELECT description FROM masks")).isEqualTo("new");
        assertThat(environment.queryLong("SELECT slot FROM export_slot_assignment")).isEqualTo(7);
        assertThat(environment.queryString("""
                SELECT outcome FROM import_slot_resolution
                WHERE delivery_id = 'delivery-survivor-preserve'
                """)).isEqualTo("SURVIVOR_MISMATCH_PRESERVED");
    }

    @Test
    void rejectMismatchPolicyRejectsWholeLogicalRowBeforeBusinessMutation() {
        Environment environment = environment("survivor-slot-reject");
        ImportPromotionPolicy preserve = new ImportPromotionPolicy(
                ImportRowFailurePolicy.ACCEPT_VALID, false,
                Optional.of(new ImportRequestedSlotPolicy(
                        "reputation", ImportExistingSlotPolicy.PRESERVE_EXISTING)));
        environment.writer(JdbcCanonicalImportObserver.NOOP).promote(environment.stage(
                "delivery-strict-seed", preserve,
                List.of(row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "strict.example", "description", "old"),
                        OptionalLong.of(7)))), List.of()));
        ImportPromotionPolicy strict = new ImportPromotionPolicy(
                ImportRowFailurePolicy.ACCEPT_VALID, false,
                Optional.of(new ImportRequestedSlotPolicy(
                        "reputation", ImportExistingSlotPolicy.REJECT_MISMATCH)));
        CanonicalImportCommand update = environment.stage(
                "delivery-survivor-reject", strict,
                List.of(row(3, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "strict.example", "description", "new"),
                        OptionalLong.of(8)))), List.of());

        var result = environment.writer(JdbcCanonicalImportObserver.NOOP).promote(update);

        assertThat(result.acceptedRows()).isZero();
        assertThat(result.rejectedRows()).isOne();
        assertThat(environment.queryString("SELECT description FROM masks")).isEqualTo("old");
        assertThat(environment.queryLong("SELECT slot FROM export_slot_assignment")).isEqualTo(7);
        assertThat(environment.queryString("""
                SELECT diagnostic_code FROM import_row_rejection
                WHERE delivery_id = 'delivery-survivor-reject'
                """)).isEqualTo("IMPORT.EXISTING_SLOT_MISMATCH");
    }

    @Test
    void sealedStageIntegrityRejectsMissingOrChangedBytes() throws IOException {
        Environment missingEnvironment = environment("stage-missing");
        CanonicalImportCommand missing = missingEnvironment.stage(
                "delivery-stage-missing", ImportPromotionPolicy.defaults(),
                List.of(row(2, branch(missingEnvironment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "missing.example"), OptionalLong.empty()))), List.of());
        missingEnvironment.deleteStage(missing);

        assertThatThrownBy(() -> missingEnvironment.writer(JdbcCanonicalImportObserver.NOOP).promote(missing))
                .isInstanceOf(IocExtractorException.class)
                .hasMessage("Pinned import stage is not a regular sealed file");

        Environment changedEnvironment = environment("stage-changed");
        CanonicalImportCommand changed = changedEnvironment.stage(
                "delivery-stage-changed", ImportPromotionPolicy.defaults(),
                List.of(row(2, branch(changedEnvironment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "changed.example"), OptionalLong.empty()))), List.of());
        Files.writeString(changedEnvironment.stagePath(changed), "tampered", StandardOpenOption.APPEND);

        assertThatThrownBy(() -> changedEnvironment.writer(JdbcCanonicalImportObserver.NOOP).promote(changed))
                .isInstanceOf(IocExtractorException.class)
                .hasMessage("Pinned import stage digest does not match sealed bytes");
    }

    @Test
    void pinnedStageMetadataRejectsEveryPromotionEvidenceMismatch() {
        Environment environment = environment("stage-evidence");
        CanonicalImportCommand command = environment.stage(
                "delivery-stage-evidence", ImportPromotionPolicy.defaults(),
                List.of(row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "evidence.example"), OptionalLong.empty()))),
                List.of(new ImportRejectedLogicalRow(3, List.of(
                        new ImportRowIssue(3, "masks", "IMPORT.INVALID_VALUE")))));
        ImportSnapshot snapshot = command.snapshot();
        ImportContractPin contract = command.contract();
        ImportStage stage = command.stage();
        List<CanonicalImportCommand> mismatches = List.of(
                commandWith(command, new ImportSnapshot(
                        snapshot.reference(), new ImportSha256("c".repeat(64)), snapshot.size()), contract, stage),
                commandWith(command, new ImportSnapshot(
                        snapshot.reference(), snapshot.digest(), snapshot.size() + 1), contract, stage),
                commandWith(command, snapshot, new ImportContractPin(
                        new ImportContractId("other-v1"), contract.version(), contract.fingerprint()), stage),
                commandWith(command, snapshot, new ImportContractPin(
                        contract.id(), contract.version() + 1, contract.fingerprint()), stage),
                commandWith(command, snapshot, new ImportContractPin(
                        contract.id(), contract.version(), new ImportContractFingerprint("c".repeat(64))), stage),
                commandWith(command, snapshot, contract, new ImportStage(
                        stage.reference(), stage.digest(), stage.sourceRows() + 1,
                        stage.acceptedRows(), stage.rejectedRows())),
                commandWith(command, snapshot, contract, new ImportStage(
                        stage.reference(), stage.digest(), stage.sourceRows(),
                        stage.acceptedRows() - 1, stage.rejectedRows())),
                commandWith(command, snapshot, contract, new ImportStage(
                        stage.reference(), stage.digest(), stage.sourceRows(),
                        stage.acceptedRows(), stage.rejectedRows() - 1)));

        for (CanonicalImportCommand mismatch : mismatches) {
            assertThatThrownBy(() -> environment.writer(JdbcCanonicalImportObserver.NOOP).promote(mismatch))
                    .isInstanceOf(IocExtractorException.class)
                    .hasMessage("Import stage metadata does not match promotion evidence");
        }
        assertThat(environment.count("import_commit")).isZero();
        assertThat(environment.count("masks")).isZero();
    }

    @Test
    void canonicalReceiptRejectsEveryIdentityMismatch() {
        Environment environment = environment("receipt-identity");
        CanonicalImportCommand command = environment.stage(
                "delivery-receipt-identity", ImportPromotionPolicy.defaults(),
                List.of(row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "receipt.example"), OptionalLong.empty()))), List.of());
        JdbcCanonicalImportWriter writer = environment.writer(JdbcCanonicalImportObserver.NOOP);
        writer.promote(command);
        List<ReceiptMutation> mutations = List.of(
                new ReceiptMutation("sequence_no", command.sequence().value() + 1),
                new ReceiptMutation("observation_id", "import:other-delivery"),
                new ReceiptMutation("source_id", "other-source"),
                new ReceiptMutation("snapshot_sha256", "c".repeat(64)),
                new ReceiptMutation("snapshot_size", command.snapshot().size() + 1),
                new ReceiptMutation("contract_id", "other-v1"),
                new ReceiptMutation("contract_version", command.contract().version() + 1),
                new ReceiptMutation("contract_fingerprint", "c".repeat(64)),
                new ReceiptMutation("stage_sha256", "c".repeat(64)));

        for (ReceiptMutation mutation : mutations) {
            Object original = environment.queryObject(
                    "SELECT " + mutation.column() + " FROM import_commit");
            try {
                environment.updateReceipt(command.deliveryId(), mutation.column(), mutation.value());
                assertThatThrownBy(() -> writer.promote(command))
                        .as(mutation.column())
                        .isInstanceOf(IocExtractorException.class)
                        .hasMessage("Import delivery identity conflicts with canonical receipt");
            } finally {
                environment.updateReceipt(command.deliveryId(), mutation.column(), original);
            }
        }
        assertThat(writer.promote(command).outcome().name()).isEqualTo("ALREADY_COMMITTED");
        assertThat(environment.count("masks")).isOne();
    }

    @Test
    void unchangedRenewalPersistsAndReplaysDeadlineOnlyArtifactEvidence() {
        Environment environment = environment("deadline-only-evidence");
        environment.writer(JdbcCanonicalImportObserver.NOOP).promote(environment.stage(
                "delivery-deadline-seed", ImportPromotionPolicy.defaults(),
                List.of(row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "renew.example"), OptionalLong.empty()))), List.of()));
        ImportPromotionPolicy renewUnchanged = new ImportPromotionPolicy(
                ImportRowFailurePolicy.ACCEPT_VALID, true, Optional.empty());
        CanonicalImportCommand renewal = environment.stage(
                "delivery-deadline-only", renewUnchanged,
                List.of(row(3, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "renew.example"), OptionalLong.empty()))), List.of());
        JdbcCanonicalImportWriter writer = environment.writer(
                JdbcCanonicalImportObserver.NOOP, NOW.plus(Duration.ofHours(1)));

        var committed = writer.promote(renewal);
        var replayed = writer.promote(renewal);

        assertThat(committed.publicMutations()).isZero();
        assertThat(committed.affectedArtifacts()).isEmpty();
        assertThat(committed.observedArtifacts()).containsExactly("masks");
        assertThat(committed.projectionGenerations()).isEmpty();
        assertThat(replayed)
                .usingRecursiveComparison()
                .ignoringFields("outcome")
                .isEqualTo(committed);
        assertThat(replayed.outcome().name()).isEqualTo("ALREADY_COMMITTED");
        assertThat(environment.queryObject(
                """
                SELECT projection_generation FROM import_commit_artifact
                WHERE delivery_id = 'delivery-deadline-only'
                """)).isNull();
    }

    @Test
    void constructorRejectsAmbiguousDefinitionsAndNonPositiveReceiptRetention() {
        Environment environment = environment("writer-configuration");
        List<ArtifactIdAllocatorDefinition> allocators = List.of(
                new ArtifactIdAllocatorDefinition("masks", ArtifactIdStrategy.ASCENDING, 1, 1),
                new ArtifactIdAllocatorDefinition("hashes", ArtifactIdStrategy.ASCENDING, 1, 1));

        assertThatThrownBy(() -> constructWriter(
                environment, List.of(schema("masks", "mask"), schema("masks", "mask")),
                allocators, Duration.ofDays(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Duplicate dataframe artifact schema: masks");
        assertThatThrownBy(() -> constructWriter(
                environment, environment.schemas,
                List.of(allocators.getFirst(), allocators.getFirst()), Duration.ofDays(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Duplicate public id allocator definition: masks");
        assertThatThrownBy(() -> constructWriter(
                environment, environment.schemas, allocators, Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("receiptRetention must be positive");
        assertThatThrownBy(() -> constructWriter(
                environment, environment.schemas, allocators, Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("receiptRetention must be positive");
    }

    private JdbcCanonicalImportWriter constructWriter(
            Environment environment,
            List<DataframeArtifactSchema> schemas,
            List<ArtifactIdAllocatorDefinition> allocators,
            Duration receiptRetention) {
        return new JdbcCanonicalImportWriter(
                environment.dataSource, schemas, allocators, environment.identities,
                environment.workspaceRoot, ignored -> EffectiveTime.at(NOW),
                new FixedRecordValidityPolicy(TTL), CLOCK, new JdbcWriterAdmission(),
                JdbcCanonicalImportObserver.NOOP, receiptRetention);
    }

    private CanonicalImportCommand commandWith(
            CanonicalImportCommand command,
            ImportSnapshot snapshot,
            ImportContractPin contract,
            ImportStage stage) {
        return new CanonicalImportCommand(
                command.deliveryId(), command.sequence(), command.sourceId(), snapshot, contract, stage);
    }

    private CanonicalImportCommand withRegistration(
            CanonicalImportCommand command, RegisteredObservation registration) {
        return new CanonicalImportCommand(
                command.deliveryId(), command.sequence(), command.sourceId(), command.snapshot(),
                command.contract(), command.stage(), registration);
    }

    @ParameterizedTest
    @EnumSource(ImportRowFailurePolicy.class)
    void sharedNewRelatedKeyRejectsCompleteFanOutBeforeMutation(ImportRowFailurePolicy failurePolicy) {
        Environment environment = environment("new-related-collision");
        ImportPromotionPolicy policy = new ImportPromotionPolicy(failurePolicy, false, Optional.empty());
        CanonicalImportCommand command = environment.stage("delivery-new-related", policy, List.of(
                row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                                values("mask", "one.example"), OptionalLong.empty()),
                        branch(environment, "hashes", ImportArtifactRole.RELATED,
                                values("hash", "SHARED"), OptionalLong.empty())),
                row(3, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                                values("mask", "two.example"), OptionalLong.empty()),
                        branch(environment, "hashes", ImportArtifactRole.RELATED,
                                values("hash", "SHARED"), OptionalLong.empty())),
                row(4, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "valid.example"), OptionalLong.empty()))), List.of());

        var result = environment.writer(JdbcCanonicalImportObserver.NOOP).promote(command);

        long accepted = failurePolicy == ImportRowFailurePolicy.ACCEPT_VALID ? 1 : 0;
        assertThat(result.acceptedRows()).isEqualTo(accepted);
        assertThat(result.rejectedRows()).isEqualTo(3 - accepted);
        assertThat(environment.count("masks")).isEqualTo(accepted);
        assertThat(environment.count("masks_sources")).isEqualTo(accepted);
        assertThat(environment.count("hashes")).isZero();
        assertThat(environment.count("canonical_match_alias")).isEqualTo(accepted);
        assertThat(environment.count("import_commit")).isOne();
        assertThat(environment.queryLong("SELECT COUNT(*) FROM import_row_rejection"
                + " WHERE diagnostic_code = 'IMPORT.DUPLICATE_NEW_TARGET'")).isEqualTo(2);
        environment.deleteStage(command);
        assertThat(environment.writer(JdbcCanonicalImportObserver.NOOP).promote(command).outcome().name())
                .isEqualTo("ALREADY_COMMITTED");
    }

    @ParameterizedTest
    @EnumSource(ImportExistingSlotPolicy.class)
    void initializedRegistryRejectsUnassignedSurvivorAsRowFailure(ImportExistingSlotPolicy existingPolicy) {
        Environment environment = environment("unassigned-survivor");
        ImportPromotionPolicy policy = new ImportPromotionPolicy(ImportRowFailurePolicy.ACCEPT_VALID, false,
                Optional.of(new ImportRequestedSlotPolicy("reputation", existingPolicy)));
        var writer = environment.writer(JdbcCanonicalImportObserver.NOOP);
        writer.promote(environment.stage("delivery-slot-seed", policy, List.of(row(2,
                branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "seed.example"), OptionalLong.of(7)))), List.of()));
        writer.promote(environment.stage("delivery-without-slot", ImportPromotionPolicy.defaults(), List.of(row(2,
                branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "late.example", "description", "old"), OptionalLong.empty()))), List.of()));
        long publicId = environment.queryLong("SELECT id FROM masks WHERE mask = 'late.example'");
        CanonicalImportCommand command = environment.stage("delivery-unassigned", policy, List.of(
                row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "late.example", "description", "new"), OptionalLong.of(publicId))),
                row(3, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "valid.example"), OptionalLong.empty()))), List.of());

        var result = writer.promote(command);

        assertThat(result.acceptedRows()).isOne();
        assertThat(result.rejectedRows()).isOne();
        assertThat(environment.queryString("SELECT description FROM masks WHERE mask = 'late.example'"))
                .isEqualTo("old");
        assertThat(environment.count("export_slot_assignment")).isOne();
        assertThat(environment.queryLong("SELECT slot FROM export_slot_assignment")).isEqualTo(7);
        assertThat(environment.queryString("SELECT diagnostic_code FROM import_row_rejection"
                + " WHERE delivery_id = 'delivery-unassigned'")).isEqualTo("IMPORT.EXISTING_SLOT_UNASSIGNED");
        assertThat(environment.queryLong("SELECT COUNT(*) FROM import_slot_resolution"
                + " WHERE delivery_id = 'delivery-unassigned'")).isZero();
        environment.deleteStage(command);
        assertThat(writer.promote(command).outcome().name()).isEqualTo("ALREADY_COMMITTED");
    }

    @ParameterizedTest
    @EnumSource(ImportExistingSlotPolicy.class)
    void matchingLargeSurvivorSlotWorksDuringFirstSeedAndLaterImports(ImportExistingSlotPolicy existingPolicy) {
        Environment environment = environment("survivor-first-seed");
        var writer = environment.writer(JdbcCanonicalImportObserver.NOOP);
        List<ImportLogicalRow> rows = new ArrayList<>();
        int seedRows = 128;
        for (int index = 0; index < seedRows; index++) {
            rows.add(row(index + 2L, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                    values("mask", "seed-" + index + ".example"), OptionalLong.empty())));
        }
        writer.promote(environment.stage("delivery-before-seed", ImportPromotionPolicy.defaults(), rows, List.of()));
        String survivor = "seed-" + (seedRows - 1) + ".example";
        long slot = environment.queryLong("SELECT id FROM masks WHERE mask = '" + survivor + "'");
        assertThat(slot).isGreaterThan(127); // Compare values outside Long's small-value cache.
        ImportPromotionPolicy policy = new ImportPromotionPolicy(ImportRowFailurePolicy.ACCEPT_VALID, false,
                Optional.of(new ImportRequestedSlotPolicy("reputation", existingPolicy)));
        for (int update = 0; update < 2; update++) {
            CanonicalImportCommand command = environment.stage("delivery-seed-update-" + update, policy,
                    List.of(row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                            values("mask", survivor, "description", "update-" + update), OptionalLong.of(slot)))), List.of());

            var result = writer.promote(command);

            assertThat(result.acceptedRows()).isOne();
            assertThat(result.rejectedRows()).isZero();
            assertThat(environment.queryLong("SELECT COUNT(*) FROM export_slot_assignment")).isEqualTo(seedRows);
            assertThat(environment.queryLong("SELECT slot FROM export_slot_assignment WHERE lifecycle_id = "
                    + "(SELECT _lifecycle_id FROM masks WHERE mask = '" + survivor + "')")).isEqualTo(slot);
            assertThat(environment.queryString("SELECT description FROM masks WHERE mask = '" + survivor + "'"))
                    .isEqualTo("update-" + update);
            assertThat(environment.queryString("SELECT outcome FROM import_slot_resolution WHERE delivery_id = '"
                    + command.deliveryId().value() + "'")).isEqualTo("SURVIVOR_MATCH");
        }
    }

    @Test
    void slotPreferencesAndEvidenceKeepInputOrderAcrossBatchBoundaries() {
        Environment environment = environment("streamed-slots");
        ImportPromotionPolicy policy = new ImportPromotionPolicy(ImportRowFailurePolicy.ACCEPT_VALID, false,
                Optional.of(new ImportRequestedSlotPolicy("reputation", ImportExistingSlotPolicy.PRESERVE_EXISTING)));
        List<ImportLogicalRow> rows = new ArrayList<>();
        // Three batches exercise the complete-set validation and sparse preference ordering.
        int rowCount = 257;
        for (int index = 0; index < rowCount; index++) {
            rows.add(row(index + 2L, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                    values("mask", "host-" + index + ".example"), OptionalLong.of(10_000L + index * 2L))));
        }
        CanonicalImportCommand command = environment.stage("delivery-streamed", policy, rows, List.of());

        var result = environment.writer(JdbcCanonicalImportObserver.NOOP).promote(command);

        assertThat(result.acceptedRows()).isEqualTo(rowCount);
        assertThat(result.rejectedRows()).isZero();
        assertThat(environment.count("export_slot_assignment")).isEqualTo(rowCount);
        assertThat(environment.count("import_slot_resolution")).isEqualTo(rowCount);
        assertThat(environment.queryLong("SELECT COUNT(*) FROM import_slot_resolution"
                + " WHERE assigned_slot <> requested_slot OR outcome <> 'EXACT'"
                + " OR source_row_number <> resolution_ordinal + 1")).isZero();
        environment.deleteStage(command);
        assertThat(environment.writer(JdbcCanonicalImportObserver.NOOP).promote(command).outcome().name())
                .isEqualTo("ALREADY_COMMITTED");
        assertThat(environment.count("import_slot_resolution")).isEqualTo(rowCount);
    }

    @ParameterizedTest
    @EnumSource(value = JdbcCanonicalImportObserver.Phase.class,
            names = {"CANONICAL_MUTATIONS_APPLIED", "RECEIPT_WRITTEN", "AFTER_COMMIT"})
    void fatalFailurePreservesAtomicityAndCommittedRecovery(JdbcCanonicalImportObserver.Phase failingPhase) {
        Environment environment = environment("fatal-import");
        CanonicalImportCommand command = environment.stage("delivery-fatal", ImportPromotionPolicy.defaults(),
                List.of(row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "fatal.example"), OptionalLong.empty()))), List.of());
        AssertionError failure = new AssertionError("injected fatal failure");
        var writer = environment.writer(phase -> { if (phase == failingPhase) { throw failure; } });

        assertThatThrownBy(() -> writer.promote(command)).isSameAs(failure);

        boolean committed = failingPhase == JdbcCanonicalImportObserver.Phase.AFTER_COMMIT;
        assertThat(environment.count("masks")).isEqualTo(committed ? 1 : 0);
        assertThat(environment.count("masks_sources")).isEqualTo(committed ? 1 : 0);
        assertThat(environment.count("import_commit")).isEqualTo(committed ? 1 : 0);
        if (committed) {
            environment.deleteStage(command);
            assertThat(environment.writer(JdbcCanonicalImportObserver.NOOP).promote(command).outcome().name())
                    .isEqualTo("ALREADY_COMMITTED");
        }
        assertThat(environment.dataSource.getHikariPoolMXBean().getActiveConnections()).isZero();
    }

    @ParameterizedTest
    @EnumSource(value = JdbcCanonicalImportObserver.Phase.class,
            names = {"BEFORE_COMMIT", "AFTER_COMMIT"})
    void pooledConnectionReleasesPlanningPayloadAndPreservesSameNamedMainTable(
            JdbcCanonicalImportObserver.Phase failingPhase) throws SQLException {
        Environment environment = environment("planning-cleanup");
        environment.dataSource.setMinimumIdle(1);
        environment.dataSource.setMaximumPoolSize(1);
        environment.dataSource.getHikariPoolMXBean().softEvictConnections();
        try (Connection connection = environment.dataSource.getConnection();
             var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE main.temp_import_plan(sentinel TEXT)");
            statement.execute("INSERT INTO main.temp_import_plan VALUES ('keep')");
        }
        CanonicalImportCommand command = environment.stage("delivery-cleanup", ImportPromotionPolicy.defaults(),
                List.of(row(2, branch(environment, "masks", ImportArtifactRole.PRIMARY,
                        values("mask", "cleanup.example"), OptionalLong.empty()))), List.of());
        var writer = environment.writer(phase -> { if (phase == failingPhase) { throw new AssertionError("stop"); } });

        assertThatThrownBy(() -> writer.promote(command)).isInstanceOf(AssertionError.class);

        assertThat(environment.queryString("SELECT sentinel FROM main.temp_import_plan")).isEqualTo("keep");
        assertThat(environment.queryLong("SELECT COUNT(*) FROM sqlite_temp_master"
                + " WHERE name LIKE 'temp_import_%' OR name LIKE 'temp_export_slot_%'")).isZero();
        assertThat(environment.queryLong("SELECT COUNT(*) FROM pragma_database_list WHERE name = 'import_stage'"))
                .isZero();
        if (failingPhase == JdbcCanonicalImportObserver.Phase.BEFORE_COMMIT) {
            environment.writer(JdbcCanonicalImportObserver.NOOP).promote(command);
            assertThat(environment.queryString("SELECT sentinel FROM main.temp_import_plan")).isEqualTo("keep");
            assertThat(environment.queryLong("SELECT COUNT(*) FROM sqlite_temp_master"
                    + " WHERE name LIKE 'temp_import_%'")).isZero();
        }
    }

    private Environment environment(String name) {
        return environment(name, List.of(schema("masks", "mask"), schema("hashes", "hash")),
                List.of(identity("masks", "mask"), identity("hashes", "hash")));
    }

    private Environment environment(String name, List<DataframeArtifactSchema> schemas, List<ArtifactIdentityDefinition> identities) {
        Path database = tempDir.resolve(databases.incrementAndGet() + "-" + name + ".db");
        HikariDataSource dataSource = new SqliteDataSourceFactory(new SqlitePragmaPolicy()).create(
                new SqliteDataSourceSettings(
                        "dataframe", "jdbc:sqlite:" + database, "low-memory", 4, 4));
        dataSources.add(dataSource);
        new SqliteUserVersionSchemaMigrator(dataSource, DataframeFormatMigrations.sqlite()).migrate();
        new DataframeSchemaReconciler(dataSource).reconcile(schemas);
        new JdbcArtifactIdentityStore(dataSource, CLOCK).ensureAll(identities);
        activate(dataSource, schemas);
        return new Environment(dataSource, tempDir.resolve("stages-" + name), schemas, identities);
    }

    private JdbcImportDeliveryLedger stagedLedger(CanonicalImportCommand command) {
        Path database = tempDir.resolve(databases.incrementAndGet() + "-service.db");
        HikariDataSource dataSource = new SqliteDataSourceFactory(new SqlitePragmaPolicy()).create(
                new SqliteDataSourceSettings(
                        "service", "jdbc:sqlite:" + database, "low-memory", 4, 4));
        dataSources.add(dataSource);
        new SqliteUserVersionSchemaMigrator(dataSource, ServiceSchemaMigrations.sqlite()).migrate();
        JdbcImportDeliveryLedger ledger = new JdbcImportDeliveryLedger(dataSource);
        ledger.reserveClaim(new ImportClaimReservation(
                command.deliveryId(), command.sourceId(), "candidate-saga", NOW));
        transition(ledger, command, ImportDeliveryState.DETECTED,
                ImportDeliveryState.CLAIMING, ImportDeliveryCheckpoint.none());
        transition(ledger, command, ImportDeliveryState.CLAIMING,
                ImportDeliveryState.CLAIMED, ImportDeliveryCheckpoint.none());
        transition(ledger, command, ImportDeliveryState.CLAIMED,
                ImportDeliveryState.SNAPSHOT_PINNED,
                ImportDeliveryCheckpoint.snapshot(command.snapshot()));
        transition(ledger, command, ImportDeliveryState.SNAPSHOT_PINNED,
                ImportDeliveryState.CONTRACT_PINNED,
                ImportDeliveryCheckpoint.contract(command.contract()));
        transition(ledger, command, ImportDeliveryState.CONTRACT_PINNED,
                ImportDeliveryState.STAGING, ImportDeliveryCheckpoint.none());
        transition(ledger, command, ImportDeliveryState.STAGING,
                ImportDeliveryState.STAGED,
                ImportDeliveryCheckpoint.stage(command.stage()));
        return ledger;
    }

    private void transition(JdbcImportDeliveryLedger ledger,
                            CanonicalImportCommand command,
                            ImportDeliveryState expected,
                            ImportDeliveryState next,
                            ImportDeliveryCheckpoint checkpoint) {
        var delivery = ledger.find(command.deliveryId()).orElseThrow();
        assertThat(delivery.state()).isEqualTo(expected);
        assertThat(ledger.transition(new ImportDeliveryTransition(
                command.deliveryId(), expected, delivery.version(), next,
                Optional.empty(), checkpoint, Optional.empty(), NOW)).name())
                .isEqualTo("APPLIED");
    }

    private DataframeArtifactSchema schema(String artifact, String keyColumn) {
        return new DataframeArtifactSchema(artifact, List.of(
                new DataframeColumn("id", "INTEGER"),
                new DataframeColumn(keyColumn, "TEXT"),
                new DataframeColumn("source", "TEXT"),
                new DataframeColumn("description", "TEXT")));
    }

    private ArtifactIdentityDefinition identity(String artifact, String keyColumn) {
        return new ArtifactIdentityDefinition(
                artifact,
                new CanonicalKeyDefinition(
                        artifact + "-row-v1", CanonicalKeyMode.COMPOSITE, List.of(keyColumn)),
                List.of(new CanonicalKeyDefinition(
                        artifact + "-match-v1", CanonicalKeyMode.COMPOSITE, List.of(keyColumn))),
                1);
    }

    private void activate(HikariDataSource dataSource, List<DataframeArtifactSchema> schemas) {
        var control = new JdbcLifecycleControlStore(dataSource, schemas);
        var disabled = control.load();
        var activating = disabled.beginActivation("import-test-fixed-12h-v1");
        assertThat(control.compareAndSet(disabled, activating)).isTrue();
        assertThat(control.compareAndSet(
                activating, activating.completeActivation(EffectiveTime.at(NOW)))).isTrue();
    }

    private ImportLogicalRow row(long sourceRow, ImportArtifactBranch... branches) {
        return new ImportLogicalRow(sourceRow, List.of(branches));
    }

    private ImportArtifactBranch branch(Environment environment,
                                        String artifact,
                                        ImportArtifactRole role,
                                        Map<String, ImportCell> cells,
                                        OptionalLong requestedSlot) {
        Map<String, ImportMergePolicy> policies = new LinkedHashMap<>();
        cells.keySet().forEach(column -> policies.put(column, ImportMergePolicy.AUTHORITATIVE));
        return branch(environment, artifact, role, cells, policies, requestedSlot);
    }

    private ImportArtifactBranch branch(Environment environment,
                                        String artifact,
                                        ImportArtifactRole role,
                                        Map<String, ImportCell> cells,
                                        Map<String, ImportMergePolicy> policies,
                                        OptionalLong requestedSlot) {
        Map<String, String> keyValues = new LinkedHashMap<>();
        cells.forEach((column, cell) -> keyValues.put(column,
                cell.presence() == ImportCell.Presence.VALUE ? cell.value() : null));
        CanonicalArtifactKeyResolver resolver = new CanonicalArtifactKeyResolver(environment.identities());
        ArtifactRow keyRow = ArtifactRow.ordered(keyValues);
        CanonicalKeyMaterial recordKey = resolver.recordKeyOf(artifact, keyRow).orElseThrow();
        return new ImportArtifactBranch(
                artifact, role, cells, policies, requestedSlot, Optional.of(recordKey),
                resolver.matchKeysOf(artifact, keyRow));
    }

    private Map<String, ImportCell> values(String... pairs) {
        Map<String, ImportCell> cells = new LinkedHashMap<>();
        for (int index = 0; index < pairs.length; index += 2) {
            cells.put(pairs[index], ImportCell.value(pairs[index + 1]));
        }
        return cells;
    }

    private Map<String, ImportCell> cells(Object... pairs) {
        Map<String, ImportCell> cells = new LinkedHashMap<>();
        for (int index = 0; index < pairs.length; index += 2) {
            cells.put((String) pairs[index], (ImportCell) pairs[index + 1]);
        }
        return cells;
    }

    private final class Environment {
        private final HikariDataSource dataSource;
        private final Path workspaceRoot;
        private final List<DataframeArtifactSchema> schemas;
        private final List<ArtifactIdentityDefinition> identities;
        private long sequence;

        private Environment(HikariDataSource dataSource,
                            Path workspaceRoot,
                            List<DataframeArtifactSchema> schemas,
                            List<ArtifactIdentityDefinition> identities) {
            this.dataSource = dataSource;
            this.workspaceRoot = workspaceRoot;
            this.schemas = schemas;
            this.identities = identities;
        }

        private List<ArtifactIdentityDefinition> identities() {
            return identities;
        }

        private JdbcCanonicalImportWriter writer(JdbcCanonicalImportObserver observer) {
            return writer(observer, NOW);
        }

        private JdbcCanonicalImportWriter writer(JdbcCanonicalImportObserver observer,
                                                  Instant effectiveAt) {
            return new JdbcCanonicalImportWriter(
                    dataSource, schemas,
                    List.of(
                            new ArtifactIdAllocatorDefinition(
                                    "masks", ArtifactIdStrategy.ASCENDING, 1, 1),
                            new ArtifactIdAllocatorDefinition(
                                    "hashes", ArtifactIdStrategy.ASCENDING, 1, 1)),
                    identities, workspaceRoot,
                    ignored -> EffectiveTime.at(effectiveAt),
                    new FixedRecordValidityPolicy(TTL), CLOCK,
                    new JdbcWriterAdmission(), observer, Duration.ofDays(90));
        }

        private JdbcCanonicalImportWriter runtimeWriter() {
            return new JdbcCanonicalImportWriter(
                    dataSource, schemas,
                    List.of(
                            new ArtifactIdAllocatorDefinition(
                                    "masks", ArtifactIdStrategy.ASCENDING, 1, 1),
                            new ArtifactIdAllocatorDefinition(
                                    "hashes", ArtifactIdStrategy.ASCENDING, 1, 1)),
                    identities, workspaceRoot,
                    new JdbcLifecycleClock(dataSource, CLOCK,
                            new LifecycleClockPolicy(Duration.ofSeconds(2), Duration.ofSeconds(30))),
                    new FixedRecordValidityPolicy(TTL), CLOCK, new JdbcWriterAdmission());
        }

        private JdbcCanonicalImportWriter orderedWriter() {
            return orderedWriter(NOW);
        }

        private JdbcCanonicalImportWriter orderedWriter(Instant effectiveAt) {
            ArtifactWritePolicy policy = new ArtifactWritePolicy(
                    ArtifactWritePolicy.DuplicateSelection.KEEP_FIRST,
                    null,
                    Map.of("source",
                            ArtifactWritePolicy.FieldUpdatePolicy.LATEST_REGISTERED_KEEP_EXISTING));
            return new JdbcCanonicalImportWriter(
                    dataSource, schemas,
                    List.of(
                            new ArtifactIdAllocatorDefinition(
                                    "masks", ArtifactIdStrategy.ASCENDING, 1, 1),
                            new ArtifactIdAllocatorDefinition(
                                    "hashes", ArtifactIdStrategy.ASCENDING, 1, 1)),
                    identities, workspaceRoot,
                    ignored -> EffectiveTime.at(effectiveAt),
                    new FixedRecordValidityPolicy(TTL), CLOCK,
                    new JdbcWriterAdmission(), JdbcCanonicalImportObserver.NOOP,
                    Duration.ofDays(90), Map.of("masks", policy, "hashes", policy));
        }

        private RegisteredObservation register(CanonicalImportCommand command) {
            return new JdbcObservationRegistrationStore(dataSource, CLOCK).registerNew(
                    new ObservationId(command.deliveryId().value()), ObservationOrigin.MANAGED_IMPORT);
        }

        private void deleteStage(CanonicalImportCommand command) {
            try {
                Files.delete(stagePath(command));
            } catch (IOException failure) {
                throw new AssertionError("Cannot remove sealed stage for receipt replay test", failure);
            }
        }

        private Path stagePath(CanonicalImportCommand command) {
            return new ImportWorkspaceLayout(workspaceRoot).paths(command.deliveryId()).sealed();
        }

        private CanonicalImportCommand stage(String delivery,
                                             ImportPromotionPolicy policy,
                                             List<ImportLogicalRow> rows,
                                             List<ImportRejectedLogicalRow> rejectedRows) {
            return stage(delivery, policy, rows, rejectedRows, List.of());
        }

        private CanonicalImportCommand stage(String delivery,
                                             ImportPromotionPolicy policy,
                                             List<ImportLogicalRow> rows,
                                             List<ImportRejectedLogicalRow> rejectedRows,
                                             List<ImportRowWarning> warnings) {
            ImportDeliveryId deliveryId = new ImportDeliveryId(delivery);
            ImportSnapshot snapshot = new ImportSnapshot(
                    new ImportSnapshotReference("snapshot:" + delivery),
                    new ImportSha256(DIGEST), 100);
            ImportContractPin contract = new ImportContractPin(
                    new ImportContractId("contract-v1"), 1,
                    new ImportContractFingerprint(FINGERPRINT));
            CreateImportWorkspaceCommand create = new CreateImportWorkspaceCommand(
                    deliveryId, snapshot, contract, ImportDuplicatePolicy.COALESCE, policy);
            JdbcImportWorkspace workspace = new JdbcImportWorkspace(
                    workspaceRoot, workspaceLimits(), CLOCK);
            ImportStage stage;
            try (ImportWorkspaceWriter writer = workspace.create(create)) {
                rows.forEach(row -> writer.append(row,
                        warnings.stream().filter(warning -> warning.sourceRowNumber() == row.sourceRowNumber())
                                .toList()));
                rejectedRows.forEach(writer::reject);
                stage = writer.seal();
            }
            workspace.verifySealed(create, stage);
            return new CanonicalImportCommand(
                    deliveryId, new ImportDeliverySequence(++sequence),
                    new ImportSourceId("local-feed"), snapshot, contract, stage);
        }

        private long count(String table) {
            return queryLong("SELECT COUNT(*) FROM " + table);
        }

        private long queryLong(String sql) {
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql);
                 ResultSet row = statement.executeQuery()) {
                assertThat(row.next()).isTrue();
                return row.getLong(1);
            } catch (SQLException failure) {
                throw new AssertionError(failure);
            }
        }

        private String queryString(String sql) {
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql);
                 ResultSet row = statement.executeQuery()) {
                assertThat(row.next()).isTrue();
                return row.getString(1);
            } catch (SQLException failure) {
                throw new AssertionError(failure);
            }
        }

        private Object queryObject(String sql) {
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql);
                 ResultSet row = statement.executeQuery()) {
                assertThat(row.next()).isTrue();
                return row.getObject(1);
            } catch (SQLException failure) {
                throw new AssertionError(failure);
            }
        }

        private void updateReceipt(ImportDeliveryId deliveryId, String column, Object value) {
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(
                         "UPDATE import_commit SET " + column + " = ? WHERE delivery_id = ?")) {
                statement.setObject(1, value);
                statement.setString(2, deliveryId.value());
                assertThat(statement.executeUpdate()).isOne();
            } catch (SQLException failure) {
                throw new AssertionError(failure);
            }
        }
    }

    private ImportWorkspaceLimits workspaceLimits() {
        return new ImportWorkspaceLimits(
                10_000, 8, 64, 10_000, 64L * 1024 * 1024,
                256L * 1024 * 1024, 192L * 1024 * 1024, 128L * 1024 * 1024,
                100,
                new com.iocextractor.application.dataframeimport.model.DelimitedInputLimits(
                        10_000, 64, 64 * 1024, 8 * 1024 * 1024));
    }

    private static final class InjectedFailure extends RuntimeException {
        private InjectedFailure(JdbcCanonicalImportObserver.Phase phase) {
            super(phase.name());
        }
    }

    private record ReceiptMutation(String column, Object value) {
    }
}
