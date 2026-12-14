# SD-DOC-02 · Просмотр и возобновление приёма документов

[English](../../requirements/SD-DOC-02.md) · [Ревью](../verification/doc-02-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-02)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-14 · SI-2 · 440b1d51 |
| Владелец всех пунктов | Владельцы CLI и приёма |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#doc-02) · [RISK-REGISTER](../RISK-REGISTER.md#doc-02) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B1 B5 B6 · Локальный оператор → picocli ingest status или resume → журнал допуска → демон. Доступ к журналу определяет ОС. С файлом работает демон.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-DOC-02.1 | REC · MUST · High | RISK-DOC-21 | Однократно снять удержание точной версии, увеличив версию на единицу с сохранением идентичности, порядка, намерения, свидетельств и бюджета парсера. При конфликте сохранить более новое состояние. |
| SD-DOC-02.2 | TRUST · MUST · Medium | RISK-DOC-22 | Ограничить доступ к журналу и выводу. Выдавать типизированный статус без текста документа и исключения. На хосте связать результат resume с субъектом, наблюдением и запрошенной версией. Отличать недоступность состояния от пустой очереди. |

<a id="owners"></a>
## 3. Ответственность и выбор

Эксплуатации выбрать ограничение доступа с аудитом хоста либо отдельный посредник команд с изменением установки. Общие учётные записи ограничивают атрибуцию. Сохранить SD-DOC-01.5 в D3 и P2.

<a id="failure"></a>
## 4. Отказ и восстановление

Отсутствующий явный ID или конфликт возобновления дают код 1. Пустой статус без ID даёт 0. Resume сбрасывает обычное состояние выполнения, сохраняя попытку парсера и время. Приостановленный успех ещё может требовать подтверждения регистрации. Исключить завершённую регистрацию и окончательный отказ.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [DocumentAdmissionOperations](../../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/admission/DocumentAdmissionOperations.java), [FileDocumentAdmissionJournal](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/FileDocumentAdmissionJournal.java), [JdbcDocumentAdmissionJournal](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentAdmissionJournal.java) | [DocumentAdmissionCompletionTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/ingest/admission/DocumentAdmissionCompletionTest.java), [FileSourceMessageHandlerIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/FileSourceMessageHandlerIT.java) | B-01, C-01 |
| .2 | [IngestCommand](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/IngestCommand.java), [CliRunner](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/CliRunner.java#L30), [FileDocumentAdmissionJournal](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/FileDocumentAdmissionJournal.java#L168), [AppConfig](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/AppConfig.java) | [EarlyCliLauncherTest](../../../../adapters/adapter-cli-picocli/src/test/java/com/iocextractor/adapter/in/cli/EarlyCliLauncherTest.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-02) · [Меры, тесты и ограничения](../verification/doc-02-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | Совместить два resume одной версии и перезапустить. Проверить один переход журнала, сохранение попытки парсера, отсутствие перемещения файла и канонической записи со стороны CLI. Отказ и завершённая регистрация остаются закрытыми. Отдельно дать демону обновить запись между чтением и заменой. Сохранить новую причину. |
| B-02 | .2 | Сравнить пустой, адресный и отсутствующий статус и версии журнала. Проверить допустимые коды и поля бюджета в диагностике, неизменность допуска и отсутствие метки документа в stdout и stderr. Закрыть доступ к непустому журналу. Запрос головы, запрос по ID и возобновление должны завершиться ошибкой без стека и пути. Вернуть доступ и сверить исходное удержание. |
| C-01 | Все | Эксплуатация проверяет недоступность журнала постороннему и сопоставляет разрешённые и конфликтующие команды с сохранённым аудитом на каждом профиле. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/doc-02-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.

14.12.2026 · Уточнены .2 и обе проверки B по результатам [локальной проверки](../verification/doc-02-review.md#access). Решение открыто.
