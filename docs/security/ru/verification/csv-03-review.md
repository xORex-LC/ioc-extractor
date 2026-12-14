# SD-CSV-03 · Полномочия импорта и каноническая запись

[English](../../verification/csv-03-review.md) · [SD-CSV-03](../requirements/SD-CSV-03.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-03)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Приложение импорта и хранилище JDBC

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#csv-03) · [THREAT-REGISTER](../THREAT-REGISTER.md#csv-03) · [RISK-REGISTER](../RISK-REGISTER.md#csv-03)

4–6 · [Варианты решения](../requirements/SD-CSV-03.md#owners) · [Восстановление](../requirements/SD-CSV-03.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Нужны фиксированный срок и JDBC. Компилятор проверяет артефакты и пределы слияния. processNext переводит STAGED в PROMOTING по версии. promote проверяет import_commit до повторного открытия стадии. Запрошенные ID относятся к слотам профиля и артефакта. Срок проверяется у первой позиции общей очереди. Более поздняя готовая поставка её не обходит.

[DataframeImportCatalogCompiler](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/contract/DataframeImportCatalogCompiler.java), [DataframeImportPromotionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportPromotionService.java), [ImportMergeResolver](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/mapping/ImportMergeResolver.java), [JdbcCanonicalImportWriter](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriter.java)

Компилятор проверен на превышение прав. Тесты JDBC охватывают обратный порядок завершения, область слотов, откат и crashAfterCommitResumesFromReceiptWithoutReapplyingCanonicalEffects. Хранилищу отдельно проверить миграцию.

[DataframeImportCatalogCompilerTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/contract/DataframeImportCatalogCompilerTest.java), [JdbcCanonicalImportWriterContractIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriterContractIT.java), [DataframeImportPromotionServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportPromotionServiceTest.java)

**FIND-CSV-31** · Medium · Приложение импорта и хранилище JDBC · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#csv-03) · [Условия возврата](../requirements/SD-CSV-03.md#acceptance)

13.12.2026 · [Результаты и ограничения G01](state-02-review.md#g01) охватывают часть B-02 на `440b1d51`. Замечание остаётся открытым.

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **FAIL · RISK-CSV-31**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
