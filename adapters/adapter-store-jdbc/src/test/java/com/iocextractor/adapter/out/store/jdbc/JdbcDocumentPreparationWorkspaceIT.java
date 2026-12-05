package com.iocextractor.adapter.out.store.jdbc;

import com.iocextractor.application.artifact.ArtifactIdSequence;
import com.iocextractor.application.artifact.ArtifactIdStrategy;
import com.iocextractor.application.artifact.ArtifactIdentityDefinition;
import com.iocextractor.application.artifact.ArtifactRow;
import com.iocextractor.application.artifact.ArtifactRowKey;
import com.iocextractor.application.artifact.ArtifactWritePlan;
import com.iocextractor.application.artifact.CanonicalArtifactIdentityResolver;
import com.iocextractor.application.artifact.CanonicalKeyMaterial;
import com.iocextractor.application.artifact.DocumentPreparationSeal;
import com.iocextractor.application.artifact.DocumentPreparationSummary;
import com.iocextractor.application.artifact.PreparedArtifactRow;
import com.iocextractor.application.artifact.RoutedArtifactCandidate;
import com.iocextractor.application.artifact.policy.ArtifactWritePolicy;
import com.iocextractor.application.artifact.lifecycle.ObservationId;
import com.iocextractor.application.observation.OccurrencePosition;
import com.iocextractor.application.port.in.ExtractionCommand;
import com.iocextractor.application.port.out.artifact.ArtifactIdentityResolver;
import com.iocextractor.application.tck.junit.IntegrationTest;
import com.iocextractor.platform.diagnostics.DiagnosticSeverity;
import com.iocextractor.platform.diagnostics.result.DiagnosticSummary;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Exercises real disk reduction, sealed recovery and resource ownership with deliberately tiny limits. */
@IntegrationTest
@Timeout(20)
class JdbcDocumentPreparationWorkspaceIT {
    private static final List<String> HEADER = List.of("id", "value", "name", "source");
    private static final Map<String, ArtifactWritePolicy> POLICIES = Map.of("first", ArtifactWritePolicy.keepFirst(),
            "last", new ArtifactWritePolicy(ArtifactWritePolicy.DuplicateSelection.LAST_NONEMPTY, "name", Map.of()));
    @TempDir Path temporary;

    @Test
    void diskAccountingCountsSqliteSidecarsAndRejectsSymlinks() throws Exception {
        Path root = Files.createDirectory(temporary.resolve("accounting"));
        Files.write(root.resolve("native.db"), new byte[100]);
        Files.write(root.resolve("native.db-wal"), new byte[31]);
        Files.write(root.resolve("prepared.db-shm"), new byte[17]);
        Path nested = Files.createDirectory(root.resolve("nested"));
        Files.write(nested.resolve("identity"), new byte[11]);
        assertThat(DocumentWorkspaceDiskUsage.bytes(root)).isEqualTo(159);
        assertThatThrownBy(() -> DocumentWorkspaceDiskUsage.bytes(root.resolve("prepared.db-journal")))
                .isInstanceOf(NoSuchFileException.class);

        Files.createSymbolicLink(root.resolve("alias"), root.resolve("native.db"));
        assertThatThrownBy(() -> DocumentWorkspaceDiskUsage.bytes(root))
                .hasMessage("Symlink in private document workspace");
    }

    @ParameterizedTest
    @ValueSource(strings = {"native.db-wal", "native.db-shm", "native.db-journal", "prepared.db-wal", "prepared.db-shm", "prepared.db-journal"})
    void diskAccountingToleratesOnlySqliteSidecarsRemovedBeforeAttributeRead(String sidecar) throws Exception {
        var usage = new DocumentWorkspaceDiskUsage(temporary);
        Path vanished = temporary.resolve(sidecar);
        var missing = new NoSuchFileException(vanished.toString());
        assertThat(usage.visitFileFailed(vanished, missing)).isEqualTo(FileVisitResult.CONTINUE);
        var denied = new AccessDeniedException(vanished.toString());
        assertThatThrownBy(() -> usage.visitFileFailed(vanished, denied)).isSameAs(denied);
    }

    @ParameterizedTest
    @ValueSource(strings = {"native.db", "prepared.db", "identity", "lease", "unexpected-wal", "missing-directory"})
    void diskAccountingPreservesMissingOwnedFileAndDirectoryFailures(String name) {
        var usage = new DocumentWorkspaceDiskUsage(temporary);
        Path vanished = temporary.resolve(name);
        var missing = new NoSuchFileException(vanished.toString());
        assertThatThrownBy(() -> usage.visitFileFailed(vanished, missing)).isSameAs(missing);
        assertThatThrownBy(() -> DocumentWorkspaceDiskUsage.bytes(vanished)).isInstanceOf(NoSuchFileException.class);
    }

    @Test
    void diskAccountingRetainsTheOriginalRootFailureWhenThereIsNoFilename() {
        var usage = new DocumentWorkspaceDiskUsage(temporary);
        Path filesystemRoot = temporary.toAbsolutePath().getRoot();
        var missing = new NoSuchFileException(filesystemRoot.toString());
        assertThatThrownBy(() -> usage.visitFileFailed(filesystemRoot, missing)).isSameAs(missing);
    }

    @Test
    void corruptRowLengthsCountsNamesAndDuplicateFieldsAreRejectedBeforeAllocation() throws Exception {
        var codec = new DocumentRowCodec(4096, 2048);
        for (int fields : new int[]{-1, 129}) {
            assertThatThrownBy(() -> codec.decode(encoded(data -> {
                data.writeInt(1); data.writeInt(-1); data.writeInt(fields);
            }))).hasRootCauseMessage("Invalid document field count");
        }
        for (int size : new int[]{-2, 2049, 10}) {
            assertThatThrownBy(() -> codec.decode(encoded(data -> {
                data.writeInt(1); data.writeInt(size);
            }))).hasRootCauseMessage("Invalid document field size");
        }
        for (String field : java.util.Arrays.asList(null, " ")) {
            assertThatThrownBy(() -> codec.decode(encoded(data -> {
                data.writeInt(1); data.writeInt(-1); data.writeInt(1); text(data, field);
            }))).hasRootCauseMessage("Invalid document field name");
        }
        for (boolean positions : new boolean[]{false, true}) {
            assertThatThrownBy(() -> codec.decode(encoded(data -> {
                data.writeInt(1); data.writeInt(-1); data.writeInt(positions ? 0 : 2);
                if (positions) { data.writeInt(2); }
                text(data, "value");
                if (positions) { data.writeLong(1); } else { text(data, null); }
                text(data, "value");
            }))).hasRootCauseMessage(positions ? "Duplicate ordered document field" : "Duplicate document field");
        }
        assertThatThrownBy(() -> codec.decode(new byte[4097])).hasMessage("Document row exceeds byte limit");
    }

    @Test
    void encodedRowsRespectColumnPositionAndUtf8ByteBudgets() {
        var codec = new DocumentRowCodec(4096, 2048);
        var fields = new LinkedHashMap<String, String>();
        var positions = new LinkedHashMap<String, OccurrencePosition>();
        for (int index = 0; index < 129; index++) {
            fields.put("field" + index, "value");
            positions.put("field" + index, new OccurrencePosition(index));
        }
        assertThatThrownBy(() -> codec.encode(new PreparedArtifactRow(ArtifactRow.ordered(fields), Optional.empty())))
                .hasMessage("Document row has too many fields");
        assertThatThrownBy(() -> codec.encode(new PreparedArtifactRow(ArtifactRow.ordered(Map.of("value", "a")),
                Optional.empty(), positions))).hasMessage("Document row has too many fields");
        assertThatThrownBy(() -> codec.encode(row("key", "я".repeat(1025), "source", 0)))
                .hasRootCauseMessage("Document field exceeds byte limit");
        assertThatThrownBy(() -> codec.encode(row("key", "a".repeat(2048), "b".repeat(2048), 0)))
                .hasMessage("Document row exceeds byte limit");
    }

    @Test
    void sealedWorkspaceRejectsMutationAndCursorHasNoStaleValueAfterEndOrClose() throws Exception {
        try (var workspace = factory(limits(1)).open(command("frozen"), POLICIES)) {
            workspace.append(candidate("first", "a", "first"), true, false);
            var rows = workspace.seal(descriptors(), summary(1)).getFirst().rows();
            assertThatThrownBy(() -> workspace.firstOriginal("new")).hasMessageContaining("sealed");
            assertThatThrownBy(() -> workspace.append(candidate("first", "b", "next"), true, false))
                    .hasMessageContaining("sealed");
            assertThatThrownBy(() -> workspace.seal(descriptors(), summary(1))).hasMessageContaining("already sealed");
            try (var cursor = rows.open()) {
                assertThatThrownBy(cursor::value).isInstanceOf(NullPointerException.class);
                assertThat(cursor.next()).isTrue();
                assertThat(cursor.value().template().value("name")).isEqualTo("first");
                assertThat(cursor.next()).isFalse();
                assertThatThrownBy(cursor::value).isInstanceOf(NullPointerException.class);
                cursor.close(); cursor.close();
                assertThatThrownBy(cursor::value).isInstanceOf(NullPointerException.class);
            }
            workspace.discard();
        }
    }

    @Test
    void retryRejectsMissingOriginalExtraCandidateAndChangedCandidateFlagsOrArtifact() throws Exception {
        var command = command("replay-shape");
        try (var workspace = factory(limits(1)).open(command, POLICIES)) {
            workspace.firstOriginal("original");
            workspace.append(candidate("first", "same", "name"), true, false);
            workspace.seal(descriptors(), summary(1));
        }
        try (var workspace = factory(limits(1)).open(command, POLICIES)) {
            assertThatThrownBy(() -> workspace.firstOriginal("missing")).hasMessageContaining("original identity differs");
        }
        for (int change = 0; change < 4; change++) {
            try (var workspace = factory(limits(1)).open(command, POLICIES)) {
                if (change == 3) { workspace.append(candidate("first", "same", "name"), true, false); }
                String artifact = change == 0 ? "last" : "first";
                boolean eligible = change != 1;
                boolean retained = change == 2;
                assertThatThrownBy(() -> workspace.append(candidate(artifact, "same", "name"), eligible, retained))
                        .hasMessageContaining("candidate differs");
            }
        }
    }

