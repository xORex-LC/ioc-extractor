# SD-DOC-02 · Просмотр и возобновление приёма документов

[English](../../verification/doc-02-review.md) · [SD-DOC-02](../requirements/SD-DOC-02.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-02)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Владельцы CLI и приёма

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#doc-02) · [THREAT-REGISTER](../THREAT-REGISTER.md#doc-02) · [RISK-REGISTER](../RISK-REGISTER.md#doc-02)

4–6 · [Варианты решения](../requirements/SD-DOC-02.md#owners) · [Восстановление](../requirements/SD-DOC-02.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

AppConfig выбирает файловый журнал ./var/ledger/document-admission по шаблону установки либо JDBC по настройке. Status выбирает указанное наблюдение или первое доступное для восстановления. Замена защищена файловой блокировкой либо условием SQL по наблюдению, версии и фазе. Ту же запись меняет демон. Привязка результата к субъекту через аудит хоста предложена отдельно. Команда выдаёт поля статуса.

[IngestCommand](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/IngestCommand.java), [AppConfig](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/AppConfig.java), [DocumentAdmissionOperations](../../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/admission/DocumentAdmissionOperations.java), [FileDocumentAdmissionJournal](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/FileDocumentAdmissionJournal.java), [JdbcDocumentAdmissionJournal](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentAdmissionJournal.java), [application.yml](../../../../packaging/templates/application.yml)

EarlyCliLauncherTest проверяет обязательные аргументы. DocumentAdmissionCompletionTest охватывает приостановленный успех и конкурентное изменение. FileSourceMessageHandlerIT проверяет устаревшую и актуальную версии. Приёму проверить оба хранилища между процессами.

[EarlyCliLauncherTest](../../../../adapters/adapter-cli-picocli/src/test/java/com/iocextractor/adapter/in/cli/EarlyCliLauncherTest.java), [DocumentAdmissionCompletionTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/ingest/admission/DocumentAdmissionCompletionTest.java), [FileSourceMessageHandlerIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/FileSourceMessageHandlerIT.java)

**FIND-DOC-21** · Medium · Владельцы CLI и приёма · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#doc-02) · [Условия возврата](../requirements/SD-DOC-02.md#acceptance)

В [G08](ops-05-review.md#g08) проверены статус, устаревший и повторный запросы продолжения для файлового и JDBC-журналов в последовательных JVM. Открыты конкуренция, роли хоста и аудит.

<a id="residual"></a>
### D2 · Однократное снятие удержания

14.12.2026 · `440b1d51` · SI-2 · B-01 и B-02. Две локальные JVM выполнили [IngestCommand](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/IngestCommand.java#L58) через picocli. Обе команды дождались друг друга после чтения версии 10 удержанной заявки перед [условной заменой](../../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/admission/DocumentAdmissionOperations.java#L28). [Файловая блокировка](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/FileDocumentAdmissionJournal.java#L154) и [обновление JDBC](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentAdmissionJournal.java#L94) дали одинаковые результаты.

- При обычном доступе пустая очередь дала код 0, неизвестный ID и устаревшая версия вернули 1. Статус по ID совпал со статусом первой заявки. Видны код отказа и параметры лимита, посторонний текст причины скрыт.
- В гонке одна команда прошла, другая сообщила о конфликте. После открытия в новой JVM версия 11 сохранила ранг 1, регистрацию, свидетельство захвата, намерение отказа и резерв повторной попытки парсера с отметкой времени. Общий счётчик попыток исполнения сброшен. Идентификатор и байты частного файла, хеш базы данных IOC не изменились.
- Когда служба приёма первой обновила удержание, команда получила отказ, новая причина сохранилась. Оба хранилища отклонили возобновление после отказа и после окончательного подтверждения. Успех команды означает только снятие удержания. Возможность завершить работу проверена в [D3](doc-03-review.md#disposition).

<a id="access"></a>
### FIND-DOC-22 · Недоступность статуса и вывод ошибок

Medium · Высокая уверенность · Блокирует проект .2 · Владельцы CLI и приёма. При закрытом локальном доступе и удержанной записи собранный CLI показал пустую очередь и код 0 для файлового журнала без указания ID. В обоих профилях запрос статуса по ID и команда возобновления вернули ошибку. В JDBC также отказал запрос головы очереди. При ошибках в stderr выводился стек вызовов, а для файлового журнала также путь к нему. Маркер документа не обнаружен. После возврата прав в обеих очередях снова видно исходное удержание. Оператор может пропустить остановку очереди, а вывод раскрывает детали реализации.

[Сканирование файлового журнала](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/FileDocumentAdmissionJournal.java#L168) принимает неопределённый результат за отсутствие каталога. В [Java 21](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/nio/file/Files.html#exists(java.nio.file.Path,java.nio.file.LinkOption...)) в обоих случаях возможен ответ false. Различать отсутствие, пустой журнал и недоступность. На [границе CLI](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/CliRunner.java#L30) возвращать краткую типизированную ошибку и ненулевой код. В [журнале аудита](https://cheatsheetseries.owasp.org/cheatsheets/Logging_Cheat_Sheet.html) связывать исполнителя, запрошенную версию и исход. C-01 и FIND-DOC-21 открыты. Изменение прав под одной учётной записью не подтверждает разделение ролей и сохранность аудита на установке.

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **FAIL · FIND-DOC-22**. До утверждения устранить расхождение с проектом .2 и пересмотреть открытые риски.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
