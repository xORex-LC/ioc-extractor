package com.iocextractor;

import com.iocextractor.platform.etl.Stage;
import com.iocextractor.platform.events.ControlEvent;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.library.dependencies.SliceAssignment;
import com.tngtech.archunit.library.dependencies.SliceIdentifier;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Tag;

import java.io.Serializable;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * Enforces the architectural boundaries from docs/BOUNDARIES.md as failing
 * tests. Production classes only (tests excluded), so the rules guard the
 * shipped code, not the test scaffolding.
 */
@AnalyzeClasses(packages = "com.iocextractor", importOptions = ImportOption.DoNotIncludeTests.class)
@Tag("architecture")
class ArchitectureTest {

    @ArchTest
    static final ArchRule layers_point_inward = layeredArchitecture().consideringOnlyDependenciesInLayers()
            .layer("domain").definedBy("..domain..")
            .layer("application").definedBy("..application..")
            .layer("adapter").definedBy("..adapter..", "com.iocextractor.config.boot..")
            .layer("bootstrap").definedBy("..bootstrap..")
            .whereLayer("bootstrap").mayNotBeAccessedByAnyLayer()
            .whereLayer("adapter").mayOnlyBeAccessedByLayers("bootstrap")
            .whereLayer("application").mayOnlyBeAccessedByLayers("adapter", "bootstrap")
            .whereLayer("domain").mayOnlyBeAccessedByLayers("application", "adapter", "bootstrap");

    @ArchTest
    static final ArchRule parser_protocol_is_jdk_only = classes()
            .that().resideInAPackage("com.iocextractor.sourceprotocol..")
            .should().onlyDependOnClassesThat().resideInAnyPackage("java..", "com.iocextractor.sourceprotocol..");

    @ArchTest
    static final ArchRule parser_protocol_consumers_are_outer_components = noClasses()
            .that().resideOutsideOfPackages("com.iocextractor.sourceprotocol..",
                    "com.iocextractor.adapter.out.source.process..", "com.iocextractor.bootstrap.worker..")
            .should().dependOnClassesThat().resideInAPackage("com.iocextractor.sourceprotocol..");

