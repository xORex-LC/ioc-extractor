# SD-DOC-04 · IOC extraction and attribution

[Русская версия](../ru/verification/doc-04-review.md) · [SD-DOC-04](../requirements/SD-DOC-04.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-04)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Domain, processing and adapter owners

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#doc-04) · [THREAT-REGISTER](../THREAT-REGISTER.md#doc-04) · [RISK-REGISTER](../RISK-REGISTER.md#doc-04)

4–6 · [Design options](../requirements/SD-DOC-04.md#owners) · [Recovery](../requirements/SD-DOC-04.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

CLI and daemon share ordered replacements and UTF-16 offsets. RE2/J is standard, JDK optional. The template caps fields at 65536 bytes. Guava PSL including private suffixes informs host classification.

[RefangSourceStreamStage](../../../core/ioc-application/src/main/java/com/iocextractor/application/pipeline/stage/RefangSourceStreamStage.java), [AttributeSourceStreamStage](../../../core/ioc-application/src/main/java/com/iocextractor/application/pipeline/stage/AttributeSourceStreamStage.java), [JdbcDocumentSourceWorkspace](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentSourceWorkspace.java), [Re2jPatternEngine](../../../adapters/adapter-regex-re2j/src/main/java/com/iocextractor/adapter/out/regex/Re2jPatternEngine.java), [JdkRegexPatternEngine](../../../adapters/adapter-regex-re2j/src/main/java/com/iocextractor/adapter/out/regex/JdkRegexPatternEngine.java), [PslHostClassifier](../../../adapters/adapter-psl/src/main/java/com/iocextractor/adapter/out/psl/PslHostClassifier.java), [application.yml](../../../packaging/templates/application.yml)

globalTypePriorityAndMarkersMatchBatchOracleAcrossPagesAndCommits covers page boundaries. Both engines have span tests. Processing must still qualify effective rules and PSL.

[JdbcDocumentSourceWorkspaceIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentSourceWorkspaceIT.java), [PatternEngineContractTest](../../../adapters/adapter-regex-re2j/src/test/java/com/iocextractor/adapter/out/regex/PatternEngineContractTest.java)

**FIND-DOC-41** · Medium · Domain, processing and adapter owners · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#doc-04) · [Return criteria](../requirements/SD-DOC-04.md#acceptance)

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
