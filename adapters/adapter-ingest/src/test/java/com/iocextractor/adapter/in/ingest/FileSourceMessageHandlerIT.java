package com.iocextractor.adapter.in.ingest;

import com.iocextractor.application.artifact.lifecycle.ObservationId;
import com.iocextractor.application.ingest.IngestionStatus;
import com.iocextractor.application.ingest.admission.DocumentAdmissionService;
import com.iocextractor.application.ingest.admission.DocumentAdmission;
import com.iocextractor.application.ingest.admission.DocumentAdmissionOperations;
import com.iocextractor.application.ingest.admission.DocumentExecutionState;
import com.iocextractor.application.ingest.admission.DocumentRejection;
import com.iocextractor.application.ingest.admission.DocumentTerminalOutcome;
import com.iocextractor.application.observation.ObservationOrder;
import com.iocextractor.application.observation.ObservationOrigin;
import com.iocextractor.application.observation.RegisteredObservation;
import com.iocextractor.application.port.in.ingest.IngestSourceCommand;
import com.iocextractor.application.port.in.ingest.IngestSourceResult;
import com.iocextractor.application.port.in.ingest.PreparedIngestion;
import com.iocextractor.application.port.in.ingest.PrepareIngestionUseCase;
import com.iocextractor.application.port.out.observation.ObservationRegistrationStore;
import com.iocextractor.application.tck.junit.IntegrationTest;
import com.iocextractor.platform.diagnostics.sink.CollectingDiagnosticSink;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Real private files and durable journal, with controlled preparation/promotion. */
@IntegrationTest
@Timeout(20)
class FileSourceMessageHandlerIT {
    @TempDir Path directory;

