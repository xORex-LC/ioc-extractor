# SD-LIB-04 · API свидетельств времени и восстановления

[English](../../requirements/SD-LIB-04.md) · [Ревью](../verification/lib-04-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-04)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-13 · SI-2 · 6899d35d |
| Владелец всех пунктов | Сопровождающие Trusted Time и клиент |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#lib-04) · [RISK-REGISTER](../RISK-REGISTER.md#lib-04) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B3 B6 · Сведения хоста, монотонные отсчёты и контрольная точка → оценка TrustedTime → строгие часы или наблюдение клиента → P4. Клиент удостоверяет поставщика.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-LIB-04.1 | TRUST · MUST · Critical | RISK-LIB-41 | Отклонять новое свидетельство старше freshFor либо выше maximumUncertainty. За пределами допустимого продолжения исключить выдачу строгой оценки. |
| SD-LIB-04.2 | REC · MUST · High | RISK-LIB-42 | Клиент привязывает восстановление к действующему доказательству отзыва. При несовпадении приостановка сохраняется. |

<a id="owners"></a>
## 3. Ответственность и выбор

Клиентам выбрать ограниченное продолжение или раннюю остановку ценой доступности. При конкурентном восстановлении использовать проверку доказательства с сохранением общего API.

<a id="failure"></a>
## 4. Отказ и восстановление

При сбое сохранения не заявлять новое доверие. После запуска проверить сохранённую опору. Сериализовать обновления и сохранить приостановку до разрешённого восстановления.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [TrustedTime](../../../../platform/platform-trusted-time/src/main/java/com/iocextractor/platform/time/TrustedTime.java), [TimePolicy](../../../../platform/platform-trusted-time/src/main/java/com/iocextractor/platform/time/TimePolicy.java) | [TrustedTimeTest](../../../../platform/platform-trusted-time/src/test/java/com/iocextractor/platform/time/TrustedTimeTest.java) | B-01, C-01 |
| .2 | [TrustedTime](../../../../platform/platform-trusted-time/src/main/java/com/iocextractor/platform/time/TrustedTime.java), [FileCheckpointStore](../../../../platform/platform-trusted-time/src/main/java/com/iocextractor/platform/time/FileCheckpointStore.java), [TrustedTimeRuntime](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/TrustedTimeRuntime.java) | [TrustedTimeTest](../../../../platform/platform-trusted-time/src/test/java/com/iocextractor/platform/time/TrustedTimeTest.java), [LinuxCheckpointIT](../../../../platform/platform-trusted-time/src/test/java/com/iocextractor/platform/time/LinuxCheckpointIT.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-04) · [Меры, тесты и ограничения](../verification/lib-04-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | На управляемых часах сравнить возраст нового свидетельства на границе freshFor и на наносекунду выше. Исчерпать holdover и проверить отказ строгих часов. Повторить принятое свидетельство. Успех не обновляет возраст и доказательство. Проверить предельный общий возраст на границе и через 1 нс. Исчерпать допуск неопределённости до конца периода свежести. |
| B-02 | .2 | После рестарта сравнить устаревшее и совпадающее доказательства с допустимыми данными. Только совпадение разрешает обновление точки. При отказе сверить байты контрольной точки и исключить повторное применение прежнего разрешения. |
| C-01 | Все | До включения P4 клиент проверяет права поставщика, смену загрузки ОС и обработку недоступности. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/lib-04-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.

14.12.2026 · Уточнены предложенные проверки после [локального разбора](../verification/lib-04-review.md#residual).
