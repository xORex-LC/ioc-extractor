# SD-LIB-03 · API инспекции настроек

[English](../../requirements/SD-LIB-03.md) · [Ревью](../verification/lib-03-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-03)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-14 · SI-2 · 398bdba1 |
| Владелец всех пунктов | Библиотека конфигурации и вызывающий код |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#lib-03) · [RISK-REGISTER](../RISK-REGISTER.md#lib-03) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B3 B6 · Запись клиента и источники Spring → объявления и охват → политика O1. Код источников выполняется в JVM клиента.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-LIB-03.1 | TRUST · MUST · High | RISK-LIB-31 | Раздельно показать неполный охват и неоднозначные имена. До заявления о полной проверке клиент обязан разрешить неопределённость. |
| SD-LIB-03.2 | DATA · MUST · High | RISK-LIB-32 | Инспектор выдаёт сведения об именах без хранения значений. Клиент фильтрует чувствительные имена перед выводом. |

<a id="owners"></a>
## 3. Ответственность и выбор

Клиентам выбрать отказ или отдельную проверку при неполном охвате. Безусловный отказ библиотеки нарушит работу динамических источников.

<a id="failure"></a>
## 4. Отказ и восстановление

Сохранять неопределённость для неперечислимых источников и повторных имён. После изменений повторять проверку актуальных источников. Полнота охвата не подтверждает корректность. Передавать ошибку перечисления источников.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [PropertyInspector](../../../../adapters/adapter-config-spring-boot/src/main/java/com/iocextractor/config/boot/PropertyInspector.java), [PropertyInspection](../../../../adapters/adapter-config-spring-boot/src/main/java/com/iocextractor/config/boot/PropertyInspection.java), [IocUnknownConfigurationPreflight](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocUnknownConfigurationPreflight.java) | [PropertyInspectionTest](../../../../adapters/adapter-config-spring-boot/src/test/java/com/iocextractor/config/boot/PropertyInspectionTest.java), [PropertySchemaTest](../../../../adapters/adapter-config-spring-boot/src/test/java/com/iocextractor/config/boot/PropertySchemaTest.java) | B-01, C-01 |
| .2 | [PropertyInspector](../../../../adapters/adapter-config-spring-boot/src/main/java/com/iocextractor/config/boot/PropertyInspector.java), [MigrationInspector](../../../../adapters/adapter-config-spring-boot/src/main/java/com/iocextractor/config/boot/MigrationInspector.java), [IocConfigurationOverrideReporter](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocConfigurationOverrideReporter.java) | [PropertyInspectionTest](../../../../adapters/adapter-config-spring-boot/src/test/java/com/iocextractor/config/boot/PropertyInspectionTest.java), [MigrationInspectionTest](../../../../adapters/adapter-config-spring-boot/src/test/java/com/iocextractor/config/boot/MigrationInspectionTest.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-03) · [Меры, тесты и ограничения](../verification/lib-03-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | Сравнить перечислимый вход с составным, содержащим неперечислимый источник. Проверить неполноту и отдельно результат связывания. Проверить приоритет непрозрачного источника, неоднозначное имя переменной окружения и отказ перечисления. Сверить охват, статус и связанные поля отдельно. |
| B-02 | .2 | Ввести перекрытое объявление и тестовый чувствительный ключ. Сверить номера источников и отсутствие маркеров в отчёте. Раздельно пометить динамические ключи, значения и метки источников. Проверить отфильтрованную диагностику при успехе и отказе. |
| C-01 | Все | Клиент проверяет опубликованный артефакт на своей версии Boot и порядке переопределений, сверяет проверку и отчёт. Проверить замену индексированного списка и сравнить отчёт об объявлениях с фактически связанными полями. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/lib-03-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.

2026-12-14 · Уточнены критерии после [выборочной проверки](../verification/lib-03-review.md#binding). C-01 открыт.
