# SD-CSV-03 · Полномочия импорта и каноническая запись

[English](../../requirements/SD-CSV-03.md) · [Ревью](../verification/csv-03-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-03)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-13 · SI-2 · 6899d35d |
| Владелец всех пунктов | Приложение импорта и хранилище JDBC |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#csv-03) · [RISK-REGISTER](../RISK-REGISTER.md#csv-03) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B1 B5 B6 · Настроенный поставщик через C2 → запечатанная стадия → первая готовая к обработке позиция общей очереди → активные записи → транзакция P1 → подтверждение P2. Доверие в пределах утверждённого каталога.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-CSV-03.1 | TRUST · MUST · Critical | RISK-CSV-31 | Проверять пределы источника на каждой ветви, различать отсутствие, указание NULL и значение. Не брать канонические ID из импорта. |
| SD-CSV-03.2 | REC · MUST · Critical | RISK-CSV-32 | Фиксировать все разрешённые изменения и квитанцию атомарно. Отклонять несовпадающие свидетельства при восстановлении. |

<a id="owners"></a>
## 3. Ответственность и выбор

Сохранить общий ранг допуска до решения владельцев данных по S2 и миграции. Зависимость от порядка завершения сделает исход конфликтов с документами случайным.

<a id="failure"></a>
## 4. Отказ и восстановление

До фиксации откатывать изменения целиком. После неё продвигать журнал по совпавшей квитанции даже без стадии. Противоречие требует остановки.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [DataframeImportCatalogCompiler](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/contract/DataframeImportCatalogCompiler.java), [ImportMergeResolver](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/mapping/ImportMergeResolver.java), [JdbcCanonicalImportWriter](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriter.java) | [DataframeImportCatalogCompilerTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/contract/DataframeImportCatalogCompilerTest.java), [JdbcCanonicalImportWriterContractIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriterContractIT.java) | B-01, C-01 |
| .2 | [DataframeImportPromotionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportPromotionService.java), [JdbcCanonicalImportWriter](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriter.java) | [JdbcCanonicalImportWriterContractIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriterContractIT.java), [DataframeImportPromotionServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportPromotionServiceTest.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-03) · [Меры, тесты и ограничения](../verification/csv-03-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | Сравнить допустимое заполнение с превышением прав замены, пропуском поля и конфликтом слота. Сверить защищённые поля, канонический ID и отдельное отображение слотов. Сверить пропуск, NULL и замену для заполненного и пустого полей. Проверить право продления при нуле публичных изменений. |
| B-02 | .2 | Прервать до и после фиксации. После двух запусков сверить обе базы, сроки и слоты. Допустимо не более одного изменения. Сверить происхождение, TTL, покрытые ревизии и единственность квитанции. Проверить отсутствие поля, NULL и значение. Отдельно переставить завершения в проекте очередей. Включить подтверждение регистрации, размещение оригинала и отчёт. |
| C-01 | Все | Эксплуатация сверяет отпечатки эквивалентного целевому каталога и восстановление на изолированных копиях БД при конкурирующих писателях. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/csv-03-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.

14.12.2026 · Уточнены предложенные проверки по итогам [локального сравнения](../verification/csv-03-review.md#residual).
