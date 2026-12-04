package com.iocextractor.application.sync;

import com.iocextractor.application.port.in.sync.FetchRemoteObjectsCommand;
import com.iocextractor.application.port.in.sync.RemoteFetchCommand;
import com.iocextractor.application.port.out.sync.FileTransport;
import com.iocextractor.application.port.out.sync.LandingCapacity;
import com.iocextractor.application.port.out.sync.RemoteFetchLedger;
import com.iocextractor.platform.diagnostics.sink.CollectingDiagnosticSink;
import com.iocextractor.diagnostics.codes.SyncDiagnosticCodes;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RemoteFetchServiceTest {

    private static final Instant NOW = Instant.parse("2026-06-28T00:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @TempDir
    Path tempDir;

    @Test
    void settlesOversizeIdentityAndDefersTheNextObjectWhenTheParserPauses() {
        var big = object("/share/big.htm", 17);
        var first = object("/share/first.htm", 2);
        var deferred = object("/share/later.htm", 2);
        var transport = new FakeTransport(List.of(big, first, deferred));
        var ledger = new FakeLedger();
        var diagnostics = new SyncDiagnosticReporter(new CollectingDiagnosticSink(), CLOCK);
        var service = new RemoteFetchService(transport, ledger, List.of(source()), tempDir,
                new Retrier(new RetryPolicy(1, Duration.ofMillis(1), 1, Duration.ofMillis(1), false)), CLOCK, diagnostics,
                () -> transport.getCalls == 0, new DownloadBudget.Limits(16, Duration.ofSeconds(4), Duration.ofSeconds(2)),
                (directory, bytes) -> Optional.of(() -> { }));

        assertThat(service.fetch(new RemoteFetchCommand(false)).fetched()).isEqualTo(1);
        assertThat(ledger.find(big.identity("src"))).hasValueSatisfying(value ->
                assertThat(value.status()).isEqualTo(RemoteFetchStatus.SKIPPED));
        assertThat(ledger.find(deferred.identity("src"))).isEmpty();
        assertThat(transport.getCalls).isEqualTo(1);
    }

    @Test
    void dryRunDoesNotReserveLandingSpaceOrSettleAnOversizeObject() {
        var object = object("/share/report.txt", 5);
        var transport = new FakeTransport(List.of(object));
        var ledger = new FakeLedger();
        var service = boundedService(transport, ledger, 4, (directory, bytes) -> {
            throw new AssertionError("Dry run reserved landing space");
        });

        assertThat(service.fetch(new RemoteFetchCommand(true)).skipped()).isEqualTo(1);
        assertThat(ledger.find(object.identity("src"))).isEmpty();
        assertThat(transport.getCalls).isZero();
        assertThat(stagingFiles()).isEmpty();
    }

    @Test
    void resumesADocumentAfterLandingCapacityBecomesAvailable() throws IOException {
        var object = object("/share/report", 2);
        var transport = new FakeTransport(List.of(object));
        var ledger = new FakeLedger();
        var released = new java.util.concurrent.atomic.AtomicBoolean();
        LandingCapacity capacity = (directory, bytes) -> {
            assertThat(directory).isEqualTo(tempDir.resolve(".sync-staging"));
            assertThat(bytes).isEqualTo(4);
            return released.get() ? Optional.of(() -> { }) : Optional.empty();
        };
        var service = boundedService(transport, ledger, 4, capacity);

        assertThat(service.fetch(new RemoteFetchCommand(false)).deferred()).isEqualTo(1);
        assertThat(ledger.find(object.identity("src"))).isEmpty();
        assertThat(transport.getCalls).isZero();
        assertThat(stagingFiles()).isEmpty();

        released.set(true);
        assertThat(service.fetch(new RemoteFetchCommand(false)).fetched()).isEqualTo(1);
        assertThat(Files.readAllBytes(landed(ledger, object))).containsExactly(0, 0);
    }

    @Test
    void recordsALandingCapacityIoFailureBeforeCallingTheTransport() {
        var object = object("/share/report.txt", 2);
        var transport = new FakeTransport(List.of(object));
        var ledger = new FakeLedger();
        var service = boundedService(transport, ledger, 4, (directory, bytes) -> {
            throw new IOException("fixture cannot reserve landing space");
        });

        assertThat(service.fetch(new RemoteFetchCommand(false)).failed()).isEqualTo(1);
        assertThat(ledger.find(object.identity("src"))).hasValueSatisfying(value -> {
            assertThat(value.status()).isEqualTo(RemoteFetchStatus.FAILED);
            assertThat(value.lastError()).isEqualTo("LANDING_CAPACITY_IO");
        });
        assertThat(transport.getCalls).isZero();
        assertThat(inboxFiles()).isEmpty();
        assertThat(stagingFiles()).isEmpty();
    }

    @Test
    void aSettledLandingSurvivesAReservationCloseFailureWithoutDownloadingAgain() {
        var object = object("/share/report.txt", 2);
        var transport = new FakeTransport(List.of(object));
        var ledger = new FakeLedger();
        var service = boundedService(transport, ledger, 4, (directory, bytes) -> Optional.of(() -> {
            throw new IOException("fixture could not release space");
        }));

        var result = service.fetch(new RemoteFetchCommand(false));

        assertThat(result.fetched()).isEqualTo(1);
        assertThat(result.failed()).isZero();
        assertThat(landed(ledger, object)).isRegularFile();
        assertThat(service.fetch(new RemoteFetchCommand(false)).skipped()).isEqualTo(1);
        assertThat(transport.getCalls).isEqualTo(1);
        assertThat(stagingFiles()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
        "1, 1, SKIPPED, SOURCE_BYTES",
        "1, 4, FAILED, Remote source size changed during fetch"
    })
    void onlyLandsBytesThatFitTheBudgetAndMatchTheDetectedIdentity(
            long listedBytes, long allowance, RemoteFetchStatus expected, String reason) {
        var object = object("/share/report.txt", listedBytes);
        var transport = new FakeTransport(List.of(object));
        var ledger = new FakeLedger();
        var service = boundedService(transport, ledger, allowance, (directory, bytes) -> Optional.of(() -> { }));

        var result = service.fetch(new RemoteFetchCommand(false));

        assertThat(result.fetched()).isZero();
        assertThat(ledger.find(object.identity("src"))).hasValueSatisfying(value -> {
            assertThat(value.status()).isEqualTo(expected);
            assertThat(value.lastError()).isEqualTo(reason);
        });
        assertThat(transport.getCalls).isEqualTo(1);
        assertThat(inboxFiles()).isEmpty();
        assertThat(stagingFiles()).isEmpty();
    }

    @Test
    void transferRetryUsesTheSameBudgetAndLeavesTheIdentityRetryableOnExhaustion() {
        var object = object("/share/report.txt", 2);
        var transport = new FakeTransport(List.of(object));
        transport.failFirstBoundedGetAfterWriting = true;
        var ledger = new FakeLedger();
        Duration deadline = Duration.ofSeconds(5);
        var service = new RemoteFetchService(transport, ledger, List.of(source()), tempDir,
                new Retrier(new RetryPolicy(2, Duration.ofMillis(1), 1, Duration.ofMillis(1), false), delay -> { }),
                CLOCK, reporter(), () -> true, new DownloadBudget.Limits(3, deadline, deadline),
                (directory, bytes) -> Optional.of(() -> { }));

        assertThat(service.fetch(new RemoteFetchCommand(false)).failed()).isEqualTo(1);
        assertThat(transport.getCalls).isEqualTo(2);
        assertThat(ledger.find(object.identity("src"))).hasValueSatisfying(record -> {
            assertThat(record.status()).isEqualTo(RemoteFetchStatus.FAILED);
            assertThat(record.lastError()).isEqualTo("RETRY_BYTES");
        });
        assertThat(inboxFiles()).isEmpty();
        assertThat(stagingFiles()).isEmpty();

        assertThat(service.fetch(new RemoteFetchCommand(false)).fetched()).isEqualTo(1);
        assertThat(landed(ledger, object)).isRegularFile();
    }

    @Test
    void accountsForActualTransferredBytesAndOneNoProgressBudget() throws Exception {
        var limits = new DownloadBudget.Limits(5, Duration.ofSeconds(2), Duration.ofMillis(150));
        var bytes = new java.io.ByteArrayOutputStream();
        var size = new DownloadBudget(limits);
        assertThatThrownBy(() -> size.copy(new java.io.ByteArrayInputStream(new byte[6]), bytes))
                .isInstanceOf(DownloadBudget.Exceeded.class).hasMessage("SOURCE_BYTES");
        assertThat(bytes.size()).isZero();
        var stalled = new DownloadBudget(limits);
        assertThatThrownBy(() -> stalled.run(() -> {
            try { Thread.sleep(1000); }
            catch (InterruptedException deadline) { Thread.currentThread().interrupt(); }
        })).isInstanceOf(DownloadBudget.Exceeded.class).hasMessage("NO_PROGRESS");
        assertThat(Thread.currentThread().isInterrupted()).isFalse();
    }

    @Test
    void chargesEarlierBytesAgainAfterRestartingTheTransfer() throws Exception {
        var budget = new DownloadBudget(new DownloadBudget.Limits(8, Duration.ofSeconds(10), Duration.ofSeconds(5)));
        var output = new java.io.ByteArrayOutputStream();
        budget.copy(new java.io.ByteArrayInputStream(new byte[5]), output);
        assertThatThrownBy(() -> budget.copy(new java.io.ByteArrayInputStream(new byte[4]), output))
                .isInstanceOfSatisfying(DownloadBudget.Exceeded.class, exceeded ->
                        assertThat(exceeded.limit()).isEqualTo(DownloadBudget.Limit.RETRY_BYTES));
        assertThat(output.size()).isEqualTo(5);
    }

    @Test
    void enforcesTheWholeDownloadDeadlineEvenWhenTheConnectionHasNotStalled() {
        var budget = new DownloadBudget(new DownloadBudget.Limits(8, Duration.ofMillis(150), Duration.ofSeconds(2)));
        assertThatThrownBy(() -> budget.run(() -> {
            try { Thread.sleep(1000); }
            catch (InterruptedException deadline) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("transport interrupted");
            }
        })).isInstanceOfSatisfying(DownloadBudget.Exceeded.class, exceeded ->
                assertThat(exceeded.limit()).isEqualTo(DownloadBudget.Limit.ELAPSED));
        assertThat(Thread.currentThread().isInterrupted()).isFalse();
    }

    @Test
    void duplicateRemoteIdentityIsSkippedWithoutTransportGet() {
        RemoteObject object = object("/share/a.htm", 10);
        FakeTransport transport = new FakeTransport(List.of(object));
        FakeLedger ledger = new FakeLedger();
        ledger.markFetched(object.identity("src"), tempDir.resolve("a.htm").toString(), NOW);

        var result = service(transport, ledger).fetch(new RemoteFetchCommand(false));

        assertThat(result.skipped()).isEqualTo(1);
        assertThat(result.fetched()).isZero();
        assertThat(transport.getCalls).isZero();
    }

    @Test
    void failedDownloadLeavesNoFinalInboxFileAndNoFetchedMark() {
        RemoteObject object = object("/share/a.htm", 10);
        FakeTransport transport = new FakeTransport(List.of(object));
        transport.failGet = true;
        FakeLedger ledger = new FakeLedger();

        var result = service(transport, ledger).fetch(new RemoteFetchCommand(false));

        assertThat(result.failed()).isEqualTo(1);
        assertThat(inboxFiles()).isEmpty();
        assertThat(stagingFiles()).isEmpty();
        assertThat(ledger.find(object.identity("src")))
                .hasValueSatisfying(record -> assertThat(record.status()).isEqualTo(RemoteFetchStatus.FAILED));
    }

    @Test
    void emitsFinalTransportDiagnosticOnlyAfterFailedLedgerTransition() {
        RemoteObject object = object("/share/a.htm", 10);
        FakeTransport transport = new FakeTransport(List.of(object));
        transport.failGet = true;
        FakeLedger ledger = new FakeLedger();
        var sink = new CollectingDiagnosticSink();
        var service = service(transport, ledger, source(), sink);

        var result = service.fetch(new RemoteFetchCommand(false));

        assertThat(result.failed()).isOne();
        assertThat(ledger.find(object.identity("src")))
                .hasValueSatisfying(record -> assertThat(record.status()).isEqualTo(RemoteFetchStatus.FAILED));
        assertThat(sink.diagnostics()).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo(SyncDiagnosticCodes.TRANSPORT_TRANSIENT);
            assertThat(diagnostic.context()).containsEntry("operation", "fetch")
                    .containsEntry("path", "/share/a.htm");
        });
    }

    @Test
    void listingRetriesBeforeEmittingOneFinalDiagnostic() {
        FakeTransport transport = new FakeTransport(List.of());
        transport.listFailure = new RemoteTransportException(RemoteErrorKind.TRANSIENT, "listing failed");
        var sink = new CollectingDiagnosticSink();
        var service = new RemoteFetchService(
                transport, new FakeLedger(), List.of(source()), tempDir,
                new Retrier(new RetryPolicy(
                        2, Duration.ofMillis(1), 1.0d, Duration.ofMillis(1), false), ignored -> { }),
                CLOCK, new SyncDiagnosticReporter(sink, CLOCK));

        assertThatThrownBy(() -> service.fetch(new RemoteFetchCommand(false)))
                .isSameAs(transport.listFailure);

        assertThat(transport.listCalls).hasSize(2);
        assertThat(sink.diagnostics()).singleElement()
                .satisfies(diagnostic -> assertThat(diagnostic.code())
                        .isEqualTo(SyncDiagnosticCodes.TRANSPORT_TRANSIENT));
    }

    @Test
    void failureAfterTempWriteBeforeMoveIsRetrySafe() {
        RemoteObject object = object("/share/a.htm", 10);
        FakeTransport transport = new FakeTransport(List.of(object));
        transport.writeThenFail = true;
        FakeLedger ledger = new FakeLedger();

        var result = service(transport, ledger).fetch(new RemoteFetchCommand(false));

        assertThat(result.failed()).isEqualTo(1);
        assertThat(inboxFiles()).isEmpty();
        assertThat(stagingFiles()).isEmpty();
        transport.writeThenFail = false;

        var retry = service(transport, ledger).fetch(new RemoteFetchCommand(false));

        assertThat(retry.fetched()).isEqualTo(1);
        assertThat(landed(ledger, object)).hasContent("content:/share/a.htm");
    }

    @Test
    void aBareLocalNameDoesNotAffectScopedLanding() throws Exception {
        Files.writeString(tempDir.resolve("a.htm"), "existing", StandardCharsets.UTF_8);
        RemoteObject object = object("/share/a.htm", 10);
        FakeTransport transport = new FakeTransport(List.of(object));
        FakeLedger ledger = new FakeLedger();

        var result = service(transport, ledger).fetch(new RemoteFetchCommand(false));

        assertThat(result.fetched()).isEqualTo(1);
        assertThat(tempDir.resolve("a.htm")).hasContent("existing");
        assertThat(landed(ledger, object)).hasFileName("a__cf82527cd57daf35adde95812ee548d2.htm")
                .hasContent("content:/share/a.htm");
    }

    @Test
    void failsWithoutDownloadingWhenTheScopedDestinationAlreadyExists() throws Exception {
        Path existing = tempDir.resolve("a__cf82527cd57daf35adde95812ee548d2.htm");
        Files.writeString(existing, "existing bytes");
        RemoteObject object = object("/share/a.htm", 10);
        FakeTransport transport = new FakeTransport(List.of(object));
        FakeLedger ledger = new FakeLedger();

        var result = service(transport, ledger).fetch(new RemoteFetchCommand(false));

        assertThat(result.failed()).isOne();
        assertThat(transport.getCalls).isZero();
        assertThat(existing).hasContent("existing bytes");
        assertThat(ledger.find(object.identity("src"))).hasValueSatisfying(record ->
                assertThat(record.status()).isEqualTo(RemoteFetchStatus.FAILED));
    }

    @Test
    void maximumLengthUtf8RemoteNameKeepsTheConfiguredExtension() {
        RemoteObject object = object("/share/" + "я".repeat(125) + ".HTML", 10);
        FakeLedger ledger = new FakeLedger();

        var result = service(new FakeTransport(List.of(object)), ledger).fetch(new RemoteFetchCommand(false));

        assertThat(result.fetched()).isOne();
        assertThat(landed(ledger, object).getFileName().toString()).matches("[a-f0-9]{32}\\.HTML");
    }

    @Test
    void includeExcludeFiltersAndSourceStaysReadOnly() throws Exception {
        RemoteObject accepted = object("/share/a.htm", 10);
        RemoteObject excluded = object("/share/b.tmp", 10);
        RemoteObject notIncluded = object("/share/c.pdf", 10);
        FakeTransport transport = new FakeTransport(List.of(accepted, excluded, notIncluded));
        FakeLedger ledger = new FakeLedger();
        RemoteFetchSource source = new RemoteFetchSource(
                "src", "endpoint", "/share", List.of("*.htm", "*.html"), List.of("*.tmp"));

        var result = service(transport, ledger, source).fetch(new RemoteFetchCommand(false));

        assertThat(result.fetched()).isEqualTo(1);
        assertThat(result.skipped()).isEqualTo(2);
        assertThat(landed(ledger, accepted)).hasContent("content:/share/a.htm");
        assertThat(inboxFiles()).hasSize(1);
        assertThat(tempDir.resolve("b.tmp")).doesNotExist();
        assertThat(tempDir.resolve("c.pdf")).doesNotExist();
        assertThat(transport.deleteCalls).isZero();
    }

    @Test
    void sourceFilterScansOnlySelectedSource() {
        RemoteObject object = object("/share/a.htm", 10);
        FakeTransport transport = new FakeTransport(List.of(object));
        FakeLedger ledger = new FakeLedger();
        List<RemoteFetchSource> sources = List.of(
                new RemoteFetchSource("one", "endpoint-one", "/one", List.of("*"), List.of()),
                new RemoteFetchSource("two", "endpoint-two", "/two", List.of("*"), List.of()));
        var service = new RemoteFetchService(
                transport, ledger, sources, tempDir,
                new Retrier(new RetryPolicy(1, Duration.ofMillis(1), 1.0d,
                        Duration.ofMillis(1), false), ignored -> { }), CLOCK,
                reporter());

        var result = service.fetch(new RemoteFetchCommand(Optional.of("two"), false));

        assertThat(result.fetched()).isOne();
        assertThat(transport.listCalls).containsExactly("endpoint-two:/two");
    }

    @Test
    void endpointFilterScansOnlySourcesOwnedBySelectedEndpoint() {
        RemoteObject object = object("/share/a.htm", 10);
        FakeTransport transport = new FakeTransport(List.of(object));
        FakeLedger ledger = new FakeLedger();
        List<RemoteFetchSource> sources = List.of(
                new RemoteFetchSource("one", "endpoint-one", "/one", List.of("*"), List.of()),
                new RemoteFetchSource("two", "endpoint-two", "/two", List.of("*"), List.of()));
        var service = new RemoteFetchService(
                transport, ledger, sources, tempDir,
                new Retrier(new RetryPolicy(1, Duration.ofMillis(1), 1.0d,
                        Duration.ofMillis(1), false), ignored -> { }), CLOCK,
                reporter());

        var result = service.fetch(new RemoteFetchCommand(
                Optional.empty(), Optional.of("endpoint-one"), false));

        assertThat(result.fetched()).isOne();
        assertThat(transport.listCalls).containsExactly("endpoint-one:/one");
    }

    @Test
    void detectedObjectFetchDoesNotListRemoteSourceAgain() throws Exception {
        RemoteObject object = object("/share/a.htm", 10);
        FakeTransport transport = new FakeTransport(List.of());
        FakeLedger ledger = new FakeLedger();

        var result = service(transport, ledger).fetch(new FetchRemoteObjectsCommand(
                "src", "endpoint", "/share", List.of(object), false));

        assertThat(result.fetched()).isOne();
        assertThat(transport.listCalls).isEmpty();
        assertThat(transport.getCalls).isOne();
        assertThat(landed(ledger, object)).hasContent("content:/share/a.htm");
        assertThat(ledger.find(object.identity("src")))
                .hasValueSatisfying(record -> assertThat(record.status()).isEqualTo(RemoteFetchStatus.FETCHED));
    }

    @Test
    void unexpectedProgrammingFailureIsNotConvertedToFetchLedgerFailure() {
        RemoteObject object = object("/share/a.htm", 10);
        FakeTransport transport = new FakeTransport(List.of(object));
        transport.unexpectedGetFailure = new IllegalArgumentException("adapter contract violation");
        FakeLedger ledger = new FakeLedger();

        assertThatThrownBy(() -> service(transport, ledger).fetch(new RemoteFetchCommand(false)))
                .isSameAs(transport.unexpectedGetFailure);
        assertThat(ledger.find(object.identity("src"))).isEmpty();
        assertThat(inboxFiles()).isEmpty();
        assertThat(stagingFiles()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {".", "..", "/share/", "/share/.", "/share/..", "/share\\"})
    void rejects_remote_objects_without_a_safe_leaf_before_download(String remotePath) {
        RemoteObject object = object(remotePath, 10);
        FakeTransport transport = new FakeTransport(List.of());
        FakeLedger ledger = new FakeLedger();
        var service = service(transport, ledger);

        assertThatThrownBy(() -> service.fetch(new FetchRemoteObjectsCommand(
                "src", "endpoint", "/share", List.of(object), false)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("remote path must end with one safe file name");
        assertThat(transport.getCalls).isZero();
        assertThat(ledger.find(object.identity("src"))).isEmpty();
        assertThat(stagingFiles()).isEmpty();
    }

    private RemoteFetchService service(FakeTransport transport, FakeLedger ledger) {
        return service(transport, ledger, source());
    }

    private RemoteFetchService boundedService(FakeTransport transport, FakeLedger ledger,
            long sourceBytes, LandingCapacity capacity) {
        return new RemoteFetchService(transport, ledger, List.of(source()), tempDir,
                new Retrier(new RetryPolicy(1, Duration.ofMillis(1), 1, Duration.ofMillis(1), false)),
                CLOCK, reporter(), () -> true,
                new DownloadBudget.Limits(sourceBytes, Duration.ofSeconds(5), Duration.ofSeconds(5)), capacity);
    }

    private RemoteFetchSource source() {
        return new RemoteFetchSource(
                "src", "endpoint", "/share", List.of("*"), List.of("*.part", ".*"));
    }

    private RemoteFetchService service(FakeTransport transport, FakeLedger ledger, RemoteFetchSource source) {
        return service(transport, ledger, source, new CollectingDiagnosticSink());
    }

    private RemoteFetchService service(FakeTransport transport,
                                       FakeLedger ledger,
                                       RemoteFetchSource source,
                                       CollectingDiagnosticSink sink) {
        return new RemoteFetchService(
                transport,
                ledger,
                List.of(source),
                tempDir,
                new Retrier(new RetryPolicy(1, Duration.ofMillis(1), 1.0d,
                        Duration.ofMillis(1), false), ignored -> { }),
                CLOCK,
                new SyncDiagnosticReporter(sink, CLOCK));
    }

    private SyncDiagnosticReporter reporter() {
        return new SyncDiagnosticReporter(new CollectingDiagnosticSink(), CLOCK);
    }

    private RemoteObject object(String path, long size) {
        return new RemoteObject(path, size, NOW);
    }

    private Path landed(FakeLedger ledger, RemoteObject object) {
        return Path.of(ledger.find(object.identity("src")).orElseThrow().localPath());
    }

    private List<Path> inboxFiles() {
        try (var children = Files.list(tempDir)) {
            return children.filter(Files::isRegularFile).toList();
        } catch (java.io.IOException failure) {
            throw new java.io.UncheckedIOException(failure);
        }
    }

    private List<Path> stagingFiles() {
        Path staging = tempDir.resolve(".sync-staging");
        if (!Files.exists(staging)) {
            return List.of();
        }
        try {
            return Files.list(staging).toList();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static final class FakeTransport implements FileTransport {
        private final List<RemoteObject> objects;
        private int getCalls;
        private int deleteCalls;
        private final List<String> listCalls = new java.util.ArrayList<>();
        private boolean failGet;
        private boolean writeThenFail;
        private boolean failFirstBoundedGetAfterWriting;
        private RuntimeException unexpectedGetFailure;
        private RemoteTransportException listFailure;

        private FakeTransport(List<RemoteObject> objects) {
            this.objects = List.copyOf(objects);
        }

        @Override
        public List<RemoteObject> list(String endpoint, String remotePath) {
            listCalls.add(endpoint + ":" + remotePath);
            if (listFailure != null) {
                throw listFailure;
            }
            return objects;
        }

        @Override
        public Optional<RemoteObject> stat(String endpoint, String remotePath) {
            return Optional.empty();
        }

        @Override
        public void get(String endpoint, String remotePath, Path localDestination) {
            getCalls++;
            if (unexpectedGetFailure != null) {
                throw unexpectedGetFailure;
            }
            if (failGet) {
                throw new RemoteTransportException(RemoteErrorKind.TRANSIENT, "download failed");
            }
            try {
                Files.writeString(localDestination, "content:" + remotePath, StandardCharsets.UTF_8);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
            if (writeThenFail) {
                throw new RemoteTransportException(RemoteErrorKind.TRANSIENT, "failed after write");
            }
        }

        @Override
        public void get(String endpoint, String remotePath, Path localDestination, DownloadBudget budget) {
            getCalls++;
            try (var output = Files.newOutputStream(localDestination)) {
                budget.copy(new java.io.ByteArrayInputStream(new byte[2]), output);
            } catch (java.io.IOException failure) {
                throw new java.io.UncheckedIOException(failure);
            }
            if (getCalls == 1 && failFirstBoundedGetAfterWriting) {
                throw new RemoteTransportException(RemoteErrorKind.TRANSIENT, "fixture interrupted the first download");
            }
        }

        @Override
        public void delete(String endpoint, String remotePath) {
            deleteCalls++;
        }

        @Override
        public PublishReceipt publishAtomically(PublishAtomicallyRequest request) {
            throw new UnsupportedOperationException("publish is not used by fetch service");
        }
    }

    private static final class FakeLedger implements RemoteFetchLedger {
        private final Map<RemoteObjectIdentity, RemoteFetchRecord> records = new LinkedHashMap<>();

        @Override
        public Optional<RemoteFetchRecord> find(RemoteObjectIdentity identity) {
            return Optional.ofNullable(records.get(identity));
        }

        @Override
        public RemoteFetchRecord markFetched(RemoteObjectIdentity identity, String localPath, Instant fetchedAt) {
            RemoteFetchRecord record = new RemoteFetchRecord(
                    identity, RemoteFetchStatus.FETCHED, localPath, 0, null, fetchedAt, fetchedAt);
            records.put(identity, record);
            return record;
        }

        @Override
        public RemoteFetchRecord markSkipped(RemoteObjectIdentity identity, String reason, Instant skippedAt) {
            RemoteFetchRecord record = new RemoteFetchRecord(
                    identity, RemoteFetchStatus.SKIPPED, null, 0, reason, null, skippedAt);
            records.put(identity, record);
            return record;
        }

        @Override
        public RemoteFetchRecord markFailed(RemoteObjectIdentity identity, String reason, Instant failedAt) {
            RemoteFetchRecord previous = records.get(identity);
            RemoteFetchRecord record = new RemoteFetchRecord(
                    identity,
                    RemoteFetchStatus.FAILED,
                    null,
                    previous == null ? 1 : previous.attempts() + 1,
                    reason,
                    null,
                    failedAt);
            records.put(identity, record);
            return record;
        }
    }
}
