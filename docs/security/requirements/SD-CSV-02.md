# SD-CSV-02 · CSV recognition and preview

[Русская версия](../ru/requirements/SD-CSV-02.md) · [Review](../verification/csv-02-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-02)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-14 · SI-2 · 440b1d51 |
| Owner for all clauses | CSV adapter and import application |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#csv-02) · [RISK-REGISTER](../RISK-REGISTER.md#csv-02) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B1 B5 · Operator file via import validate or daemon snapshot C1/S3 → source contract → typed rows. Only staged runtime rows reach C3.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-CSV-02.1 | TRUST · MUST · High | RISK-CSV-21 | Reject ambiguous, missing or duplicate canonical headers including aliases before mapping. Never use preview as admission. |
| SD-CSV-02.2 | RES · MUST · High | RISK-CSV-22 | Enforce decoding, widths and limits before accepting a record. Stop structural failure without promotion. |
| SD-CSV-02.3 | TRUST · MUST · High | RISK-CSV-23 | Apply the same formula policy in preview and import to the value after transforms. Permit machine-only-preserve only with explicit source authority and an exclusively machine destination. |

<a id="owners"></a>
## 3. Responsibilities and options

Keep preview advisory. Reusing its result would save work but require immutable identity. Import owner must define formula exceptions with E1 consumers.

The source owner grants preservation only for named machine profiles. The adapter checks policy after mapping. The recipient prevents spreadsheet reuse or qualifies a separate representation. Prefer rejection when the intended reader is unknown.

<a id="failure"></a>
## 4. Failure and recovery

Reject structural failures. Keep preview separate from delivery even during concurrent validation. Reuse only matching pinned evidence on restart.

Contract → mapping → CSV reader. Deny unauthorized preservation at configuration. Under `reject`, a prohibited field rejects the whole logical row. `accept-valid` allows the remaining valid rows. `reject-delivery` excludes all business changes but can leave a receipt. Do not silently rewrite an IOC.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [ImportValidateCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ImportValidateCommand.java), [DataframeImportValidationService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportValidationService.java), [DataframeImportRecognizer](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/contract/DataframeImportRecognizer.java), [DataframeImportRowMapper](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/mapping/DataframeImportRowMapper.java) | [DataframeImportRecognizerTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/contract/DataframeImportRecognizerTest.java), [DataframeImportRowMapperTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/mapping/DataframeImportRowMapperTest.java) | B-01, C-01 |
| .2 | [CommonsCsvDelimitedRecordReader](../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/in/csv/CommonsCsvDelimitedRecordReader.java), [DelimitedInputLimitingReader](../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/in/csv/DelimitedInputLimitingReader.java), [DelimitedInputLimits](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/model/DelimitedInputLimits.java), [DataframeImportStagingService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportStagingService.java) | [CommonsCsvDelimitedRecordReaderTest](../../../adapters/adapter-csv/src/test/java/com/iocextractor/adapter/in/csv/CommonsCsvDelimitedRecordReaderTest.java) | B-02, C-01 |
| .3 | [G03](../verification/csv-02-review.md#g03) · DataframeImportCatalogCompiler, DataframeImportRowMapper | One local contract compared. Verify every reader. | B-03, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-02) · [Controls, tests and limits](../verification/csv-02-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Compare preview and staging for reordered and aliased headers. Require the same fingerprint. Reject missing or duplicate canonical headers and zero or multiple matches. Compare input, ledgers, canonical state and projections before and after CLI startup and validation. |
| B-02 | .2 | Check quoted records and exact limits. Refuse malformed encoding, short or extra width after a valid record and each limit exceeded by one. Verify no partial business rows and successful processing of the next valid file. |
| B-03 | .3 | Compare preview and staging on raw and transformed fields. Cover whitespace, each of = + - @, a prefix exposed by a transform, neutral text and both authority states. Verify exact permitted values. Compare both row policies against final receipts and business changes. Preview must leave input and import state intact. Distinguish storage initialization at CLI startup. |
| C-01 | All | Operations compares CLI and daemon catalogs and verifies unchanged input during preview. Separate D3 from C1. Inventory access and actual readers of originals, snapshots, terminal and quarantine copies and E1–E3. Exclude spreadsheets until separately qualified. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/csv-02-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-13 · Proposed .3 and B-03. Extend C-01. Approval pending.

2026-12-14 · Refined B-01 and B-02 after the [local review](../verification/csv-02-review.md#local). Approval pending.
