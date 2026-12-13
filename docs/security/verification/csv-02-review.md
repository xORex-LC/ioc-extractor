# SD-CSV-02 · CSV recognition and preview

[Русская версия](../ru/verification/csv-02-review.md) · [SD-CSV-02](../requirements/SD-CSV-02.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-02)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · CSV adapter and import application

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#csv-02) · [THREAT-REGISTER](../THREAT-REGISTER.md#csv-02) · [RISK-REGISTER](../RISK-REGISTER.md#csv-02)

4–6 · [Design options](../requirements/SD-CSV-02.md#owners) · [Recovery](../requirements/SD-CSV-02.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Recognizer requires one allowed match. Commons CSV checks default ceilings of 1000000 rows, 512 columns and 1048576/8388608 characters per field/record. validate maps rows and returns counts and bounded codes.

[ImportValidateCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ImportValidateCommand.java), [DataframeImportValidationService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportValidationService.java), [DataframeImportRecognizer](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/contract/DataframeImportRecognizer.java), [CommonsCsvDelimitedRecordReader](../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/in/csv/CommonsCsvDelimitedRecordReader.java), [DelimitedInputLimitingReader](../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/in/csv/DelimitedInputLimitingReader.java), [DelimitedInputLimits](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/model/DelimitedInputLimits.java), [DataframeImportRowMapper](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/mapping/DataframeImportRowMapper.java), [DataframeImportStagingService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportStagingService.java)

Recognizer tests distinguish zero and multiple matches. Mapper tests reject whole branches on dangerous formulas. Import owns preview versus runtime comparisons.

[DataframeImportRecognizerTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/contract/DataframeImportRecognizerTest.java), [CommonsCsvDelimitedRecordReaderTest](../../../adapters/adapter-csv/src/test/java/com/iocextractor/adapter/in/csv/CommonsCsvDelimitedRecordReaderTest.java), [DataframeImportRowMapperTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/mapping/DataframeImportRowMapperTest.java)

**FIND-CSV-21** · Medium · CSV adapter and import application · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#csv-02) · [Return criteria](../requirements/SD-CSV-02.md#acceptance)

**FIND-CSV-23** · Medium · CSV adapter and import application · Mapper tests cover rejection only in part. Reader policy and end-to-end equivalence remain open. [G03](coverage-review.md#g03) · [B-03, C-01](../requirements/SD-CSV-02.md#acceptance)

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
