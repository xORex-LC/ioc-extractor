package com.iocextractor.application.artifact.lifecycle;

import com.iocextractor.application.artifact.lifecycle.CanonicalArtifactConfirmation.RowSelection;
import com.iocextractor.application.port.out.artifact.RowSource;
import java.util.List;
import java.util.Objects;

/**
 * Prepared rows for one artifact recovered from a complete source receipt.
 *
 * @param artifactName stable artifact name
 * @param header public columns in write order
 * @param records repeatable prepared observations in their original order
 * @param rowSelection contract under which the observations were selected
 */
public record ConfirmationReceiptArtifact(String artifactName,
                                          List<String> header,
                                          RowSource<CanonicalRecordConfirmation> records,
                                          RowSelection rowSelection) {

    public ConfirmationReceiptArtifact {
        Objects.requireNonNull(artifactName, "artifactName");
        header = List.copyOf(Objects.requireNonNull(header, "header"));
        Objects.requireNonNull(records, "records");
        Objects.requireNonNull(rowSelection, "rowSelection");
        if (artifactName.isBlank() || header.isEmpty()) {
            throw new IllegalArgumentException("Receipt artifact identity and header are required");
        }
    }
    /** Creates a receipt projection whose rows have unique final keys. */
    public ConfirmationReceiptArtifact(String artifactName, List<String> header,
            RowSource<CanonicalRecordConfirmation> records) {
        this(artifactName, header, records, RowSelection.UNIQUE_KEYS);
    }

    public ConfirmationReceiptArtifact(String artifactName, List<String> header,
            List<CanonicalRecordConfirmation> records) {
        this(artifactName, header, RowSource.of(records));
    }
}
