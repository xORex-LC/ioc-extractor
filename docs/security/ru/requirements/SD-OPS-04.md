# SD-OPS-04 · Сигналы работоспособности

[English](../../requirements/SD-OPS-04.md) · [Ревью](../verification/ops-04-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-04)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-14 · SI-3 · 398bdba1 |
| Владелец всех пунктов | Bootstrap и эксплуатация |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#ops-04) · [RISK-REGISTER](../RISK-REGISTER.md#ops-04) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B5 B6 · Локальные наблюдатели → Actuator демона → потребители состояния или CLI. Доверяем пользователям хоста и выбранному адресу. URL CLI важнее хоста и порта.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-OPS-04.1 | TRUST · MUST · High | RISK-OPS-41 | Ограничить детальные ответы согласованным кругом. Не допускать профиль при лишней доступности. |
| SD-OPS-04.2 | REC · MUST · High | RISK-OPS-42 | Для активации принимать только общий UP нужной службы. Не заменять успехом отдельного компонента. Использовать общую точку без подмены компонента или URL. |
| SD-OPS-04.3 | RES · MUST · Medium | RISK-OPS-43 | При чтении каждого ответа соблюдать утверждённый предел байтов. Отклонять слишком большие и неполные ответы без подтверждения готовности. |

<a id="owners"></a>
## 3. Ответственность и выбор

Эксплуатации сохранить локальный доступ либо согласовать аутентифицированный мониторинг до открытия извне. Снижение детализации затрудняет диагностику O5.

Эксплуатации подобрать N в байтах тела до декодирования по наибольшему разрешённому профилю. Контроль при чтении действует и при отсутствии длины в заголовке. Время ограничивать отдельно.

<a id="failure"></a>
## 4. Отказ и восстановление

Одновременные запросы только наблюдают. После запуска запросить заново. Разобранный статус кроме UP даёт 1, отсутствие статуса или сбой связи 2.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [application.yml](../../../../packaging/templates/application.yml) | [HealthCommandTest](../../../../adapters/adapter-cli-picocli/src/test/java/com/iocextractor/adapter/in/cli/HealthCommandTest.java) | B-01, C-01 |
| .2 | [HealthCommand](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/HealthCommand.java), [SyncHealthIndicator](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/SyncHealthIndicator.java), [ioc-config](../../../../packaging/templates/ioc-config), [DataframeImportHealthIndicator](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportHealthIndicator.java), [JdbcImportStatusReader](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java) | [HealthCommandTest](../../../../adapters/adapter-cli-picocli/src/test/java/com/iocextractor/adapter/in/cli/HealthCommandTest.java), [SyncHealthIndicatorTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/SyncHealthIndicatorTest.java), [DataframeImportHealthIndicatorTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DataframeImportHealthIndicatorTest.java) | B-02, C-01 |
| .3 | У HealthCommand.call и ioc_release_health есть тайм-ауты. Явный предел размера ответа не установлен. | HealthCommandTest проверяет трактовку статуса. | B-03, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-04) · [Меры, тесты и ограничения](../verification/ops-04-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | Сравнить разрешённые локальные запросы и запрет внешнего доступа до и после запуска, включая info. Проверить принадлежность порта ожидаемой службе и действующие переопределения. |
| B-02 | .2 | При вложенном UP и общем DEGRADED с HTTP 200 ожидать выход 1. После общего UP ожидать 0. При сбое чтения статуса импорта сопоставить ping, общее состояние и CLI на одном журнале. Отдельно проверить расхождение кода HTTP и статуса в теле. До активации требовать успешный HTTP и общий UP. Повторить для настроек, установки, обновления и отката при успешных ответах компонентов и отказе общего состояния. |
| B-03 | .3 | На обоих клиентах проверить ответы с фиксированной длиной и по частям при N−1, N и N+1 байтах тела, прерванное чтение и следующий исправный запрос. Принимать только полный корректный UP до N включительно. Сверить потребление, освобождение ресурсов и восстановление. В C-01 записать N и пиковое потребление. |
| C-01 | Все | Эксплуатация проверяет переопределения адреса, круг доступа и откат при устойчивой деградации в O2. Проверить допуск каждой локальной роли и обнаружение потери статуса независимо от работоспособности процесса. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/ops-04-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.

2026-12-14 · [Расширены проверки общего состояния и активации](../verification/ops-04-review.md#aggregate).

2026-12-14 · Ревью SI-3. Предложены .3 и [B-03](../verification/ops-04-review.md#callers). Согласование и выполнение открыты.

2026-12-14 · Добавлена [проверка активации O7](../verification/ops-04-review.md#activation). B-02 открыт до проверки всех вызывающих сторон.
