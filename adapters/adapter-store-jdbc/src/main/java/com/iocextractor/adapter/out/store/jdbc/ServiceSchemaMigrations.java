package com.iocextractor.adapter.out.store.jdbc;

import com.iocextractor.common.IocExtractorException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Versioned schema migrations for the service storage context.
 */
public final class ServiceSchemaMigrations {

    private static final String V1 = "com/iocextractor/adapter/out/store/jdbc/service/v1__service_schema.sql";
    private static final String V2 = "com/iocextractor/adapter/out/store/jdbc/service/v2__run_ledger.sql";
    private static final String V3 = "com/iocextractor/adapter/out/store/jdbc/service/v3__drop_legacy_ingestion_child_table.sql";
    private static final String V4 = "com/iocextractor/adapter/out/store/jdbc/service/v4__ingest_run_ledger.sql";
    private static final String V5 = "com/iocextractor/adapter/out/store/jdbc/service/v5__export_state.sql";
    private static final String V6 = "com/iocextractor/adapter/out/store/jdbc/service/v6__sync_ledgers.sql";
    private static final String V7 = "com/iocextractor/adapter/out/store/jdbc/service/v7__publish_reconcile_index.sql";
    private static final String V8 = "com/iocextractor/adapter/out/store/jdbc/service/v8__ingestion_observation_identity.sql";
    private static final String V9 = "com/iocextractor/adapter/out/store/jdbc/service/v9__managed_dataframe_import.sql";
    private static final String V10 = "com/iocextractor/adapter/out/store/jdbc/service/v10__document_admission_journal.sql";
    private static final String V11 = "com/iocextractor/adapter/out/store/jdbc/service/v11__import_observation_reservation.sql";
    private static final String V12 = "com/iocextractor/adapter/out/store/jdbc/service/v12__document_processing_policy.sql";
    private static final String V13 = "com/iocextractor/adapter/out/store/jdbc/service/v13__export_profile_single_flight.sql";

    private static final String V14 = "com/iocextractor/adapter/out/store/jdbc/service/v14__document_execution_admission.sql";
    private static final String V15 = "com/iocextractor/adapter/out/store/jdbc/service/v15__source_scoped_remote_fetch.sql";

    private static final String V16 = "com/iocextractor/adapter/out/store/jdbc/service/v16__document_rejection.sql";

    private static final String V17 = "com/iocextractor/adapter/out/store/jdbc/service/v17__remove_unscoped_remote_fetch.sql";

    private static final String V18 = "com/iocextractor/adapter/out/store/jdbc/service/v18__document_run_recovery.sql";

    private static final String V19 = "com/iocextractor/adapter/out/store/jdbc/service/v19__document_parser_attempt.sql";

    private ServiceSchemaMigrations() {
    }

    public static List<SqliteSchemaMigration> sqlite() {
        return List.of(
                new SqliteSchemaMigration(1, "service schema", resource(V1)),
                new SqliteSchemaMigration(2, "run ledger", resource(V2)),
                new SqliteSchemaMigration(3, "drop legacy ingestion child table", resource(V3)),
                new SqliteSchemaMigration(4, "ingest run ledger", resource(V4)),
                new SqliteSchemaMigration(5, "export state", resource(V5)),
                new SqliteSchemaMigration(6, "sync ledgers", resource(V6)),
                new SqliteSchemaMigration(7, "publish reconcile index", resource(V7)),
                new SqliteSchemaMigration(8, "ingestion observation identity", resource(V8)),
                new SqliteSchemaMigration(9, "managed dataframe import", resource(V9)),
                new SqliteSchemaMigration(10, "document admission journal", resource(V10)),
                new SqliteSchemaMigration(11, "import observation reservation", resource(V11)),
                new SqliteSchemaMigration(12, "document processing policy", resource(V12)),
                new SqliteSchemaMigration(13, "export profile single-flight", resource(V13)),
                new SqliteSchemaMigration(14, "document execution admission", resource(V14)),
                new SqliteSchemaMigration(15, "source-scoped remote fetch", resource(V15)),
                new SqliteSchemaMigration(16, "document rejection", resource(V16)),
                new SqliteSchemaMigration(17, "remove unscoped remote fetch", resource(V17)),
                new SqliteSchemaMigration(18, "document run recovery", resource(V18)),
                new SqliteSchemaMigration(19, "document parser attempt", resource(V19)));
    }

    private static String resource(String name) {
        ClassLoader loader = ServiceSchemaMigrations.class.getClassLoader();
        try (var input = loader.getResourceAsStream(name)) {
            if (input == null) {
                throw new IocExtractorException("Missing schema migration resource: " + name);
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IocExtractorException("Failed to read schema migration resource: " + name, e);
        }
    }
}
