# SD-OPS-01 · Фактическая конфигурация

[English](../../requirements/SD-OPS-01.md) · [Ревью](../verification/ops-01-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-01)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-13 · SI-2 · 6899d35d |
| Владелец всех пунктов | Bootstrap и эксплуатация |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#ops-01) · [RISK-REGISTER](../RISK-REGISTER.md#ops-01) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B5 B6 · Доверенные операторы → Boot ConfigData и переопределения → настройки CLI и демона. Защитить импорты наравне с основным файлом.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-OPS-01.1 | DATA · MUST · High | RISK-OPS-11 | До приёма отклонять неполные обязательные элементы и сверять замену списков с замыслом оператора. |
| SD-OPS-01.2 | TRUST · MUST · High | RISK-OPS-12 | Ограничить запись во всех каналах и отклонять дополнительные источники бинов при семантической проверке. |

<a id="owners"></a>
## 3. Ответственность и выбор

Сохранить профили Boot для совместимости либо ограничить импорты для воспроизводимости. Эксплуатации определить допустимые источники для O2 и O3.

<a id="failure"></a>
## 4. Отказ и восстановление

Остановить ошибочный запуск. Повторно проверять при перезапуске или параллельной правке. Списки замещаются целиком.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [IocUnknownConfigurationPreflight](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocUnknownConfigurationPreflight.java), [IocConfigPreflight](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocConfigPreflight.java), [IocSemanticConfigurationCheck](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocSemanticConfigurationCheck.java) | [IocConfigurationContextIT](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/IocConfigurationContextIT.java) | B-01, C-01 |
| .2 | [IocConfigPreflight](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocConfigPreflight.java), [IocConfigurationOverrideReporter](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocConfigurationOverrideReporter.java) | [IocConfigurationContextIT](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/IocConfigurationContextIT.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-01) · [Меры, тесты и ограничения](../verification/ops-01-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | Заменить два правила одним и увидеть только его. Удалить обязательное поле и получить отказ. Сопоставить список в основном документе с двумя последовательными импортами. Проверить точный набор оставшихся узлов. |
| B-02 | .2 | Проверить скалярный и индексированный spring.main.sources и обычный профиль. Успех только у обычного профиля, без следов создания лишнего бина. |
| C-01 | Все | Эксплуатация подтверждает совпадение входов службы и проверки, профилей и имён приоритетных источников без записи секретов. Для YAML, импортов, среды, JVM и CLI указать уполномоченных писателей и подтвердить запрет изменений для читателя. При неполном перечислении сверить привязку с отчётом и отметить неопределённость итогового источника. [G08](../verification/ops-01-review.md#g08) Учесть стандартные пути поиска и проверить допустимую настройку, отсутствующую в кандидате. Разобрать расхождения до активации. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/ops-01-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.

14.12.2026 · Уточнены предложенные проверки после [локального разбора](../verification/ops-01-review.md#residual).
