# SD-DOC-04 · Извлечение и атрибуция IOC

[English](../../requirements/SD-DOC-04.md) · [Ревью](../verification/doc-04-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-04)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-14 · SI-3 · 440b1d51 |
| Владелец всех пунктов | Владельцы домена, обработки и адаптеров |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#doc-04) · [RISK-REGISTER](../RISK-REGISTER.md#doc-04) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B1 B5 · Текст поставщика из D1 → частный восстановленный текст → совпадения и ближайший предшествующий маркер → классифицированные представления D5. Правила задаёт оператор.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-DOC-04.1 | TRUST · MUST · High | RISK-DOC-41 | Использовать предшествующие маркеры только для атрибуции. Заголовок не предоставляет права импорта и не меняет писателя. |
| SD-DOC-04.2 | RES · MUST · High | RISK-DOC-42 | До записи проверять лимиты полей рабочей области и сохранять совместимость выражений с RE2/J. |
| SD-DOC-04.3 | DATA · MUST · High | RISK-DOC-43 | Не использовать классификацию для принятия решений, если утверждённый профиль не позволяет установить идентичность и область совпадения. Отличать сохранённое наблюдение от допустимого совпадения. |

<a id="owners"></a>
## 3. Ответственность и выбор

Владельцу обработки оставить RE2/J до оценки стоимости JDK. При изменении PSL перепроверить маски до E1.

Сохранять нужные для расследования наблюдения и отдельно определять область применения. За допустимость отвечают обработка и профиль получателя. Повторить проверку при смене движка, PSL, маршрута или получателя.

<a id="failure"></a>
## 4. Отказ и восстановление

Изолировать параллельные курсоры. При прерывании отбросить неполный результат, повторить только в рамках D1. Отсутствие маркера допускает значения без атрибуции.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [RefangSourceStreamStage](../../../../core/ioc-application/src/main/java/com/iocextractor/application/pipeline/stage/RefangSourceStreamStage.java), [AttributeSourceStreamStage](../../../../core/ioc-application/src/main/java/com/iocextractor/application/pipeline/stage/AttributeSourceStreamStage.java), [PslHostClassifier](../../../../adapters/adapter-psl/src/main/java/com/iocextractor/adapter/out/psl/PslHostClassifier.java) | [JdbcDocumentSourceWorkspaceIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentSourceWorkspaceIT.java) | B-01, C-01 |
| .2 | [JdbcDocumentSourceWorkspace](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentSourceWorkspace.java), [Re2jPatternEngine](../../../../adapters/adapter-regex-re2j/src/main/java/com/iocextractor/adapter/out/regex/Re2jPatternEngine.java), [JdkRegexPatternEngine](../../../../adapters/adapter-regex-re2j/src/main/java/com/iocextractor/adapter/out/regex/JdkRegexPatternEngine.java) | [JdbcDocumentSourceWorkspaceIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentSourceWorkspaceIT.java), [PatternEngineContractTest](../../../../adapters/adapter-regex-re2j/src/test/java/com/iocextractor/adapter/out/regex/PatternEngineContractTest.java) | B-02, C-01 |
| .3 | Извлечение признаков, политика и маршрутизация D5. Проверка допустимости не подтверждена. | ExactNetworkCellParsingTest охватывает отдельные токены и структурированные ячейки. | B-03, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-04) · [Меры, тесты и ограничения](../verification/doc-04-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | Сверить IOC без маркера и с двумя маркерами подряд. Ожидаются отсутствие метки и последняя метка при неизменных правах. |
| B-02 | .2 | Сверить разделённые токены и смещения UTF-16 на двух движках. Проверить ASCII и многобайтовые значения на байт ниже предела, на границе и на байт выше. Отказать до записи превышающего значения. Проверить очистку. |
| B-03 | .3 | Сравнить оба движка документов и строгий импорт с независимой разметкой границ, пропусков, кодов и строк выдачи. Включить октеты с ведущими нулями, граничные порты, IDN в Unicode и ASCII, неизвестные суффиксы, пересечения хешей и пунктуацию. При неоднозначности не допускать применения по умолчанию. В C-01 сверить трактовку получателя. |
| C-01 | Все | Эксплуатация измеряет продвижение и память на выбранном движке с крупным поддерживаемым корпусом и подтверждает дальнейший приём. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/doc-04-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.

14.12.2026 · Расширена B-02 по итогам [локальной проверки](../verification/doc-04-review.md#local). Решение открыто.

2026-12-14 · Ревью SI-3. Предложены .3 и [B-03](../verification/doc-04-review.md#scope-check). Согласование и выполнение открыты.
