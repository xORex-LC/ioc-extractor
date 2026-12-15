# SD-DOC-04 · Извлечение и атрибуция IOC

[English](../../verification/doc-04-review.md) · [SD-DOC-04](../requirements/SD-DOC-04.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-04)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Владельцы домена, обработки и адаптеров

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#doc-04) · [THREAT-REGISTER](../THREAT-REGISTER.md#doc-04) · [RISK-REGISTER](../RISK-REGISTER.md#doc-04)

4–6 · [Варианты решения](../requirements/SD-DOC-04.md#owners) · [Восстановление](../requirements/SD-DOC-04.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

CLI и демон используют упорядоченные замены и позиции UTF-16. Штатно RE2/J, опционально JDK. Шаблон ограничивает поле 65536 байтами. Классификация хоста учитывает PSL Guava с частными суффиксами.

[RefangSourceStreamStage](../../../../core/ioc-application/src/main/java/com/iocextractor/application/pipeline/stage/RefangSourceStreamStage.java), [AttributeSourceStreamStage](../../../../core/ioc-application/src/main/java/com/iocextractor/application/pipeline/stage/AttributeSourceStreamStage.java), [JdbcDocumentSourceWorkspace](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentSourceWorkspace.java), [Re2jPatternEngine](../../../../adapters/adapter-regex-re2j/src/main/java/com/iocextractor/adapter/out/regex/Re2jPatternEngine.java), [JdkRegexPatternEngine](../../../../adapters/adapter-regex-re2j/src/main/java/com/iocextractor/adapter/out/regex/JdkRegexPatternEngine.java), [PslHostClassifier](../../../../adapters/adapter-psl/src/main/java/com/iocextractor/adapter/out/psl/PslHostClassifier.java), [application.yml](../../../../packaging/templates/application.yml)

globalTypePriorityAndMarkersMatchBatchOracleAcrossPagesAndCommits проверяет границы страниц. Диапазоны проверяются для обоих движков. Остаётся проверить правила установки и обновления PSL.

[JdbcDocumentSourceWorkspaceIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentSourceWorkspaceIT.java), [PatternEngineContractTest](../../../../adapters/adapter-regex-re2j/src/test/java/com/iocextractor/adapter/out/regex/PatternEngineContractTest.java)

**FIND-DOC-41** · Medium · Владельцы домена, обработки и адаптеров · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#doc-04) · [Условия возврата](../requirements/SD-DOC-04.md#acceptance)

<a id="local"></a>
### D4 · Атрибуция и границы полей

14.12.2026 · `440b1d51` · SI-2 · Linux, локальная SQLite, собранные CLI и рабочий процесс парсера. В B-01 и B-02 проверены встроенные правила с обоими движками.

- У одного и того же тестового домена до первого маркера метка отсутствовала. В другом запуске после двух маркеров подряд он получил вторую метку. Следующий заголовок повлиял только на последующие значения. [AttributeSourceStreamStage](../../../../core/ioc-application/src/main/java/com/iocextractor/application/pipeline/stage/AttributeSourceStreamStage.java#L33) учитывает позиции после восстановления текста. В [ObservationOrderedExtractionDecorator](../../../../core/ioc-application/src/main/java/com/iocextractor/application/observation/ObservationOrderedExtractionDecorator.java#L30) вид регистрации остался ONESHOT. Квитанций импорта не появилось. Метка передаёт утверждение автора документа и не удостоверяет поставщика.
- На смешанном примере оба движка дали побайтово одинаковые пять CSV. Поддомен получил код точного совпадения, URL с путём остался без кода хоста. [PslHostClassifierTest](../../../../adapters/adapter-psl/src/test/java/com/iocextractor/adapter/out/psl/PslHostClassifierTest.java#L15) охватывает частные суффиксы. Повторить при изменении правил, движка или данных PSL.
- Для каждого движка проверили пять положений токена около границы страницы с символом вне основной многоязычной плоскости. Решения и смещения совпали с пакетной обработкой. [RegexIndicatorExtractor](../../../../core/ioc-domain/src/main/java/com/iocextractor/domain/extract/RegexIndicatorExtractor.java#L77) ограничивает длину совпадения. [JdbcDocumentSourceWorkspace](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentSourceWorkspace.java#L100) проверяет байты до вставки. Отдельные URL длиной 65 535 и 65 536 байт UTF-8 с ASCII, кириллицей и четырёхбайтовыми символами приняты. При 65 537 байтах после отказа нет записей о решениях и принятых значениях. Временные файлы удалены при закрытии.

Рекомендуется оставить [RE2/J](https://github.com/google/re2j) по умолчанию. Выборочная проверка не устанавливает предел затрат JDK и пропускную способность на корпусе установки. FIND-DOC-41 и C-01 остаются открытыми.

<a id="scope-check"></a>
### B-03 · Область совпадения

2026-12-14 · `440b1d51` · **FIND-DOC-43 · Medium · Высокая уверенность** в пробеле проверки. [Штатные правила](../../../../packaging/templates/application.yml#L185) ищут лексических кандидатов. `RegexIndicatorExtractor` разрешает пересечения в порядке правил. `NetworkAddressParser` отклоняет неоднозначные октеты и неподдерживаемый синтаксис хоста. `DefaultIndicatorFeatureExtractor.extract` может вернуть UNKNOWN с ложными флагами. При подходящей маршрутизации `FeaturePredicates` и последнее правило масок без условий оставляют возможность назначения широких кодов. Выражение домена требует буквенного суффикса ASCII. Длина и алфавит хеша подтверждают только синтаксис.

При импорте с обработкой `ExactIndicatorParser.parse` требует единственного целого токена и успешного разбора сетевого значения. Обычные сопоставленные столбцы имеют отдельные контракты. Ошибочная классификация у получателя не установлена. Сопоставить результаты до принятия решений по маршруту. B-03 и проверка получателя открыты.

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