    @Test
    void terminalObservationPreservesCompletionAndDuplicateFields() {
        var logger = (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger(DocumentCompletionObserver.class);
        var previousLevel = logger.getLevel();
        boolean previousAdditive = logger.isAdditive();
        var appender = new ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent>();
        appender.start();
        logger.addAppender(appender);
        logger.setLevel(ch.qos.logback.classic.Level.TRACE);
        logger.setAdditive(false);
        var key = new com.iocextractor.application.ingest.SourceKey("digest");
        try {
            for (var status : com.iocextractor.application.pipeline.CompletionStatus.values()) {
                var extraction = new com.iocextractor.application.port.in.ExtractionResult("run-17", 1, 1,
                        Map.of("masks", 1), status, List.of(), com.iocextractor.platform.diagnostics.result.DiagnosticSummary.empty());
                DocumentCompletionObserver.completed(new IngestSourceResult(key, IngestionStatus.SOURCE_ARCHIVED,
                        false, extraction), directory.resolve("source.html"), key);
                var event = appender.list.getLast();
                Map<String, Object> fields = new java.util.HashMap<>();
                event.getKeyValuePairs().forEach(pair -> fields.put(pair.key, pair.value));
                assertThat(fields).containsEntry("ioc.run.id", "run-17")
                        .containsEntry(com.iocextractor.observability.LogField.IOC_COMPLETION_STATUS.key(), status.toString())
                        .containsEntry(com.iocextractor.observability.LogField.EVENT_OUTCOME.key(),
                                status == com.iocextractor.application.pipeline.CompletionStatus.COMPLETED_WITH_ERRORS
                                        ? "failure" : "success");
            }
            DocumentCompletionObserver.completed(new IngestSourceResult(key, IngestionStatus.SOURCE_ARCHIVED,
                    true, null), directory.resolve("duplicate.html"), key);
            Map<String, Object> fields = new java.util.HashMap<>();
            appender.list.getLast().getKeyValuePairs().forEach(pair -> fields.put(pair.key, pair.value));
            assertThat(fields).containsEntry(com.iocextractor.observability.LogField.IOC_INGEST_DISPOSITION.key(), "duplicate")
                    .doesNotContainKeys(com.iocextractor.observability.LogField.IOC_RUN_ID.key(),
                            com.iocextractor.observability.LogField.IOC_COMPLETION_STATUS.key());
        } finally {
            logger.detachAppender(appender);
            appender.stop();
            logger.setLevel(previousLevel);
            logger.setAdditive(previousAdditive);
        }
    }

    @Test
    void newerPreparationCannotOvertakeCanonicalPromotionAndFloodedHintsCoalesce() throws Exception {
        var release = new CountDownLatch(1);
        var newerReady = new CountDownLatch(1);
        var done = new CountDownLatch(2);
        var order = java.util.Collections.synchronizedList(new ArrayList<String>());
        var ranks = java.util.Collections.synchronizedList(new ArrayList<Long>());
        Fixture fixture = new Fixture(4, 100);
        Path first = fixture.file("first.html", "old");
        Path second = fixture.file("second.html", "new");
        try (var dispatcher = fixture.dispatcher(command -> {
            if (command.source().equals(first)) { await(release); }
            else { newerReady.countDown(); }
            return fixture.prepared(command, () -> {
                order.add(command.source().getFileName().toString());
                ranks.add(command.registration().admissionOrder().value());
                done.countDown();
            });
        })) {
            dispatcher.start();
            dispatcher.handle(first.toFile());
            dispatcher.handle(second.toFile());
            for (int i = 0; i < 1000; i++) { dispatcher.nudge(); }
            assertThat(newerReady.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(order).isEmpty();
            assertThat(dispatcher.snapshot().pending()).isEqualTo(2);
            assertThat(dispatcher.snapshot().preparing() + dispatcher.snapshot().ready()).isLessThanOrEqualTo(4);
            release.countDown();
            assertThat(done.await(5, TimeUnit.SECONDS)).isTrue();
        } finally { release.countDown(); }
        assertThat(order).containsExactly("first.html", "second.html");
        assertThat(ranks).containsExactly(1L, 2L);
        assertThat(fixture.handler.pending(10)).isEmpty();
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({"false,none", "true,none", "false,shared", "true,shared",
            "false,secondary", "true,secondary", "true,active-runtime", "true,active-shared", "true,active-fatal"})
    void fatalWorkerStopsDispatchReleasesPreparationsAndRestartRecoversOrderedAdmissions(
            boolean duringPromotion, String cleanup) throws Exception {
        Fixture fixture = new Fixture(4, 100);
        Path older = fixture.file("fatal.html", "old");
        Path newer = fixture.file("following.html", "new");
        var releaseFatal = new CountDownLatch(1);
        var leasesClosed = new CountDownLatch(duringPromotion ? 2 : 1);
        var fatal = new AssertionError("synthetic fatal worker");
        try (var dispatcher = fixture.dispatcher(command -> {
            if (command.source().equals(older)) {
                await(releaseFatal);
                if (!duringPromotion) { throw fatal; }
            }
            return new PreparedIngestion() {
                public IngestSourceResult promote() { throw fatal; }
                public void close() {
                    leasesClosed.countDown();
                    if (command.source().equals(newer)) {
                        if (cleanup.equals("shared")) { throw fatal; }
                        if (cleanup.equals("secondary")) { throw new IllegalStateException("secondary cleanup"); }
                    } else {
                        if (cleanup.equals("active-runtime")) { throw new IllegalStateException("secondary cleanup"); }
                        if (cleanup.equals("active-shared")) { throw fatal; }
                        if (cleanup.equals("active-fatal")) { throw new AssertionError("secondary cleanup"); }
                    }
                }
            };
        })) {
            dispatcher.start(); dispatcher.handle(older.toFile()); dispatcher.handle(newer.toFile());
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (dispatcher.snapshot().ready() == 0 && System.nanoTime() < deadline) {
                new CountDownLatch(1).await(10, TimeUnit.MILLISECONDS);
            }
            assertThat(dispatcher.snapshot().ready()).isEqualTo(1);
            releaseFatal.countDown();
            assertThat(leasesClosed.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(dispatcher.snapshot()).satisfies(state -> {
                assertThat(state.running()).isFalse();
                assertThat(state.lastFailure()).isEqualTo("AssertionError");
                assertThat(state.pending()).isEqualTo(2);
                assertThat(state.preparing() + state.ready() + state.promoting()).isZero();
            });
            assertThatThrownBy(dispatcher::start).hasMessageContaining("requires restart");
        } finally { releaseFatal.countDown(); }
        if (cleanup.equals("secondary") || cleanup.equals("active-runtime") || cleanup.equals("active-fatal")) {
            assertThat(fatal.getSuppressed()).singleElement()
                    .satisfies(secondary -> assertThat(secondary).hasMessage("secondary cleanup"));
        } else { assertThat(fatal.getSuppressed()).isEmpty(); }
        var order = java.util.Collections.synchronizedList(new ArrayList<String>());
        var done = new CountDownLatch(2);
        try (var restarted = fixture.dispatcher(command -> fixture.prepared(command, () -> {
            order.add(command.source().getFileName().toString()); done.countDown();
        }))) {
            restarted.start(); assertThat(done.await(5, TimeUnit.SECONDS)).isTrue();
        }
        assertThat(order).containsExactly("fatal.html", "following.html");
        assertThat(fixture.handler.pending(10)).isEmpty();
        assertThat(fixture.registrations.next).hasValue(2);
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(booleans = {false, true})
    void completedPromotionSurvivesCleanupFailureWithoutReapplyingTheDocument(boolean fatalCleanup) throws Exception {
        Fixture fixture = new Fixture(4, 100);
        Path completed = fixture.file("completed.html", "old");
        Path following = fixture.file("following.html", "new");
        var releasePromotion = new CountDownLatch(1);
        var newerReady = new CountDownLatch(1);
        var activeClosed = new CountDownLatch(1);
        var promoted = java.util.Collections.synchronizedList(new ArrayList<String>());
        try (var dispatcher = fixture.dispatcher(command -> {
            if (command.source().equals(following)) { newerReady.countDown(); }
            var prepared = fixture.prepared(command, () -> promoted.add(command.source().getFileName().toString()));
            return new PreparedIngestion() {
                public IngestSourceResult promote() {
                    if (command.source().equals(completed)) { await(releasePromotion); }
                    return prepared.promote();
                }
                public void close() {
                    if (command.source().equals(completed)) {
                        activeClosed.countDown();
                        if (fatalCleanup) { throw new AssertionError("completed cleanup"); }
                        throw new IllegalStateException("completed cleanup");
                    }
                }
            };
        })) {
            dispatcher.start(); dispatcher.handle(completed.toFile()); dispatcher.handle(following.toFile());
            assertThat(newerReady.await(5, TimeUnit.SECONDS)).isTrue();
            releasePromotion.countDown();
            assertThat(activeClosed.await(5, TimeUnit.SECONDS)).isTrue();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while ((fatalCleanup ? dispatcher.snapshot().running() : dispatcher.snapshot().pending() != 0)
                    && System.nanoTime() < deadline) { new CountDownLatch(1).await(10, TimeUnit.MILLISECONDS); }
            if (fatalCleanup) {
                assertThat(dispatcher.snapshot().running()).isFalse();
                assertThat(fixture.handler.pending(10)).hasSize(1);
            } else { assertThat(fixture.handler.pending(10)).isEmpty(); }
        } finally { releasePromotion.countDown(); }
        var recovered = new CountDownLatch(fatalCleanup ? 1 : 0);
        try (var restarted = fixture.dispatcher(command -> fixture.prepared(command, () -> {
            promoted.add(command.source().getFileName().toString()); recovered.countDown();
        }))) {
            restarted.start(); assertThat(recovered.await(5, TimeUnit.SECONDS)).isTrue();
        }
        assertThat(promoted).containsExactly("completed.html", "following.html");
        assertThat(fixture.handler.pending(10)).isEmpty();
        assertThat(fixture.registrations.next).hasValue(2);
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(ints = {2, 4})
    void countAndByteSaturationLeaveUnclaimedInputDiscoverableAndBacklogDrains(int maxPending) throws Exception {
        var release = new CountDownLatch(1);
        var prepared = new CountDownLatch(2);
        var done = new CountDownLatch(3);
        Fixture fixture = new Fixture(maxPending, 6);
        Path first = fixture.file("first.html", "one");
        Path second = fixture.file("second.html", "two");
        Path third = fixture.file("third.html", "tri");
        try (var dispatcher = fixture.dispatcher(command -> {
            prepared.countDown();
            if (command.source().equals(first)) { await(release); }
            return fixture.prepared(command, done::countDown);
        })) {
            dispatcher.start();
            dispatcher.handle(first.toFile());
            dispatcher.handle(second.toFile());
            assertThat(prepared.await(5, TimeUnit.SECONDS)).isTrue();
            for (int i = 0; i < 100; i++) { dispatcher.handle(third.toFile()); dispatcher.nudge(); }
            assertThat(third).exists();
            assertThat(dispatcher.snapshot().pending()).isEqualTo(2);
            assertThat(dispatcher.snapshot().sourceBytes()).isEqualTo(6);
            assertThat(dispatcher.snapshot().saturationCount()).isEqualTo(100);
            release.countDown();
            // Terminal CAS happens before this preparation's completion notification.
            awaitCount(done, 1);
            dispatcher.handle(third.toFile());
            assertThat(done.await(5, TimeUnit.SECONDS)).isTrue();
        } finally { release.countDown(); }
        assertThat(fixture.handler.pending(10)).isEmpty();
        assertThat(third).doesNotExist();
    }

    @Test
    void periodicJournalScanFindsClaimPersistedBeforeAnyEnqueueOrHint() throws Exception {
        Fixture fixture = new Fixture(4, 100);
        Path source = fixture.file("recover.html", "ioc");
        var id = new ObservationId("persisted-before-enqueue");
        fixture.handler.claim(source, id, fixture.clock.instant());
        var done = new CountDownLatch(1);
        try (var dispatcher = fixture.dispatcher(command -> {
            assertThat(command.observationId()).isEqualTo(id);
            assertThat(command.claimedSourceOptional()).isPresent();
            return fixture.prepared(command, done::countDown);
        })) {
            assertThat(fixture.handler.pending(10)).hasSize(1);
            dispatcher.start();
            assertThat(done.await(5, TimeUnit.SECONDS)).isTrue();
        }
        assertThat(fixture.registrations.next.get()).isEqualTo(1);
        assertThat(fixture.handler.pending(10)).isEmpty();
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(booleans = {false, true})
    void retriesReuseDurableIdentityAndRankAndPersistAttemptCount(boolean duringPromotion) throws Exception {
        Fixture fixture = new Fixture(4, 100);
        var attempts = new AtomicInteger();
        var ids = java.util.Collections.synchronizedList(new ArrayList<ObservationId>());
        var done = new CountDownLatch(1);
        try (var dispatcher = fixture.dispatcher(command -> {
            ids.add(command.observationId());
            if (attempts.incrementAndGet() == 1) {
                if (!duringPromotion) { throw new IllegalStateException("transient preparation"); }
                return new PreparedIngestion() {
                    public IngestSourceResult promote() { throw new IllegalStateException("transient promotion"); }
                    public void close() { }
                };
            }
            return fixture.prepared(command, done::countDown);
        })) {
            dispatcher.start();
            dispatcher.handle(fixture.file("retry.html", "ioc").toFile());
            assertThat(done.await(5, TimeUnit.SECONDS)).isTrue();
        }
        assertThat(ids).hasSize(2).allMatch(ids.getFirst()::equals);
        assertThat(fixture.registrations.next.get()).isEqualTo(1);
        var reopened = new FileDocumentAdmissionJournal(fixture.journalPath);
        assertThat(reopened.find(ids.getFirst()).orElseThrow().execution().attempts()).isEqualTo(2);
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(ints = {0, -1})
    void invalidWorkspaceCapacityRejectsDispatchBeforeStartingWorkers(int capacity) {
        Fixture fixture = new Fixture(4, 100);
        assertThatThrownBy(() -> new DurableDocumentDispatcher(fixture.handler,
                command -> { throw new AssertionError("invalid capacity admitted work"); },
                fixture.properties,
                fixture.clock, fixture.diagnostics, capacity)).hasMessage("Workspace capacity must be positive");
        assertThat(fixture.handler.pending(10)).isEmpty();
    }

    @Test
    void parserCrashKeepsTheObservationDuringAnOutageAndConsumesOneRetryAfterRestart() throws Exception {
        Fixture fixture = new Fixture(2, 500);
        var reads = new AtomicInteger();
        var probeFailed = new CountDownLatch(1);
        var crashed = new PrepareIngestionUseCase() {
            @Override
            public PreparedIngestion prepare(IngestSourceCommand command) {
                throw new AssertionError("Expected parser admission callback");
            }

            @Override
            public PreparedIngestion prepare(IngestSourceCommand command, Runnable beforeParser) {
                beforeParser.run();
                reads.incrementAndGet();
                throw new com.iocextractor.diagnostics.DiagnosticException(
                        new com.iocextractor.platform.diagnostics.DiagnosticFactory(fixture.clock)
                                .create(com.iocextractor.diagnostics.codes.SourceDiagnosticCodes.PARSER_FAILED)
                                .with("source", command.observationId().value()).with("reason", "controlled stop").build());
            }
        };
        var unavailable = new com.iocextractor.application.ingest.admission.DocumentParserAvailability(
                fixture.clock, () -> {
                    probeFailed.countDown();
                    return false;
                }, Duration.ofSeconds(5));
        Path source = fixture.file("crash.html", "fixture");
        try (var dispatcher = fixture.dispatcher(crashed, unavailable)) {
            dispatcher.start();
            dispatcher.handle(source.toFile());
            assertThat(probeFailed.await(8, TimeUnit.SECONDS)).isTrue();
            assertThat(reads).hasValue(1);
            assertThat(fixture.terminal()).isEmpty();
        }

        var available = new com.iocextractor.application.ingest.admission.DocumentParserAvailability(
                fixture.clock, () -> true, Duration.ofSeconds(5));
        try (var dispatcher = fixture.dispatcher(crashed, available)) {
            dispatcher.start();
            awaitTerminal(fixture);
        }
        assertThat(reads).hasValue(2);
        assertThat(fixture.terminal().getFirst().rejection().orElseThrow().code())
                .isEqualTo(DocumentRejection.Code.PARSER_RETRY_EXHAUSTED);
    }

    @Test
    void oversizeInputIsRejectedWithoutReadingOrHashingIt() throws Exception {
        Fixture fixture = new Fixture(2, 6);
        var calls = new AtomicInteger();
        Path source = fixture.file("large.html", "too many bytes");
        try (var dispatcher = fixture.dispatcher(command -> {
            calls.incrementAndGet();
            throw new AssertionError("oversize source reached preparation");
        })) {
            dispatcher.start();
            dispatcher.handle(source.toFile());
            awaitTerminal(fixture);
            assertThat(dispatcher.snapshot().saturationCount()).isZero();
        }
        var terminal = fixture.terminal().getFirst();
        var intent = terminal.rejection().orElseThrow();
        assertThat(intent.source()).isEqualTo(terminal.claimPath());
        assertThat(intent.target()).hasContent("too many bytes");
        assertThat(intent.target().resolveSibling(intent.target().getFileName() + ".error"))
                .hasContent("SOURCE_TOO_LARGE\nbudget=SOURCE_BYTES\nunit=bytes\nlimit=6\nobserved=14\n");
        assertThat(terminal.sourceKey()).isEmpty();
        assertThat(fixture.ledger.find(terminal.observationId())).isEmpty();
        assertThat(source).doesNotExist();
        assertThat(calls).hasValue(0);
    }

    @Test
    void contentionForTheParserSlotDefersTheSameObservationWithoutTakingACrashRetry() throws Exception {
        Fixture fixture = new Fixture(2, 500);
        var observations = new java.util.concurrent.CopyOnWriteArrayList<ObservationId>();
        var diagnostics = new com.iocextractor.platform.diagnostics.DiagnosticFactory(fixture.clock);
        var contention = new PrepareIngestionUseCase() {
            @Override
            public PreparedIngestion prepare(IngestSourceCommand command) {
                throw new AssertionError("Expected the parser admission callback");
            }

            @Override
            public PreparedIngestion prepare(IngestSourceCommand command, Runnable beforeParser) {
                beforeParser.run();
                observations.add(command.observationId());
                if (observations.size() == 1) {
                    throw new com.iocextractor.diagnostics.DiagnosticException(diagnostics
                            .create(com.iocextractor.diagnostics.codes.SourceDiagnosticCodes.PARSER_CAPACITY)
                            .with("source", "fixture").with("reason", "occupied slot").build());
                }
                return fixture.prepared(command, () -> { });
            }
        };
        try (var dispatcher = fixture.dispatcher(contention)) {
            dispatcher.start();
            dispatcher.handle(fixture.file("waiting.html", "fixture").toFile());
            awaitTerminal(fixture);
        }
        var terminal = fixture.terminal().getFirst();
        assertThat(observations).containsExactly(terminal.observationId(), terminal.observationId());
        assertThat(terminal.terminalOutcome()).contains(DocumentTerminalOutcome.SUCCEEDED);
        assertThat(terminal.execution().parserAttempt()).isEqualTo(
                com.iocextractor.application.ingest.admission.ParserAttempt.INITIAL_STARTED);
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({
        "PARSER_LIMIT,SOURCE_TOO_LARGE,SOURCE_BYTES",
        "PARSER_LIMIT,PARSER_LIMIT,HTML_REGION",
        "PARSER_LIMIT,PARSER_LIMIT,",
        "DOCUMENT_PASSWORD_REQUIRED,PASSWORD_REQUIRED,",
        "DOCUMENT_ARCHIVE_REJECTED,ARCHIVE_COMPRESSION_RATIO,",
        "PDF_WITHOUT_TEXT,PDF_WITHOUT_TEXT,",
        "UNSUPPORTED_FORMAT,UNSUPPORTED_DOCUMENT,",
        "PARSER_RETRY_EXHAUSTED,PARSER_RETRY_EXHAUSTED,"
    })
    void persistsTerminalParserRejectionWithItsOriginalEvidence(
            com.iocextractor.diagnostics.codes.SourceDiagnosticCodes failure,
            DocumentRejection.Code rejection, DocumentRejection.Resource resource) throws Exception {
        var fixture = new Fixture(2, 500);
        var calls = new AtomicInteger();
        var budget = Optional.ofNullable(resource).map(value -> new DocumentRejection.Budget(value, 16, 20L));
        Path source = fixture.file("rejected.html", "original document");

        try (var dispatcher = fixture.dispatcher(command -> {
            calls.incrementAndGet();
            var diagnostic = new com.iocextractor.platform.diagnostics.DiagnosticFactory(fixture.clock)
                    .create(failure).with("source", source).with("reason", "controlled parser result");
            budget.ifPresent(value -> diagnostic.with("budget", value.encode()));
            throw new com.iocextractor.diagnostics.DiagnosticException(diagnostic.build());
        })) {
            dispatcher.start();
            dispatcher.handle(source.toFile());
            awaitTerminal(fixture);
        }

        var admission = fixture.terminal().getFirst();
        assertThat(admission.terminalOutcome()).contains(DocumentTerminalOutcome.REJECTED);
        var intent = admission.rejection().orElseThrow();
        assertThat(intent.code()).isEqualTo(rejection);
        assertThat(intent.budget()).isEqualTo(budget);
        assertThat(intent.target()).hasContent("original document");
        assertThat(intent.target().resolveSibling(intent.target().getFileName() + ".error"))
                .hasContent(rejection.name() + "\n" + budget.map(DocumentRejection.Budget::render).orElse(""));
        assertThat(source).doesNotExist();
        assertThat(calls).hasValue(1);
    }

    @Test
    void holdsAChangedDocumentPolicyForOperatorReview() throws Exception {
        var fixture = new Fixture(2, 500);
        Path source = fixture.file("policy.html", "original document");
        try (var dispatcher = fixture.dispatcher(command -> {
            throw new com.iocextractor.diagnostics.DiagnosticException(
                    new com.iocextractor.platform.diagnostics.DiagnosticFactory(fixture.clock)
                            .create(com.iocextractor.diagnostics.codes.SourceDiagnosticCodes.DOCUMENT_POLICY_CHANGED)
                            .with("source", source).with("reason", "different policy").build());
        })) {
            dispatcher.start();
            dispatcher.handle(source.toFile());
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (dispatcher.snapshot().blocked() == 0 && System.nanoTime() < deadline) {
                new CountDownLatch(1).await(10, TimeUnit.MILLISECONDS);
            }
            assertThat(dispatcher.snapshot().blocked()).isOne();
        }
        var admission = new FileDocumentAdmissionJournal(fixture.journalPath).findRecoverable(1).getFirst();
        assertThat(admission.execution().failure()).isEqualTo("DOCUMENT_POLICY_CHANGED");
        assertThat(admission.terminalOutcome()).isEmpty();
        assertThat(fixture.terminal()).isEmpty();
    }

    @Test
    void orderedWindowCannotOversubscribeOneWorkspaceLease() throws Exception {
        Fixture fixture = new Fixture(4, 100);
        var headEntered = new CountDownLatch(1);
        var releaseHead = new CountDownLatch(1);
        var done = new CountDownLatch(2);
        var calls = new AtomicInteger();
        Path older = fixture.file("one-lease-older.html", "old");
        Path newer = fixture.file("one-lease-newer.html", "new");
        try (var dispatcher = new DurableDocumentDispatcher(fixture.handler, command -> {
            calls.incrementAndGet();
            if (command.source().equals(older)) { headEntered.countDown(); await(releaseHead); }
            else { assertThat(done.getCount()).as("head promoted before the next lease").isEqualTo(1); }
            return fixture.prepared(command, done::countDown);
        }, fixture.properties,
                fixture.clock, fixture.diagnostics, 1)) {
            try {
                dispatcher.start();
                dispatcher.handle(older.toFile());
                assertThat(headEntered.await(5, TimeUnit.SECONDS)).isTrue();
                dispatcher.handle(newer.toFile());
                assertThat(dispatcher.snapshot().pending()).isEqualTo(2);
                assertThat(calls).hasValue(1);
                releaseHead.countDown();
                assertThat(done.await(5, TimeUnit.SECONDS)).isTrue();
            } finally { releaseHead.countDown(); }
        }
        assertThat(calls).hasValue(2);
        assertThat(fixture.handler.pending(10)).isEmpty();
    }

    @Test
    void timeDeferralLeavesDocumentPendingWithoutSpendingAnExecutionAttempt() throws Exception {
        var fixture = new Fixture(4, 100);
        var source = fixture.file("waiting-for-utc.html", "ioc");
        var id = new ObservationId("waiting-for-utc");
        fixture.handler.claim(source, id, fixture.clock.instant());
        var available = new java.util.concurrent.atomic.AtomicBoolean();
        var deferred = new CountDownLatch(1);
        try (var dispatcher = fixture.dispatcher(command -> new PreparedIngestion() {
            @Override
            public IngestSourceResult promote() {
                if (!available.get()) {
                    throw new com.iocextractor.application.artifact.lifecycle.LifecycleTimeDeferredException("UTC unavailable");
                }
                return fixture.prepared(command, () -> { }).promote();
            }

            @Override
            public void close() {
                if (!available.get()) {
                    deferred.countDown();
                }
            }
        })) {
            dispatcher.start();
            assertThat(deferred.await(5, TimeUnit.SECONDS)).isTrue();
            var pending = fixture.handler.required(id);
            assertThat(fixture.handler.linkedDocument(pending).source().processingPath()).exists();
            assertThat(pending.execution().attempts()).isZero();

            available.set(true);
            awaitTerminal(fixture);
            assertThat(fixture.handler.required(id).terminalOutcome()).contains(DocumentTerminalOutcome.SUCCEEDED);
            assertThat(fixture.handler.required(id).execution().attempts()).isOne();
        }
    }

    @Test
    void prehashFailureRejectsOwnedFileWithoutInventingContentIdentity() throws Exception {
        Fixture fixture = new Fixture(4, 100);
        Path source = fixture.file("changing.html", "ioc");
        var id = new ObservationId("changed-after-claim");
        var admitted = fixture.handler.claim(source, id, fixture.clock.instant());
        Files.writeString(admitted.claimPath(), "changed-size");
        try (var dispatcher = fixture.dispatcher(command -> {
            throw new AssertionError("unstable snapshot reached preparation");
        })) {
            dispatcher.start();
            awaitTerminal(fixture);
        }
        var durable = new FileDocumentAdmissionJournal(fixture.journalPath).find(id).orElseThrow();
        assertThat(durable.sourceKey()).isEmpty();
        assertThat(durable.execution().attempts()).isEqualTo(2);
        assertThat(durable.terminalOutcome()).contains(DocumentTerminalOutcome.REJECTED);
        var intent = durable.rejection().orElseThrow();
        assertThat(intent.target()).hasContent("changed-size");
        assertThat(intent.target().resolveSibling(intent.target().getFileName() + ".error"))
                .hasContent("SOURCE_HASH_FAILED\n");
        assertThat(admitted.claimPath()).doesNotExist();
        assertThat(fixture.ledger.find(id)).isEmpty();
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(booleans = {false, true})
    void exhaustedPreparationRejectsOneDurableOccurrenceAndUnblocksTheNext(boolean typedFailure) throws Exception {
        Fixture fixture = new Fixture(4, 100);
        var done = new CountDownLatch(1);
        Path bad = fixture.file("bad.html", "bad");
        Path good = fixture.file("good.html", "good");
        RuntimeException failure = typedFailure
                ? new com.iocextractor.diagnostics.DiagnosticException(
                        new com.iocextractor.platform.diagnostics.DiagnosticFactory(fixture.clock)
                                .create(com.iocextractor.diagnostics.codes.SourceDiagnosticCodes.READ_FAILED)
                                .with("source", bad).with("reason", "invalid document").build())
                : new IllegalStateException("invalid document");
        try (var dispatcher = fixture.dispatcher(command -> {
            if (command.source().equals(bad)) { throw failure; }
            return fixture.prepared(command, done::countDown);
        })) {
            dispatcher.start();
            dispatcher.handle(bad.toFile());
            dispatcher.handle(good.toFile());
            boolean drained = done.await(5, TimeUnit.SECONDS);
            assertThat(drained).as("admissions=%s; capacity=%s; diagnostics=%s",
                    fixture.handler.inspectPending(10), dispatcher.snapshot(), fixture.diagnostics.diagnostics()).isTrue();
        }
        assertThat(fixture.handler.pending(10)).isEmpty();
        var rejected = fixture.terminal().stream()
                .filter(value -> value.terminalOutcome().orElseThrow() == DocumentTerminalOutcome.REJECTED)
                .findFirst().orElseThrow();
        assertThat(rejected.execution().attempts()).isEqualTo(2);
        var intent = rejected.rejection().orElseThrow();
        assertThat(intent.target()).hasContent("bad");
        assertThat(intent.target().resolveSibling(intent.target().getFileName() + ".error"))
                .hasContent("DOCUMENT_PREPARATION_FAILED\n");
        assertThat(intent.source()).doesNotExist();
        assertThat(fixture.ledger.find(rejected.observationId())).get().satisfies(record -> {
            assertThat(record.archivedPath()).isEqualTo(intent.target());
            assertThat(record.originalPath()).isEqualTo(bad);
        });
    }

    @Test
    void detectorBacksOffWhenCandidateOwnershipCannotBeEstablished() throws Exception {
        Fixture fixture = new Fixture(4, 100);
        Path original = fixture.file("original.html", "ioc");
        Path link = Files.createSymbolicLink(directory.resolve("link.html"), original);
        try (var dispatcher = fixture.dispatcher(command -> {
            throw new AssertionError("Unverified file reached preparation");
        })) {
            dispatcher.handle(link.toFile());
            assertThat(fixture.diagnostics.diagnostics()).isEmpty();
            dispatcher.start();
            dispatcher.handle(link.toFile());
            dispatcher.handle(link.toFile());
            assertThat(dispatcher.snapshot().lastFailure()).isEqualTo("CLAIM_UNCONFIRMED");
            assertThat(fixture.diagnostics.diagnostics()).hasSize(1);
            assertThat(dispatcher.snapshot().pending()).isZero();
        }
        assertThat(original).hasContent("ioc");
        assertThat(Files.isSymbolicLink(link)).isTrue();
        assertThat(fixture.registrations.next).hasValue(0);
    }

    @Test
    void startupFinishesPersistedIntentBeforeAnyPreparation() throws Exception {
        Fixture fixture = new Fixture(4, 100);
        var id = new ObservationId("startup-rejection");
        fixture.handler.admit(fixture.file("bad.html", "bad"), id, fixture.clock.instant());
        var rejecting = fixture.handler.beginRejection(fixture.service.find(id).orElseThrow(),
                DocumentRejection.Code.DOCUMENT_PREPARATION_FAILED);
        var intent = rejecting.rejection().orElseThrow();
        Files.createDirectories(intent.target().getParent());
        Files.move(intent.source(), intent.target());

        try (var dispatcher = fixture.dispatcher(command -> {
            throw new AssertionError("Persisted disposition must bypass document preparation");
        })) {
            assertThat(dispatcher.recoverBeforeIntake()).isOne();
        }

        assertThat(fixture.terminal()).singleElement().satisfies(value -> {
            assertThat(value.terminalOutcome()).contains(DocumentTerminalOutcome.REJECTED);
            assertThat(value.registrationFinalized()).isTrue();
        });
        assertThat(intent.target().resolveSibling(intent.target().getFileName() + ".error"))
                .hasContent("DOCUMENT_PREPARATION_FAILED\n");
    }

    @Test
    void heldDispositionResumesOnlyAtItsCurrentVersion() throws Exception {
        Fixture fixture = new Fixture(4, 100);
        var id = new ObservationId("held-rejection");
        fixture.handler.admit(fixture.file("bad.html", "bad"), id, fixture.clock.instant());
        var rejecting = fixture.handler.beginRejection(fixture.service.find(id).orElseThrow(),
                DocumentRejection.Code.DOCUMENT_PREPARATION_FAILED);
        var intent = rejecting.rejection().orElseThrow();
        Files.createDirectories(intent.target().getParent());
        Files.writeString(intent.target(), "foreign");
        var operations = new DocumentAdmissionOperations(
                () -> new FileDocumentAdmissionJournal(fixture.journalPath), fixture.clock);

        try (var dispatcher = fixture.dispatcher(command -> {
            throw new AssertionError("Rejection intent must bypass promotion");
        })) {
            dispatcher.start();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (dispatcher.snapshot().blocked() == 0 && System.nanoTime() < deadline) {
                new CountDownLatch(1).await(10, TimeUnit.MILLISECONDS);
            }
            assertThat(dispatcher.snapshot().blocked()).isOne();
            var held = operations.status(Optional.empty()).orElseThrow();
            assertThat(held.observationId()).isEqualTo(id);
            assertThat(held.registration()).isEqualTo(rejecting.registration());
            assertThat(held.rejection()).contains(intent);
            assertThat(held.terminalOutcome()).isEmpty();
            assertThat(intent.source()).hasContent("bad");
            assertThat(intent.target()).hasContent("foreign");
            assertThatThrownBy(() -> operations.resume(id, held.version() - 1))
                    .hasMessageContaining("not held at the requested version");

            Files.move(intent.target(), directory.resolve("foreign-saved"));
            var resumed = operations.resume(id, held.version());
            assertThat(resumed.version()).isEqualTo(held.version() + 1);
            assertThat(resumed.registration()).isEqualTo(held.registration());
            assertThat(resumed.rejection()).contains(intent);
            dispatcher.nudge();
            awaitTerminal(fixture);
        }
        assertThat(intent.target()).hasContent("bad");
        assertThat(directory.resolve("foreign-saved")).hasContent("foreign");
    }

    @Test
    void promotionClaimWithoutOutcomeRemainsHeldAcrossRestart() throws Exception {
        Fixture fixture = new Fixture(4, 100);
        var id = new ObservationId("promotion-unknown");
        var admitted = fixture.handler.admit(fixture.file("uncertain.html", "ioc"), id, fixture.clock.instant());
        fixture.ledger.markClaimed(admitted.source());

        try (var dispatcher = fixture.dispatcher(command -> {
            throw new AssertionError("Unknown promotion must be reconciled before preparation");
        })) {
            dispatcher.start();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (dispatcher.snapshot().blocked() == 0 && System.nanoTime() < deadline) {
                new CountDownLatch(1).await(10, TimeUnit.MILLISECONDS);
            }
            assertThat(dispatcher.snapshot().blocked()).isOne();
        }
        assertThat(fixture.service.find(id)).get().satisfies(value -> {
            assertThat(value.execution().failure()).isEqualTo("PROMOTION_OUTCOME_UNKNOWN");
            assertThat(value.rejection()).isEmpty();
            assertThat(value.terminalOutcome()).isEmpty();
        });
        assertThat(admitted.source().processingPath()).hasContent("ioc");
        assertThat(fixture.ledger.find(id)).get().satisfies(record ->
                assertThat(record.status()).isEqualTo(IngestionStatus.CLAIMED));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void pinnedPromotionResumesWithOriginalRegistrationWhetherSourceIsAlreadyArchived(boolean alreadyArchived)
            throws Exception {
        Fixture fixture = new Fixture(4, 100);
        var id = new ObservationId("promotion-recovery");
        var admitted = fixture.handler.admit(fixture.file("recover.html", "ioc"), id, fixture.clock.instant());
        var linked = fixture.service.find(id).orElseThrow();
        var source = admitted.source();
        var evidence = linked.claimedEvidence().orElseThrow();
        Path target = fixture.sources.archivePath(source);
        fixture.ledger.markClaimed(source);
        if (alreadyArchived) {
            assertThat(fixture.sources.archive(source, evidence)).isEqualTo(target);
            fixture.ledger.markSourceArchived(id, target);
            assertThat(source.processingPath()).doesNotExist();
            assertThat(fixture.handler.pinsRejectionLeaf(target)).isTrue();
        }
        var pinned = new AtomicBoolean(true);
        var promotions = new AtomicInteger();

        try (var dispatcher = fixture.dispatcher(new PrepareIngestionUseCase() {
            @Override public boolean hasPromotionPlan(ObservationId observationId) {
                return id.equals(observationId) && pinned.get();
            }

            @Override public PreparedIngestion prepare(IngestSourceCommand command) {
                assertThat(command).isEqualTo(new IngestSourceCommand(source, admitted.registration()));
                assertThat(fixture.service.find(id)).get().satisfies(value -> {
                    assertThat(value.terminalOutcome()).isEmpty();
                    assertThat(value.registrationFinalized()).isFalse();
                });
                return new PreparedIngestion() {
                    @Override public IngestSourceResult promote() {
                        assertThat(fixture.sources.archive(source, evidence)).isEqualTo(target);
                        fixture.ledger.markSourceArchived(id, target);
                        promotions.incrementAndGet();
                        fixture.service.complete(id, DocumentTerminalOutcome.SUCCEEDED, () -> pinned.set(false));
                        return new IngestSourceResult(command.key(), IngestionStatus.SOURCE_ARCHIVED, false, null);
                    }

                    @Override public void close() { }
                };
            }
        })) {
            dispatcher.start();
            awaitTerminal(fixture);
        }

        assertThat(promotions).hasValue(1);
        assertThat(fixture.registrations.next).hasValue(1);
        assertThat(fixture.terminal()).singleElement().satisfies(value -> {
            assertThat(value.registration()).contains(admitted.registration());
            assertThat(value.terminalOutcome()).contains(DocumentTerminalOutcome.SUCCEEDED);
            assertThat(value.registrationFinalized()).isTrue();
        });
        assertThat(fixture.ledger.find(id)).get().satisfies(record -> {
            assertThat(record.status()).isEqualTo(IngestionStatus.SOURCE_ARCHIVED);
            assertThat(record.archivedPathOptional()).contains(target);
        });
        assertThat(source.processingPath()).doesNotExist();
        assertThat(target).hasContent("ioc");
        assertThat(fixture.handler.pinsRejectionLeaf(target)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void pinnedPromotionExhaustionHoldsOriginalClaimAndRegistration(boolean failureDuringPromotion) throws Exception {
        Fixture fixture = new Fixture(4, 100);
        var id = new ObservationId("promotion-exhausted");
        var admitted = fixture.handler.admit(fixture.file("recover.html", "ioc"), id, fixture.clock.instant());
        fixture.ledger.markClaimed(admitted.source());
        var attempts = new AtomicInteger();

        try (var dispatcher = fixture.dispatcher(new PrepareIngestionUseCase() {
            @Override public boolean hasPromotionPlan(ObservationId observationId) {
                return id.equals(observationId);
            }

            @Override public PreparedIngestion prepare(IngestSourceCommand command) {
                assertThat(command.registrationOptional()).contains(admitted.registration());
                attempts.incrementAndGet();
                if (!failureDuringPromotion) {
                    throw new IllegalStateException("Cannot reopen the pinned plan");
                }
                return new PreparedIngestion() {
                    @Override public IngestSourceResult promote() {
                        throw new IllegalStateException("Cannot finish the pinned plan");
                    }

                    @Override public void close() { }
                };
            }
        })) {
            dispatcher.start();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (dispatcher.snapshot().blocked() == 0 && System.nanoTime() < deadline) {
                new CountDownLatch(1).await(10, TimeUnit.MILLISECONDS);
            }
            assertThat(dispatcher.snapshot().blocked()).isOne();
        }

        assertThat(attempts).hasValue(2);
        assertThat(fixture.service.find(id)).get().satisfies(value -> {
            assertThat(value.registration()).contains(admitted.registration());
            assertThat(value.execution()).isEqualTo(new DocumentExecutionState(2, DocumentExecutionState.HELD,
                    DocumentExecutionState.Failure.PROMOTION_RECOVERY_FAILED.name()));
            assertThat(value.rejection()).isEmpty();
            assertThat(value.terminalOutcome()).isEmpty();
            assertThat(value.registrationFinalized()).isFalse();
        });
        assertThat(fixture.ledger.find(id)).get().satisfies(record -> {
            assertThat(record.status()).isEqualTo(IngestionStatus.CLAIMED);
            assertThat(record.archivedPathOptional()).isEmpty();
        });
        assertThat(admitted.source().processingPath()).hasContent("ioc");
        assertThat(fixture.sources.archivePath(admitted.source())).doesNotExist();
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"none", "runtime", "fatal-first", "fatal-second", "fatal-shared"})
    void gracefulStopClosesReadyPreparationAndDurableOwnershipSurvivesRestart(String cleanup) throws Exception {
        Fixture fixture = new Fixture(4, 100);
        var olderEntered = new CountDownLatch(1);
        var releaseOlder = new CountDownLatch(1);
        var newerReady = new CountDownLatch(1);
        var closed = new AtomicInteger();
        var shared = new AssertionError("shared cleanup");
        Path older = fixture.file("older.html", "old");
        Path newer = fixture.file("newer.html", "new");
        var dispatcher = fixture.dispatcher(command -> {
            if (command.source().equals(older)) { olderEntered.countDown(); await(releaseOlder); }
            else { newerReady.countDown(); }
            return new PreparedIngestion() {
                public IngestSourceResult promote() { throw new AssertionError("stopped preparation promoted"); }
                public void close() {
                    closed.incrementAndGet();
                    if (cleanup.equals("fatal-shared")) { throw shared; }
                    String name = command.source().getFileName().toString();
                    if (cleanup.equals("fatal-first") && command.source().equals(older)
                            || cleanup.equals("fatal-second") && command.source().equals(newer)) { throw new AssertionError(name); }
                    if (!cleanup.equals("none")) { throw new IllegalStateException(name); }
                }
            };
        });
        var shutdown = java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            dispatcher.start(); dispatcher.handle(older.toFile()); dispatcher.handle(newer.toFile());
            assertThat(olderEntered.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(newerReady.await(5, TimeUnit.SECONDS)).isTrue();
            var stopped = shutdown.submit(dispatcher::close);
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (dispatcher.snapshot().running() && System.nanoTime() < deadline) {
                new CountDownLatch(1).await(10, TimeUnit.MILLISECONDS);
            }
            assertThat(dispatcher.snapshot().running()).isFalse();
            releaseOlder.countDown();
            if (!cleanup.equals("none")) {
                String primary = cleanup.equals("fatal-second") ? "newer.html" : "older.html";
                String suppressed = cleanup.equals("fatal-second") ? "older.html" : "newer.html";
                assertThatThrownBy(() -> stopped.get(5, TimeUnit.SECONDS))
                        .isInstanceOf(java.util.concurrent.ExecutionException.class)
                        .hasCauseInstanceOf(cleanup.equals("runtime") ? IllegalStateException.class : AssertionError.class)
                        .satisfies(failure -> {
                            if (cleanup.equals("fatal-shared")) {
                                assertThat(failure.getCause()).isSameAs(shared);
                                assertThat(shared.getSuppressed()).isEmpty();
                            } else {
                                assertThat(failure.getCause()).hasMessage(primary);
                                assertThat(failure.getCause().getSuppressed()).singleElement()
                                        .satisfies(secondary -> assertThat(secondary).hasMessage(suppressed));
                            }
                        });
            } else { stopped.get(5, TimeUnit.SECONDS); }
            assertThat(closed).hasValue(2);
            assertThat(fixture.handler.pending(10)).hasSize(2);
            var done = new CountDownLatch(2);
            try (var restarted = fixture.dispatcher(command -> fixture.prepared(command, done::countDown))) {
                restarted.start();
                assertThat(done.await(5, TimeUnit.SECONDS)).isTrue();
            }
            assertThat(fixture.registrations.next).hasValue(2);
            assertThat(fixture.handler.pending(10)).isEmpty();
        } finally {
            releaseOlder.countDown(); dispatcher.close(); shutdown.shutdownNow();
            assertThat(shutdown.awaitTermination(5, TimeUnit.SECONDS)).isTrue();
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) { throw new IllegalStateException("test coordination timeout"); }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("test interrupted", interrupted);
        }
    }

    private static void awaitCount(CountDownLatch latch, long count) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (latch.getCount() > count && System.nanoTime() < deadline) {
            new CountDownLatch(1).await(10, TimeUnit.MILLISECONDS);
        }
        assertThat(latch.getCount()).isEqualTo(count);
    }

    private static void awaitTerminal(Fixture fixture) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (fixture.terminal().isEmpty() && System.nanoTime() < deadline) {
            new CountDownLatch(1).await(10, TimeUnit.MILLISECONDS);
        }
        assertThat(fixture.terminal()).as("document reached terminal state").hasSize(1);
    }

    private final class Fixture {
        // Admission/retry policy time is controlled; worker termination uses timed latches.
        private final Clock clock = Clock.fixed(java.time.Instant.parse("2026-10-06T00:00:00Z"),
                java.time.ZoneOffset.UTC);
        private final Path journalPath = directory.resolve("admission");
        private final MemoryRegistrations registrations = new MemoryRegistrations();
        private final FileSystemSourceLifecycle sources = new FileSystemSourceLifecycle(
                directory.resolve("processing"), directory.resolve("done"), directory.resolve("failed"));
        private final DocumentAdmissionService service = new DocumentAdmissionService(
                new FileDocumentAdmissionJournal(journalPath), registrations, clock);
        private final FileIngestionLedger ledger = new FileIngestionLedger(directory.resolve("ingestion-ledger"), clock);
        private final OrderedDocumentAdmissionHandler handler = new OrderedDocumentAdmissionHandler(
                service, sources, new FileDocumentCandidateEvidenceReader(), new FileSourceHasher(), ledger);
        private final CollectingDiagnosticSink diagnostics = new CollectingDiagnosticSink();
        private final IngestAdapterProperties properties;
        private Fixture(int pending, long bytes) {
            properties = new IngestAdapterProperties(null, null, null, null,
                    new IngestAdapterProperties.Retry(2, Duration.ZERO), null, 1,
                    new IngestAdapterProperties.Execution(2, Math.min(4, pending), pending, bytes, bytes));
        }
        private List<DocumentAdmission> terminal() {
            return new FileDocumentAdmissionJournal(journalPath).findTerminalBefore(clock.instant().plusSeconds(1), 10);
        }
        private Path file(String name, String content) throws Exception {
            return Files.writeString(directory.resolve(name), content).toAbsolutePath();
        }
        private DurableDocumentDispatcher dispatcher(PrepareIngestionUseCase prepare) {
            return new DurableDocumentDispatcher(handler, prepare, properties, clock, diagnostics);
        }
        private DurableDocumentDispatcher dispatcher(PrepareIngestionUseCase prepare,
                com.iocextractor.application.ingest.admission.DocumentParserAvailability parser) {
            return new DurableDocumentDispatcher(handler, prepare, properties, clock, diagnostics, 4, parser);
        }
        private PreparedIngestion prepared(IngestSourceCommand command, Runnable callback) {
            return new PreparedIngestion() {
                @Override public IngestSourceResult promote() {
                    sources.archive(command.claimedSourceOptional().orElseThrow());
                    service.complete(command.observationId(), DocumentTerminalOutcome.SUCCEEDED);
                    callback.run();
                    return new IngestSourceResult(command.key(), IngestionStatus.SOURCE_ARCHIVED, false, null);
                }
                @Override public void close() { }
            };
        }
    }

    private static final class MemoryRegistrations implements ObservationRegistrationStore {
        private static final String NAMESPACE = "0123456789abcdef0123456789abcdef";
        private final Map<ObservationId, RegisteredObservation> values = new ConcurrentHashMap<>();
        private final AtomicInteger next = new AtomicInteger();
        @Override public RegisteredObservation registerNew(ObservationId id, ObservationOrigin origin) {
            return values.computeIfAbsent(id, ignored -> new RegisteredObservation(id, NAMESPACE,
                    new ObservationOrder(next.incrementAndGet()), origin));
        }
        @Override public RegisteredObservation resume(ObservationId id, String namespace) {
            assertThat(namespace).isEqualTo(NAMESPACE);
            return java.util.Objects.requireNonNull(values.get(id));
        }
        @Override public void markTerminal(ObservationId id, String namespace) { resume(id, namespace); }
        @Override public boolean purgeTerminal(RegisteredObservation registration) {
            return values.remove(registration.observationId(), registration);
        }
    }
}
