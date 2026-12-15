# SD-OUT-03 · Публикация SMB и доверие получателя

[English](../../requirements/SD-OUT-03.md) · [Ревью](../verification/out-03-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#out-03)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-14 · SI-2 · `440b1d51` |
| Владелец всех пунктов | Публикация, транспорт и получатель |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#out-03) · [RISK-REGISTER](../RISK-REGISTER.md#out-03) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B2 B5 B6 · CLI sync publish или all, опрос или событие демона → каталог E2 → пара в журнале → ресурс O3 → получатель. Требуется отдельное пространство назначения.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-OUT-03.1 | TRUST · MUST · High | RISK-OUT-31 | Получатель игнорирует временные каталоги и до применения проверяет маркер, состав, размеры и хеши, отклоняя несоответствия. |
| SD-OUT-03.2 | REC · MUST · Critical | RISK-OUT-32 | Эксплуатация изолирует назначения. Публикация сохраняет конфликтующие завершённые данные и отклоняет изменение привязки существующей пары. |
| SD-OUT-03.3 | TRUST · MUST · High | RISK-OUT-33 | Связать издателя, профиль, назначение, ревизию и срок действия с независимо доверенным эталоном. Помнить последнюю принятую версию после перезапуска. Для отката требовать отдельное разрешение и аудит. |

<a id="owners"></a>
## 3. Ответственность и выбор

Получателю проверять файлы самостоятельно либо потребовать более дорогого обратного чтения отправителем. Оба варианта требуют исключительного владения записью и доверия к происхождению манифеста.

Отправитель указывает поколение. Получатель выбирает независимый защищённый каталог либо проверяемое свидетельство издателя и хранит историю приёма. До проверки согласовать с владельцем данных предельный возраст в секундах. Назначение определяет [E4](SD-OUT-04.md).

Публикации и хранилищу предусмотреть общую проверку привязки для обнаружения, повтора, события и очистки. Учитывать фактического получателя и каталог вместе с идентификатором цели. Смена сетевого ресурса под тем же именем требует явного перехода. Новый идентификатор может привести к отправке всех сохранённых срезов. До перехода согласовать с эксплуатацией допустимость такой выдачи.

<a id="failure"></a>
## 4. Отказ и восстановление

Отклонить несовпадение маркера. Итоговый каталог без маркера может удаляться при повторе. Сверять зависшие операции. ABANDONED снимает удержание P5 без доказательства доставки.

Срез E2 → маркер E3 → история получателя. Отклонить недоверенную или более раннюю выдачу. Прежнюю использовать только в пределах разрешённого срока, затем приостановить и оповестить.

При конфликте привязки сохранить прежнюю пару и локальные данные, сообщить о расхождении, остановить передачу и очистку для этой пары. Оператор должен явно определить судьбу прежнего обязательства.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [ArtifactPublishService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/ArtifactPublishService.java), [SmbFileTransport](../../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbFileTransport.java) | [ArtifactPublishServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/sync/ArtifactPublishServiceTest.java), [SmbFileTransportIT](../../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbFileTransportIT.java) | B-01, C-01 |
| .2 | [ArtifactPublishService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/ArtifactPublishService.java), [JdbcPublishLedger](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcPublishLedger.java), [SmbFileTransport](../../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbFileTransport.java), [PublishLedgerSliceRetentionGuard](../../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/PublishLedgerSliceRetentionGuard.java), [PublishLedgerSliceRetentionGuard](../../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/PublishLedgerSliceRetentionGuard.java#L24) | [ArtifactPublishServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/sync/ArtifactPublishServiceTest.java), [JdbcPublishLedgerIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcPublishLedgerIT.java), [SmbFileTransportIT](../../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbFileTransportIT.java) | B-02, C-01 |
| .3 | [G05](../verification/coverage-review.md#g05) · Предлагаемая мера | Совпадение маркера не доказывает независимого происхождения и последней применённой получателем версии. | B-03, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#out-03) · [Меры, тесты и ограничения](../verification/out-03-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | Принять целый итоговый срез. В тестовой копии изменить байты без смены длины и маркера. Проверить отказ даже при успехе в журнале. Потерять ответ после записи маркера, перезапустить и сопоставить решения отправителя, очистки и получателя. |
| B-02 | .2 | Повторить совпадающую запись и отдельно изменить привязку или маркер. Исключить перезапись, сохранить исходную пару и продвижение других назначений. После перезапуска изменить только каталог, отдельно сменить ресурс под прежним именем подключения. Для ожидающих и успешных пар требовать сообщения о конфликте при пробном запуске, сверке и обработке события. Исключить передачу и снятие защиты P5. |
| B-03 | .3 | Принять новую разрешённую ревизию с теми же байтами. После перезапуска отклонить старую целую версию и недоверенную замену манифеста вместе с файлами. Различить разрешённый откат. Проверить отставание одного артефакта в профиле из нескольких. Сверить по независимой истории. [G05](../verification/out-03-review.md#g05) |
| C-01 | Все | Эксплуатация и получатель проверяют запрет посторонней записи, восстановление после прерывания переименования и независимую сверку данных на выделенном стенде. Прервать обновления до конца срока. На границе проверить отказ, сигнал и последующее восстановление у получателя даже при успешной публикации. Включить пересечение срока интервалом неопределённости часов и потерю свидетельств времени. Зафиксировать последнее использование и время оповещения. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/out-03-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.

2026-12-13 · Предложены .3 и B-03. Расширена C-01. Согласование открыто.

2026-12-14 · [Привязка и очистка после перезапуска](../verification/out-03-review.md#binding).
