# SD-LIB-02 · Контракты диагностики и логирования

[English](../../requirements/SD-LIB-02.md) · [Ревью](../verification/lib-02-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-02)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-14 · SI-2 · 398bdba1 |
| Владелец всех пунктов | Владельцы библиотек диагностики и логирования |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#lib-02) · [RISK-REGISTER](../RISK-REGISTER.md#lib-02) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B3 B6 · Данные клиента → пакет диагностики → политика. Поля → SLF4J и контекст потока → читатели O5. Клиент выбирает значения и провайдер.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-LIB-02.1 | DATA · MUST · High | RISK-LIB-21 | Коллектор сохраняет значимые счётчики при ограничении деталей и отклоняет синтетические маркеры на входе. |
| SD-LIB-02.2 | TRUST · MUST · High | RISK-LIB-22 | Производитель исключает секреты либо полностью маскирует до отправки и восстанавливает контекст после сбоя. |

<a id="owners"></a>
## 3. Ответственность и выбор

Сохранить явные маски полей и описать обязанности клиента. Автоматическое изменение текста исказит диагностику без гарантии полноты.

<a id="failure"></a>
## 4. Отказ и восстановление

Не выводить успех по усечённой выборке. Закрывать контекст в исходном потоке и при ошибке. Не повторять переданную часть.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [BoundedDiagnosticCollector](../../../../platform/platform-diagnostics-api/src/main/java/com/iocextractor/platform/diagnostics/result/BoundedDiagnosticCollector.java) | [BoundedNotificationTest](../../../../platform/platform-diagnostics-api/src/test/java/com/iocextractor/platform/diagnostics/result/BoundedNotificationTest.java) | B-01, C-01 |
| .2 | [LogRedaction](../../../../platform/platform-logging-slf4j/src/main/java/com/iocextractor/platform/logging/redaction/LogRedaction.java), [MdcScope](../../../../platform/platform-logging-slf4j/src/main/java/com/iocextractor/platform/logging/MdcScope.java), [LoggingPipelineObserver](../../../../platform/platform-observability/src/main/java/com/iocextractor/observability/logging/LoggingPipelineObserver.java) | [LogRedactionTest](../../../../platform/platform-logging-slf4j/src/test/java/com/iocextractor/platform/logging/LogRedactionTest.java), [MdcScopeTest](../../../../platform/platform-logging-slf4j/src/test/java/com/iocextractor/platform/logging/MdcScopeTest.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-02) · [Меры, тесты и ограничения](../verification/lib-02-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | Сверить бюджет один с полным потоком при поздних ошибках. Проверить счётчики и решение после переполнения. Сопоставить обе встроенные политики при объединении стадий. Отклонить маркер на входе. Отличать прерванную передачу от полного объединения с устойчивым приёмником. |
| B-02 | .2 | Вызвать исключение во вложенном контексте, повторно использовать поток. Сверить ключи и отсутствие маркера секрета в полях, сообщении и причине. Включить одноимённый ключ MDC. Отдельно проверить пределы частичной маскировки URL и передачу исключений. |
| C-01 | Все | Потребитель проверяет вывод провайдера и изоляцию контекста на поддерживаемых уровнях в целевой JVM. Учесть поток OPERATION и отказ приёмника. Сверить суммарный объём, итоговую ошибку и очистку MDC с O5. Измерять сохранённые детали, попытки передачи и счётчики отдельно. Проверить действующие каналы вывода и сбои провайдера. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/lib-02-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.

2026-12-14 · [Уточнены проверки потребителя по итогам локального разбора](../verification/lib-02-review.md#counts).
