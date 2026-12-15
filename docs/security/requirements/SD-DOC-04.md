# SD-DOC-04 · IOC extraction and attribution

[Русская версия](../ru/requirements/SD-DOC-04.md) · [Review](../verification/doc-04-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-04)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-14 · SI-3 · 440b1d51 |
| Owner for all clauses | Domain, processing and adapter owners |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#doc-04) · [RISK-REGISTER](../RISK-REGISTER.md#doc-04) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B1 B5 · Writer text from D1 → private refanged text → matches and nearest preceding marker → classified views for D5. Trust only operator rules.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-DOC-04.1 | TRUST · MUST · High | RISK-DOC-41 | Use preceding markers for attribution only. Never grant import authority or change writer identity from a heading. |
| SD-DOC-04.2 | RES · MUST · High | RISK-DOC-42 | Enforce workspace field limits before recording and keep supported patterns compatible with RE2/J. |
| SD-DOC-04.3 | DATA · MUST · High | RISK-DOC-43 | Withhold actionable classification when the approved profile cannot establish the intended identity and match scope. Keep any retained observation distinguishable from an eligible match. |

<a id="owners"></a>
## 3. Responsibilities and options

Prefer explicit scope decisions over dropping raw observations needed for investigation. Keep eligibility with processing and the receiving profile. Recheck after engine, PSL, route or receiver changes.

Processing owner should retain RE2/J unless JDK costs are qualified. Recheck masks on PSL changes before E1.

<a id="failure"></a>
## 4. Failure and recovery

Keep concurrent cursors separate. Discard incomplete work on interruption, retry only under D1 identity. Missing markers allow unattributed values.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [RefangSourceStreamStage](../../../core/ioc-application/src/main/java/com/iocextractor/application/pipeline/stage/RefangSourceStreamStage.java), [AttributeSourceStreamStage](../../../core/ioc-application/src/main/java/com/iocextractor/application/pipeline/stage/AttributeSourceStreamStage.java), [PslHostClassifier](../../../adapters/adapter-psl/src/main/java/com/iocextractor/adapter/out/psl/PslHostClassifier.java) | [JdbcDocumentSourceWorkspaceIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentSourceWorkspaceIT.java) | B-01, C-01 |
| .2 | [JdbcDocumentSourceWorkspace](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentSourceWorkspace.java), [Re2jPatternEngine](../../../adapters/adapter-regex-re2j/src/main/java/com/iocextractor/adapter/out/regex/Re2jPatternEngine.java), [JdkRegexPatternEngine](../../../adapters/adapter-regex-re2j/src/main/java/com/iocextractor/adapter/out/regex/JdkRegexPatternEngine.java) | [JdbcDocumentSourceWorkspaceIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentSourceWorkspaceIT.java), [PatternEngineContractTest](../../../adapters/adapter-regex-re2j/src/test/java/com/iocextractor/adapter/out/regex/PatternEngineContractTest.java) | B-02, C-01 |
| .3 | Feature extraction, policy and D5 routing. No demonstrated eligibility check. | ExactNetworkCellParsingTest covers selected tokens and structured cells. | B-03, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-04) · [Controls, tests and limits](../verification/doc-04-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Compare identical IOC with no marker and two successive markers. Expect absent and last labels with unchanged access rights. |
| B-02 | .2 | Compare both engines on split tokens and UTF-16 offsets. Check ASCII and multibyte values one byte below, at and above the field cap. Reject overflow before recording that value. Check cleanup. |
| B-03 | .3 | Compare both document engines and exact import with independently labelled spans, omissions, codes and output rows. Include leading-zero octets, port boundaries, Unicode and ASCII IDN forms, unknown suffixes, hash overlaps and punctuation. Require no actionable fallback on ambiguity. In C-01 compare actual receiver interpretation. |
| C-01 | All | Operations measures worker progress and memory on the selected engine with the supported large corpus and confirms subsequent intake. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/doc-04-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-14 · Extended B-02 after the [local review](../verification/doc-04-review.md#local). Approval pending.

2026-12-14 · SI-3 baseline review. Proposed .3 and [B-03](../verification/doc-04-review.md#scope-check). Owner approval and execution pending.
