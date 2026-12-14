# SD-CSV-02 · CSV recognition and preview

[Русская версия](../ru/verification/csv-02-review.md) · [SD-CSV-02](../requirements/SD-CSV-02.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-02)

1 · Retrospective review of existing controls · SI-2 · 2026-12-14 · 440b1d51 · CSV adapter and import application

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#csv-02) · [THREAT-REGISTER](../THREAT-REGISTER.md#csv-02) · [RISK-REGISTER](../RISK-REGISTER.md#csv-02)

4–6 · [Design options](../requirements/SD-CSV-02.md#owners) · [Recovery](../requirements/SD-CSV-02.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Recognizer requires one allowed match. Commons CSV checks default ceilings of 1000000 rows, 512 columns and 1048576/8388608 characters per field/record. validate maps rows and returns counts and bounded codes.

[ImportValidateCommand](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ImportValidateCommand.java), [DataframeImportValidationService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportValidationService.java), [DataframeImportRecognizer](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/contract/DataframeImportRecognizer.java), [CommonsCsvDelimitedRecordReader](../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/in/csv/CommonsCsvDelimitedRecordReader.java), [DelimitedInputLimitingReader](../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/in/csv/DelimitedInputLimitingReader.java), [DelimitedInputLimits](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/model/DelimitedInputLimits.java), [DataframeImportRowMapper](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/mapping/DataframeImportRowMapper.java), [DataframeImportStagingService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportStagingService.java)

Recognizer tests distinguish zero and multiple matches. Mapper tests cover rejection of a logical row.

[DataframeImportRecognizerTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/contract/DataframeImportRecognizerTest.java), [CommonsCsvDelimitedRecordReaderTest](../../../adapters/adapter-csv/src/test/java/com/iocextractor/adapter/in/csv/CommonsCsvDelimitedRecordReaderTest.java), [DataframeImportRowMapperTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/mapping/DataframeImportRowMapperTest.java)

**FIND-CSV-21** · Medium · CSV adapter and import application · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#csv-02) · [Return criteria](../requirements/SD-CSV-02.md#acceptance)

**FIND-CSV-23** · Medium · CSV adapter and import application · Local equivalence covers one contract. Reader restrictions remain unverified. [G03](#g03) · [B-03, C-01](../requirements/SD-CSV-02.md#acceptance)

<a id="g03"></a>
### G03 · One CSV, two intake paths and several readers

2026-12-13 · `440b1d51` · SI-2 · Local Spring contexts, separate roots, identical bytes. The [installation template](../../../packaging/templates/application.yml) disables managed import and has no configured sources. For this comparison we enabled a local `processed` contract (`host-masks-v1`) and supplied seven distinct hosts. The document inbox completed one run, extracted seven masks with null `source` and created no import delivery or receipt. It treats the CSV as document text.

For managed import we varied the `source` field. Four values began with `=`, `+`, `-` or `@` after optional whitespace. Removing `Tag ` exposed a fifth prefix. The controls were plain text and quoted Cyrillic text containing a delimiter and quotes. The [catalog compiler](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/contract/DataframeImportCatalogCompiler.java) refused preservation without the source grant. With valid configurations, preview and staging agreed on the contract fingerprint and row counts within each run.

| Formula and row policies | Preview and staging, accepted / rejected | Terminal result | Receipt, accepted / rejected | Changes to masks |
| --- | --- | --- | --- | --- |
| `reject` + `accept-valid` | 2 / 5 | `COMPLETED_WITH_ERRORS` | 2 / 5 | 2 |
| `reject` + `reject-delivery` | 2 / 5 | `REJECTED` | 0 / 7 | 0 |
| Authorized `machine-only-preserve` + `accept-valid` | 7 / 0 | `SUCCEEDED` | 7 / 0 | 7 |

Before admission, preview left input bytes unchanged and created no delivery, receipt or mask. For the two `accept-valid` runs we also repeated `import validate` via CLI. Exit codes were 3 and 0 respectively. Fingerprints and counts matched. Logical dataframe dumps stayed equal while SQLite headers changed. [Starting the CLI](../../../docs/guides/dataframe-import.md) can initialize storage. Preview does not decide admission, duplicate reduction or final mutation counts.

In both `accept-valid` runs the snapshot and terminal `source.csv` retained all seven original rows, including rejected text. An independent strict CSV parser recovered the exact canonical `(mask, source)` pairs from the mutable projection and the `reputation-lists` slice. We checked membership, artifact hashes and the manifest digest against `_SUCCESS`. [Publication](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/ArtifactPublishService.java) passes files to [SMB](../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbFileTransport.java) without cell conversion. An existing matching marker can end delivery without rereading remote content.

**Recommendation.** Keep `reject` as the default. Limit preservation to explicitly authorized machine recipients. Inventory readers of originals, snapshots, terminal and quarantine copies as well as E1–E3. Keep spreadsheet use outside the profile pending [separate qualification](../../../docs/known-issues/OUT-2.md). This comparison covers one mapping. It did not exercise a spreadsheet, live E3, recipient access or all mappings. The source grant alone cannot establish how a recipient opens a file.

<a id="local"></a>
### Recognition and staging · 2026-12-14 · 440b1d51

Using one synthetic catalog, we validated each file and separately staged a snapshot of the same bytes. [DataframeImportRecognizer](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/contract/DataframeImportRecognizer.java#L32) requires a single allowed plan. [CommonsCsvDelimitedRecordReader](../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/in/csv/CommonsCsvDelimitedRecordReader.java#L40) enforces record structure.

| Inputs | Both paths |
| --- | --- |
| Standard, reordered or aliased headers, quoted separator with escaped quote and newline, field of 1,048,576 ASCII characters | Five accepted, one row each with the same contract fingerprint |
| Alias plus original, missing header, two matching plans, malformed UTF-8, short or extra row width after a valid row, field one character over | Seven refused. Malformed input can fail during recognition before row diagnostics. |

Four separate managed deliveries with duplicate headers, malformed encoding or either width error ended `REJECTED` without masks or commit receipts. The next valid delivery succeeded once. This covers structural failure separately from [G03 row policy](#g03). Staging the largest field does not establish its eligibility for canonical storage.

<a id="preview"></a>
### CLI effects

With one completed delivery, `import validate` returned 0 for valid input and 3 for ambiguous and short input. The accepted fingerprint matched the daemon in that profile. Logical dumps of both SQLite databases, the submitted files and the existing files outside SQLite stayed equal.

We also ran the packaged CLI on a pre-activation database copy with explicit expiry on activation and separately after a validity deadline. Five checks on the copy and one after expiry preserved logical dataframe contents and all five CSV hashes. Startup can create directories. These observations apply to the tested profiles only. Preview grants no ownership or permission to write.

Keep FIND-CSV-21 and FIND-CSV-23 open. Repeat B-01–B-03 on the deployed catalogs, limits and grants. C-01 still needs actual file access and reader evidence. No live SMB or spreadsheet evaluation.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
