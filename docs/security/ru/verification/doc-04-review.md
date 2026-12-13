# SD-DOC-04 · Извлечение и атрибуция IOC

[English](../../verification/doc-04-review.md) · [SD-DOC-04](../requirements/SD-DOC-04.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-04)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Владельцы домена, обработки и адаптеров

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#doc-04) · [THREAT-REGISTER](../THREAT-REGISTER.md#doc-04) · [RISK-REGISTER](../RISK-REGISTER.md#doc-04)

4–6 · [Варианты решения](../requirements/SD-DOC-04.md#owners) · [Восстановление](../requirements/SD-DOC-04.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

CLI и демон используют упорядоченные замены и позиции UTF-16. Штатно RE2/J, опционально JDK. Шаблон ограничивает поле 65536 байтами. Классификация хоста учитывает PSL Guava с частными суффиксами.

[RefangSourceStreamStage](../../../../core/ioc-application/src/main/java/com/iocextractor/application/pipeline/stage/RefangSourceStreamStage.java), [AttributeSourceStreamStage](../../../../core/ioc-application/src/main/java/com/iocextractor/application/pipeline/stage/AttributeSourceStreamStage.java), [JdbcDocumentSourceWorkspace](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentSourceWorkspace.java), [Re2jPatternEngine](../../../../adapters/adapter-regex-re2j/src/main/java/com/iocextractor/adapter/out/regex/Re2jPatternEngine.java), [JdkRegexPatternEngine](../../../../adapters/adapter-regex-re2j/src/main/java/com/iocextractor/adapter/out/regex/JdkRegexPatternEngine.java), [PslHostClassifier](../../../../adapters/adapter-psl/src/main/java/com/iocextractor/adapter/out/psl/PslHostClassifier.java), [application.yml](../../../../packaging/templates/application.yml)

globalTypePriorityAndMarkersMatchBatchOracleAcrossPagesAndCommits проверяет границы страниц. Диапазоны проверяются для обоих движков. Обработке подтвердить реальные правила и PSL.

[JdbcDocumentSourceWorkspaceIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentSourceWorkspaceIT.java), [PatternEngineContractTest](../../../../adapters/adapter-regex-re2j/src/test/java/com/iocextractor/adapter/out/regex/PatternEngineContractTest.java)

**FIND-DOC-41** · Medium · Владельцы домена, обработки и адаптеров · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#doc-04) · [Условия возврата](../requirements/SD-DOC-04.md#acceptance)

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
