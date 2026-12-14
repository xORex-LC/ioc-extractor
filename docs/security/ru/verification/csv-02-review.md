# SD-CSV-02 · Распознавание и проверка CSV

[English](../../verification/csv-02-review.md) · [SD-CSV-02](../requirements/SD-CSV-02.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#csv-02)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Адаптер CSV и приложение импорта

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#csv-02) · [THREAT-REGISTER](../THREAT-REGISTER.md#csv-02) · [RISK-REGISTER](../RISK-REGISTER.md#csv-02)

4–6 · [Варианты решения](../requirements/SD-CSV-02.md#owners) · [Восстановление](../requirements/SD-CSV-02.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Распознавание требует одного разрешённого совпадения. Commons CSV с адаптером проверяет пределы 1000000 строк, 512 столбцов, 1048576/8388608 символов поля/записи. validate возвращает счётчики и ограниченный набор кодов.

[ImportValidateCommand](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ImportValidateCommand.java), [DataframeImportValidationService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportValidationService.java), [DataframeImportRecognizer](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/contract/DataframeImportRecognizer.java), [CommonsCsvDelimitedRecordReader](../../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/in/csv/CommonsCsvDelimitedRecordReader.java), [DelimitedInputLimitingReader](../../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/in/csv/DelimitedInputLimitingReader.java), [DelimitedInputLimits](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/model/DelimitedInputLimits.java), [DataframeImportRowMapper](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/mapping/DataframeImportRowMapper.java), [DataframeImportStagingService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportStagingService.java)

Тесты распознавания различают отсутствие и множественность совпадений. Тесты отображения проверяют отказ для логической строки.

[DataframeImportRecognizerTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/contract/DataframeImportRecognizerTest.java), [CommonsCsvDelimitedRecordReaderTest](../../../../adapters/adapter-csv/src/test/java/com/iocextractor/adapter/in/csv/CommonsCsvDelimitedRecordReaderTest.java), [DataframeImportRowMapperTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/mapping/DataframeImportRowMapperTest.java)

**FIND-CSV-21** · Medium · Адаптер CSV и приложение импорта · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#csv-02) · [Условия возврата](../requirements/SD-CSV-02.md#acceptance)

**FIND-CSV-23** · Medium · Адаптер CSV и приложение импорта · Локальное совпадение проверено для одного контракта. Ограничения программ чтения не подтверждены. [G03](#g03) · [B-03, C-01](../requirements/SD-CSV-02.md#acceptance)

<a id="g03"></a>
### G03 · Один CSV, два пути приёма и несколько потребителей

13.12.2026 · `440b1d51` · SI-2 · Локальные запуски Spring с отдельными каталогами и одинаковыми байтами. В [шаблоне установки](../../../../packaging/templates/application.yml) управляемый импорт отключён, источники не заданы. Для сравнения включили локальный контракт `host-masks-v1` в режиме `processed` и передали семь разных узлов. Документный вход завершил один запуск, извлёк семь масок с пустым `source` (NULL). Поставок и квитанций импорта нет. Этот путь читает CSV как текст документа.

При управляемом импорте меняли поле `source`. В четырёх значениях после возможных пробелов шли `=`, `+`, `-` или `@`. В пятом такой префикс появился после удаления `Tag `. Для сравнения взяли простой текст и кириллицу с разделителем и кавычками. [Компилятор каталога](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/contract/DataframeImportCatalogCompiler.java) запретил сохранение без полномочия источника. Во всех допустимых конфигурациях при предварительной проверке и подготовке совпали отпечаток контракта и счётчики строк в пределах каждого запуска.

| Политики формул и ошибок строк | Проверка и подготовка, принято / отклонено | Итог поставки | Квитанция, принято / отклонено | Изменения масок |
| --- | --- | --- | --- | --- |
| `reject` + `accept-valid` | 2 / 5 | `COMPLETED_WITH_ERRORS` | 2 / 5 | 2 |
| `reject` + `reject-delivery` | 2 / 5 | `REJECTED` | 0 / 7 | 0 |
| Разрешённый `machine-only-preserve` + `accept-valid` | 7 / 0 | `SUCCEEDED` | 7 / 0 | 7 |

До приёма проверка сохранила исходные байты, поставок, квитанций и масок не появилось. Для обоих вариантов `accept-valid` дополнительно повторили `import validate` через CLI. Коды выхода 3 и 0 соответственно. Отпечатки и счётчики совпали. Логические выгрузки БД данных остались одинаковыми, заголовки SQLite изменились. [Запуск CLI](../../../../docs/guides/dataframe-import.md) может инициализировать хранилище. Предварительная проверка не определяет допуск, объединение дубликатов и итоговое число изменений.

В обоих вариантах `accept-valid` снимок и конечный `source.csv` сохранили все семь исходных строк, включая отклонённый текст. Независимый строгий разбор CSV вернул точные канонические пары `(mask, source)` из изменяемой проекции и среза `reputation-lists`. Сверили состав, хеши файлов и хеш манифеста с `_SUCCESS`. [Публикация](../../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/ArtifactPublishService.java) передаёт файлы в [SMB](../../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbFileTransport.java) без преобразования ячеек. При совпадении существующего маркера доставка может завершиться без повторного чтения удалённых данных.

**Рекомендация.** Сохранить `reject` по умолчанию. Разрешать сохранение только для явно согласованных машинных получателей. Помимо E1–E3 учесть программы чтения оригиналов, снимков, конечных и карантинных копий. Исключить открытие в электронных таблицах до [отдельной проверки](../../../../docs/known-issues/OUT-2.md). Сравнение охватило одно отображение полей. Табличные программы, живую доставку E3, доступ получателя и остальные отображения не проверяли. Полномочие источника само по себе не определяет, как получатель откроет файл.

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
