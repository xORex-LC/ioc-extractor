# SD-STATE-04 · Срок действия и допуск по времени

[English](../../requirements/SD-STATE-04.md) · [Ревью](../verification/state-04-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-04)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-13 · SI-2 · 6899d35d |
| Владелец всех пунктов | Жизненный цикл и эксплуатация |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#state-04) · [RISK-REGISTER](../RISK-REGISTER.md#state-04) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B5 B6 · Часы хоста или разрешённые свидетельства → допуск UTC → сроки SQLite → чтение и экспорт. Требуется защита свидетельств и политики.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-STATE-04.1 | TRUST · MUST · High | RISK-STATE-41 | При небезопасном времени отказать. При точном времени равенство сроку означает истечение. Отложить обработку сроков внутри доверительного интервала выше нижней границы. |
| SD-STATE-04.2 | REC · MUST · Critical | RISK-STATE-42 | Отклонить неявный переход со старыми строками. До завершения закрыть приём и экспорт. |

<a id="owners"></a>
## 3. Ответственность и выбор

Эксплуатации выбрать часы хоста либо проверить L4 со свидетельствами для усиления гарантий ценой пауз приёма. Согласовать P1 и E1.

<a id="failure"></a>
## 4. Отказ и восстановление

Проверять время после допуска писателя. При неопределённом сроке отложить операцию без потери работы. После аварии для Trusted Time получить свежие свидетельства.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [JdbcLifecycleClock](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleClock.java), [JdbcTrustedTimeCheckpoint](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcTrustedTimeCheckpoint.java), [LifecycleTimeWindow](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/LifecycleTimeWindow.java), [trusted-time-chrony.py](../../../../packaging/trusted-time-chrony.py), [HostTimeEvidenceFile](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/HostTimeEvidenceFile.java), [TrustedTimeRuntime](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/TrustedTimeRuntime.java) | [JdbcLifecycleRuntimeIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleRuntimeIT.java), [DocumentPromotionRecoveryIT](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DocumentPromotionRecoveryIT.java), [HostTimeEvidenceFileTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/HostTimeEvidenceFileTest.java) | B-01, C-01 |
| .2 | [JdbcLifecycleActivationStore](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleActivationStore.java) | [JdbcLifecycleRuntimeIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleRuntimeIT.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-04) · [Меры, тесты и ограничения](../verification/state-04-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | Прочитать до истечения и при равенстве. Раздельно проверить нижнюю и верхнюю границы интервала. После запуска исключить преждевременное продление. Повторить после смены идентичности загрузки. До восстановления доверия при разрыве шкалы требовать свежее свидетельство. При опережении системных часов сверить чтение и истечение на обеих границах UTC и сразу выше верхней границы. |
| B-02 | .2 | При reject сохранить строки. Прервать явное expire, после восстановления сверить архив и активные строки. Отклонить возврат к disabled. |
| C-01 | Все | Эксплуатация проверяет потерю и возврат свидетельств на целевом профиле. Открывать приём при допустимом времени после активации. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/state-04-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.

14.12.2026 · Уточнены предложенные проверки после [локального разбора](../verification/state-04-review.md#residual).
