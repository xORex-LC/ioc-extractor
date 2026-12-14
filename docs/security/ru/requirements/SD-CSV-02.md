# SD-CSV-02 · Распознавание и проверка CSV

[English](../../requirements/SD-CSV-02.md) · [Ревью](../verification/csv-02-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-02)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-14 · SI-2 · 440b1d51 |
| Владелец всех пунктов | Адаптер CSV и приложение импорта |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#csv-02) · [RISK-REGISTER](../RISK-REGISTER.md#csv-02) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B1 B5 · Файл оператора через import validate или снимок демона C1/S3 → контракт источника → типизированные строки. В C3 поступают только подготовленные строки демона.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-CSV-02.1 | TRUST · MUST · High | RISK-CSV-21 | До отображения отклонять неоднозначность, отсутствие обязательных и дубли заголовков с учётом псевдонимов. Проверка не разрешает импорт. |
| SD-CSV-02.2 | RES · MUST · High | RISK-CSV-22 | Проверять кодировку, ширину и лимиты до допуска записи. При структурной ошибке остановиться без записи в базу. |
| SD-CSV-02.3 | TRUST · MUST · High | RISK-CSV-23 | В предварительной проверке и импорте применять одну политику формул к значению после преобразований. Допускать machine-only-preserve только при явном разрешении источнику и исключительно машинном назначении. |

<a id="owners"></a>
## 3. Ответственность и выбор

Оставить проверку справочной. Повторное использование сэкономит ресурсы, но потребует неизменной идентичности. Владельцу импорта согласовать исключения для формул с E1.

Владелец источника разрешает сохранение только для указанных машинных профилей. Адаптер проверяет политику после преобразований. Получатель исключает открытие в таблице либо квалифицирует отдельное представление. При неизвестной программе чтения предпочтителен отказ.

<a id="failure"></a>
## 4. Отказ и восстановление

Отклонять структурные ошибки. Изолировать проверку от поставки и при параллельной работе. После перезапуска использовать только совпадающие свидетельства.

Контракт → преобразование → программа чтения CSV. Запретить сохранение без полномочия при настройке. При `reject` запрещённое поле отклоняет всю логическую строку. `accept-valid` допускает остальные корректные строки. `reject-delivery` исключает все бизнес-изменения, при этом возможна квитанция. Исключить скрытое изменение IOC.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [ImportValidateCommand](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ImportValidateCommand.java), [DataframeImportValidationService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportValidationService.java), [DataframeImportRecognizer](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/contract/DataframeImportRecognizer.java), [DataframeImportRowMapper](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/mapping/DataframeImportRowMapper.java) | [DataframeImportRecognizerTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/contract/DataframeImportRecognizerTest.java), [DataframeImportRowMapperTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/mapping/DataframeImportRowMapperTest.java) | B-01, C-01 |
| .2 | [CommonsCsvDelimitedRecordReader](../../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/in/csv/CommonsCsvDelimitedRecordReader.java), [DelimitedInputLimitingReader](../../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/in/csv/DelimitedInputLimitingReader.java), [DelimitedInputLimits](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/model/DelimitedInputLimits.java), [DataframeImportStagingService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportStagingService.java) | [CommonsCsvDelimitedRecordReaderTest](../../../../adapters/adapter-csv/src/test/java/com/iocextractor/adapter/in/csv/CommonsCsvDelimitedRecordReaderTest.java) | B-02, C-01 |
| .3 | [G03](../verification/csv-02-review.md#g03) · DataframeImportCatalogCompiler, DataframeImportRowMapper | Сверен один локальный контракт. Проверить всех потребителей. | B-03, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-02) · [Меры, тесты и ограничения](../verification/csv-02-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | Сравнить проверку и подготовку для перестановки и псевдонима заголовка. Требовать того же отпечатка. Отклонить пропуски, дубликаты, отсутствие совпадений и неоднозначность. Сравнить вход, журналы, основные данные и проекции до запуска CLI и после проверки. |
| B-02 | .2 | Проверить поля в кавычках и точные пределы. Отклонить ошибку кодировки, нехватку и избыток полей после корректной записи и превышение каждого предела на единицу. Проверить отсутствие частичной записи и успех следующего корректного файла. |
| B-03 | .3 | Сопоставить предварительную проверку и подготовку на исходных и итоговых полях. Проверить пробелы, каждый из = + - @, появление префикса после преобразования, обычный текст и оба варианта полномочий. Сверить точность разрешённых значений. Сопоставить обе политики ошибок строк с квитанциями и бизнес-изменениями. Проверка сохраняет вход и состояние импорта. Отдельно учесть инициализацию хранилища при запуске CLI. |
| C-01 | Все | Эксплуатация сверяет каталоги CLI и демона и неизменность файла при проверке. Различать входы D3 и C1. Установить права доступа и фактические программы чтения оригиналов, снимков, конечных и карантинных копий и E1–E3. Исключить таблицы до отдельной проверки. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/csv-02-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.

2026-12-13 · Предложены .3 и B-03. Расширена C-01. Согласование открыто.

2026-12-14 · Уточнены B-01 и B-02 по итогам [локальной проверки](../verification/csv-02-review.md#local). Утверждение открыто.