    @Test
    void sealRequiresEveryCandidateAndAnAdmittedCatalog() throws Exception {
        var command = command("incomplete-replay");
        try (var workspace = factory(limits(1)).open(command, POLICIES)) {
            workspace.append(candidate("first", "key", "name"), true, false);
            workspace.seal(descriptors(), summary(1));
        }
        try (var workspace = factory(limits(1)).open(command, POLICIES)) {
            assertThatThrownBy(() -> workspace.seal(descriptors(), summary(1))).hasMessageContaining("candidate count mismatch");
            workspace.discard();
        }
        try (var workspace = factory(limits(1)).open(command("catalog"), POLICIES)) {
            assertThatThrownBy(() -> workspace.seal(java.util.Collections.nCopies(129, descriptors().getFirst()), summary(0)))
                    .hasMessageContaining("catalog exceeds limit");
            var longHeader = new ArtifactWritePlan("first", List.of("h".repeat(32769)), List.of(), ids());
            assertThatThrownBy(() -> workspace.seal(List.of(longHeader), summary(0))).hasMessageContaining("catalog exceeds limit");
        }
    }

    @Test
    void emptyLastNonemptyAndMissingOrOversizedFinalIdentityAreHandledExplicitly() throws Exception {
        try (var workspace = factory(limits(1)).open(command("null-last"), POLICIES)) {
            workspace.append(candidate("last", "host", "name"), true, true);
            workspace.append(candidate("last", "host", null), true, true);
            workspace.append(candidate("last", "host", "\t\u00A0\u202F"), true, true);
            assertThat(workspace.seal(descriptors(), summary(3)).get(1).rows().snapshot()).singleElement()
                    .satisfies(row -> assertThat(row.template().value("name")).isEqualTo("name"));
            workspace.discard();
        }
        for (String key : java.util.Arrays.asList(null, "k".repeat(4097), "я".repeat(2049))) {
            ArtifactIdentityResolver resolver = new ArtifactIdentityResolver() {
                public Optional<ArtifactRowKey> keyOf(String artifact, ArtifactRow row) { return Optional.empty(); }
                public Optional<CanonicalKeyMaterial> materialOf(String artifact, ArtifactRow row) {
                    return key == null ? Optional.empty() : Optional.of(new CanonicalKeyMaterial("def", "a".repeat(64), key));
                }
            };
            var factory = new JdbcDocumentPreparationWorkspaceFactory(temporary.resolve("workspace"), limits(1), resolver, "policy");
            try (var workspace = factory.open(command("bad-key"), POLICIES)) {
                assertThatThrownBy(() -> workspace.append(candidate("first", "a", "name"), true, false))
                        .hasMessageContaining(key == null ? "no final identity" : "identity exceeds row limit");
            }
        }
        try (var workspace = factory(limits(1)).open(command("utf8-original"), POLICIES)) {
            assertThatThrownBy(() -> workspace.firstOriginal("я".repeat(1025))).hasMessageContaining("field limit");
        }
    }

    @Test
    void utf8LimitKeepsExactBoundariesForAsciiAndMultibyteText() {
        for (String value : List.of("ascii", "я", "界", "a😀")) {
            int bytes = value.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            assertThat(DocumentPreparationLimits.exceedsUtf8Limit(value, bytes)).isFalse();
            assertThat(DocumentPreparationLimits.exceedsUtf8Limit(value, bytes - 1)).isTrue();
        }
    }

    @Test
    void documentPreparationKeepsAnEmptyOrderedColumnUnsetForNewRows() throws Exception {
        var ordered = new ArtifactWritePolicy(ArtifactWritePolicy.DuplicateSelection.LAST_NONEMPTY, "name",
                Map.of("name", ArtifactWritePolicy.FieldUpdatePolicy.LATEST_REGISTERED_KEEP_EXISTING));
        try (var workspace = factory(limits(1)).open(command("blank-ordered"),
                Map.of("first", ArtifactWritePolicy.keepFirst(), "last", ordered))) {
            workspace.append(candidate("last", "blank.example", "\u00A0\u2007\t"), true, true);
            workspace.append(candidate("last", "named.example", " Feed A "), true, true);
            workspace.append(candidate("last", "named.example", "   "), true, true);

            var rows = workspace.seal(descriptors(), summary(3)).get(1).rows().snapshot();

            assertThat(rows).satisfiesExactly(
                    blank -> assertThat(blank.template().values()).containsEntry("name", null),
                    named -> assertThat(named.template().values()).containsEntry("name", " Feed A "));
            workspace.discard();
        }
    }

    @Test
    @Timeout(5)
    void invalidOpenArgumentsDoNotConsumeTheOnlyMemoryLease() throws Exception {
        var configured = limits(1);
        var single = new DocumentPreparationLimits(configured.leaseBytes(), configured.cacheKiB(),
                configured.maximumRowBytes(), configured.maximumFieldBytes(), configured.workspaceBytes(),
                configured.totalDiskBytes(), configured.batchRows());
        var factory = factory(single);
        var command = command("valid-after-invalid");

        assertThatThrownBy(() -> factory.open(null, POLICIES)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> factory.open(command, null)).isInstanceOf(NullPointerException.class);

        try (var workspace = factory.open(command, POLICIES)) {
            assertThat(factory.pressure().leasedWorkspaces()).isOne();
            workspace.discard();
        }
        assertThat(factory.pressure().leasedWorkspaces()).isZero();
    }

    @Test
    void failedDirectoryCleanupStillReleasesAdmissionAndPreservesTheCause() throws Exception {
        var command = command("cleanup-failure");
        var factory = factory(limits(1));
        var workspace = factory.open(command, POLICIES);
        Path nested = pin(command).resolve("unexpected-directory");
        Files.createDirectories(nested); Files.writeString(nested.resolve("file"), "unexpected");
        assertThatThrownBy(workspace::close).hasMessageContaining("close failed")
                .hasRootCauseInstanceOf(java.nio.file.DirectoryNotEmptyException.class);
        Files.delete(nested.resolve("file")); Files.delete(nested);
        try (var retry = factory.open(command, POLICIES)) { retry.discard(); }
        assertThat(pin(command)).doesNotExist();
    }

    @Test
    void independentFactoriesCannotLeaseOrReapAnotherLiveWorkspace() throws Exception {
        var command = command("leased");
        var first = factory(limits(1));
        try (var live = first.open(command, POLICIES)) {
            live.seal(descriptors(), summary(0));
            Files.setLastModifiedTime(pin(command).resolve("seal"), FileTime.from(Instant.now().minus(Duration.ofDays(2))));
            assertThatThrownBy(() -> factory(limits(1)).open(command, POLICIES))
                    .hasRootCauseInstanceOf(java.nio.channels.OverlappingFileLockException.class);
            try (var other = factory(limits(1)).open(command("other-factory"), POLICIES)) {
                assertThat(pin(command).resolve("seal")).exists(); other.discard();
            }
            live.discard();
        }
    }

    @Test
    void rootAndMarkerSymlinksOrInvalidOwnershipCannotRedirectPrivateWrites() throws Exception {
        var command = command("unsafe-root");
        Path outside = temporary.resolve("outside"); Files.createDirectories(outside);
        Path root = temporary.resolve("workspace");
        Files.createSymbolicLink(root, outside);
        assertThatThrownBy(() -> factory(limits(1)).open(command, POLICIES)).hasRootCauseMessage("Private workspace is a symlink");
        Files.delete(root); Files.createDirectory(root);
        for (String marker : List.of("short", "x".repeat(26))) {
            Files.writeString(root.resolve(".owner"), marker);
            assertThatThrownBy(() -> factory(limits(1)).open(command, POLICIES)).hasRootCauseMessage("Invalid document workspace ownership marker");
        }
        Files.delete(root.resolve(".owner"));
        Files.writeString(outside.resolve("marker"), "ioc-document-workspace-v1\n");
        Files.createSymbolicLink(root.resolve(".owner"), outside.resolve("marker"));
        assertThatThrownBy(() -> factory(limits(1)).open(command, POLICIES)).hasRootCauseMessage("Invalid document workspace ownership marker");
        try (var files = Files.list(outside)) { assertThat(files.toList()).hasSize(1); }
    }

    @Test
    void sourceIdentityExtensionAndDiskGrowthAreBounded() throws Exception {
        for (Duration retention : List.of(Duration.ZERO, Duration.ofSeconds(-1))) {
            assertThatThrownBy(() -> new JdbcDocumentPreparationWorkspaceFactory(temporary.resolve("workspace"),
                    limits(1), identities(), "policy", retention)).hasMessageContaining("retention must be positive");
        }
        var command = command("pin-identity");
        var hugeFingerprint = new JdbcDocumentPreparationWorkspaceFactory(temporary.resolve("workspace"), limits(1), identities(), "p".repeat(32769));
        assertThatThrownBy(() -> hugeFingerprint.open(command, POLICIES)).hasRootCauseMessage("Document pin identity exceeds limit");
        Path noExtension = temporary.resolve("source"); Files.writeString(noExtension, "source");
        try (var workspace = factory(limits(1)).open(new ExtractionCommand("no-ext", noExtension, false), POLICIES)) {
            assertThat(workspace.source().getFileName().toString()).isEqualTo("source"); workspace.discard();
        }
        Path extension = temporary.resolve("source." + "a".repeat(33)); Files.writeString(extension, "source");
        assertThatThrownBy(() -> factory(limits(1)).open(new ExtractionCommand("bad-ext", extension, false), POLICIES))
                .hasRootCauseMessage("Document extension exceeds limit");
        var small = new DocumentPreparationLimits(1048576, 64, 4096, 2048, 131072, 262144, 1);
        try (var workspace = factory(small).open(command("disk-growth"), POLICIES)) {
            Files.write(pin(new ExtractionCommand("disk-growth", noExtension, false)).resolve("external-growth"), new byte[131073]);
            assertThatThrownBy(() -> workspace.append(candidate("first", "a", "name"), true, false))
                    .hasMessageContaining("disk quota exhausted");
        }
    }

