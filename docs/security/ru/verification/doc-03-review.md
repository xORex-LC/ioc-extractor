# SD-DOC-03 · Владение файлом и завершение приёма

[English](../../verification/doc-03-review.md) · [SD-DOC-03](../requirements/SD-DOC-03.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-03)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Приём демона и эксплуатация

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#doc-03) · [THREAT-REGISTER](../THREAT-REGISTER.md#doc-03) · [RISK-REGISTER](../RISK-REGISTER.md#doc-03)

4–6 · [Варианты решения](../requirements/SD-DOC-03.md#owners) · [Восстановление](../requirements/SD-DOC-03.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Spring Integration просматривает до max(256, maxMessagesPerPoll) записей за вызов сканера. Необязательные уведомления занимают до половины. Обход продолжается в обоих режимах. По шаблону возраст mtime ≥ 2 с. sealClaim закрепляет частную копию для хеширования.

[IngestFlowConfiguration](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/IngestFlowConfiguration.java), [BoundedInboxScanner](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/BoundedInboxScanner.java), [IngestFileListFilter](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/IngestFileListFilter.java), [FileSystemSourceLifecycle](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/FileSystemSourceLifecycle.java), [OrderedDocumentAdmissionHandler](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/OrderedDocumentAdmissionHandler.java), [DocumentAdmissionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/admission/DocumentAdmissionService.java), [application.yml](../../../../packaging/templates/application.yml)

boundedScannerContinuesFromItsLastDirectoryPosition проверяет оба режима. restartDoesNotClaimReplacementAtReservedInboxPath проверяет перезапуск. Эксплуатации подтвердить профиль установки.

[IngestFileListFilterIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/IngestFileListFilterIT.java), [FileSystemSourceLifecycleIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/FileSystemSourceLifecycleIT.java), [FileSourceMessageHandlerIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/FileSourceMessageHandlerIT.java)

**FIND-DOC-31** · Medium · Приём демона и эксплуатация · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#doc-03) · [Условия возврата](../requirements/SD-DOC-03.md#acceptance)

<a id="residual"></a>
### D3 · Владение при перезапуске

14.12.2026 · `440b1d51` · SI-2 · B-01 и B-02, локальная файловая система Linux. В обоих режимах сканирования временные и скрытые имена исключены. Подходящий CSV с будущей отметкой и возрастом 1999 мс отложен, при 2000 и 2001 мс допущен. [Фильтр](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/IngestFileListFilter.java#L67) не может доказать закрытие файла писателем. Публиковать закрытые файлы из исключённого каталога, ограничить доступ к частным каталогам. В [S1](smb-fetch-review.md#decision) остаются отдельные требования к коллизиям и смене версии.

В каждом из восьми опытов использовали три JVM, файловый журнал либо JDBC и регистрацию в SQLite. После переноса в частный каталог до записи о захвате по исходному имени появился новый файл. [Восстановление](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/OrderedDocumentAdmissionHandler.java#L250) сохранило ранг 1 и не затронуло новый файл. В случаях с однозначным результатом после второго прерывания [архивация](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/FileSystemSourceLifecycle.java#L174) или [отказ](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/DocumentRejectionFiles.java#L47) завершились по перемещённому файлу. При одновременном наличии частного файла и файла назначения сохранились оба, регистрация осталась открытой. Проверено завершение работы с файлами без канонической записи. Для C-01 и FIND-DOC-31 остаются тома установки, права писателей и читателей.

<a id="disposition"></a>
### FIND-DOC-33 · Отказ не завершается в профиле JDBC

High · Высокая уверенность в локальном результате · Блокирует проект .3 · Владельцы приёма и JDBC. На границе подготовки задали восемь [исходов парсера](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/FileSourceMessageHandlerIT.java#L437). В файловом журнале все восемь завершились подтверждённым отказом. В JDBC завершился один, семь остались на удержании. [Шаблон установки](../../../../packaging/templates/application.yml#L514) выбирает файловый журнал отдельно от хранилища служебной БД.

Набор кодов [диспетчера](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/DurableDocumentDispatcher.java#L446) расходится с [допустимыми кодами журнала](../../../../adapters/adapter-store-jdbc/src/main/resources/com/iocextractor/adapter/out/store/jdbc/service/v16__document_rejection.sql#L23). При [отказе записи](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/DurableDocumentDispatcher.java#L494) частный файл сохраняется. Следующая заявка дошла до подготовки, но не смогла обойти удержанную голову очереди. В отдельной проверке перезапуска и [возобновления](doc-02-review.md#residual) с резервированием попыток сохранился лимит повторов. После резервирования попыток имитатор подготовки вызывался дважды. До третьего запуска дело не дошло. Удержание сохранилось.

Рекомендуется новая миграция и отдельное восстановление уже удержанных заявок с сохранением порядка и свидетельств. До допуска профиля JDBC проверить новую и обновлённую схемы с обоими журналами. Смена настройки журнала сама по себе не переносит ожидающие заявки. Повторить при изменении исходов парсера, схемы или порядка очереди. В этом сравнении не использовали настоящий парсер и SMB, простой на хосте не проверяли.

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **FAIL · FIND-DOC-33**. До утверждения устранить расхождение с проектом .3 и пересмотреть открытые риски.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
