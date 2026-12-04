package com.iocextractor.adapter.out.transport.smb;

import com.iocextractor.application.sync.DownloadBudget;
import com.iocextractor.application.sync.PublishAtomicallyRequest;
import com.iocextractor.application.sync.RemoteErrorKind;
import com.iocextractor.application.sync.RemoteTransportException;
import com.iocextractor.application.tck.junit.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
class SmbFileTransportIT {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-06-28T00:00:00Z"), ZoneOffset.UTC);

    @TempDir
    Path tempDir;

    @Test
    void boundedListingRejectsTheEntireBatchAndCanRecoverAfterTheDirectoryShrinks() {
        var factory = new FakeFactory();
        factory.precreated.putText("incoming/report.txt", "report");
        factory.precreated.createDirectories("incoming/subdir");
        try (var sessions = new SmbSessionPool(List.of(settings()), factory, CLOCK);
             var transport = new SmbFileTransport(sessions, 1)) {
            assertThatThrownBy(() -> transport.list("primary", "/incoming/"))
                    .isInstanceOfSatisfying(RemoteTransportException.class,
                            failure -> assertThat(failure.kind()).isEqualTo(RemoteErrorKind.RESOURCE_EXHAUSTED));
            assertThat(factory.precreated.closed).isTrue();

            var available = new FakeSmbShareClient();
            available.putText("incoming/report.txt", "report");
            factory.precreated = available;
            assertThat(transport.list("primary", "/incoming/")).singleElement().satisfies(object -> {
                assertThat(object.path()).isEqualTo("incoming/report.txt");
                assertThat(object.size()).isEqualTo(6);
            });
            assertThat(factory.openedClients).hasSize(2);
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void downloadsTheExactFileWithoutChangingTheRemoteCopy(boolean bounded) {
        var factory = new FakeFactory();
        factory.precreated.putText("incoming/report.txt", "report");
        Path destination = tempDir.resolve("download.part");
        try (var transport = transport(factory)) {
            if (bounded) {
                transport.get("primary", "/incoming/report.txt", destination, budget(6));
            } else {
                transport.get("primary", "/incoming/report.txt", destination);
            }

            assertThat(destination).hasContent("report");
            assertThat(factory.precreated.readText("incoming/report.txt")).isEqualTo("report");
        }
    }

    @Test
    void sourceByteLimitSurvivesTheSessionBoundaryWithoutDiscardingTheSession() {
        var factory = new FakeFactory();
        factory.precreated.putText("incoming/report.txt", "report");
        Path destination = tempDir.resolve("download.part");
        try (var transport = transport(factory)) {
            assertThatThrownBy(() -> transport.get("primary", "/incoming/report.txt", destination, budget(5)))
                    .isInstanceOfSatisfying(DownloadBudget.Exceeded.class,
                            failure -> assertThat(failure.limit()).isEqualTo(DownloadBudget.Limit.SOURCE_BYTES));
            assertThat(destination).isEmptyFile();
            assertThat(factory.precreated.closed).isFalse();
            transport.get("primary", "/incoming/report.txt", destination, budget(6));
            assertThat(destination).hasContent("report");
            assertThat(factory.openedClients).hasSize(1);
        }
    }

    private static DownloadBudget budget(long bytes) {
        return new DownloadBudget(new DownloadBudget.Limits(bytes, Duration.ofSeconds(5), Duration.ofSeconds(5)));
    }

    @Test
    void publishAtomicallyExposesMarkerOnlyWithCompleteFinalData() throws IOException {
        Path localSlice = localSlice("manifest-sha-1");
        FakeFactory factory = new FakeFactory();
        SmbFileTransport transport = transport(factory);

        var receipt = transport.publishAtomically(new PublishAtomicallyRequest(
                "primary",
                "export/profile/slice-1",
                localSlice,
                "_SUCCESS"));

        assertThat(receipt.remotePath()).isEqualTo("export/profile/slice-1");
        FakeSmbShareClient client = factory.openedClients.getFirst();
        assertThat(client.fileExists("export/profile/slice-1/_SUCCESS")).isTrue();
        assertThat(client.readText("export/profile/slice-1/_SUCCESS")).isEqualTo("manifest-sha-1");
        assertThat(client.readText("export/profile/slice-1/masks.csv")).isEqualTo("mask,row\n");
        assertThat(client.readText("export/profile/slice-1/hashes.csv")).isEqualTo("hash,row\n");
        assertThat(client.directories).doesNotContain("export/profile/slice-1.tmp-orphan");
        int firstDataUpload = indexOfPrefix(client.operations, "upload:export/profile/slice-1.tmp-");
        int markerUpload = indexOfPrefix(client.operations, "upload-marker:export/profile/slice-1.tmp-");
        int rename = indexOfPrefix(client.operations, "rename:export/profile/slice-1.tmp-");
        assertThat(firstDataUpload).isGreaterThan(indexOf(client.operations, "mkdir:export/profile"));
        assertThat(markerUpload).isGreaterThan(firstDataUpload);
        assertThat(rename).isGreaterThan(markerUpload);
        assertThat(client.statPaths)
                .as("size verification must address the exact paths selected for upload")
                .containsExactlyInAnyOrderElementsOf(client.uploadPaths);
    }

    @Test
    void failureBeforeMarkerLeavesNoCommittedSlice() throws IOException {
        Path localSlice = localSlice("manifest-sha-1");
        FakeFactory factory = new FakeFactory();
        factory.failOnUploadName = "hashes.csv";
        SmbFileTransport transport = transport(factory);

        assertThatThrownBy(() -> transport.publishAtomically(new PublishAtomicallyRequest(
                "primary",
                "export/profile/slice-1",
                localSlice,
                "_SUCCESS")))
                .isInstanceOf(RemoteTransportException.class)
                .hasMessage("SMB publish failed for 'primary' (TRANSIENT)").hasNoCause();

        FakeSmbShareClient client = factory.openedClients.getFirst();
        assertThat(client.directoryExists("export/profile/slice-1")).isFalse();
        assertThat(client.fileExists("export/profile/slice-1/_SUCCESS")).isFalse();
        assertThat(client.directories).noneMatch(path -> path.contains(".tmp"));
    }

    @Test
    void cleanupFailureIsSuppressedOnThePrimaryPublishFailure() throws IOException {
        Path localSlice = localSlice("manifest-sha-1");
        FakeFactory factory = new FakeFactory();
        factory.failOnUploadName = "hashes.csv";
        factory.failDeleteTree = true;
        SmbFileTransport transport = transport(factory);

        assertThatThrownBy(() -> transport.publishAtomically(new PublishAtomicallyRequest(
                "primary",
                "export/profile/slice-1",
                localSlice,
                "_SUCCESS")))
                .isInstanceOf(RemoteTransportException.class)
                .hasMessage("SMB publish failed for 'primary' (TRANSIENT)").hasNoCause()
                .satisfies(failure -> {
                    assertThat(failure.getSuppressed()).singleElement().satisfies(cleanup -> assertThat(cleanup)
                            .hasMessage("SMB publish cleanup failed for 'primary' (TRANSIENT)").hasNoCause());
                });
    }

    @Test
    void matchingRemoteMarkerIsIdempotentSuccessWithoutUpload() throws IOException {
        Path localSlice = localSlice("manifest-sha-1");
        FakeFactory factory = new FakeFactory();
        FakeSmbShareClient initial = factory.precreated;
        initial.createDirectories("export/profile/slice-1");
        initial.putText("export/profile/slice-1/_SUCCESS", "manifest-sha-1");
        SmbFileTransport transport = transport(factory);

        var receipt = transport.publishAtomically(new PublishAtomicallyRequest(
                "primary",
                "export/profile/slice-1",
                localSlice,
                "_SUCCESS"));

        assertThat(receipt.verification()).contains("already committed");
        assertThat(initial.operations).doesNotContain("upload:export/profile/slice-1.tmp");
    }

    @Test
    void mismatchingRemoteMarkerFailsWithoutSuccess() throws IOException {
        Path localSlice = localSlice("manifest-sha-1");
        FakeFactory factory = new FakeFactory();
        factory.precreated.createDirectories("export/profile/slice-1");
        factory.precreated.putText("export/profile/slice-1/_SUCCESS", "other-sha");
        SmbFileTransport transport = transport(factory);

        assertThatThrownBy(() -> transport.publishAtomically(new PublishAtomicallyRequest(
                "primary",
                "export/profile/slice-1",
                localSlice,
                "_SUCCESS")))
                .isInstanceOf(RemoteTransportException.class)
                .extracting("kind")
                .isEqualTo(RemoteErrorKind.TRANSIENT);
    }

    @Test
    void transientFailureClosesClientAndNextCallReconnects() {
        FakeFactory factory = new FakeFactory();
        factory.precreated.failList = true;
        SmbFileTransport transport = transport(factory);

        assertThatThrownBy(() -> transport.list("primary", "remote"))
                .isInstanceOf(RemoteTransportException.class)
                .extracting("kind")
                .isEqualTo(RemoteErrorKind.TRANSIENT);

        assertThat(factory.precreated.closed).isTrue();
        factory.precreated = new FakeSmbShareClient();
        assertThat(transport.list("primary", "remote")).isEmpty();
        assertThat(factory.openedClients).hasSize(2);
    }

    @Test
    void rejectsUnsafeRemotePaths() {
        SmbFileTransport transport = transport(new FakeFactory());

        for (String path : new String[]{null, "", " ", ".", "/", "a/../b", "../slice", "slice/.."}) {
            assertThatThrownBy(() -> transport.stat("primary", path))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("remotePath");
        }
        for (String leaf : new String[]{null, "", " ", ".", "..", "a/b", "a\\b"}) {
            assertThatThrownBy(() -> SmbFileTransport.join("root", leaf))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("path segment");
        }

        assertThat(SmbFileTransport.normalizeRemotePath("//remote\\nested///"))
                .isEqualTo("remote/nested");
        assertThat(SmbFileTransport.join("/remote//nested/", "file.csv"))
                .isEqualTo("remote/nested/file.csv");
    }

    @Test
    void listAndStatExposeOnlyRegularRemoteObjects() {
        FakeFactory factory = new FakeFactory();
        factory.precreated.createDirectories("remote/folder");
        factory.precreated.putText("remote/file.csv", "content");
        SmbFileTransport transport = transport(factory);

        assertThat(transport.list("primary", "remote"))
                .extracting(object -> object.path())
                .containsExactly("remote/file.csv");
        assertThat(transport.stat("primary", "remote/file.csv")).isPresent();
        assertThat(transport.stat("primary", "remote/folder")).isEmpty();
        assertThat(transport.stat("primary", "remote/missing.csv")).isEmpty();
    }

    @Test
    void publishReplacesUncommittedRemoteDirectoryBeforeAtomicRename() throws IOException {
        FakeFactory factory = new FakeFactory();
        factory.precreated.createDirectories("export/profile/slice-1");
        factory.precreated.putText("export/profile/slice-1/stale.csv", "stale");
        SmbFileTransport transport = transport(factory);

        transport.publishAtomically(new PublishAtomicallyRequest(
                "primary", "export/profile/slice-1", localSlice("manifest-sha-1"), "_SUCCESS"));

        assertThat(factory.precreated.files).doesNotContainKey("export/profile/slice-1/stale.csv");
        assertThat(factory.precreated.operations).contains("delete-tree:export/profile/slice-1");
    }

    @Test
    void publishVerifiesEveryUploadedFileAndCommittedMarker() throws IOException {
        assertPublishFailure(client -> client.hideUploadedStat = true, "uploaded file is absent");
        assertPublishFailure(client -> client.corruptUploadedSize = true, "uploaded file size mismatch");
        assertPublishFailure(client -> client.removeMarkerAfterRename = true,
                "remote commit marker is absent after publish");
        assertPublishFailure(client -> client.replaceMarkerAfterRename = true,
                "remote commit marker mismatch after publish");
    }

    private Path localSlice(String marker) throws IOException {
        Path slice = Files.createDirectories(tempDir.resolve("slice"));
        Files.writeString(slice.resolve("masks.csv"), "mask,row\n", StandardCharsets.UTF_8);
        Files.writeString(slice.resolve("hashes.csv"), "hash,row\n", StandardCharsets.UTF_8);
        Files.writeString(slice.resolve("_SUCCESS"), marker, StandardCharsets.UTF_8);
        return slice;
    }

    private void assertPublishFailure(java.util.function.Consumer<FakeSmbShareClient> fault,
                                      String expectedMessage) throws IOException {
        FakeFactory factory = new FakeFactory();
        fault.accept(factory.precreated);
        SmbFileTransport transport = transport(factory);

        assertThatThrownBy(() -> transport.publishAtomically(new PublishAtomicallyRequest(
                "primary", "export/profile/slice-1", localSlice("manifest-sha-1"), "_SUCCESS")))
                .isInstanceOf(RemoteTransportException.class)
                .hasMessageContaining(expectedMessage);
    }

    private static SmbFileTransport transport(FakeFactory factory) {
        return new SmbFileTransport(List.of(settings()), factory, CLOCK);
    }

    private static SmbEndpointSettings settings() {
        return new SmbEndpointSettings("primary", "files.example.test", "export", "", "sync-user",
                "secret".toCharArray(), SmbEncryptionPolicy.DISABLED,
                Duration.ofSeconds(5), Duration.ofSeconds(30), Duration.ofMinutes(5));
    }

    private static int indexOf(List<String> values, String expected) {
        int index = values.indexOf(expected);
        assertThat(index).as("index of %s in %s", expected, values).isNotNegative();
        return index;
    }

    private static int indexOfPrefix(List<String> values, String prefix) {
        for (int index = 0; index < values.size(); index++) {
            if (values.get(index).startsWith(prefix)) {
                return index;
            }
        }
        assertThat(values).as("operations with prefix " + prefix).anyMatch(value -> value.startsWith(prefix));
        return -1;
    }

    private static final class FakeFactory implements SmbShareClientFactory {

        private final List<FakeSmbShareClient> openedClients = new ArrayList<>();
        private FakeSmbShareClient precreated = new FakeSmbShareClient();
        private String failOnUploadName;
        private boolean failDeleteTree;

        @Override
        public SmbShareClient open(SmbEndpointSettings settings) {
            precreated.failOnUploadName = failOnUploadName;
            precreated.failDeleteTree = failDeleteTree;
            openedClients.add(precreated);
            return precreated;
        }
    }

    private static final class FakeSmbShareClient implements SmbShareClient {

        private final Map<String, byte[]> files = new HashMap<>();
        private final Set<String> directories = new HashSet<>();
        private final List<String> operations = new ArrayList<>();
        private final List<String> uploadPaths = new ArrayList<>();
        private final List<String> statPaths = new ArrayList<>();
        private String failOnUploadName;
        private boolean failDeleteTree;
        private boolean failList;
        private boolean hideUploadedStat;
        private boolean corruptUploadedSize;
        private boolean removeMarkerAfterRename;
        private boolean replaceMarkerAfterRename;
        private boolean closed;

        @Override
        public List<SmbRemoteEntry> list(String remotePath) {
            if (failList) {
                throw new RuntimeException("transport connection reset");
            }
            String prefix = remotePath + "/";
            return java.util.stream.Stream.concat(
                            files.entrySet().stream().map(entry -> new SmbRemoteEntry(
                                    entry.getKey(), entry.getValue().length, Instant.EPOCH, false, 0L)),
                            directories.stream().map(path -> new SmbRemoteEntry(
                                    path, 0, Instant.EPOCH, true, 0L)))
                    .filter(entry -> entry.path().startsWith(prefix))
                    .toList();
        }

        @Override
        public Optional<SmbRemoteEntry> stat(String remotePath) {
            statPaths.add(remotePath);
            if (hideUploadedStat && remotePath.contains(".tmp-")) {
                return Optional.empty();
            }
            if (directories.contains(remotePath)) {
                return Optional.of(new SmbRemoteEntry(
                        remotePath, 0, Instant.EPOCH, true, 0L));
            }
            byte[] content = files.get(remotePath);
            if (content == null) {
                return Optional.empty();
            }
            return Optional.of(new SmbRemoteEntry(
                    remotePath, content.length + (corruptUploadedSize ? 1 : 0),
                    Instant.EPOCH, false, 0L));
        }

        @Override
        public void download(String remotePath, Path localDestination) {
            try {
                Files.write(localDestination, files.get(remotePath));
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }

        @Override
        public void download(String remotePath, Path localDestination, DownloadBudget budget) {
            try (var input = new ByteArrayInputStream(files.get(remotePath));
                 var output = Files.newOutputStream(localDestination)) {
                budget.copy(input, output);
            } catch (IOException failure) {
                throw new java.io.UncheckedIOException(failure);
            }
        }

        @Override
        public void delete(String remotePath) {
            files.remove(remotePath);
            directories.remove(remotePath);
        }

        @Override
        public void deleteRegularFile(String remotePath) {
            files.remove(remotePath);
        }

        @Override
        public boolean fileExists(String remotePath) {
            return files.containsKey(remotePath);
        }

        @Override
        public boolean directoryExists(String remotePath) {
            return directories.contains(remotePath);
        }

        @Override
        public String readText(String remotePath) {
            return new String(files.get(remotePath), StandardCharsets.UTF_8);
        }

        @Override
        public void createDirectories(String remotePath) {
            String[] parts = remotePath.split("/");
            StringBuilder current = new StringBuilder();
            for (String part : parts) {
                if (!current.isEmpty()) {
                    current.append('/');
                }
                current.append(part);
                directories.add(current.toString());
                operations.add("mkdir:" + current);
            }
        }

        @Override
        public void createEmptyFile(String remotePath) {
            if (files.putIfAbsent(remotePath, new byte[0]) != null) {
                throw new IllegalStateException("file exists");
            }
        }

        @Override
        public void upload(Path localFile, String remotePath) {
            if (remotePath.endsWith("/" + failOnUploadName)) {
                throw new RuntimeException("simulated upload failure: " + failOnUploadName);
            }
            try {
                uploadPaths.add(remotePath);
                files.put(remotePath, Files.readAllBytes(localFile));
                operations.add(remotePath.endsWith("/_SUCCESS")
                        ? "upload-marker:" + parent(remotePath)
                        : "upload:" + parent(remotePath));
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }

        @Override
        public void rename(String sourcePath, String targetPath) {
            List<String> movedFiles = files.keySet().stream()
                    .filter(path -> path.startsWith(sourcePath + "/"))
                    .toList();
            for (String source : movedFiles) {
                files.put(targetPath + source.substring(sourcePath.length()), files.remove(source));
            }
            List<String> movedDirectories = directories.stream()
                    .filter(path -> path.equals(sourcePath) || path.startsWith(sourcePath + "/"))
                    .toList();
            directories.removeAll(movedDirectories);
            for (String source : movedDirectories) {
                directories.add(targetPath + source.substring(sourcePath.length()));
            }
            if (removeMarkerAfterRename) {
                files.remove(targetPath + "/_SUCCESS");
            } else if (replaceMarkerAfterRename) {
                putText(targetPath + "/_SUCCESS", "different-marker");
            }
            operations.add("rename:" + sourcePath + "->" + targetPath);
        }

        @Override
        public void deleteTree(String remotePath) {
            if (failDeleteTree) {
                throw new IllegalStateException("simulated cleanup failure");
            }
            files.keySet().removeIf(path -> path.equals(remotePath) || path.startsWith(remotePath + "/"));
            directories.removeIf(path -> path.equals(remotePath) || path.startsWith(remotePath + "/"));
            operations.add("delete-tree:" + remotePath);
        }

        @Override
        public void close() {
            closed = true;
        }

        private void putText(String remotePath, String value) {
            files.put(remotePath, value.getBytes(StandardCharsets.UTF_8));
        }

        private static String parent(String remotePath) {
            return remotePath.substring(0, remotePath.lastIndexOf('/'));
        }
    }
}
