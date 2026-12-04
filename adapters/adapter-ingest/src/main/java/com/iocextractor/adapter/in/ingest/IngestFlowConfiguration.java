package com.iocextractor.adapter.in.ingest;

import com.iocextractor.application.port.in.ingest.PrepareIngestionUseCase;
import com.iocextractor.application.port.out.ingest.IngestionLedger;
import com.iocextractor.application.ingest.admission.DocumentAdmissionService;
import com.iocextractor.platform.diagnostics.sink.DiagnosticSink;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.integration.config.EnableIntegration;
import org.springframework.integration.dsl.IntegrationFlow;
import org.springframework.integration.dsl.Pollers;
import org.springframework.integration.file.inbound.FileReadingMessageSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.Objects;

/**
 * Spring Integration wiring for daemon-mode file discovery.
 */
@Configuration
@EnableIntegration
@EnableConfigurationProperties(IngestAdapterProperties.class)
@ConditionalOnProperty(prefix = "ioc.runtime", name = "mode", havingValue = "daemon")
public class IngestFlowConfiguration {

    @Bean
    public Clock ingestClock() {
        return Clock.systemUTC();
    }

    @Bean
    public FileSourceHasher fileSourceHasher() {
        return new FileSourceHasher();
    }

    @Bean
    public IngestionLifecycleState ingestionLifecycleState() {
        return new IngestionLifecycleState();
    }

    @Bean
    public IngestionStartupObserver ingestionStartupObserver(DiagnosticSink diagnosticSink,
                                                             Clock ingestClock) {
        return new LoggingIngestionStartupObserver(diagnosticSink, ingestClock);
    }

    @Bean
    public FileSystemSourceLifecycle sourceLifecycle(IngestAdapterProperties properties) {
        return new FileSystemSourceLifecycle(
                Path.of(properties.dirs().processing()),
                Path.of(properties.dirs().done()),
                Path.of(properties.dirs().failed()));
    }

    @Bean
    public OrderedDocumentAdmissionHandler orderedDocumentAdmissionHandler(
            DocumentAdmissionService admissions,
            FileSystemSourceLifecycle sources,
            FileSourceHasher hasher,
            IngestionLedger ledger) {
        return new OrderedDocumentAdmissionHandler(
                admissions, sources, new FileDocumentCandidateEvidenceReader(), hasher, ledger);
    }

    @Bean
    @ConditionalOnProperty(prefix = "ioc.ingestion.ledger", name = "type", havingValue = "file",
            matchIfMissing = true)
    public IngestionLedger ingestionLedger(IngestAdapterProperties properties, Clock ingestClock) {
        return new FileIngestionLedger(Path.of(properties.ledger().path()), ingestClock);
    }

    @Bean
    public DurableDocumentDispatcher fileSourceMessageHandler(PrepareIngestionUseCase useCase,
                                                             com.iocextractor.platform.diagnostics.sink.DiagnosticSink diagnosticSink,
                                                             IngestAdapterProperties properties,
                                                             Clock ingestClock,
                                                             OrderedDocumentAdmissionHandler orderedAdmissions,
                                                             com.iocextractor.application.port.out.artifact.DocumentPreparationWorkspaceFactory workspaces,
                                                             org.springframework.beans.factory.ObjectProvider<com.iocextractor.application.ingest.admission.DocumentParserAvailability> parser) {
        var availability = parser.getIfAvailable(() ->
                new com.iocextractor.application.ingest.admission.DocumentParserAvailability(
                        ingestClock, () -> true, Duration.ofSeconds(5)));
        return new DurableDocumentDispatcher(orderedAdmissions, useCase,
                properties, ingestClock, diagnosticSink, workspaces.maximumConcurrentWorkspaces(), availability);
    }

    @Bean
    BoundedInboxScanner boundedInboxScanner(IngestAdapterProperties properties) {
        return new BoundedInboxScanner(Math.max(256, properties.detect().maxMessagesPerPoll()),
                properties.detect().useWatchService());
    }

    @Bean
    public IntegrationFlow iocIngestionFlow(IngestAdapterProperties properties,
                                            DurableDocumentDispatcher handler,
                                            Clock ingestClock,
                                            BoundedInboxScanner boundedInboxScanner) {
        FileReadingMessageSource source = new FileReadingMessageSource();
        source.setDirectory(ensureDirectory(Path.of(properties.dirs().inbox())).toFile());
        var filter = new IngestFileListFilter(properties.patterns().include(), properties.patterns().exclude(),
                properties.stability().quietPeriod(), ingestClock);
        boundedInboxScanner.setFilter(filter);
        source.setScanner(boundedInboxScanner);

        Duration interval = properties.detect().reconcileInterval();
        DurableDocumentDispatcher messageHandler = Objects.requireNonNull(handler, "handler");
        return IntegrationFlow.from(source, spec -> spec
                        .autoStartup(false)
                        .poller(Pollers
                                .fixedDelay(interval.toMillis())
                                .maxMessagesPerPoll(properties.detect().maxMessagesPerPoll())))
                .handle(messageHandler, "handle")
                .get();
    }

    private Path ensureDirectory(Path directory) {
        try {
            return Files.createDirectories(directory);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot create ingestion directory: " + directory, e);
        }
    }
}
