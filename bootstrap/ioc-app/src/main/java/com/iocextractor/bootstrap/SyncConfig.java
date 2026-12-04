package com.iocextractor.bootstrap;

import com.iocextractor.adapter.out.sink.csv.FileSystemCompletedSliceCatalog;
import com.iocextractor.adapter.out.store.jdbc.JdbcPublishLedger;
import com.iocextractor.adapter.out.store.jdbc.JdbcRemoteFetchLedger;
import com.iocextractor.adapter.out.transport.smb.SmbChangeNotifyWatcher;
import com.iocextractor.adapter.out.transport.smb.SmbEndpointSettings;
import com.iocextractor.adapter.out.transport.smb.SmbEncryptionPolicy;
import com.iocextractor.adapter.out.transport.smb.SmbFileTransport;
import com.iocextractor.adapter.out.transport.smb.SmbSessionPool;
import com.iocextractor.adapter.out.transport.smb.SmbTransportTelemetry;
import com.iocextractor.application.port.in.sync.ArtifactPublishUseCase;
import com.iocextractor.application.port.in.sync.RemoteFetchUseCase;
import com.iocextractor.application.port.in.sync.ValidateSyncSelectionUseCase;
import com.iocextractor.application.port.out.export.SliceManifestCodec;
import com.iocextractor.application.port.out.export.SliceRetentionGuard;
import com.iocextractor.application.port.out.sync.CompletedSliceCatalog;
import com.iocextractor.application.port.out.sync.PublishLedger;
import com.iocextractor.application.port.out.sync.RemoteFetchLedger;
import com.iocextractor.application.sync.ArtifactPublishService;
import com.iocextractor.application.sync.PublishLedgerSliceRetentionGuard;
import com.iocextractor.application.sync.PublishTarget;
import com.iocextractor.application.sync.RemoteFetchService;
import com.iocextractor.application.sync.RemoteFetchInFlightRegistry;
import com.iocextractor.application.sync.RemoteFetchSource;
import com.iocextractor.application.sync.RemoteSourceMonitor;
import com.iocextractor.application.sync.Retrier;
import com.iocextractor.application.sync.RetryPolicy;
import com.iocextractor.application.sync.SyncDiagnosticReporter;
import com.iocextractor.platform.diagnostics.DiagnosticFactory;
import com.iocextractor.platform.diagnostics.sink.DiagnosticSink;
import com.iocextractor.platform.concurrent.BoundedKeyedSerialExecutor;
import com.iocextractor.platform.concurrent.KeyedSerialExecutor;
import com.iocextractor.platform.events.ControlEventObserver;
import com.iocextractor.platform.events.ControlEventPublisher;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/** Composition root segment for remote sync transports, use cases and daemon lifecycle. */
@Configuration
public class SyncConfig {

    private static final int DEFAULT_SYNC_QUEUE_PER_ENDPOINT = 64;
    private static final int DEFAULT_FETCH_BATCH_SIZE = 128;

    @Bean
    public ValidateSyncSelectionUseCase validateSyncSelectionUseCase(IocProperties props) {
        return new SyncSelectionCatalog(props);
    }

    @Bean
    public SyncHealthState syncHealthState(Clock clock) {
        return new SyncHealthState(clock);
    }

