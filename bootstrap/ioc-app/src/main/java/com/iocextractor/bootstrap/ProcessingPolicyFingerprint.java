package com.iocextractor.bootstrap;

import com.iocextractor.adapter.in.csv.CsvImportValueValidatorRegistry;
import com.iocextractor.application.artifact.FingerprintFraming;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.RecordComponent;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.temporal.TemporalAmount;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;

/** Stable identity of every configured input that can alter prepared canonical rows. */
final class ProcessingPolicyFingerprint {

    private static final String POLICY_EPOCH = "processing-policy:v4";
    private static final String DOCUMENT_ROUTE_SEMANTICS = "document-route:v2";
    private static final String PROCESSED_IMPORT_ROUTE_SEMANTICS = "processed-import-route:v1";
    private static final String EXACT_PARSE_SEMANTICS = "exact-indicator-parser:v1";
    private static final String HOST_DERIVATION_SEMANTICS = "network-host-derivation:v1";

    private ProcessingPolicyFingerprint() {
    }

    static String from(IocProperties properties) {
        Objects.requireNonNull(properties, "properties");
        MessageDigest digest = sha256();
        add(digest, POLICY_EPOCH);
        add(digest, DOCUMENT_ROUTE_SEMANTICS);
        add(digest, PROCESSED_IMPORT_ROUTE_SEMANTICS);
        add(digest, EXACT_PARSE_SEMANTICS);
        add(digest, HOST_DERIVATION_SEMANTICS);
        add(digest, "document-source:streamed-html-sax-docx:v1");
        addValue(digest, properties.processing().workspace().maximumRowBytes());
        addValue(digest, properties.processing().workspace().maximumFieldBytes());
        addValue(digest, properties.source());
        addValue(digest, properties.refang());
        addValue(digest, properties.engine());
        addValue(digest, properties.patterns());
        addValue(digest, properties.classify());
        addValue(digest, properties.sink());
        addValue(digest, properties.pipeline());
        addValue(digest, properties.artifactIdentity());
        addValue(digest, properties.processing());
        return HexFormat.of().formatHex(digest.digest());
    }

    static String forDocumentAcceptance(IocProperties properties) {
        var digest = sha256();
        var source = properties.source();
        add(digest, "document-acceptance:v1");
        addValue(digest, source.parser());
        addValue(digest, source.execution().readTimeout());
        addValue(digest, source.execution().noProgressTimeout());
        addValue(digest, source.execution().scratchBytes());
        addValue(digest, source.execution().scratchFiles());
        addValue(digest, properties.ingestion().execution().maxSourceBytes());
        return HexFormat.of().formatHex(digest.digest());
    }

    static String forImport(IocProperties properties) {
        MessageDigest digest = sha256();
        add(digest, from(properties));
        add(digest, CsvImportValueValidatorRegistry.semanticRevision());
        return HexFormat.of().formatHex(digest.digest());
    }

    private static void addValue(MessageDigest digest, Object value) {
        if (value == null) {
            add(digest, null);
            return;
        }
        if (value instanceof IdStart idStart) {
            add(digest, idStart.normalized());
            return;
        }
        if (value instanceof IocProperties.Sink.Artifact.Column column) {
            add(digest, "column:v2");
            add(digest, column.name());
            add(digest, column.from());
            add(digest, column.value());
            add(digest, column.type());
            addValue(digest, column.transform());
            if (column.whenType() == null && column.whenTypes() == null) {
                add(digest, "types:any");
            } else {
                var types = new ArrayList<String>();
                if (column.whenType() != null) {
                    types.add(column.whenType().name());
                }
                if (column.whenTypes() != null) {
                    column.whenTypes().forEach(type -> types.add(type.name()));
                }
                types.sort(String::compareTo);
                addValue(digest, types);
            }
            if (column.when() == null) {
                add(digest, "conditions:any");
            } else {
                var conditions = new ArrayList<>(column.when());
                conditions.sort(String::compareTo);
                addValue(digest, conditions);
            }
            return;
        }
        if (value instanceof Enum<?> enumValue) {
            add(digest, enumValue.name());
            return;
        }
        if (value instanceof CharSequence || value instanceof Number
                || value instanceof Boolean || value instanceof TemporalAmount) {
            add(digest, value.toString());
            return;
        }
        if (value instanceof Map<?, ?> map) {
            var entries = new ArrayList<>(map.entrySet());
            entries.sort(Comparator.comparing(entry -> Objects.toString(entry.getKey())));
            add(digest, "map:" + entries.size());
            entries.forEach(entry -> {
                addValue(digest, entry.getKey());
                addValue(digest, entry.getValue());
            });
            return;
        }
        if (value instanceof Iterable<?> iterable) {
            var items = new ArrayList<>();
            iterable.forEach(items::add);
            add(digest, "list:" + items.size());
            items.forEach(item -> addValue(digest, item));
            return;
        }
        if (value instanceof IocProperties.Source source) {
            // Preserve the framing of existing document receipts and sealed managed CSV stages.
            add(digest, value.getClass().getName());
            add(digest, "type");
            addValue(digest, source.type());
            add(digest, "charset");
            addValue(digest, source.charset());
            add(digest, "sectionMarkers");
            addValue(digest, source.sectionMarkers());
            return;
        }
        if (value instanceof IocProcessingProperties processing) {
            add(digest, value.getClass().getName());
            add(digest, "documentPlan");
            addValue(digest, processing.documentPlan());
            add(digest, "plans");
            addValue(digest, processing.plans());
            return;
        }
        if (value.getClass().isRecord()) {
            add(digest, value.getClass().getName());
            for (RecordComponent component : value.getClass().getRecordComponents()) {
                add(digest, component.getName());
                addValue(digest, invoke(component, value));
            }
            return;
        }
        add(digest, value.getClass().getName());
        add(digest, value.toString());
    }

    private static Object invoke(RecordComponent component, Object value) {
        try {
            return component.getAccessor().invoke(value);
        } catch (IllegalAccessException | InvocationTargetException failure) {
            throw new IllegalStateException(
                    "Cannot fingerprint configuration component: " + component.getName(), failure);
        }
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private static void add(MessageDigest digest, String value) {
        FingerprintFraming.addNullable(digest, value);
    }
}