    @Test
    void retainedPinsRejectReplacedMetadataSnapshotAndValidLengthBadChecksum() throws Exception {
        for (String change : List.of("identity-size", "identity-link", "snapshot", "seal-digest", "catalog-size", "lease-link")) {
            var command = command(change);
            try (var workspace = factory(limits(1)).open(command, POLICIES)) { workspace.seal(descriptors(), summary(0)); }
            Path directory = pin(command);
            switch (change) {
                case "identity-size" -> Files.writeString(directory.resolve("identity"), "x".repeat(131073));
                case "identity-link" -> {
                    Files.delete(directory.resolve("identity")); Files.createSymbolicLink(directory.resolve("identity"), command.source());
                }
                case "snapshot" -> Files.writeString(directory.resolve("source.html"), "changed snapshot");
                case "seal-digest" -> Files.writeString(directory.resolve("seal"), "0".repeat(64));
                case "catalog-size" -> {
                    Files.writeString(directory.resolve("catalog"), "x".repeat(131073));
                    Files.writeString(directory.resolve("seal"), ArtifactIdentityDefinition.sha256(
                            JdbcDocumentPreparationWorkspace.hash(directory.resolve("prepared.db"))
                            + JdbcDocumentPreparationWorkspace.hash(directory.resolve("identity"))
                            + JdbcDocumentPreparationWorkspace.hash(directory.resolve("catalog"))));
                }
                case "lease-link" -> {
                    Files.delete(directory.resolve("lease")); Files.createSymbolicLink(directory.resolve("lease"), command.source());
                }
                default -> throw new AssertionError(change);
            }
            if (change.equals("catalog-size")) {
                try (var workspace = factory(limits(1)).open(command, POLICIES)) {
                    assertThatThrownBy(() -> workspace.seal(descriptors(), summary(0))).hasMessageContaining("schema mismatch");
                }
            } else {
                assertThatThrownBy(() -> factory(limits(1)).open(command, POLICIES)).hasMessage("Cannot open private document workspace");
            }
            assertThat(directory.resolve("seal")).exists();
            JdbcDocumentPreparationWorkspaceFactory.deletePrivateDirectory(directory);
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void largeTransactionChecksDiskBeforeCommitAndReleasesRejectedWorkspace(boolean sharedQuota) throws Exception {
        int workspaceBytes = 2 * 1024 * 1024;
        int rootBytes = 3 * workspaceBytes;
        var limits = new DocumentPreparationLimits(4 * 1024 * 1024, 256, 16384, 8192,
                workspaceBytes, rootBytes, 1024);
        var factory = factory(limits);
        var retained = command("retained");
        try (var workspace = factory.open(retained, POLICIES)) {
            workspace.seal(descriptors(), summary(0));
        }

        var rejected = command("over-quota");
        var sibling = command("sibling");
        var large = candidate("first", "value", "x".repeat(4096));
        try (var other = factory.open(sibling, POLICIES)) {
            try (var workspace = factory.open(rejected, POLICIES)) {
                for (int row = 1; row < 128; row++) {
                    workspace.append(large, true, false);
                }
                Path scope = sharedQuota ? pin(rejected).getParent() : pin(rejected);
                int limit = sharedQuota ? rootBytes : workspaceBytes;
                int excess = Math.toIntExact(limit - DocumentWorkspaceDiskUsage.bytes(scope) + 1);
                Path occupied = Files.write(scope.resolve("occupied"), new byte[excess]);
                try {
                    assertThatThrownBy(() -> workspace.append(large, true, false))
                            .hasMessageContaining("disk quota exhausted");
                    assertThatThrownBy(workspace::beginPromotion).hasMessageContaining("unsealed");
                } finally {
                    Files.delete(occupied);
                }
            }
            assertThat(pin(rejected)).doesNotExist();
            assertThat(pin(retained).resolve("seal")).exists();
            assertThat(factory.pressure().leasedWorkspaces()).isEqualTo(1);
            try (var next = factory.open(command("next"), POLICIES)) {
                next.append(large, true, false);
                next.seal(descriptors(), summary(1));
            }
            other.discard();
        }
        assertThat(factory.pressure().leasedWorkspaces()).isZero();
    }

    @Test
    void workspaceAndRemoteLandingShareTheSameBudget() throws Exception {
        var small = new DocumentPreparationLimits(1048576, 64, 4096, 2048, 131072, 262144, 1);
        var factory = factory(small);
        Path inbox = temporary.resolve("inbox");
        try (var landing = factory.reserveLanding(inbox, 196608).orElseThrow()) {
            assertThat(factory.reserveLanding(inbox, 65537)).isEmpty();
            assertThatThrownBy(() -> factory.open(command("during-download"), POLICIES))
                    .hasMessageContaining("SOURCE.PARSER_CAPACITY");
        }
        try (var document = factory.open(command("after-download"), POLICIES)) {
            assertThat(factory.reserveLanding(inbox, 196608)).isEmpty();
            document.discard();
        }
    }

    @Test
    void transferReservationRejectsADifferentDirectoryAndReleasesCapacityOnClose() throws Exception {
        var limits = new DocumentPreparationLimits(1048576, 64, 4096, 2048, 131072, 262144, 1);
        Path staging = temporary.resolve("inbox/.sync-staging");
        Path other = Files.createDirectory(temporary.resolve("unrelated"));
        var factory = factory(limits);
        var restarted = factory(limits);
        long reservationBytes = limits.totalDiskBytes();

        try (var reservation = factory.reserveLanding(staging, reservationBytes).orElseThrow()) {
            assertThatThrownBy(() -> reservation.stage(other)).hasMessage("Invalid landing directory");
            try (var files = Files.list(other)) { assertThat(files).isEmpty(); }
            Path partial = Files.writeString(reservation.stage(staging), "partial download");

            assertThat(restarted.reserveLanding(staging, 1)).isEmpty();
            assertThat(partial).hasContent("partial download");
        }
        try (var reservation = restarted.reserveLanding(staging, reservationBytes).orElseThrow()) {
            assertThat(reservation.stage(staging)).isEmptyFile();
        }
        try (var files = Files.list(staging)) { assertThat(files).isEmpty(); }
    }

    @Test
    void diskHeadroomIsRequiredEvenWhenTheApplicationQuotaHasSpace() throws Exception {
        var factory = new JdbcDocumentPreparationWorkspaceFactory(temporary.resolve("workspace"), limits(1),
                identities(), "policy", Duration.ofDays(1), 1024, 1024, Long.MAX_VALUE);
        Path staging = temporary.resolve("inbox/.sync-staging");

        assertThat(factory.reserveLanding(staging, 1)).isEmpty();
        assertThatThrownBy(() -> factory.open(command("no-headroom"), POLICIES))
                .hasMessageContaining("SOURCE.PARSER_CAPACITY");
        assertThat(factory.pressure().leasedWorkspaces()).isZero();
        try (var files = Files.list(staging)) { assertThat(files).isEmpty(); }
    }

    @Test
    void transferCapacityCannotBeReservedThroughAnAliasOfTheLandingDirectory() throws Exception {
        var factory = factory(limits(1));
        Path ownDirectory = Files.createDirectory(temporary.resolve("real-staging"));
        Path alias = Files.createSymbolicLink(temporary.resolve("staging-alias"), ownDirectory);

        assertThatThrownBy(() -> factory.reserveLanding(alias, 1)).hasMessage("Landing directory is a symlink");
        try (var files = Files.list(ownDirectory)) { assertThat(files).isEmpty(); }
    }

    @Test
    void transferReservationIsBoundedByUsableSpaceEvenWithAnUnlimitedApplicationQuota() throws Exception {
        var limits = new DocumentPreparationLimits(1048576, 64, 4096, 2048, 131072, Long.MAX_VALUE, 1);
        var factory = factory(limits);
        long largerThanVolume = Math.incrementExact(Files.getFileStore(temporary).getTotalSpace());
        Path staging = temporary.resolve("inbox/.sync-staging");

        assertThat(factory.reserveLanding(staging, largerThanVolume)).isEmpty();
        try (var files = Files.list(staging)) { assertThat(files).isEmpty(); }
    }

    @ParameterizedTest
    @ValueSource(strings = {"relative", "/untrusted/../landing", "oversize"})
    void unreadableLandingReservationsPreventNewTransfersAndKeepTheirEvidence(String directory) throws Exception {
        var factory = factory(limits(1));
        Path staging = temporary.resolve("inbox/.sync-staging");
        try (var reservation = factory.reserveLanding(staging, 1).orElseThrow()) {
            assertThat(reservation.stage(staging)).isEmptyFile();
        }
        String metadata = "1\n" + (directory.equals("oversize") ? "x".repeat(8193) : directory);
        Path recorded = Files.writeString(temporary.resolve("workspace/.transfer-123.lease"), metadata);

        assertThatThrownBy(() -> factory.reserveLanding(staging, 1))
                .isInstanceOf(java.io.IOException.class)
                .hasMessage(directory.equals("oversize") ? "Invalid landing reservation" : "Invalid recorded landing directory");
        assertThat(recorded).hasContent(metadata);
        try (var files = Files.list(staging)) { assertThat(files).isEmpty(); }
    }

    @Test
    void reconcilesAnOrphanedLandingPartialWithoutTouchingAnOwnedTransfer() throws Exception {
        var factory = factory(limits(1));
        Path staging = temporary.resolve("inbox/.sync-staging");
        try (var active = factory.reserveLanding(staging, 1).orElseThrow()) {
            Path owned = active.stage(staging);
            Files.writeString(owned, "active");
            Path partial = Files.writeString(staging.resolve("fetch-123.part"), "abandoned");
            Path leftover = Files.writeString(temporary.resolve("workspace/.transfer-123.lease"), "1\n" + staging);
            try (var next = factory.reserveLanding(staging, 1).orElseThrow()) {
                assertThat(leftover).doesNotExist();
                assertThat(partial).doesNotExist();
                assertThat(owned).hasContent("active");
                assertThat(next.stage(staging)).exists();
            }
        }
        try (var files = Files.list(staging)) { assertThat(files).isEmpty(); }
    }

    @Test
    void pinCountAndRootDiskGrowthAreAdmissionLimitsAndSameObservationCannotBeLeasedTwice() throws Exception {
        var command = command("same-observation");
        var factory = factory(limits(1));
        try (var workspace = factory.open(command, POLICIES)) {
            assertThatThrownBy(() -> factory.open(command, POLICIES)).hasRootCauseMessage("Document workspace is already leased");
            workspace.discard();
        }
        Path root = temporary.resolve("workspace");
        for (int index = 0; index < 128; index++) { Files.createDirectory(root.resolve(ArtifactIdentityDefinition.sha256("pin-" + index))); }
        assertThatThrownBy(() -> factory.open(command, POLICIES)).hasMessageContaining("SOURCE.PARSER_CAPACITY");
        for (int index = 0; index < 128; index++) {
            JdbcDocumentPreparationWorkspaceFactory.deletePrivateDirectory(root.resolve(ArtifactIdentityDefinition.sha256("pin-" + index)));
        }
        var small = new DocumentPreparationLimits(1048576, 64, 4096, 2048, 131072, 262144, 1);
        try (var workspace = factory(small).open(command("root-growth"), POLICIES)) {
            Files.write(root.resolve("outside-pin-growth"), new byte[262145]);
            assertThatThrownBy(() -> workspace.seal(descriptors(), summary(0))).hasMessageContaining("disk quota exhausted");
            workspace.discard();
        }
        Files.delete(root.resolve("outside-pin-growth"));
    }

    @Test
    void pinHashAndCopyPropagateCancellationBeforeConsumingMoreInput() throws Exception {
        var command = command("pin-cancel");
        Thread.currentThread().interrupt();
        try {
            assertThatThrownBy(() -> JdbcDocumentPreparationWorkspace.hash(command.source())).hasMessageContaining("hashing interrupted");
            assertThatThrownBy(() -> DocumentWorkspaceFiles.copy(command.source(), temporary.resolve("cancelled-copy"), 4096))
                    .isInstanceOf(java.io.IOException.class);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
            assertThat(Files.size(temporary.resolve("cancelled-copy"))).isZero();
        } finally { Thread.interrupted(); }
    }

    private static byte[] encoded(IoWrite write) throws Exception {
        var bytes = new java.io.ByteArrayOutputStream();
        try (var data = new java.io.DataOutputStream(bytes)) { write.accept(data); }
        return bytes.toByteArray();
    }
    private static void text(java.io.DataOutputStream data, String text) throws java.io.IOException {
        if (text == null) { data.writeInt(-1); return; }
        byte[] bytes = text.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        data.writeInt(bytes.length); data.write(bytes);
    }
    @FunctionalInterface private interface IoWrite { void accept(java.io.DataOutputStream data) throws java.io.IOException; }

    @Test
    void rowCodecRejectsMalformedVersionTrailingBytesAndInvalidUtf8() throws Exception {
        var codec = new DocumentRowCodec(4096, 2048);
        byte[] valid = codec.encode(row("key", "name", "source", 1));
        assertThat(codec.decode(valid)).isEqualTo(row("key", "name", "source", 1));
        byte[] version = valid.clone();
        version[3] = 2;
        assertThatThrownBy(() -> codec.decode(version)).hasMessageContaining("Corrupt document");
        assertThatThrownBy(() -> codec.decode(java.util.Arrays.copyOf(valid, valid.length + 1)))
                .hasMessageContaining("Corrupt document");
        var bytes = new java.io.ByteArrayOutputStream();
        try (var data = new java.io.DataOutputStream(bytes)) {
            data.writeInt(1); data.writeInt(-1); data.writeInt(1);
            data.writeInt(1); data.writeByte('x');
            data.writeInt(1); data.writeByte(0x80); data.writeInt(0);
        }
        assertThatThrownBy(() -> codec.decode(bytes.toByteArray())).hasMessageContaining("Corrupt document");
    }

    @Test
    void rowCodecReadsIndependentMixedUtf8SlicesAndOwnsDecodedStrings() throws Exception {
        byte[] payload = encoded(data -> {
            data.writeInt(1); text(data, "id"); data.writeInt(5);
            text(data, "mask"); text(data, "a".repeat(256));
            text(data, "source"); text(data, "БИБ — 東京 🌐");
            text(data, "名"); text(data, "é\u0000z");
            text(data, "empty"); text(data, "");
            text(data, "null"); text(data, null);
            data.writeInt(2);
            text(data, "source"); data.writeLong(7);
            text(data, "名"); data.writeLong(19);
        });
        var values = new LinkedHashMap<String, String>();
        values.put("mask", "a".repeat(256)); values.put("source", "БИБ — 東京 🌐");
        values.put("名", "é\u0000z"); values.put("empty", ""); values.put("null", null);
        var expected = new PreparedArtifactRow(ArtifactRow.ordered(values), Optional.of("id"),
                Map.of("source", new OccurrencePosition(7), "名", new OccurrencePosition(19)));
        var codec = new DocumentRowCodec(4096, 256);

        var decoded = codec.decode(payload);

        assertThat(codec.encode(expected)).containsExactly(payload);
        java.util.Arrays.fill(payload, (byte) 0);
        assertThat(decoded).isEqualTo(expected);
        assertThat(decoded.template().values().keySet()).containsExactly("mask", "source", "名", "empty", "null");
        assertThat(decoded.template().values()).doesNotContainKey("absent");
        assertThat(codec.decode(codec.encode(expected))).isEqualTo(expected);
    }

    @Test
    void rowCodecRejectsOverlongSurrogateTruncatedAndOutOfRangeUtf8AndTruncatedRows() throws Exception {
        var codec = new DocumentRowCodec(4096, 256);
        for (byte[] malformed : new byte[][]{
                {(byte) 0x80}, {(byte) 0xc0, (byte) 0xaf},
                {(byte) 0xed, (byte) 0xa0, (byte) 0x80},
                {(byte) 0xf4, (byte) 0x90, (byte) 0x80, (byte) 0x80},
                {(byte) 0xe2, (byte) 0x82}, {'a', (byte) 0x80}}) {
            byte[] payload = encoded(data -> {
                data.writeInt(1); text(data, "id"); data.writeInt(1); text(data, "name");
                data.writeInt(malformed.length); data.write(malformed); data.writeInt(0);
            });
            assertThatThrownBy(() -> codec.decode(payload)).hasMessage("Corrupt document preparation row");
        }
        byte[] valid = codec.encode(row("key", "БИБ 🌐", "source", 1));
        for (int length = 0; length < valid.length; length++) {
            byte[] truncated = java.util.Arrays.copyOf(valid, length);
            assertThatThrownBy(() -> codec.decode(truncated)).hasMessage("Corrupt document preparation row");
        }
        assertThat(codec.decode(valid)).isEqualTo(row("key", "БИБ 🌐", "source", 1));
    }

    @Test
    void pinCopyRejectsGrowingInputBeforeWritingBeyondByteLimit() throws Exception {
        Path input = temporary.resolve("large-source");
        Files.write(input, new byte[20000]);
        Path target = temporary.resolve("snapshot");
        assertThatThrownBy(() -> DocumentWorkspaceFiles.copy(input, target, 17000))
                .hasMessageContaining("exceeds quota");
        assertThat(Files.size(target)).isLessThanOrEqualTo(17000);
    }

    @Test
    void nonemptyUnownedRootIsNeverUsedOrDeleted() throws Exception {
        Path root = temporary.resolve("workspace");
        Files.createDirectories(root);
        Path unrelated = root.resolve("operator-data");
        Files.writeString(unrelated, "preserve");
        assertThatThrownBy(() -> factory(limits(1)).open(command("unowned"), POLICIES))
                .hasRootCauseMessage("Document workspace root must be empty or owned");
        assertThat(Files.readString(unrelated)).isEqualTo("preserve");
        assertThat(root.resolve(".owner")).doesNotExist();
    }

    @ParameterizedTest
    @ValueSource(ints = {64, 4096})
    void diskReducerMatchesIndependentWholeRowOracleAcrossManyBatchBoundaries(int cacheKiB) throws Exception {
        var expected = new LinkedHashMap<String, PreparedArtifactRow>();
        var first = new LinkedHashMap<String, PreparedArtifactRow>();
        var random = new Random(4204);
        var command = command("selection");
        var limits = new DocumentPreparationLimits(16 * 1024 * 1024, cacheKiB, 4096, 2048,
                10485760, 104857600, 2);
        try (var workspace = factory(limits).open(command, POLICIES)) {
            for (int index = 0; index < 1000; index++) {
                String key = "host-" + random.nextInt(100);
                String name = index % 5 == 0 ? "" : "name-" + index;
                var row = row(key, name, "source-" + index, index);
                first.putIfAbsent(key, row);
                if (!expected.containsKey(key) || !name.isBlank()) { expected.put(key, row); }
                workspace.append(new RoutedArtifactCandidate("first", row), true, false);
                workspace.append(new RoutedArtifactCandidate("last", row), true, false);
            }
            var plans = workspace.seal(descriptors(), summary(1000));
            assertThat(plans.get(0).rows().snapshot()).containsExactlyElementsOf(first.values());
            assertThat(plans.get(1).rows().snapshot()).containsExactlyElementsOf(expected.values());
            // A new cursor repeats the same frozen row/position evidence.
            assertThat(plans.get(1).rows().snapshot()).containsExactlyElementsOf(expected.values());
            workspace.discard();
        }
        assertThat(pin(command)).doesNotExist();
    }

    @Test
    void invalidPhysicalBudgetsCannotOpenAnUnboundedWorkspace() {
        long memory = 2097152;
        for (var invalid : List.of(
                new long[]{memory, 63, 4096, 2048, 10485760, 104857600, 128},
                new long[]{memory, 64, 4096, 0, 10485760, 104857600, 128},
                new long[]{memory, 64, 4096, 4097, 10485760, 104857600, 128},
                new long[]{memory, 64, 16777217, 2048, 10485760, 104857600, 128},
                new long[]{memory, 64, 4096, 2048, 10485760, 104857600, 0},
                new long[]{memory, 64, 4096, 2048, 10485760, 104857600, 4097},
                new long[]{memory, 64, 4096, 2048, 65535, 104857600, 128},
                new long[]{memory, 64, 4096, 2048, 10485760, 10485759, 128},
                new long[]{163839, 64, 4096, 2048, 10485760, 104857600, 128})) {
            assertThatThrownBy(() -> new DocumentPreparationLimits(invalid[0], (int) invalid[1],
                    (int) invalid[2], (int) invalid[3], invalid[4], invalid[5], (int) invalid[6]))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Invalid document preparation limits");
        }
        assertThat(temporary.resolve("workspace")).doesNotExist();
    }

    @Test
    void hashCollisionCannotMergeDifferentFullIdentityMaterial() throws Exception {
        ArtifactIdentityResolver collision = new ArtifactIdentityResolver() {
            public Optional<ArtifactRowKey> keyOf(String artifact, ArtifactRow row) { return Optional.of(new ArtifactRowKey("same-digest")); }
            public Optional<CanonicalKeyMaterial> materialOf(String artifact, ArtifactRow row) {
                return Optional.of(new CanonicalKeyMaterial("definition", "a".repeat(64), row.value("value")));
            }
        };
        var factory = new JdbcDocumentPreparationWorkspaceFactory(temporary.resolve("workspace"), limits(1), collision, "policy");
        try (var workspace = factory.open(command("collision"), POLICIES)) {
            workspace.append(candidate("first", "a", "one"), true, false);
            workspace.append(candidate("first", "b", "two"), true, false);
            assertThat(workspace.seal(descriptors(), summary(2)).getFirst().rows().size()).isEqualTo(2);
            workspace.discard();
        }
    }

    @Test
    void compositeIdentityAndExplicitNullArePreserved() throws Exception {
        var resolver = new CanonicalArtifactIdentityResolver(List.of(
                new ArtifactIdentityDefinition("first", List.of("value", "name"), false, 1),
                new ArtifactIdentityDefinition("last", List.of("value", "name"), false, 1)));
        var factory = new JdbcDocumentPreparationWorkspaceFactory(temporary.resolve("workspace"), limits(1), resolver, "policy");
        try (var workspace = factory.open(command("composite"), POLICIES)) {
            var nullable = new LinkedHashMap<String, String>();
            nullable.put("id", null); nullable.put("value", "host"); nullable.put("name", null);
            var nullRow = new PreparedArtifactRow(ArtifactRow.ordered(nullable), Optional.of("id"));
            workspace.append(new RoutedArtifactCandidate("first", nullRow), true, false);
            workspace.append(candidate("first", "host", "different"), true, false);
            var rows = workspace.seal(descriptors(), summary(2)).getFirst().rows().snapshot();
            assertThat(rows).hasSize(2);
            assertThat(rows.getFirst().template().values()).containsEntry("name", null).doesNotContainKey("source");
            workspace.discard();
        }
    }

    @Test
    void retainedObservationPolicyKeepsEligibleOccurrencesInsteadOfCollapsingFinalKeys() throws Exception {
        try (var workspace = factory(limits(1)).open(command("observations"), POLICIES)) {
            assertThat(workspace.firstOriginal("original-a")).isTrue();
            workspace.append(candidate("first", "host", "one"), true, true);
            assertThat(workspace.firstOriginal("original-a")).isFalse();
            workspace.append(candidate("first", "host", "dropped"), false, true);
            assertThat(workspace.firstOriginal("original-b")).isTrue();
            workspace.append(candidate("first", "host", "two"), true, true);
            assertThat(workspace.seal(descriptors(), summary(3)).getFirst().rows().snapshot())
                    .extracting(row -> row.template().value("name")).containsExactly("one", "two");
            workspace.discard();
        }
    }

    @Test
    void originalKeyCollisionsLeavePersistedOrderAndReplayIntact() throws Exception {
        var command = command("original-cache");
        var factory = factory(limits(1));
        String longKey = "z".repeat(129);
        for (int attempt = 0; attempt < 2; attempt++) {
            try (var workspace = factory.open(command, POLICIES)) {
                // Both strings have the same Java hash. Only SQLite decides a cache miss.
                assertThat(workspace.firstOriginal("Aa")).isTrue();
                assertThat(workspace.firstOriginal("Aa")).isFalse();
                assertThat(workspace.firstOriginal("BB")).isTrue();
                assertThat(workspace.firstOriginal("Aa")).isFalse();
                assertThat(workspace.firstOriginal(longKey)).isTrue();
                assertThat(workspace.firstOriginal(longKey)).isFalse();
                assertThat(workspace.firstOriginal("last")).isTrue();
                workspace.seal(descriptors(), summary(7));
                if (attempt > 0) { workspace.discard(); }
            }
        }
    }

    @Test
    void restartRevalidatesEveryCandidateIncludingLosersAndOriginalDuplicates() throws Exception {
        var command = command("restart");
        var factory = factory(limits(1));
        for (int attempt = 0; attempt < 2; attempt++) {
            try (var workspace = factory.open(command, POLICIES)) {
                assertThat(workspace.firstOriginal("a")).isTrue();
                workspace.append(candidate("first", "same", "winner"), true, false);
                assertThat(workspace.firstOriginal("a")).isFalse();
                workspace.append(candidate("first", "same", "loser"), false, false);
                var rows = workspace.seal(descriptors(), summary(2)).getFirst().rows().snapshot();
                assertThat(rows).singleElement().satisfies(row -> assertThat(row.template().value("name")).isEqualTo("winner"));
                workspace.beginPromotion();
                assertThat(workspace.promotionStarted()).isTrue();
                if (attempt == 1) { workspace.discard(); }
            }
            if (attempt == 0) { assertThat(pin(command).resolve("seal")).exists(); }
        }
        assertThat(pin(command)).doesNotExist();
    }

    @Test
    void losingCandidateOrCheckpointCountMismatchFailsClosedOnRetry() throws Exception {
        var command = command("loser-mismatch");
        try (var workspace = factory(limits(1)).open(command, POLICIES)) {
            workspace.append(candidate("first", "same", "winner"), true, false);
            workspace.append(candidate("first", "same", "loser"), true, false);
            workspace.seal(descriptors(), summary(2));
        }
        try (var workspace = factory(limits(1)).open(command, POLICIES)) {
            workspace.append(candidate("first", "same", "winner"), true, false);
            assertThatThrownBy(() -> workspace.append(candidate("first", "same", "changed loser"), true, false))
                    .hasMessageContaining("candidate differs");
        }
        try (var workspace = factory(limits(1)).open(command, POLICIES)) {
            workspace.append(candidate("first", "same", "winner"), true, false);
            workspace.append(candidate("first", "same", "loser"), true, false);
            assertThatThrownBy(() -> workspace.seal(descriptors(), summary(3))).hasMessageContaining("schema mismatch");
            workspace.discard();
        }
    }

    @Test
    void corruptedDatabaseOrManifestCannotBePromoted() throws Exception {
        for (String file : List.of("prepared.db", "catalog", "identity", "seal")) {
            var command = command("corrupt-" + file);
            try (var workspace = factory(limits(1)).open(command, POLICIES)) { workspace.seal(descriptors(), summary(0)); }
            Files.writeString(pin(command).resolve(file), "corrupt");
            assertThatThrownBy(() -> factory(limits(1)).open(command, POLICIES))
                    .hasMessageContaining("Cannot open private document workspace");
            // Test-owned corrupted pins are explicitly disposed, not left on the developer disk.
            JdbcDocumentPreparationWorkspaceFactory.deletePrivateDirectory(pin(command));
        }
    }

    @Test
    void snapshotKeepsTheOriginalFormatHintAndRecoversOldSealedNames() throws Exception {
        Path claim = Files.writeString(temporary.resolve("claimed.csv.sealed"), "type,value\nip,192.0.2.1");
        var current = new ExtractionCommand("current-csv", claim, false, null, null, "original.csv");
        var old = new ExtractionCommand("old-csv", claim, false);
        var factory = factory(limits(1));
        try (var workspace = factory.open(current, POLICIES)) {
            assertThat(workspace.source().getFileName()).isEqualTo(Path.of("source.csv"));
        }
        var summary = summary(1);
        DocumentPreparationSeal seal;
        try (var workspace = factory.open(old, POLICIES)) {
            assertThat(workspace.source().getFileName()).isEqualTo(Path.of("source.sealed"));
            workspace.append(candidate("first", "keep", "winner"), true, false);
            seal = workspace.pinForRecovery(old.runId(), workspace.seal(descriptors(), summary), summary);
        }
        Files.delete(claim);
        var resume = new ExtractionCommand(old.runId(), claim, false, null, null, "original.csv");
        try (var workspace = factory.reopen(resume, POLICIES)) {
            assertThat(workspace.source().getFileName()).isEqualTo(Path.of("source.sealed"));
            assertThat(workspace.restore(resume.runId(), seal, descriptors()).plans().getFirst().rows().snapshot())
                    .hasSize(1);
        }
    }

    @Test
    void checkpointPinRestoresExactRowsWithoutInputAndSurvivesAgePruning() throws Exception {
        var command = command("durable-plan");
        var observation = new ObservationId(command.runId());
        var diagnostics = new DiagnosticSummary(3, 1, Map.of(DiagnosticSeverity.WARN, 2L, DiagnosticSeverity.ERROR, 1L));
        var summary = new DocumentPreparationSummary(2, 1, diagnostics);
        var factory = factory(limits(1));
        DocumentPreparationSeal seal;
        try (var workspace = factory.open(command, POLICIES)) {
            workspace.append(candidate("first", "keep", "winner"), true, false);
            var plans = workspace.seal(descriptors(), summary);
            seal = workspace.pinForRecovery(command.runId(), plans, summary);
        }
        Files.setLastModifiedTime(pin(command).resolve("seal"), FileTime.from(Instant.now().minus(Duration.ofDays(2))));
        var restarted = factory(limits(1));
        try (var workspace = restarted.open(command, POLICIES)) {
            assertThat(workspace.recoverySeal(descriptors())).isEqualTo(seal);
        }
        Files.delete(command.source());
        var wrongSeal = new DocumentPreparationSeal("0".repeat(64), seal.artifacts());
        assertThatThrownBy(() -> restarted.discardPlan(observation, wrongSeal))
                .hasMessageContaining("manifest checksum mismatch");
        try (var workspace = restarted.reopen(command, POLICIES)) {
            assertThatThrownBy(() -> workspace.restore("other-run", seal, descriptors()))
                    .hasMessageContaining("another run");
            assertThatThrownBy(() -> workspace.restore(command.runId(), seal, descriptors().reversed()))
                    .hasMessageContaining("artifact catalog mismatch");
            var restored = workspace.restore(command.runId(), seal, descriptors());
            assertThat(restored.summary()).isEqualTo(summary);
            assertThat(restored.plans()).extracting(ArtifactWritePlan::artifactName).containsExactly("first", "last");
            assertThat(restored.plans().getFirst().rows().snapshot()).singleElement()
                    .satisfies(row -> assertThat(row.template().value("value")).isEqualTo("keep"));
            assertThat(restored.plans().getLast().rows().snapshot()).isEmpty();
            workspace.beginPromotion();
            assertThatThrownBy(() -> restarted.discardPlan(observation, seal)).hasMessageContaining("leased");
        }
        assertThatThrownBy(() -> restarted.discardUnlinkedPlan(observation, command.runId()))
                .hasMessageContaining("promoting run");
        restarted.discardPlan(observation, seal);
        restarted.discardPlan(observation, seal);
        assertThat(pin(command)).doesNotExist();
    }

    @Test
    void unlinkedPinCanOnlyBeRetiredForItsExactRunBeforePromotion() throws Exception {
        var command = command("unlinked-plan");
        var observation = new ObservationId(command.runId());
        var factory = factory(limits(1));
        try (var workspace = factory.open(command, POLICIES)) {
            var plans = workspace.seal(descriptors(), summary(0));
            workspace.pinForRecovery(command.runId(), plans, summary(0));
        }
        assertThatThrownBy(() -> factory.discardUnlinkedPlan(observation, "other-run"))
                .hasMessageContaining("another or promoting run");
        assertThat(pin(command)).exists();

        factory.discardUnlinkedPlan(observation, command.runId());
        factory.discardUnlinkedPlan(observation, command.runId());
        assertThat(pin(command)).doesNotExist();
    }

    @Test
    void checkpointPinWithChangedPolicyOrCorruptWorkspaceIsRetained() throws Exception {
        var command = command("unreadable-plan");
        var factory = factory(limits(1));
        try (var workspace = factory.open(command, POLICIES)) {
            var plans = workspace.seal(descriptors(), summary(0));
            workspace.pinForRecovery(command.runId(), plans, summary(0));
        }
        var changed = new JdbcDocumentPreparationWorkspaceFactory(temporary.resolve("workspace"), limits(1),
                identities(), "changed-policy");
        assertThatThrownBy(() -> changed.reopen(command, POLICIES))
                .hasRootCauseMessage("Document preparation pin identity mismatch");
        Files.writeString(pin(command).resolve("prepared.db"), "corrupt");
        assertThatThrownBy(() -> factory.reopen(command, POLICIES))
                .hasRootCauseMessage("Document workspace seal checksum mismatch");
        assertThat(pin(command).resolve("recovery")).exists();
        assertThat(factory.pressure().leasedWorkspaces()).isZero();
    }

    @Test
    void changedPolicySourceOrSchemaIsRejected() throws Exception {
        var command = command("identity");
        var factory = factory(limits(1));
        try (var workspace = factory.open(command, POLICIES)) { workspace.seal(descriptors(), summary(0)); }
        var changed = new JdbcDocumentPreparationWorkspaceFactory(temporary.resolve("workspace"), limits(1), identities(), "changed-policy");
        assertThatThrownBy(() -> changed.open(command, POLICIES)).hasRootCauseMessage("Document preparation pin identity mismatch");
        try (var workspace = factory.open(command, POLICIES)) {
            var descriptor = new ArtifactWritePlan("first", List.of("wrong"), List.of(), ids());
            assertThatThrownBy(() -> workspace.seal(List.of(descriptor), summary(0))).hasMessageContaining("schema mismatch");
        }
        Files.writeString(command.source(), "changed source");
        assertThatThrownBy(() -> factory.open(command, POLICIES)).hasRootCauseMessage("Document preparation pin identity mismatch");
    }

    @ParameterizedTest
    @ValueSource(strings = {"absent", "unpinned", "missing-seal"})
    void reopeningRequiresBothDurableRecoveryMarkers(String state) throws Exception {
        var command = command("reopen-" + state);
        var factory = factory(limits(1));
        if (!state.equals("absent")) {
            try (var workspace = factory.open(command, POLICIES)) {
                var plans = workspace.seal(descriptors(), summary(0));
                if (state.equals("missing-seal")) { workspace.pinForRecovery(command.runId(), plans, summary(0)); }
            }
        }
        if (state.equals("missing-seal")) { Files.delete(pin(command).resolve("seal")); }

        assertThatThrownBy(() -> factory.reopen(command, POLICIES))
                .hasRootCauseMessage("Pinned document recovery workspace is missing");
        assertThat(factory.pressure().leasedWorkspaces()).isZero();
        if (state.equals("missing-seal")) { assertThat(pin(command).resolve("recovery")).exists(); }
    }

    @ParameterizedTest
    @ValueSource(strings = {"missing-identity", "oversize-identity", "truncated-identity", "broken-digest",
            "changed-context", "missing-snapshot", "missing-recovery"})
    void incompleteRecoveryEvidenceIsRejectedWithoutReplacingTheRemainingPin(String defect) throws Exception {
        var command = command("recovery-" + defect);
        var factory = factory(limits(1));
        DocumentPreparationSeal seal;
        try (var workspace = factory.open(command, POLICIES)) {
            var plans = workspace.seal(descriptors(), summary(0));
            seal = workspace.pinForRecovery(command.runId(), plans, summary(0));
        }
        Path directory = pin(command);
        Path identity = directory.resolve("identity");
        String metadata = Files.readString(identity);
        int digestStart = metadata.indexOf("\npolicy\n") + "\npolicy\n".length();
        switch (defect) {
            case "missing-identity" -> Files.delete(identity);
            case "oversize-identity" -> Files.writeString(identity, "x".repeat(131073));
            case "truncated-identity" -> Files.writeString(identity, metadata.substring(0, digestStart));
            case "broken-digest" -> Files.writeString(identity,
                    metadata.substring(0, digestStart) + "z" + metadata.substring(digestStart + 1));
            case "changed-context" -> Files.writeString(identity, metadata + "different");
            case "missing-snapshot" -> Files.delete(directory.resolve("source.html"));
            case "missing-recovery" -> Files.delete(directory.resolve("recovery"));
            default -> throw new AssertionError(defect);
        }

        assertThatThrownBy(() -> factory.reopen(command, POLICIES)).hasMessage("Cannot open private document workspace");
        assertThat(directory.resolve("seal")).exists();
        assertThat(factory.pressure().leasedWorkspaces()).isZero();
        if (defect.equals("missing-recovery")) {
            assertThatThrownBy(() -> factory.discardPlan(new ObservationId(command.runId()), seal))
                    .hasMessageContaining("manifest is missing or invalid");
            assertThat(directory.resolve("seal")).exists();
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void existingSnapshotsUseTheOriginalSuffixWhenRecoveryOwnershipAllowsIt(boolean pinned) throws Exception {
        Path claim = Files.writeString(temporary.resolve("claimed.csv.sealed"), "type,value\nip,192.0.2.1");
        var old = new ExtractionCommand("old-snapshot", claim, false);
        var current = new ExtractionCommand(old.runId(), claim, false, null, null, "original.csv");
        var factory = factory(limits(1));
        try (var workspace = factory.open(old, POLICIES)) {
            var plans = workspace.seal(descriptors(), summary(0));
            if (pinned) { workspace.pinForRecovery(old.runId(), plans, summary(0)); }
        }

        try (var workspace = factory.open(current, POLICIES)) {
            assertThat(workspace.source()).hasFileName(pinned ? "source.sealed" : "source.csv")
                    .hasContent("type,value\nip,192.0.2.1");
            if (!pinned) { assertThat(pin(old).resolve("source.sealed")).doesNotExist(); }
        }
    }

    @Test
    void onlyAnIdenticalManifestCanReuseARecoveryPin() throws Exception {
        var command = command("retry-pin");
        var factory = factory(limits(1));
        var summary = summary(0);
        DocumentPreparationSeal seal;
        try (var workspace = factory.open(command, POLICIES)) {
            var plans = workspace.seal(descriptors(), summary);
            seal = workspace.pinForRecovery(command.runId(), plans, summary);

            assertThat(workspace.pinForRecovery(command.runId(), plans, summary)).isEqualTo(seal);
            assertThatThrownBy(() -> workspace.pinForRecovery(command.runId(), plans, summary(1)))
                    .hasMessageContaining("recovery manifest differs");
        }
        try (var workspace = factory.reopen(command, POLICIES)) {
            assertThat(workspace.restore(command.runId(), seal, descriptors()).summary()).isEqualTo(summary);
        }
    }

    @Test
    void restoresTheDiagnosticCountsAlongsideThePinnedPreparation() throws Exception {
        var command = command("diagnostics-on-recovery");
        var factory = factory(limits(1));
        var expected = new DocumentPreparationSummary(4, 3, new DiagnosticSummary(4, 1, Map.of(
                DiagnosticSeverity.WARN, 3L, DiagnosticSeverity.ERROR, 1L)));
        DocumentPreparationSeal seal;
        try (var workspace = factory.open(command, POLICIES)) {
            seal = workspace.pinForRecovery(command.runId(), workspace.seal(descriptors(), expected), expected);
        }

        try (var workspace = factory(limits(1)).reopen(command, POLICIES)) {
            var restored = workspace.restore(command.runId(), seal, descriptors());
            assertThat(restored.summary()).isEqualTo(expected);
            assertThat(restored.plans()).extracting(ArtifactWritePlan::artifactName).containsExactly("first", "last");
        }
    }

    @Test
    void oversizedRecoveryManifestCannotSupplyAReplayReference() throws Exception {
        var command = command("oversized-manifest");
        var factory = factory(limits(1));
        try (var workspace = factory.open(command, POLICIES)) {
            var summary = summary(0);
            workspace.pinForRecovery(command.runId(), workspace.seal(descriptors(), summary), summary);
        }
        Path manifest = Files.writeString(pin(command).resolve("recovery"), "x".repeat(513));

        try (var workspace = factory.reopen(command, POLICIES)) {
            assertThatThrownBy(() -> workspace.recoverySeal(descriptors()))
                    .hasMessage("Document recovery manifest is missing or invalid");
        }
        assertThat(manifest).hasContent("x".repeat(513));
        assertThat(factory.pressure().leasedWorkspaces()).isZero();
    }

    @Test
    void cleanupWaitsForALiveRecoveryLeaseThenRemovesOnlyThePinnedWorkspace() throws Exception {
        var command = command("discard-after-lease");
        var factory = factory(limits(1));
        DocumentPreparationSeal seal;
        try (var workspace = factory.open(command, POLICIES)) {
            var summary = summary(0);
            seal = workspace.pinForRecovery(command.runId(), workspace.seal(descriptors(), summary), summary);
        }
        var observation = new ObservationId(command.runId());
        Path directory = pin(command);
        Path other = Files.writeString(temporary.resolve("unrelated"), "keep");
        try (var workspace = factory.reopen(command, POLICIES)) {
            assertThat(workspace.recoverySeal(descriptors())).isEqualTo(seal);
            assertThatThrownBy(() -> factory.discardPlan(observation, seal))
                    .hasMessage("Cannot discard document recovery workspace while it is leased or invalid");
            assertThat(directory.resolve("recovery")).exists();
        }

        factory.discardPlan(observation, seal);
        factory.discardPlan(observation, seal);
        assertThat(directory).doesNotExist();
        Path unexpected = Files.writeString(directory, "manual recovery notes");
        assertThatThrownBy(() -> factory.discardPlan(observation, seal))
                .hasMessage("Cannot discard document recovery workspace while it is leased or invalid");
        assertThat(unexpected).hasContent("manual recovery notes");
        assertThat(other).hasContent("keep");
    }

    @ParameterizedTest
    @ValueSource(strings = {"missing-header", "unknown-version", "different-artifacts", "missing-counter"})
    void replayRejectsAnInvalidRecoveryManifestEvenWhenItsHashMatches(String defect) throws Exception {
        var command = command("replay-" + defect);
        var factory = factory(limits(1));
        try (var workspace = factory.open(command, POLICIES)) {
            var summary = summary(0);
            workspace.pinForRecovery(command.runId(), workspace.seal(descriptors(), summary), summary);
        }
        Path manifest = pin(command).resolve("recovery");
        var lines = new java.util.ArrayList<>(Files.readAllLines(manifest));
        switch (defect) {
            case "missing-header" -> lines.subList(1, lines.size()).clear();
            case "unknown-version" -> lines.set(0, "ioc-document-recovery-v99");
            case "different-artifacts" -> lines.set(3, ArtifactIdentityDefinition.sha256("other artifacts"));
            case "missing-counter" -> lines.removeLast();
            default -> throw new AssertionError(defect);
        }
        String contents = String.join("\n", lines) + "\n";
        Files.writeString(manifest, contents);
        try (var workspace = factory.reopen(command, POLICIES)) {
            var reference = workspace.recoverySeal(descriptors());

            assertThatThrownBy(() -> workspace.restore(command.runId(), reference, descriptors()))
                    .hasMessage(defect.equals("missing-counter")
                            ? "Invalid document recovery counts" : "Document recovery artifact catalog mismatch");
        }
        assertThat(manifest).hasContent(contents);
        assertThat(factory.pressure().leasedWorkspaces()).isZero();
    }

    @Test
    void interruptedDiscardFinishesOnRestartBeforeAnotherWorkspaceIsAdmitted() throws Exception {
        var command = command("interrupted-discard");
        var factory = factory(limits(1));
        DocumentPreparationSeal seal;
        try (var workspace = factory.open(command, POLICIES)) {
            var summary = summary(0);
            seal = workspace.pinForRecovery(command.runId(), workspace.seal(descriptors(), summary), summary);
        }
        Path directory = pin(command);
        Path discarded = directory.resolveSibling(".discarded-" + directory.getFileName());
        Files.move(directory, discarded, StandardCopyOption.ATOMIC_MOVE);

        var restarted = factory(limits(1));
        restarted.discardPlan(new ObservationId(command.runId()), seal);
        assertThat(discarded).doesNotExist();
        assertThat(directory).doesNotExist();
        try (var next = restarted.open(command("after-discard"), POLICIES)) {
            assertThat(next.source()).isRegularFile();
            next.discard();
        }
    }

    @Test
    void unsealedFailureDeletesPrivateFilesAndReleasesAdmission() throws Exception {
        var command = command("failed");
        var factory = factory(limits(1));
        try (var workspace = factory.open(command, POLICIES)) {
            workspace.append(candidate("first", "a", "b"), true, false);
            assertThatThrownBy(workspace::beginPromotion).hasMessageContaining("unsealed");
        }
        assertThat(pin(command)).doesNotExist();
        try (var workspace = factory.open(command, POLICIES)) { workspace.discard(); }
    }

    @Test
    void rowAndDiskLimitsFailBeforeCanonicalPromotionAndCleanUp() throws Exception {
        var command = command("limits");
        try (var workspace = factory(limits(1)).open(command, POLICIES)) {
            assertThatThrownBy(() -> workspace.append(candidate("first", "a", "x".repeat(2049)), true, false))
                    .hasRootCauseMessage("Document field exceeds byte limit");
            assertThatThrownBy(() -> workspace.firstOriginal("a".repeat(2049))).hasMessageContaining("field limit");
        }
        var small = new DocumentPreparationLimits(1048576, 64, 4096, 2048, 131072, 131072, 1);
        try (var workspace = factory(small).open(command, POLICIES)) {
            assertThatThrownBy(() -> {
                for (int index = 0; index < 1000; index++) {
                    workspace.append(candidate("first", "value-" + index, "x".repeat(1000)), true, false);
                }
            }).hasMessageContaining("storage failed");
        }
        assertThat(pin(command)).doesNotExist();
    }

    @Test
    void snapshotAndAggregateDiskAdmissionAreBounded() throws Exception {
        var small = new DocumentPreparationLimits(1048576, 64, 4096, 2048, 131072, 131072, 1);
        var command = command("big-source");
        Files.writeString(command.source(), "a".repeat(32769));
        assertThatThrownBy(() -> factory(small).open(command, POLICIES)).hasMessageContaining("SOURCE.PARSER_LIMIT");
        assertThat(pin(command)).doesNotExist();
        var factory = factory(small);
        try (var workspace = factory.open(command("one-live"), POLICIES)) {
            assertThatThrownBy(() -> factory.open(command("second-live"), POLICIES)).hasMessageContaining("SOURCE.PARSER_CAPACITY");
            workspace.discard();
        }
    }

    @Test
    void cursorCloseShortCircuitAndWorkspaceCloseReleaseTheirOwnership() throws Exception {
        var workspace = factory(limits(1)).open(command("cursor"), POLICIES);
        workspace.append(candidate("first", "a", "one"), true, false);
        var rows = workspace.seal(descriptors(), summary(1)).getFirst().rows();
        assertThat(rows.anyMatch(row -> row.template().value("value").equals("a"))).isTrue();
        var cursor = rows.open();
        assertThat(cursor.next()).isTrue();
        assertThatThrownBy(rows::open).hasMessageContaining("one sealed cursor");
        workspace.discard(); workspace.close(); workspace.close();
        assertThatThrownBy(cursor::next).hasMessageContaining("closed");
        assertThatThrownBy(rows::open).hasMessageContaining("closed");
    }

    @Test
    void interruptionPropagatesAndLeavesNoLeasedResources() throws Exception {
        var factory = factory(limits(1));
        try (var workspace = factory.open(command("interrupted"), POLICIES)) {
            workspace.append(candidate("first", "a", "one"), true, false);
            var rows = workspace.seal(descriptors(), summary(1)).getFirst().rows();
            try (var cursor = rows.open()) {
                Thread.currentThread().interrupt();
                try { assertThatThrownBy(cursor::next).hasMessageContaining("interrupted"); }
                finally { Thread.interrupted(); }
            }
            workspace.discard();
        }
        Thread.currentThread().interrupt();
        try { assertThatThrownBy(() -> factory.open(command("interrupted-admission"), POLICIES)).hasMessageContaining("admission interrupted"); }
        finally { Thread.interrupted(); }
    }

    @Test
    void memoryAdmissionIsGlobalAndWaitingInvocationIsCancellable() throws Exception {
        var limits = limits(1);
        limits = new DocumentPreparationLimits(limits.leaseBytes(), 64, 4096, 2048, 10485760, 20971520, 1);
        var factory = factory(limits);
        var entered = new CountDownLatch(1);
        var executor = Executors.newSingleThreadExecutor();
        try (var workspace = factory.open(command("held"), POLICIES)) {
            var future = executor.submit(() -> {
                entered.countDown();
                try (var another = factory.open(new ExtractionCommand("waiting", workspace.source(), true), POLICIES)) {
                    throw new AssertionError("memory lease must not be admitted while held");
                }
            });
            assertThat(entered.await(2, TimeUnit.SECONDS)).isTrue();
            assertThat(future.isDone()).isFalse();
            assertThat(future.cancel(true)).isTrue();
            workspace.discard();
        } finally {
            executor.shutdownNow();
            assertThat(executor.awaitTermination(2, TimeUnit.SECONDS)).isTrue();
        }
        try (var workspace = factory.open(command("after-cancel"), POLICIES)) { workspace.discard(); }
    }

    @Test
    void expiredSealsAreReapedButLivePinsArePreserved() throws Exception {
        var factory = factory(limits(1));
        var old = command("old");
        try (var workspace = factory.open(old, POLICIES)) { workspace.seal(descriptors(), summary(0)); }
        Files.setLastModifiedTime(pin(old).resolve("seal"), FileTime.from(Instant.now().minus(Duration.ofDays(2))));
        try (var live = factory.open(command("live"), POLICIES)) {
            live.seal(descriptors(), summary(0));
            var livePin = pin(new ExtractionCommand("live", live.source(), true));
            Files.setLastModifiedTime(livePin.resolve("seal"), FileTime.from(Instant.now().minus(Duration.ofDays(2))));
            try (var another = factory.open(command("next"), POLICIES)) {
                assertThat(pin(old)).doesNotExist();
                assertThat(livePin).exists();
                another.discard();
            }
            live.discard();
        }
    }

    private ExtractionCommand command(String id) throws Exception {
        Path source = temporary.resolve(id.replace('.', '-') + ".html");
        Files.writeString(source, "<p>fixture</p>");
        return new ExtractionCommand(id, source, false);
    }

    @Test
    void sourceScratchClosesBeforeSealAndCannotBeOpenedTwice() throws Exception {
        var command = command("source-owner");
        try (var workspace = factory(limits(1)).open(command, POLICIES)) {
            var source = workspace.sourceWorkspace();
            assertThatThrownBy(workspace::sourceWorkspace).hasMessageContaining("already open");
            try (var writer = source.writer()) { writer.write("body.test"); }
            assertThat(source.text().toString()).isEqualTo("body.test");
            workspace.seal(descriptors(), summary(0));
            assertThatThrownBy(source::text).hasMessageContaining("closed");
            assertThat(pin(command).resolve("source-text.utf16")).doesNotExist();
            assertThat(pin(command).resolve("source-decisions.db")).doesNotExist();
            workspace.discard();
        }
        assertThat(pin(command)).doesNotExist();
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({"false,false,false", "false,true,false", "true,false,false", "true,true,false", "true,true,true"})
    void failedSourceAndLeaseCleanupStillClosesAndReleasesTheParentOwner(boolean sourceFatal, boolean releaseFatal, boolean shared) throws Exception {
        Path directory = temporary.resolve("owned-parent"); Files.createDirectory(directory);
        Path snapshot = directory.resolve("source.html"); Files.writeString(snapshot, "source");
        var failCleanup = new java.util.concurrent.atomic.AtomicBoolean();
        var releases = new java.util.concurrent.atomic.AtomicInteger();
        Throwable sourceFailure = sourceFatal ? new AssertionError("source close") : new IllegalStateException("source close");
        Throwable releaseFailure = shared ? sourceFailure : releaseFatal ? new AssertionError("lease close") : new IllegalStateException("lease close");
        var workspace = new JdbcDocumentPreparationWorkspace(directory, snapshot, limits(1), identities(), POLICIES,
                () -> {
                    if (failCleanup.get()) {
                        if (sourceFailure instanceof Error fatal) { throw fatal; }
                        throw (RuntimeException) sourceFailure;
                    }
                }, () -> {
                    releases.incrementAndGet();
                    if (releaseFailure instanceof Error fatal) { throw fatal; }
                    throw (RuntimeException) releaseFailure;
                });
        var source = workspace.sourceWorkspace();
        source.writer().write("body.test");
        failCleanup.set(true);
        assertThatThrownBy(workspace::close).satisfies(failure -> {
            Throwable primary = sourceFatal || releaseFatal ? failure : failure.getCause();
            assertThat(primary).hasMessage(sourceFatal ? "source close"
                    : releaseFatal ? "lease close" : "Document source workspace close failed");
            if (shared) { assertThat(primary).isSameAs(sourceFailure); assertThat(primary.getSuppressed()).isEmpty(); }
            else { assertThat(primary.getSuppressed()).singleElement().satisfies(suppressed ->
                    assertThat(suppressed).hasMessageContaining(sourceFatal || !releaseFatal
                            ? "lease close" : "Document source workspace close failed")); }
        });
        workspace.close();
        assertThat(releases).hasValue(1);
        assertThat(directory).doesNotExist();
    }

    @Test
    void failedInitializationAfterOpeningSqliteClosesTheDatabaseOwner() throws Exception {
        Path directory = temporary.resolve("missing-source"); Files.createDirectory(directory);
        Path source = directory.resolve("source.html");
        assertThatThrownBy(() -> new JdbcDocumentPreparationWorkspace(directory, source, limits(1), identities(),
                POLICIES, () -> { }, () -> { })).hasMessageContaining("Cannot initialize");
        // A fresh owner can use the same database after the partial open failed.
        Files.writeString(source, "source");
        try (var workspace = new JdbcDocumentPreparationWorkspace(directory, source, limits(1), identities(),
                POLICIES, () -> { }, () -> { })) { workspace.discard(); }
        assertThat(directory).doesNotExist();
    }

    @Test
    void fatalPolicySnapshotFailureReleasesFactoryAdmissionAndPrivatePin() throws Exception {
        var factory = factory(limits(1));
        var command = command("failed-policy-snapshot");
        var fatal = new AssertionError("policy snapshot failed");
        Map<String, ArtifactWritePolicy> broken = new java.util.AbstractMap<>() {
            public java.util.Set<Entry<String, ArtifactWritePolicy>> entrySet() { throw fatal; }
        };
        assertThatThrownBy(() -> factory.open(command, broken)).isSameAs(fatal);
        assertThat(factory.pressure().leasedWorkspaces()).isZero();
        assertThat(pin(command)).doesNotExist();
        try (var workspace = factory.open(command, POLICIES)) { workspace.discard(); }
        assertThat(factory.pressure().leasedWorkspaces()).isZero();
    }

    @Test
    void expiredPinDiscoverySkipsSymlinksAndNonDirectoriesWithoutTouchingTheirTargets() throws Exception {
        var factory = factory(limits(1));
        try (var workspace = factory.open(command("initialize-root"), POLICIES)) { workspace.discard(); }
        Path root = temporary.resolve("workspace");
        Path outside = temporary.resolve("outside"); Files.createDirectory(outside);
        Path sentinel = outside.resolve("operator-data"); Files.writeString(sentinel, "preserve");
        Path link = root.resolve(ArtifactIdentityDefinition.sha256("linked-pin"));
        Path file = root.resolve(ArtifactIdentityDefinition.sha256("non-directory-pin"));
        Files.createSymbolicLink(link, outside); Files.writeString(file, "preserve");
        assertThatThrownBy(() -> factory.open(command("skip-unowned"), POLICIES))
                .hasRootCauseMessage("Symlink in private document workspace");
        assertThat(Files.isSymbolicLink(link)).isTrue();
        assertThat(Files.readString(sentinel)).isEqualTo("preserve");
        assertThat(Files.readString(file)).isEqualTo("preserve");
        assertThat(factory.pressure().leasedWorkspaces()).isZero();
        Files.delete(link);
        try (var workspace = factory.open(command("safe-retry"), POLICIES)) { workspace.discard(); }
    }
    private Path pin(ExtractionCommand command) { return temporary.resolve("workspace").resolve(ArtifactIdentityDefinition.sha256(command.runId())); }
    private JdbcDocumentPreparationWorkspaceFactory factory(DocumentPreparationLimits limits) {
        return new JdbcDocumentPreparationWorkspaceFactory(temporary.resolve("workspace"), limits, identities(), "policy");
    }
    private ArtifactIdentityResolver identities() {
        return new CanonicalArtifactIdentityResolver(List.of(new ArtifactIdentityDefinition("first", List.of("value"), false, 1),
                new ArtifactIdentityDefinition("last", List.of("value"), false, 1)));
    }
    private DocumentPreparationLimits limits(int batch) { return new DocumentPreparationLimits(2097152, 64, 4096, 2048, 10485760, 104857600, batch); }
    private ArtifactIdSequence ids() { return new ArtifactIdSequence(ArtifactIdStrategy.ASCENDING, 100); }
    private List<ArtifactWritePlan> descriptors() { return List.of(new ArtifactWritePlan("first", HEADER, List.of(), ids()), new ArtifactWritePlan("last", HEADER, List.of(), ids())); }
    private DocumentPreparationSummary summary(int size) { return new DocumentPreparationSummary(size, size, DiagnosticSummary.empty()); }
    private RoutedArtifactCandidate candidate(String artifact, String key, String name) { return new RoutedArtifactCandidate(artifact, row(key, name, "source", 0)); }
    private PreparedArtifactRow row(String key, String name, String source, int ordinal) {
        var values = new LinkedHashMap<String, String>();
        values.put("id", null); values.put("value", key); values.put("name", name); values.put("source", source);
        return new PreparedArtifactRow(ArtifactRow.ordered(values), Optional.of("id"), Map.of("name", new OccurrencePosition(ordinal)));
    }
}