    @Bean
    @Lazy
    @ConditionalOnProperty(prefix = "ioc.sync", name = "enabled", havingValue = "true")
    public TransportRegistry transportRegistry(IocProperties props,
                                               SmbFileTransport smb,
                                               SmbChangeNotifyWatcher smbWatcher) {
        List<IocProperties.Sync.Endpoint> smbEndpoints = props.sync().endpoints().stream()
                .filter(endpoint -> endpoint.transport() == SyncTransport.SMB)
                .toList();
        List<TransportRegistry.Binding> bindings = smbEndpoints.stream()
                .map(endpoint -> new TransportRegistry.Binding(
                        endpoint.name(), smb, smb::closeIdle, smb, smbWatcher))
                .toList();
        return new TransportRegistry(bindings);
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnExpression("'${ioc.sync.enabled:false}' == 'true' || "
            + "'${ioc.dataframe-import.enabled:false}' == 'true'")
    public SmbSessionPool smbSessionPool(
            IocProperties props,
            SmbTransportTelemetry telemetry) {
        List<SmbEndpointSettings> settings = props.sync().endpoints().stream()
                .filter(endpoint -> endpoint.transport() == SyncTransport.SMB)
                .map(this::smbSettings)
                .toList();
        return new SmbSessionPool(settings, telemetry);
    }

    @Bean
    @ConditionalOnExpression("'${ioc.sync.enabled:false}' == 'true' || "
            + "'${ioc.dataframe-import.enabled:false}' == 'true'")
    public SmbTransportTelemetry smbTransportTelemetry(Clock clock) {
        return new SmbTransportTelemetry(clock);
    }

    @Bean
    @ConditionalOnExpression("'${ioc.sync.enabled:false}' == 'true' || "
            + "'${ioc.dataframe-import.enabled:false}' == 'true'")
    public SmbFileTransport smbFileTransport(SmbSessionPool pool, IocProperties props) {
        return new SmbFileTransport(pool, props.source().execution().remoteDirectoryEntries());
    }

    @Bean
    @ConditionalOnExpression("'${ioc.sync.enabled:false}' == 'true' || "
            + "'${ioc.dataframe-import.enabled:false}' == 'true'")
    public SmbChangeNotifyWatcher smbChangeNotifyWatcher(
            IocProperties props,
            SmbTransportTelemetry telemetry) {
        List<SmbEndpointSettings> settings = props.sync().endpoints().stream()
                .filter(endpoint -> endpoint.transport() == SyncTransport.SMB)
                .map(this::smbSettings)
                .toList();
        return new SmbChangeNotifyWatcher(settings, syncRetryPolicy(props), telemetry);
    }

    @Bean("smbTransportHealthIndicator")
    @ConditionalOnExpression("'${ioc.runtime.mode}' == 'daemon' && ("
            + "'${ioc.sync.enabled:false}' == 'true' || "
            + "'${ioc.dataframe-import.enabled:false}' == 'true')")
    public HealthIndicator smbTransportHealthIndicator(
            SmbTransportTelemetry telemetry,
            IocProperties properties) {
        return new SmbTransportHealthIndicator(
                telemetry, SmbSessionDemandPlanner.plan(properties));
    }

    @Bean
    @ConditionalOnExpression("'${ioc.runtime.mode}' == 'daemon' && ("
            + "'${ioc.sync.enabled:false}' == 'true' || "
            + "'${ioc.dataframe-import.enabled:false}' == 'true')")
    SmbTransportMetrics smbTransportMetrics(
            MeterRegistry registry,
            SmbTransportTelemetry telemetry,
            IocProperties properties) {
        return new SmbTransportMetrics(
                registry, telemetry, SmbSessionDemandPlanner.plan(properties));
    }

    @Bean
    @Lazy
    @ConditionalOnExpression("'${ioc.sync.enabled:false}' == 'true' && "
            + "'${ioc.storage.service.type:disabled}' == 'jdbc'")
    public RemoteFetchLedger remoteFetchLedger(LazyServiceStorage storage) {
        return new JdbcRemoteFetchLedger(storage.dataSource());
    }

    @Bean
    @Lazy
    @ConditionalOnExpression("'${ioc.sync.enabled:false}' == 'true' && "
            + "'${ioc.storage.service.type:disabled}' == 'jdbc'")
    public PublishLedger publishLedger(LazyServiceStorage storage, Clock clock) {
        return new JdbcPublishLedger(storage.dataSource(), clock);
    }

    @Bean
    @Lazy
    @ConditionalOnProperty(prefix = "ioc.sync", name = "enabled", havingValue = "true")
    public CompletedSliceCatalog completedSliceCatalog(IocProperties props,
                                                       SliceManifestCodec codec,
                                                       DiagnosticSink diagnostics,
                                                       Clock clock) {
        return new FileSystemCompletedSliceCatalog(
                Path.of(props.export().root()), codec, diagnostics, new DiagnosticFactory(clock));
    }

    @Bean
    @Lazy
    @ConditionalOnProperty(prefix = "ioc.sync", name = "enabled", havingValue = "true")
    public Retrier syncRetrier(IocProperties props) {
        return new Retrier(syncRetryPolicy(props));
    }

    @Bean
    @ConditionalOnProperty(prefix = "ioc.sync", name = "enabled", havingValue = "true")
    public SyncDiagnosticReporter syncDiagnosticReporter(DiagnosticSink diagnostics, Clock clock) {
        return new SyncDiagnosticReporter(diagnostics, clock);
    }

    @Bean
    @Lazy
    @ConditionalOnExpression("'${ioc.sync.enabled:false}' == 'true' && "
            + "'${ioc.sync.fetch.enabled:false}' == 'true' && "
            + "'${ioc.storage.service.type:disabled}' == 'jdbc'")
    public RemoteFetchUseCase remoteFetchUseCase(
            TransportRegistry transports,
            RemoteFetchLedger ledger,
            Retrier syncRetrier,
            SyncDiagnosticReporter diagnosticReporter,
            IocProperties props,
            Clock clock,
            com.iocextractor.application.ingest.admission.DocumentParserAvailability parser,
            ParserInstallationState installation,
            com.iocextractor.application.port.out.SourceReader reader,
            com.iocextractor.adapter.out.store.jdbc.JdbcDocumentPreparationWorkspaceFactory workspaces) {
        return new RemoteFetchService(
                transports, ledger, fetchSources(props), Path.of(props.ingestion().dirs().inbox()),
                syncRetrier, clock, diagnosticReporter, () -> props.runtime().mode() == RuntimeMode.DAEMON
                        ? parser.snapshot().available() : installation.allowsNewWork(reader::checkAvailability),
                new com.iocextractor.application.sync.DownloadBudget.Limits(
                        Math.min(props.ingestion().execution().maxSourceBytes(),
                                props.processing().workspace().workspaceBytes() / 4),
                        props.source().execution().downloadTimeout(), props.source().execution().downloadNoProgressTimeout()),
                workspaces::reserveLanding);
    }

    @Bean
    @Lazy
    @ConditionalOnExpression("'${ioc.sync.enabled:false}' == 'true' && "
            + "'${ioc.sync.fetch.enabled:false}' == 'true' && "
            + "'${ioc.storage.service.type:disabled}' == 'jdbc'")
    public RemoteSourceMonitor remoteSourceMonitor(
            TransportRegistry transports,
            RemoteFetchLedger ledger,
            RemoteFetchInFlightRegistry inFlight,
            Retrier syncRetrier,
            SyncDiagnosticReporter diagnosticReporter,
            IocProperties props,
            Clock clock) {
        return new RemoteSourceMonitor(
                transports, ledger, inFlight, fetchSources(props), DEFAULT_FETCH_BATCH_SIZE,
                clock, syncRetrier, diagnosticReporter);
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnExpression("'${ioc.runtime.mode}' == 'daemon' && "
            + "'${ioc.sync.enabled:false}' == 'true' && "
            + "'${ioc.sync.fetch.enabled:false}' == 'true' && "
            + "'${ioc.storage.service.type:disabled}' == 'jdbc'")
    public RemoteFetchDetectionCoordinator remoteFetchDetectionCoordinator(
            RemoteSourceMonitor monitor,
            ControlEventPublisher eventPublisher,
            TransportRegistry transports,
            SyncHealthState healthState,
            IocProperties props) {
        return new RemoteFetchDetectionCoordinator(
                fetchSources(props), monitor, eventPublisher, transports, healthState, fetchDebounces(props));
    }

    @Bean
    @Lazy
    @ConditionalOnExpression("'${ioc.sync.enabled:false}' == 'true' && "
            + "'${ioc.sync.fetch.enabled:false}' == 'true' && "
            + "'${ioc.storage.service.type:disabled}' == 'jdbc'")
    public RemoteFetchInFlightRegistry remoteFetchInFlightRegistry() {
        return new RemoteFetchInFlightRegistry();
    }

    @Bean
    @Lazy
    @ConditionalOnExpression("'${ioc.sync.enabled:false}' == 'true' && "
            + "'${ioc.sync.publish.enabled:false}' == 'true' && "
            + "'${ioc.storage.service.type:disabled}' == 'jdbc'")
    public ArtifactPublishUseCase artifactPublishUseCase(
            CompletedSliceCatalog catalog,
            PublishLedger ledger,
            TransportRegistry transports,
            Retrier syncRetrier,
            DiagnosticSink diagnostics,
            SyncDiagnosticReporter diagnosticReporter,
            IocProperties props,
            Clock clock) {
        return new ArtifactPublishService(
                catalog, ledger, transports, publishTargets(props), syncRetrier, diagnostics,
                clock, diagnosticReporter);
    }

    @Bean
    @ConditionalOnExpression("'${ioc.runtime.mode}' == 'daemon' && "
            + "'${ioc.sync.enabled:false}' == 'true' && "
            + "'${ioc.sync.publish.enabled:false}' == 'true' && "
            + "'${ioc.storage.service.type:disabled}' == 'jdbc'")
    public SliceRetentionGuard publishLedgerSliceRetentionGuard(
            PublishLedger ledger,
            IocProperties props) {
        return new PublishLedgerSliceRetentionGuard(ledger, publishTargets(props));
    }

    @Bean
    @ConditionalOnExpression("'${ioc.runtime.mode}' == 'daemon' && "
            + "'${ioc.sync.enabled:false}' == 'true' && "
            + "'${ioc.sync.fetch.enabled:false}' == 'true' && "
            + "'${ioc.storage.service.type:disabled}' == 'jdbc'")
    public DaemonFetchScheduler daemonFetchScheduler(
            RemoteFetchDetectionCoordinator detectionCoordinator,
            IocProperties props) {
        return new DaemonFetchScheduler(
                fetchSources(props), detectionCoordinator, props.sync().fetch().interval());
    }

    @Bean
    @ConditionalOnExpression("'${ioc.runtime.mode}' == 'daemon' && "
            + "'${ioc.sync.enabled:false}' == 'true' && "
            + "'${ioc.sync.fetch.enabled:false}' == 'true' && "
            + "'${ioc.storage.service.type:disabled}' == 'jdbc'")
    public RemoteChangeWatchLifecycle remoteChangeWatchLifecycle(
            TransportRegistry transports,
            RemoteFetchDetectionCoordinator detectionCoordinator,
            IocProperties props) {
        return new RemoteChangeWatchLifecycle(changeNotifyFetchSources(props), transports, detectionCoordinator);
    }

    @Bean
    @ConditionalOnExpression("'${ioc.runtime.mode}' == 'daemon' && "
            + "'${ioc.sync.enabled:false}' == 'true' && "
            + "'${ioc.sync.publish.enabled:false}' == 'true' && "
            + "'${ioc.storage.service.type:disabled}' == 'jdbc'")
    public DaemonPublishScheduler daemonPublishScheduler(
            ArtifactPublishUseCase useCase,
            TransportRegistry transports,
            SyncHealthState healthState,
            @Qualifier("syncKeyedExecutor") KeyedSerialExecutor syncPublishKeyedExecutor,
            IocProperties props) {
        return new DaemonPublishScheduler(
                publishTargets(props), useCase, transports, healthState,
                syncPublishKeyedExecutor, props.sync().publish().interval());
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnExpression("'${ioc.runtime.mode}' == 'daemon' && "
            + "'${ioc.sync.enabled:false}' == 'true' && "
            + "('${ioc.sync.fetch.enabled:false}' == 'true' || "
            + "'${ioc.sync.publish.enabled:false}' == 'true') && "
            + "'${ioc.storage.service.type:disabled}' == 'jdbc'")
    public KeyedSerialExecutor syncKeyedExecutor(IocProperties props, SyncHealthState healthState) {
        long fetchEndpoints = fetchSources(props).stream()
                .map(source -> source.endpoint())
                .distinct()
                .count();
        long publishEndpoints = publishTargets(props).stream()
                .map(target -> target.endpoint())
                .distinct()
                .count();
        int workers = Math.max(1, (int) Math.max(fetchEndpoints, publishEndpoints));
        return new BoundedKeyedSerialExecutor(
                Executors.newFixedThreadPool(workers, runnable -> {
                    Thread thread = new Thread(runnable, "ioc-sync-worker");
                    thread.setDaemon(false);
                    return thread;
                }),
                DEFAULT_SYNC_QUEUE_PER_ENDPOINT,
                new SyncKeyedExecutorObserver(healthState));
    }

    @Bean
    @ConditionalOnExpression("'${ioc.runtime.mode}' == 'daemon' && "
            + "'${ioc.sync.enabled:false}' == 'true' && "
            + "'${ioc.sync.publish.enabled:false}' == 'true' && "
            + "'${ioc.storage.service.type:disabled}' == 'jdbc'")
    public SliceCompletedPublishListener sliceCompletedPublishListener(
            ArtifactPublishUseCase useCase,
            @Qualifier("syncKeyedExecutor") KeyedSerialExecutor syncKeyedExecutor,
            ControlEventObserver observer,
            IocProperties props) {
        return new SliceCompletedPublishListener(
                useCase, syncKeyedExecutor, observer, publishTargets(props));
    }

    @Bean
    @ConditionalOnExpression("'${ioc.runtime.mode}' == 'daemon' && "
            + "'${ioc.sync.enabled:false}' == 'true' && "
            + "'${ioc.sync.fetch.enabled:false}' == 'true' && "
            + "'${ioc.storage.service.type:disabled}' == 'jdbc'")
    public RemoteChangeFetchListener remoteChangeFetchListener(
            RemoteFetchUseCase useCase,
            @Qualifier("syncKeyedExecutor") KeyedSerialExecutor syncKeyedExecutor,
            ControlEventObserver observer,
            SyncHealthState healthState,
            RemoteFetchInFlightRegistry inFlight) {
        return new RemoteChangeFetchListener(
                useCase, syncKeyedExecutor, observer, healthState, inFlight);
    }

    @Bean("syncHealthIndicator")
    @ConditionalOnExpression("'${ioc.runtime.mode}' == 'daemon' && "
            + "'${ioc.sync.enabled:false}' == 'true' && "
            + "('${ioc.sync.fetch.enabled:false}' == 'true' || "
            + "'${ioc.sync.publish.enabled:false}' == 'true') && "
            + "'${ioc.storage.service.type:disabled}' == 'jdbc'")
    public HealthIndicator syncHealthIndicator(
            SyncHealthState state,
            PublishLedger ledger,
            CompletedSliceCatalog catalog,
            @Qualifier("syncKeyedExecutor") KeyedSerialExecutor syncKeyedExecutor,
            ObjectProvider<SliceRetentionGuard> retentionGuard,
            IocProperties props) {
        return new SyncHealthIndicator(
                fetchSources(props), publishTargets(props), state, ledger, catalog,
                syncKeyedExecutor::snapshot,
                retentionGuard.getIfAvailable(() -> descriptor -> true));
    }

    private SmbEndpointSettings smbSettings(IocProperties.Sync.Endpoint endpoint) {
        IocProperties.Sync.Endpoint.Smb smb = endpoint.smb();
        char[] password = smb.password().toCharArray();
        try {
            return new SmbEndpointSettings(
                    endpoint.name(), smb.host(), smb.resolvedPort(), smb.share(), smb.domain(),
                    smb.username(), password,
                    encryptionPolicy(smb.resolvedEncryption()),
                    defaultDuration(smb.connectTimeout(), Duration.ofSeconds(10)),
                    defaultDuration(smb.requestTimeout(), Duration.ofSeconds(30)),
                    defaultDuration(smb.idleTimeout(), Duration.ofMinutes(5)));
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private SmbEncryptionPolicy encryptionPolicy(SmbEncryptionMode mode) {
        return switch (mode) {
            case DISABLED -> SmbEncryptionPolicy.DISABLED;
            case PREFERRED -> SmbEncryptionPolicy.PREFERRED;
            case REQUIRED -> SmbEncryptionPolicy.REQUIRED;
        };
    }

    private RetryPolicy syncRetryPolicy(IocProperties props) {
        IocProperties.Sync.Retry retry = props.sync().retry();
        return new RetryPolicy(
                retry.maxAttempts(), retry.backoff(), retry.multiplier(),
                retry.maxBackoff(), retry.jitter());
    }

    private List<RemoteFetchSource> fetchSources(IocProperties props) {
        return props.sync().fetch().sources().stream()
                .map(source -> new RemoteFetchSource(
                        source.name(), source.endpoint(), source.remotePath(),
                        source.include(), source.exclude()))
                .toList();
    }

    private List<RemoteFetchSource> changeNotifyFetchSources(IocProperties props) {
        return props.sync().fetch().sources().stream()
                .filter(source -> source.changeNotify().enabled())
                .map(source -> new RemoteFetchSource(
                        source.name(), source.endpoint(), source.remotePath(),
                        source.include(), source.exclude()))
                .toList();
    }

    private Map<String, Duration> fetchDebounces(IocProperties props) {
        return props.sync().fetch().sources().stream()
                .collect(Collectors.toUnmodifiableMap(
                        source -> source.name(),
                        source -> source.changeNotify().debounce()));
    }

    private List<PublishTarget> publishTargets(IocProperties props) {
        return props.sync().publish().targets().stream()
                .map(target -> new PublishTarget(
                        target.name(), target.endpoint(), target.remotePath(), target.exportProfile()))
                .toList();
    }

    private Duration defaultDuration(Duration configured, Duration fallback) {
        return configured == null ? fallback : configured;
    }
}