    @ArchTest
    static final ArchRule domain_is_framework_free = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "org.apache..", "com.google.re2j..",
                    "info.picocli..", "com.google.common..", "org.slf4j..",
                    "ch.qos.logback..", "..platform.logging..", "com.iocextractor.observability..");

    @ArchTest
    static final ArchRule application_depends_only_inward = noClasses()
            .that().resideInAPackage("..application..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..adapter..", "..bootstrap..", "org.springframework..",
                    "org.slf4j..", "ch.qos.logback..", "..platform.logging..", "com.iocextractor.observability..");

    @ArchTest
    static final ArchRule camel_is_confined_to_adapters_and_bootstrap = noClasses()
            .that().resideInAnyPackage("..domain..", "..application..", "..platform..")
            .should().dependOnClassesThat().resideInAPackage("org.apache.camel..");

    @ArchTest
    static final ArchRule dataframe_import_core_is_framework_and_integration_free = noClasses()
            .that().resideInAnyPackage(
                    "..application.dataframeimport..",
                    "..application.port.in.dataframeimport..",
                    "..application.port.out.dataframeimport..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..adapter..", "..bootstrap..", "..application.pipeline.stage..",
                    "org.springframework..", "org.apache.commons.csv..",
                    "java.sql..", "javax.sql..", "org.sqlite..",
                    "com.hierynomus..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule diagnostics_core_is_framework_and_adapter_free = noClasses()
            .that().resideInAPackage("com.iocextractor.diagnostics..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "org.slf4j..", "ch.qos.logback..",
                    "..adapter..", "..bootstrap..", "..application.service..");

    @ArchTest
    static final ArchRule reusable_diagnostics_depends_only_on_itself_and_jdk = classes()
            .that().resideInAPackage("com.iocextractor.platform.diagnostics..")
            .should().onlyDependOnClassesThat().resideInAnyPackage(
                    "java..", "com.iocextractor.platform.diagnostics..");

    @ArchTest
    static final ArchRule reusable_logging_depends_only_on_itself_jdk_and_slf4j = classes()
            .that().resideInAPackage("com.iocextractor.platform.logging..")
            .should().onlyDependOnClassesThat().resideInAnyPackage(
                    "java..", "com.iocextractor.platform.logging..", "org.slf4j..");

    @ArchTest
    static final ArchRule reusable_configuration_depends_only_on_itself_jdk_and_spring = classes()
            .that().resideInAPackage("com.iocextractor.config.boot..")
            .should().onlyDependOnClassesThat().resideInAnyPackage(
                    "java..", "com.iocextractor.config.boot..", "org.springframework..");

    @ArchTest
    static final ArchRule configuration_inspection_stays_outside_framework_free_layers = noClasses()
            .that().resideInAnyPackage(
                    "..domain..", "..processing..", "..application..", "..platform..",
                    "..diagnostics..", "..observability..")
            .should().dependOnClassesThat().resideInAPackage("com.iocextractor.config.boot..");

    @ArchTest
    static final ArchRule domain_does_not_depend_on_diagnostics_delivery = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..diagnostics.sink..", "..diagnostics.render..");

    @ArchTest
    static final ArchRule platform_etl_is_generic_and_framework_free = noClasses()
            .that().resideInAPackage("..platform.etl..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..domain..", "..application..", "..adapter..", "..bootstrap..",
                    "..observability..", "..platform.logging..", "org.springframework..", "org.slf4j..",
                    "ch.qos.logback..", "info.picocli..", "org.apache.tika..",
                    "org.apache.commons.csv..");

    @ArchTest
    static final ArchRule platform_events_is_framework_free_and_not_a_broker = noClasses()
            .that().resideInAPackage("..platform.events..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..domain..", "..application..", "..adapter..", "..bootstrap..",
                    "..platform.concurrent..", "..platform.logging..", "..observability..",
                    "org.springframework..", "org.slf4j..",
                    "ch.qos.logback..", "java.io..", "com.fasterxml.jackson..",
                    "org.springframework.integration..", "org.springframework.amqp..",
                    "org.apache.kafka..", "com.rabbitmq..", "jakarta.jms..",
                    "javax.jms..", "org.apache.camel..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule events_spring_depends_only_on_contracts_jdk_spring_and_slf4j = classes()
            .that().resideInAPackage("com.iocextractor.adapter.out.events.spring..")
            .should().onlyDependOnClassesThat().resideInAnyPackage(
                    "java..", "com.iocextractor.adapter.out.events.spring..",
                    "com.iocextractor.platform.events..", "org.springframework.context..", "org.slf4j..");

    @ArchTest
    static final ArchRule control_events_are_not_serializable = noClasses()
            .that().implement(ControlEvent.class)
            .should().beAssignableTo(Serializable.class)
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule keyed_execution_is_not_part_of_platform_events = noClasses()
            .that().resideInAPackage("..platform.events..")
            .should().haveSimpleNameContaining("KeyedSerialExecutor")
            .orShould().haveSimpleNameContaining("SingleFlight")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule platform_concurrency_is_framework_free_and_event_free = noClasses()
            .that().resideInAPackage("..platform.concurrent..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..domain..", "..application..", "..adapter..", "..bootstrap..",
                    "..platform.events..", "..platform.logging..", "..observability..",
                    "org.springframework..", "org.slf4j..",
                    "ch.qos.logback..", "com.fasterxml.jackson..",
                    "org.springframework.integration..", "org.springframework.amqp..",
                    "org.apache.kafka..", "com.rabbitmq..", "jakarta.jms..",
                    "javax.jms..", "org.apache.camel..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule core_does_not_use_spring_event_types = noClasses()
            .that().resideInAnyPackage("..domain..", "..application..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework.context..");

    @ArchTest
    static final ArchRule application_pipeline_is_framework_and_adapter_free = noClasses()
            .that().resideInAPackage("..application.pipeline..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "org.slf4j..", "ch.qos.logback..",
                    "info.picocli..", "org.apache.tika..", "org.apache.commons.csv..",
                    "..adapter..", "..bootstrap..");

    @ArchTest
    static final ArchRule storage_mechanism_types_stay_in_adapters_and_bootstrap = noClasses()
            .that().resideOutsideOfPackages("..adapter..", "..bootstrap..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "java.sql..", "javax.sql..", "org.springframework.jdbc..",
                    "org.springframework.transaction..", "org.sqlite..", "com.zaxxer.hikari..");

    @ArchTest
    static final ArchRule remote_transport_types_stay_in_adapters_and_bootstrap = noClasses()
            .that().resideOutsideOfPackages("..adapter..", "..bootstrap..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "com.hierynomus.smbj..", "com.hierynomus.msfscc..", "com.hierynomus.msdtyp..",
                    "com.hierynomus.protocol..", "com.hierynomus.smb..");

    @ArchTest
    static final ArchRule domain_does_not_depend_on_application_pipeline = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage("..application.pipeline..");

    @ArchTest
    static final ArchRule adapters_do_not_depend_on_concrete_pipeline_stages = noClasses()
            .that().resideInAPackage("..adapter..")
            .should().dependOnClassesThat().resideInAnyPackage("..application.pipeline.stage..");

    @ArchTest
    static final ArchRule streaming_snapshot_reader_does_not_materialize_canonical_artifacts = noClasses()
            .that().haveSimpleName("JdbcSnapshotSliceReader")
            .should().dependOnClassesThat().haveSimpleName("CanonicalArtifact");

    @ArchTest
    static final ArchRule slice_writer_owns_no_jdbc_or_materialized_repository_model = noClasses()
            .that().resideInAPackage("..adapter.out.sink.csv..")
            .and().haveSimpleNameContaining("Slice")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "java.sql..", "javax.sql..", "..adapter.out.store.jdbc..")
            .orShould().dependOnClassesThat().haveSimpleName("CanonicalArtifact");

    @ArchTest
    static final ArchRule jackson_manifest_mapping_stays_in_its_adapter = noClasses()
            .that().resideOutsideOfPackages(
                    "..adapter.out.manifest.json..",
                    "..adapter.in.cli..",
                    "..bootstrap..")
            .should().dependOnClassesThat().resideInAnyPackage("com.fasterxml.jackson..");

    @ArchTest
    static final ArchRule concrete_pipeline_stages_do_not_own_pipeline_order = noClasses()
            .that().resideInAPackage("..application.pipeline.stage..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..platform.etl.Pipeline",
                    "..platform.etl.PipelineRunner");

    @ArchTest
    static final ArchRule concrete_pipeline_stages_implement_stage = classes()
            .that().resideInAPackage("..application.pipeline.stage..")
            .and().haveSimpleNameEndingWith("Stage")
            .should().implement(Stage.class);

    @ArchTest
    static final ArchRule logging_diagnostic_sink_is_outside_diagnostics_core = noClasses()
            .that().resideInAPackage("com.iocextractor.diagnostics..")
            .should().haveSimpleName("LoggingDiagnosticSink");

    @ArchTest
    static final ArchRule observability_does_not_depend_on_business_or_adapters = noClasses()
            .that().resideInAPackage("..observability..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..domain..", "..adapter..", "..bootstrap..");

    @ArchTest
    static final ArchRule ports_are_interfaces = classes()
            .that().resideInAPackage("..application.port..")
            .and().haveSimpleNameNotEndingWith("Command")
            .and().haveSimpleNameNotEndingWith("Result")
            .should().beInterfaces();

    // ING-6: source-key / partition-wrapper concerns stay inside ingest. Neither the
    // domain nor the generic extraction pipeline may depend on ingest packages, so a
    // SourceKey can only reach the core as opaque Envelope metadata.
    @ArchTest
    static final ArchRule domain_does_not_depend_on_ingest = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage("..ingest..");

    @ArchTest
    static final ArchRule extraction_pipeline_does_not_depend_on_ingest = noClasses()
            .that().resideInAPackage("..application.pipeline..")
            .should().dependOnClassesThat().resideInAnyPackage("..ingest..");

    @ArchTest
    static final ArchRule no_package_cycles = slices()
            .assignedFrom(new SliceAssignment() {
                @Override
                public SliceIdentifier getIdentifierOf(JavaClass type) {
                    var parts = type.getPackageName().split("\\.");
                    if (parts.length < 3) {
                        return SliceIdentifier.ignore();
                    }
                    // Platform modules have independent ownership; collapsing them
                    // hides their actual dependency direction behind one large slice.
                    return SliceIdentifier.of(parts[2].equals("platform") && parts.length > 3
                            ? parts[2] + "." + parts[3] : parts[2]);
                }

                @Override
                public String getDescription() {
                    return "top-level packages and individual platform subsystems";
                }
            })
            .should().beFreeOfCycles();
}
