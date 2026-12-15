# SD-OPS-03 · Общая политика SMB

[English](../../requirements/SD-OPS-03.md) · [Ревью](../verification/ops-03-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-03)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-13 · SI-2 · 6899d35d |
| Владелец всех пунктов | Транспорт и эксплуатация |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#ops-03) · [RISK-REGISTER](../RISK-REGISTER.md#ops-03) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B2 B5 B6 · CLI и демон → заданная точка SMBJ → общий ресурс или отдельная сессия CHANGE_NOTIFY. Оператор отвечает за разрешение имён, сетевой экран, учётную запись и ACL.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-OPS-03.1 | TRUST · MUST · High | RISK-OPS-31 | При required отклонять отсутствие подтверждения шифрования до доступа к ресурсу, включая переподключение и уведомления. |
| SD-OPS-03.2 | TRUST · MUST · High | RISK-OPS-32 | Закрепить согласованные адресаты и минимальные права за маршрутами. При отсутствии необходимых прав запретить допуск. |
| SD-OPS-03.3 | TRUST · MUST · High | RISK-OPS-33 | Для каждой точки указать разрешение имён, способ подтверждения узла, разрешённые направления сети и минимальные роли. Перепроверять сессии данных и уведомлений при переподключении и прекращать отозванный доступ к согласованному сроку. |

<a id="owners"></a>
## 3. Ответственность и выбор

Эксплуатации решить, оправдывает ли совместимость ослабление для S1–S3 и E3. Для конфиденциальности предпочтителен required.

Эксплуатация управляет разрешением имён, исходящими соединениями и ролями сервера. Транспорт сверяет свидетельства узла по профилю. От решения оператора задать предельную задержку отзыва в секундах и указать способ завершения существующих сессий.

<a id="failure"></a>
## 4. Отказ и восстановление

Изолировать сессии по адресатам. Менять секреты через перезапуск. При переподключении повторять проверку, после сбоя уведомлений сохранять опрос.

Разрешение имён → сетевая политика → узел → ресурс. При сомнении в узле остановить затронутый обмен и уведомить эксплуатацию. Возобновить после сверки. Опрос также требует доверенного канала данных.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [SmbjShareClientFactory](../../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbjShareClientFactory.java), [SmbjChangeNotifySessionFactory](../../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbjChangeNotifySessionFactory.java) | [SmbjShareClientFactoryTest](../../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbjShareClientFactoryTest.java), [SmbjChangeNotifySessionFactoryTest](../../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbjChangeNotifySessionFactoryTest.java), [SmbEncryptionContractIT](../../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbEncryptionContractIT.java) | B-01, C-01 |
| .2 | [SmbSessionPool](../../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbSessionPool.java), [remote-storage-sync.md](../../../../docs/guides/remote-storage-sync.md) | [SmbEncryptionContractIT](../../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbEncryptionContractIT.java) | B-02, C-01 |
| .3 | [G05](../verification/coverage-review.md#g05) · Предлагаемая мера | Проверка шифрования сама по себе не подтверждает настройки разрешения имён, сетевого экрана, привязку узла и смену полномочий. | B-03, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-03) · [Меры, тесты и ограничения](../verification/ops-03-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | Сравнить шифрованную и неподтверждённую сессии обеих фабрик. Только успешная открывает ресурс. Учесть ошибку чтения состояния шифрования. Проверить отсутствие открытия ресурса, закрытие клиента и успех новой сессии. |
| B-02 | .2 | Проверить разрешённые действия службы и запрет записи поставщику в закрытые каталоги до и после смены секрета. Разделить права на загрузку, публикацию, карантин импорта и уведомления. Проверить запрет изменения данных другого маршрута. |
| B-03 | .3 | Смоделировать ожидаемый и чужой узел, ротацию и переподключение данных и уведомлений. Исключить файловые операции при расхождении и прежние права на границе срока отзыва. Поддерживать оба сеанса активными при смене полномочий. Сопоставить последний доступ со старыми правами и первый отказ с результатами новых соединений. [G05](../verification/ops-03-review.md#g05) |
| C-01 | Все | Эксплуатация фиксирует узел, согласованную политику, результаты проверки прав и очистки на каждом тестовом ресурсе без секретов. Подтвердить разрешённый и запрещённый маршруты, закрытие файла до передачи, разные роли поставщика и службы и задержку отзыва для обоих видов сессий. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/ops-03-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.

2026-12-13 · Предложены .3 и B-03. Расширена C-01. Согласование открыто.

14.12.2026 · Уточнены предложенные проверки после [локального разбора](../verification/ops-03-review.md#residual).
