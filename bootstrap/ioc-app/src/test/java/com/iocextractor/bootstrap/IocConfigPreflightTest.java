package com.iocextractor.bootstrap;

import com.iocextractor.domain.model.IndicatorType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;
import org.springframework.validation.MapBindingResult;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class IocConfigPreflightTest {

    @Test
    void parserPreflightReportsInvalidExecutionAndDownloadDurationsTogether() {
        var invalid = new IocProperties.Source.ParserExecution(1, 256,
                Duration.ZERO, Duration.ofSeconds(2), Duration.ofSeconds(3), Duration.ofDays(2),
                Duration.ofSeconds(5), Duration.ofSeconds(2), Duration.ofSeconds(3), 100, 10, 67_108_864, 100);
        assertThat(fields(validate(withParserExecution(invalid)))).contains("source.execution.startupTimeout",
                "source.execution.cleanupTimeout", "source.execution.noProgressTimeout",
                "source.execution.downloadNoProgressTimeout");
    }

    @ParameterizedTest
    @CsvSource({
        "0, 2, readTimeout, downloadTimeout",
        "2, 0, noProgressTimeout, downloadNoProgressTimeout",
        "86401, 2, readTimeout, downloadTimeout"
    })
    void validatesEachDeadlineBeforeComparingItToItsPartner(long total, long idle,
            String parserField, String downloadField) {
        var execution = new IocProperties.Source.ParserExecution(1, 256, Duration.ofSeconds(1),
                Duration.ofSeconds(total), Duration.ofSeconds(idle), Duration.ofSeconds(1), Duration.ofSeconds(1),
                Duration.ofSeconds(total), Duration.ofSeconds(idle), 100, 10, 67_108_864, 100);

        assertThat(fields(validate(withParserExecution(execution))).stream()
                .filter(field -> field.startsWith("source.execution.")))
                .containsExactlyInAnyOrder("source.execution." + parserField, "source.execution." + downloadField);
    }

    @Test
    void acceptsEqualExecutionAndNoProgressDeadlinesAtTheMaximum() {
        Duration maximum = Duration.ofDays(1);
        var execution = new IocProperties.Source.ParserExecution(1, 256, maximum, maximum, maximum,
                maximum, maximum, maximum, maximum, 100, 10, 67_108_864, 100);

        assertThat(fields(validate(withParserExecution(execution))))
                .noneMatch(field -> field.startsWith("source.execution."));
    }

    @Test
    void leavesAnAbsentSourceSectionToBeanValidation() {
        assertThat(fields(validate(withSource(defaults(), null))))
                .noneMatch(field -> field.startsWith("source.execution."));
    }

    @Test
    void trustedTimeValidatesClockPolicyAndModeWithoutRequiringItWhenDisabled() {
        var disabled = new TrustedTimeProperties(false, null, null, null, null, 0, 0, null);
        var incomplete = new TrustedTimeProperties(true, null, null, null, null, 0, 0, null);
        assertThat(fields(validate(withTrustedTime(disabled, LifecycleValidityMode.DISABLED)))).isEmpty();
        assertThat(fields(validate(withTrustedTime(incomplete, LifecycleValidityMode.FIXED))))
                .contains("trustedTime");
        assertThat(fields(validate(withTrustedTime(trustedTime(null), LifecycleValidityMode.DISABLED))))
                .contains("trustedTime.enabled");
        assertThat(fields(validate(withTrustedTime(trustedTime(null), LifecycleValidityMode.FIXED)))).isEmpty();
    }

    @Test
    void trustedTimeRequiresApprovedPeersAndAnExplicitNumericResolverForNames() {
        var peer = new TrustedTimeProperties.Endpoint("time.example.", 123, "test-source");
        var loopback = new TrustedTimeProperties.Endpoint("127.0.0.1", 123, "test-source");
        assertThat(fields(validate(withTrustedTime(trustedTime(ntp(null, null)), LifecycleValidityMode.FIXED))))
                .contains("trustedTime");
        assertThat(fields(validate(withTrustedTime(trustedTime(ntp(List.of(peer), "resolver.example.")),
                LifecycleValidityMode.FIXED)))).contains("trustedTime");
        assertThat(fields(validate(withTrustedTime(trustedTime(ntp(List.of(peer), "bad:resolver")),
                LifecycleValidityMode.FIXED)))).contains("trustedTime");
        assertThat(trustedTime(ntp(List.of(peer), "127.0.0.1")).synchronization().orElseThrow().nameServer())
                .hasValueSatisfying(resolver -> assertThat(resolver.getAddress().isLoopbackAddress()).isTrue());
        assertThat(trustedTime(ntp(List.of(peer), "::1")).synchronization().orElseThrow().nameServer())
                .hasValueSatisfying(resolver -> assertThat(resolver.getAddress().isLoopbackAddress()).isTrue());
        assertThat(trustedTime(ntp(List.of(loopback), null)).synchronization().orElseThrow().nameServer()).isEmpty();
    }

    @Test
    void trustedTimeKeepsAConfigurationSnapshotAndRejectsAnIncompletePeer() {
        var peers = new java.util.ArrayList<TrustedTimeProperties.Endpoint>();
        peers.add(new TrustedTimeProperties.Endpoint("127.0.0.1", 123, "test-source"));
        var policy = ntp(peers, null);
        peers.clear();
        assertThat(policy.endpoints()).hasSize(1);
        assertThat(fields(validate(withTrustedTime(trustedTime(ntp(java.util.Collections.singletonList(null), null)),
                LifecycleValidityMode.FIXED)))).contains("trustedTime");
        assertThat(fields(validate(withTrustedTime(trustedTime(ntp(
                List.of(new TrustedTimeProperties.Endpoint(null, 123, "test-source")), null)),
                LifecycleValidityMode.FIXED)))).contains("trustedTime");
    }

    private TrustedTimeProperties trustedTime(TrustedTimeProperties.Ntp ntp) {
        return new TrustedTimeProperties(true, Duration.ofSeconds(30), Duration.ofMinutes(5),
                Duration.ofMillis(100), Duration.ofSeconds(1), 50, 500, ntp);
    }

    private TrustedTimeProperties.Ntp ntp(List<TrustedTimeProperties.Endpoint> peers, String resolver) {
        return new TrustedTimeProperties.Ntp(peers, resolver, 1, Duration.ofMillis(500),
                Duration.ofSeconds(2), Duration.ofSeconds(15), Duration.ofMinutes(1), Duration.ofMillis(50));
    }

    private IocProperties withTrustedTime(TrustedTimeProperties time, LifecycleValidityMode mode) {
        var defaults = defaults();
        var lifecycle = defaults.lifecycle();
        var validity = new IocProperties.Lifecycle.Validity(mode, Duration.ofHours(12), ExistingRecordsPolicy.REJECT);
        return new IocProperties(defaults.engine(), defaults.runtime(), defaults.storage(), defaults.source(),
                defaults.refang(), defaults.patterns(), defaults.classify(), defaults.sink(), defaults.pipeline(),
                defaults.ingestion(), defaults.artifactIdentity(), defaults.dataframeImport(), defaults.export(),
                defaults.sync(), defaults.maintenance(), new IocProperties.Lifecycle(validity,
                        lifecycle.historyRetention(), lifecycle.historyCleanupInterval(), lifecycle.receiptRetention(),
                        lifecycle.reconcile(), lifecycle.clock()), defaults.observability(), defaults.processing(), time);
    }

    private IocProperties withParserExecution(IocProperties.Source.ParserExecution execution) {
        var properties = defaults();
        var source = properties.source();
        return withSource(properties,
                new IocProperties.Source(source.type(), source.charset(), source.sectionMarkers(), source.parser(), execution));
    }

    private IocProperties withSource(IocProperties properties, IocProperties.Source source) {
        return new IocProperties(properties.engine(), properties.runtime(), properties.storage(),
                source,
                properties.refang(), properties.patterns(), properties.classify(), properties.sink(),
                properties.pipeline(), properties.ingestion(), properties.artifactIdentity(),
                properties.dataframeImport(), properties.export(), properties.sync(), properties.maintenance(),
                properties.lifecycle(), properties.observability(), properties.processing(), properties.trustedTime());
    }

    @Test
    void validates_csv_null_markers_and_delimiters_before_writing() {
        var source = defaults();
        for (String marker : List.of("N;A", "\"NULL\"", "N\rA", "N\nA")) {
            var csv = new IocProperties.Sink.Csv(";", "\"", marker, "UTF-8");
            var properties = withSink(source, new IocProperties.Sink(csv, source.sink().artifacts()));

            assertThat(fields(validate(properties))).contains("sink.csv");
        }
        var invalid = withSink(source, new IocProperties.Sink(
                new IocProperties.Sink.Csv(";", ";", "NULL", "UTF-8"), source.sink().artifacts()));
        assertThat(fields(validate(invalid))).contains("sink.csv");
        assertThat(fields(validate(withSink(source, new IocProperties.Sink(
                new IocProperties.Sink.Csv(";", "\"", "NULL", ""), source.sink().artifacts())))))
                .doesNotContain("sink.csv");
    }

    @Test
    void rejects_csv_grammar_that_cannot_delimit_records_or_fields() {
        var source = defaults();
        for (String[] syntax : List.of(new String[] {";;", "\""}, new String[] {";", "''"},
                new String[] {"\r", "\""}, new String[] {"\n", "\""},
                new String[] {";", "\r"}, new String[] {";", "\n"})) {
            var csv = new IocProperties.Sink.Csv(syntax[0], syntax[1], "NULL", "UTF-8");
            assertThat(fields(validate(withSink(source, new IocProperties.Sink(csv, source.sink().artifacts())))))
                    .contains("sink.csv");
        }
    }

    @Test
    void leaves_missing_csv_values_to_bean_validation_without_throwing() {
        var source = defaults();
        assertThat(fields(validate(withSink(source, null)))).doesNotContain("sink.csv");
        assertThat(fields(validate(withSink(source, new IocProperties.Sink(null, source.sink().artifacts())))))
                .doesNotContain("sink.csv");
        for (var csv : List.of(new IocProperties.Sink.Csv(null, "\"", "NULL", "UTF-8"),
                new IocProperties.Sink.Csv(";", null, "NULL", "UTF-8"),
                new IocProperties.Sink.Csv(";", "\"", null, "UTF-8"))) {
            assertThat(fields(validate(withSink(source, new IocProperties.Sink(csv, source.sink().artifacts())))))
                    .doesNotContain("sink.csv");
        }
    }

    @Test
    void supportsOnlyTheTypedRootAndIgnoresForeignTargets() {
        IocConfigPreflight preflight = new IocConfigPreflight();
        var errors = errors();

        preflight.validate("not ioc properties", errors);

        assertThat(preflight.supports(IocProperties.class)).isTrue();
        assertThat(preflight.supports(Object.class)).isFalse();
        assertThat(errors.hasErrors()).isFalse();
    }

    @Test
    void rejectsNonPositiveLifecycleDurationsAndParallelIngestion() {
        IocProperties source = defaults();
        IocProperties.Lifecycle invalidLifecycle = new IocProperties.Lifecycle(
                new IocProperties.Lifecycle.Validity(
                        LifecycleValidityMode.FIXED, Duration.ZERO, ExistingRecordsPolicy.REJECT),
                Duration.ZERO,
                Duration.ofSeconds(-1),
                Duration.ZERO,
                new IocProperties.Lifecycle.Reconcile(Duration.ZERO, 1),
                new IocProperties.Lifecycle.ClockSafety(Duration.ZERO, Duration.ofSeconds(-1)));
        IocProperties.Ingestion ingestion = new IocProperties.Ingestion(
                source.ingestion().dirs(), source.ingestion().patterns(), source.ingestion().detect(),
                source.ingestion().stability(), source.ingestion().retry(), source.ingestion().ledger(), 2);

        var errors = validate(withLifecycleAndIngestion(source, invalidLifecycle, ingestion));

        assertThat(fields(errors)).contains(
                "lifecycle.validity.fixedTtl",
                "lifecycle.historyRetention",
                "lifecycle.historyCleanupInterval",
                "lifecycle.receiptRetention",
                "lifecycle.reconcile.backstopInterval",
                "lifecycle.clock.maxBackwardSkew",
                "lifecycle.clock.maxClampDuration",
                "ingestion.concurrency");
    }

    @Test
    void rejectsExecutionWindowAndSourceBudgetThatCannotFitPrivateWorkspace() {
        var source = defaults();
        var original = source.ingestion();
        var invalid = new IocProperties.Ingestion(original.dirs(), original.patterns(), original.detect(),
                original.stability(), original.retry(), original.ledger(), 1,
                new IocProperties.Ingestion.Execution(3, 2, 1, Long.MAX_VALUE, Long.MAX_VALUE));
        assertThat(fields(validate(withLifecycleAndIngestion(source, source.lifecycle(), invalid))))
                .contains("ingestion.execution", "ingestion.execution.maxSourceBytes");
    }

    @ParameterizedTest
    @CsvSource({
            "0, 4, 64, 1000, 100",
            "3, 4, 64, 1000, 100",
            "2, 1, 64, 1000, 100",
            "2, 5, 4, 1000, 100",
            "2, 4, 257, 1000, 100",
            "2, 4, 64, 1000, 0",
            "2, 4, 64, 99, 100"
    })
    void rejectsEachInvalidDocumentAdmissionBound(int workers, int window, int pending,
            long pendingBytes, long sourceBytes) {
        var source = defaults();
        var original = source.ingestion();
        var ingestion = new IocProperties.Ingestion(original.dirs(), original.patterns(), original.detect(),
                original.stability(), original.retry(), original.ledger(), 1,
                new IocProperties.Ingestion.Execution(workers, window, pending, pendingBytes, sourceBytes));

        assertThat(fields(validate(withLifecycleAndIngestion(source, source.lifecycle(), ingestion))))
                .containsExactly("ingestion.execution");
    }

    @ParameterizedTest
    @CsvSource({"1, 1, 1", "2, 256, 256"})
    void acceptsInclusiveDocumentAdmissionAndSourcePinLimits(int workers, int window, int pending) {
        var source = defaults();
        var original = source.ingestion();
        long sourceBytes = source.processing().workspace().workspaceBytes() / 4;
        var ingestion = new IocProperties.Ingestion(original.dirs(), original.patterns(), original.detect(),
                original.stability(), original.retry(), original.ledger(), 1,
                new IocProperties.Ingestion.Execution(workers, window, pending, sourceBytes, sourceBytes));

        assertThat(validate(withLifecycleAndIngestion(source, source.lifecycle(), ingestion)).hasErrors()).isFalse();

        var oversized = new IocProperties.Ingestion(original.dirs(), original.patterns(), original.detect(),
                original.stability(), original.retry(), original.ledger(), 1,
                new IocProperties.Ingestion.Execution(workers, window, pending, sourceBytes + 1, sourceBytes + 1));
        assertThat(fields(validate(withLifecycleAndIngestion(source, source.lifecycle(), oversized))))
                .containsExactly("ingestion.execution.maxSourceBytes");
    }

    @Test
    void omittedDocumentExecutionBindsTheSupportedDefaults() {
        var source = defaults();
        var original = source.ingestion();
        var ingestion = new IocProperties.Ingestion(original.dirs(), original.patterns(), original.detect(),
                original.stability(), original.retry(), original.ledger(), 1, null);

        assertThat(ingestion.execution()).isEqualTo(IocProperties.Ingestion.Execution.defaults());
        assertThat(validate(withLifecycleAndIngestion(source, source.lifecycle(), ingestion)).hasErrors()).isFalse();
    }

    @Test
    void requiresFixedLifecycleWhenManagedImportIsEnabled() {
        IocProperties source = defaults();
        IocProperties.DataframeImport enabled = new IocProperties.DataframeImport(
                true,
                source.dataframeImport().sources(),
                source.dataframeImport().authorityProfiles(),
                source.dataframeImport().contracts(),
                source.dataframeImport().runtime());

        var errors = validate(withDataframeImport(source, enabled));

        assertThat(fields(errors)).contains("dataframeImport.enabled");
    }

    @Test
    void rejectsInvalidRetryEndpointAndSmbContracts() {
        IocProperties source = defaults();
        IocProperties.Sync.Endpoint missingSmb = new IocProperties.Sync.Endpoint(
                "shared", SyncTransport.SMB, null);
        IocProperties.Sync.Endpoint conflictingSmb = new IocProperties.Sync.Endpoint(
                "shared", SyncTransport.SMB,
                new IocProperties.Sync.Endpoint.Smb(
                        "host", null, "share", null, "user", "secret",
                        SmbEncryptionMode.REQUIRED, true,
                        Duration.ZERO, Duration.ofSeconds(-1), Duration.ZERO));
        IocProperties.Sync sync = new IocProperties.Sync(
                true,
                new IocProperties.Sync.Retry(0, Duration.ofSeconds(2), 0.5d, Duration.ofSeconds(1), false),
                List.of(missingSmb, conflictingSmb),
                source.sync().fetch(),
                source.sync().publish());

        var errors = validate(withSync(source, sync));

        assertThat(fields(errors)).contains(
                "sync.retry.maxAttempts",
                "sync.retry.multiplier",
                "sync.retry.maxBackoff",
                "sync.endpoints[0].smb",
                "sync.endpoints[1].name",
                "sync.endpoints[1].smb.encryption",
                "sync.endpoints[1].smb.connectTimeout",
                "sync.endpoints[1].smb.requestTimeout",
                "sync.endpoints[1].smb.idleTimeout");
    }

    @Test
    void rejectsNonPositiveRetryBoundsIndependently() {
        IocProperties source = defaults();
        IocProperties.Sync sync = new IocProperties.Sync(
                true,
                new IocProperties.Sync.Retry(1, Duration.ZERO, 1.0d, Duration.ofSeconds(-1), false),
                source.sync().endpoints(), source.sync().fetch(), source.sync().publish());

        var errors = validate(withSync(source, sync));

        assertThat(fields(errors)).contains("sync.retry.backoff", "sync.retry.maxBackoff");
    }

    @Test
    void leavesStructuralNullCollectionsToBeanValidationWithoutCrashing() {
        IocProperties source = defaults();
        IocProperties properties = new IocProperties(
                source.engine(), source.runtime(), source.storage(), source.source(), source.refang(),
                source.patterns(), source.classify(), new IocProperties.Sink(source.sink().csv(), null),
                source.pipeline(), source.ingestion(), new IocProperties.ArtifactIdentity(null),
                source.dataframeImport(),
                new IocProperties.Export(
                        source.export().enabled(), source.export().root(), source.export().trigger(), null,
                        source.export().retention()),
                new IocProperties.Sync(
                        source.sync().enabled(), source.sync().retry(), null,
                        new IocProperties.Sync.Fetch(false, Duration.ofMinutes(1), null),
                        new IocProperties.Sync.Publish(false, Duration.ofMinutes(1), null)),
                source.maintenance(), source.lifecycle(), source.observability(), source.processing(), source.trustedTime());

        var errors = validate(properties);

        assertThat(errors.hasErrors()).isFalse();
    }

    @Test
    void rejectsInvalidFetchAndPublishReferencesAndCadence() {
        IocProperties source = defaults();
        IocProperties.Sync.Fetch.Source firstSource = new IocProperties.Sync.Fetch.Source(
                "duplicate", "missing", "/incoming", List.of("*"), List.of(),
                new IocProperties.Sync.Fetch.Source.ChangeNotify(true, Duration.ZERO));
        IocProperties.Sync.Fetch.Source secondSource = new IocProperties.Sync.Fetch.Source(
                "duplicate", "missing", "/other", List.of("*"), List.of(), null);
        IocProperties.Sync.Publish.Target firstTarget = new IocProperties.Sync.Publish.Target(
                "duplicate", "missing", "/out", "missing-profile");
        IocProperties.Sync.Publish.Target secondTarget = new IocProperties.Sync.Publish.Target(
                "duplicate", "missing", "/other", "missing-profile");
        IocProperties.Sync sync = new IocProperties.Sync(
                true,
                source.sync().retry(),
                List.of(),
                new IocProperties.Sync.Fetch(true, Duration.ZERO, List.of(firstSource, secondSource)),
                new IocProperties.Sync.Publish(true, Duration.ZERO, List.of(firstTarget, secondTarget)));

        var errors = validate(withSync(source, sync));

        assertThat(fields(errors)).contains(
                "sync.fetch.interval",
                "sync.fetch.sources[0].endpoint",
                "sync.fetch.sources[0].changeNotify.debounce",
                "sync.fetch.sources[1].name",
                "sync.publish.interval",
                "sync.publish.targets[0].endpoint",
                "sync.publish.targets[0].exportProfile",
                "sync.publish.targets[1].name");
    }

    @Test
    void rejectsMalformedSinkArtifactsAndColumns() {
        IocProperties source = defaults();
        IocProperties.Sink.Artifact.Column value = new IocProperties.Sink.Artifact.Column(
                "value", "value", null, null, null, List.of());
        IocProperties.Sink.Artifact.Column duplicate = new IocProperties.Sink.Artifact.Column(
                "value", "value", null, null, null, List.of());
        IocProperties.Sink.Artifact.Column blank = new IocProperties.Sink.Artifact.Column(
                " ", "value", null, null, null, List.of());
        List<IocProperties.Sink.Artifact.Column> malformedColumns =
                new ArrayList<>(Arrays.asList(null, value, duplicate, blank));
        IocProperties.Sink.Artifact rootPath = new IocProperties.Sink.Artifact(
                "orphan", true, "/", List.of(IndicatorType.DOMAIN), List.of(), List.of(),
                new IocProperties.Sink.Artifact.Id(ArtifactIdStrategy.ASCENDING, IdStart.explicit(7)),
                malformedColumns);
        IocProperties.Sink.Artifact invalidPath = new IocProperties.Sink.Artifact(
                "orphan", true, "invalid\0path", List.of(IndicatorType.DOMAIN), List.of(), List.of(),
                null, List.of(value));
        IocProperties.Sink.Artifact noColumns = new IocProperties.Sink.Artifact(
                "no-columns", false, "output.csv", List.of(IndicatorType.DOMAIN), List.of(), List.of(),
                null, null);
        List<IocProperties.Sink.Artifact> artifacts = new ArrayList<>(Arrays.asList(
                null, rootPath, invalidPath, noColumns));
        IocProperties.Sink sink = new IocProperties.Sink(source.sink().csv(), artifacts);

        var errors = validate(withSink(source, sink));

        assertThat(fields(errors)).contains(
                "sink.artifacts[0]",
                "sink.artifacts[1].columns[0]",
                "sink.artifacts[1].columns[2].name",
                "sink.artifacts[1].path",
                "sink.artifacts[1].id.start",
                "sink.artifacts[2].name",
                "sink.artifacts[2].path",
                "sink.artifacts[1].name");
        assertThat(noColumns.hasPublicIdColumn()).isFalse();
    }

    @Test
    void rejectsMalformedIdentityDefinitionsAndMatchKeys() {
        IocProperties source = defaults();
        IocProperties.ArtifactIdentity.Artifact.MatchKey empty =
                new IocProperties.ArtifactIdentity.Artifact.MatchKey("duplicate", List.of());
        IocProperties.ArtifactIdentity.Artifact.MatchKey malformed =
                new IocProperties.ArtifactIdentity.Artifact.MatchKey(
                        "duplicate", new ArrayList<>(Arrays.asList("", "mask", "mask", "missing")));
        IocProperties.ArtifactIdentity.Artifact unknown =
                new IocProperties.ArtifactIdentity.Artifact(
                        "unknown", List.of("value"), ArtifactKeyMode.COMPOSITE, 1, null, null);
        IocProperties.ArtifactIdentity.Artifact masks =
                new IocProperties.ArtifactIdentity.Artifact(
                        "masks", new ArrayList<>(Arrays.asList("", "missing")),
                        ArtifactKeyMode.COMPOSITE, 1, "mask-row-v1",
                        new ArrayList<>(Arrays.asList(null, empty, malformed)));
        IocProperties.ArtifactIdentity.Artifact duplicateMasks =
                new IocProperties.ArtifactIdentity.Artifact(
                        "masks", List.of("mask"), ArtifactKeyMode.COMPOSITE, 1, "mask-row-v1", List.of());
        IocProperties.ArtifactIdentity identity = new IocProperties.ArtifactIdentity(
                new ArrayList<>(Arrays.asList(null, unknown, masks, duplicateMasks)));

        var errors = validate(withArtifactIdentity(source, identity));

        assertThat(fields(errors)).contains(
                "artifactIdentity.artifacts[0]",
                "artifactIdentity.artifacts[1].name",
                "artifactIdentity.artifacts[1].recordKey",
                "artifactIdentity.artifacts[2].keyColumns[0]",
                "artifactIdentity.artifacts[2].keyColumns[1]",
                "artifactIdentity.artifacts[2].matchKeys[0]",
                "artifactIdentity.artifacts[2].matchKeys[1].keyColumns",
                "artifactIdentity.artifacts[2].matchKeys[2].name",
                "artifactIdentity.artifacts[2].matchKeys[2].keyColumns[0]",
                "artifactIdentity.artifacts[2].matchKeys[2].keyColumns[2]",
                "artifactIdentity.artifacts[2].matchKeys[2].keyColumns[3]",
                "artifactIdentity.artifacts[3].name");
    }

    private MapBindingResult validate(IocProperties properties) {
        var errors = errors();
        new IocConfigPreflight().validate(properties, errors);
        return errors;
    }

    private MapBindingResult errors() {
        return new MapBindingResult(new LinkedHashMap<>(), "ioc");
    }

    private List<String> fields(MapBindingResult errors) {
        return errors.getFieldErrors().stream().map(error -> error.getField()).toList();
    }

    private IocProperties defaults() {
        try {
            var source = new YamlPropertySourceLoader()
                    .load("defaults", new ClassPathResource("application.yml")).getFirst();
            ApplicationConversionService conversionService = new ApplicationConversionService();
            conversionService.addConverter(String.class, IdStart.class, IdStart::parse);
            conversionService.addConverter(Number.class, IdStart.class, IdStart::from);
            return new Binder(ConfigurationPropertySources.from(source), null, conversionService)
                    .bind("ioc", Bindable.of(IocProperties.class))
                    .orElseThrow(() -> new IllegalStateException("default ioc properties did not bind"));
        } catch (Exception exception) {
            throw new IllegalStateException("failed to load default ioc properties", exception);
        }
    }

    private IocProperties withLifecycleAndIngestion(
            IocProperties source,
            IocProperties.Lifecycle lifecycle,
            IocProperties.Ingestion ingestion) {
        return copy(source, source.sink(), source.artifactIdentity(), source.dataframeImport(),
                source.sync(), lifecycle, ingestion);
    }

    private IocProperties withDataframeImport(
            IocProperties source,
            IocProperties.DataframeImport dataframeImport) {
        return copy(source, source.sink(), source.artifactIdentity(), dataframeImport,
                source.sync(), source.lifecycle(), source.ingestion());
    }

    private IocProperties withSync(IocProperties source, IocProperties.Sync sync) {
        return copy(source, source.sink(), source.artifactIdentity(), source.dataframeImport(),
                sync, source.lifecycle(), source.ingestion());
    }

    private IocProperties withSink(IocProperties source, IocProperties.Sink sink) {
        return copy(source, sink, source.artifactIdentity(), source.dataframeImport(),
                source.sync(), source.lifecycle(), source.ingestion());
    }

    private IocProperties withArtifactIdentity(
            IocProperties source,
            IocProperties.ArtifactIdentity artifactIdentity) {
        return copy(source, source.sink(), artifactIdentity, source.dataframeImport(),
                source.sync(), source.lifecycle(), source.ingestion());
    }

    private IocProperties copy(
            IocProperties source,
            IocProperties.Sink sink,
            IocProperties.ArtifactIdentity artifactIdentity,
            IocProperties.DataframeImport dataframeImport,
            IocProperties.Sync sync,
            IocProperties.Lifecycle lifecycle,
            IocProperties.Ingestion ingestion) {
        return new IocProperties(
                source.engine(), source.runtime(), source.storage(), source.source(), source.refang(),
                source.patterns(), source.classify(), sink, source.pipeline(), ingestion,
                artifactIdentity, dataframeImport, source.export(), sync, source.maintenance(),
                lifecycle, source.observability(), source.processing(), source.trustedTime());
    }
}
