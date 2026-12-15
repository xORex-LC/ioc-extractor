# SD-DOC-04 · IOC extraction and attribution

[Русская версия](../ru/verification/doc-04-review.md) · [SD-DOC-04](../requirements/SD-DOC-04.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-04)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Domain, processing and adapter owners

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#doc-04) · [THREAT-REGISTER](../THREAT-REGISTER.md#doc-04) · [RISK-REGISTER](../RISK-REGISTER.md#doc-04)

4–6 · [Design options](../requirements/SD-DOC-04.md#owners) · [Recovery](../requirements/SD-DOC-04.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

CLI and daemon share ordered replacements and UTF-16 offsets. RE2/J is standard, JDK optional. The template caps fields at 65536 bytes. Guava PSL including private suffixes informs host classification.

[RefangSourceStreamStage](../../../core/ioc-application/src/main/java/com/iocextractor/application/pipeline/stage/RefangSourceStreamStage.java), [AttributeSourceStreamStage](../../../core/ioc-application/src/main/java/com/iocextractor/application/pipeline/stage/AttributeSourceStreamStage.java), [JdbcDocumentSourceWorkspace](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentSourceWorkspace.java), [Re2jPatternEngine](../../../adapters/adapter-regex-re2j/src/main/java/com/iocextractor/adapter/out/regex/Re2jPatternEngine.java), [JdkRegexPatternEngine](../../../adapters/adapter-regex-re2j/src/main/java/com/iocextractor/adapter/out/regex/JdkRegexPatternEngine.java), [PslHostClassifier](../../../adapters/adapter-psl/src/main/java/com/iocextractor/adapter/out/psl/PslHostClassifier.java), [application.yml](../../../packaging/templates/application.yml)

globalTypePriorityAndMarkersMatchBatchOracleAcrossPagesAndCommits covers page boundaries. Both engines have span tests. Installed rules and PSL updates still require qualification.

[JdbcDocumentSourceWorkspaceIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentSourceWorkspaceIT.java), [PatternEngineContractTest](../../../adapters/adapter-regex-re2j/src/test/java/com/iocextractor/adapter/out/regex/PatternEngineContractTest.java)

**FIND-DOC-41** · Medium · Domain, processing and adapter owners · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#doc-04) · [Return criteria](../requirements/SD-DOC-04.md#acceptance)

<a id="local"></a>
### D4 · Attribution and field boundaries

2026-12-14 · `440b1d51` · SI-2 · Linux, local SQLite, packaged CLI and worker. B-01 and B-02 cover the classpath rules with both engines.

- The same synthetic domain had no label before any marker and the second label after two consecutive markers in a separate run. A later heading applied only to subsequent values. The [cursor](../../../core/ioc-application/src/main/java/com/iocextractor/application/pipeline/stage/AttributeSourceStreamStage.java#L33) follows positions in refanged text. [Registration](../../../core/ioc-application/src/main/java/com/iocextractor/application/observation/ObservationOrderedExtractionDecorator.java#L30) remained ONESHOT. No import receipt was created. Consumers must treat labels as writer claims. They cannot establish supplier identity.
- Both engines produced byte-identical sets of five CSVs for the mixed sample. The subdomain used exact host matching and the URL with a path had no host code. [PslHostClassifierTest](../../../adapters/adapter-psl/src/test/java/com/iocextractor/adapter/out/psl/PslHostClassifierTest.java#L15) includes private suffixes. Repeat on rule, engine or suffix data changes.
- Five token positions near a page boundary per engine included a supplementary character. The streamed decisions and offsets agreed with the batch result. [RegexIndicatorExtractor](../../../core/ioc-domain/src/main/java/com/iocextractor/domain/extract/RegexIndicatorExtractor.java#L77) bounds match length. [JdbcDocumentSourceWorkspace](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentSourceWorkspace.java#L100) checks bytes before insertion. Isolated URL values of 65,535 and 65,536 UTF-8 bytes survived with ASCII, Cyrillic and four-byte characters. At 65,537 bytes both decision and accepted rows were empty after refusal. Scratch files were removed on close.

Keep [RE2/J](https://github.com/google/re2j) as the default. These checks cover selected values and patterns. They establish neither a JDK cost bound nor worker capacity on the installed corpus. FIND-DOC-41 and C-01 remain open.

<a id="scope-check"></a>
### B-03 · Match scope

2026-12-14 · `440b1d51` · **FIND-DOC-43 · Medium · High Confidence** for a coverage gap.
[Shipped rules](../../../packaging/templates/application.yml#L185) match lexical candidates.
`RegexIndicatorExtractor` resolves overlapping spans in configured order.
`NetworkAddressParser` rejects ambiguous octets and unsupported host syntax.
`DefaultIndicatorFeatureExtractor.extract` can return UNKNOWN with false flags.
`FeaturePredicates` and the empty last mask rule leave broad codes available
where routing allows the value. The configured domain expression has an ASCII
alphabetic suffix. Hash length and character checks establish syntax only.
`ExactIndicatorParser.parse` requires one whole token and a successful network
parse for processed import. Ordinary mapped columns have separate contracts.

No demonstrated receiver misclassification. Compare the results before
relying on a route for decisions. B-03 and receiver qualification remain open.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
