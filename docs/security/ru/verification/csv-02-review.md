# SD-CSV-02 · Распознавание и проверка CSV

[English](../../verification/csv-02-review.md) · [SD-CSV-02](../requirements/SD-CSV-02.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-02)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Адаптер CSV и приложение импорта

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#csv-02) · [THREAT-REGISTER](../THREAT-REGISTER.md#csv-02) · [RISK-REGISTER](../RISK-REGISTER.md#csv-02)

4–6 · [Варианты решения](../requirements/SD-CSV-02.md#owners) · [Восстановление](../requirements/SD-CSV-02.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Распознавание требует одного разрешённого совпадения. Commons CSV с адаптером проверяет пределы 1000000 строк, 512 столбцов, 1048576/8388608 символов поля/записи. validate возвращает счётчики и ограниченный набор кодов.

[ImportValidateCommand](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ImportValidateCommand.java), [DataframeImportValidationService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportValidationService.java), [DataframeImportRecognizer](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/contract/DataframeImportRecognizer.java), [CommonsCsvDelimitedRecordReader](../../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/in/csv/CommonsCsvDelimitedRecordReader.java), [DelimitedInputLimitingReader](../../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/in/csv/DelimitedInputLimitingReader.java), [DelimitedInputLimits](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/model/DelimitedInputLimits.java), [DataframeImportRowMapper](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/mapping/DataframeImportRowMapper.java), [DataframeImportStagingService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportStagingService.java)

Тесты распознавания различают отсутствие и множественность совпадений. Тесты отображения проверяют отклонение ветвей при опасных формулах. Импорту сопоставить проверку и рабочий режим.

[DataframeImportRecognizerTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/contract/DataframeImportRecognizerTest.java), [CommonsCsvDelimitedRecordReaderTest](../../../../adapters/adapter-csv/src/test/java/com/iocextractor/adapter/in/csv/CommonsCsvDelimitedRecordReaderTest.java), [DataframeImportRowMapperTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/mapping/DataframeImportRowMapperTest.java)

**FIND-CSV-21** · Medium · Адаптер CSV и приложение импорта · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#csv-02) · [Условия возврата](../requirements/SD-CSV-02.md#acceptance)

**FIND-CSV-23** · Medium · Адаптер CSV и приложение импорта · Тесты преобразования частично проверяют отказ. Политика потребителя и сквозное совпадение решений открыты. [G03](coverage-review.md#g03) · [B-03, C-01](../requirements/SD-CSV-02.md#acceptance)

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
