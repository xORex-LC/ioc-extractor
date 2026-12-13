# SD-OPS-02 · Применение конфигурации

[English](../../requirements/SD-OPS-02.md) · [Ревью](../verification/ops-02-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-02)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-13 · SI-2 · 6899d35d |
| Владелец всех пунктов | Сопровождающий установки и эксплуатация |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#ops-02) · [RISK-REGISTER](../RISK-REGISTER.md#ops-02) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B5 B6 · Оператор с правами root → ioc-config check/apply → копия YAML → проверка от имени службы → рабочий файл и демон. Импорты и окружение должны оставаться стабильными.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-OPS-02.1 | TRUST · MUST · High | RISK-OPS-21 | Применять только проверенные байты при исключительном владении всеми входами. Отклонять конфликты. |
| SD-OPS-02.2 | REC · MUST · High | RISK-OPS-22 | Требовать активную службу и общий UP. При неготовности восстановить файл и сообщить о неудаче восстановления. |

<a id="owners"></a>
## 3. Ответственность и выбор

Эксплуатации выбрать согласованное изменение импортов либо неизменный комплект с затратами на миграцию. Перед откатом сверить O1, O4 и P3.

<a id="failure"></a>
## 4. Отказ и восстановление

При неуспехе восстановить YAML и повторить запуск. После прерывания между перемещениями нужна сверка до повтора. Записи в БД могут сохраниться.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [ioc-config](../../../../packaging/templates/ioc-config), [IocSemanticConfigurationCheck](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocSemanticConfigurationCheck.java) | [packaging-contract-test.sh](../../../../packaging/tests/packaging-contract-test.sh), [IocConfigurationContextIT](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/IocConfigurationContextIT.java) | B-01, C-01 |
| .2 | [ioc-config](../../../../packaging/templates/ioc-config) | [packaging-contract-test.sh](../../../../packaging/tests/packaging-contract-test.sh) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-02) · [Меры, тесты и ограничения](../verification/ops-02-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | После check хеш прежний. При занятой блокировке второй apply отклонён. После успеха хеш совпал с проверенной копией. |
| B-02 | .2 | Проверить успех на попытке 40 и исчерпание 40 попыток. Только во втором случае ожидаются возврат прежнего хеша и ошибка. |
| C-01 | Все | Эксплуатация проверяет защиту копий и отклонённого файла, восстановление работоспособности прежней конфигурации на временном хосте systemd. Сравнить все импортированные файлы при проверке и активации. При откате проверить совместимость с состоянием, изменённым до сбоя. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/ops-02-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.
