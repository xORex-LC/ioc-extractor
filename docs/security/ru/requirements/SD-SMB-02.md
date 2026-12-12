# SD-SMB-02 · Восстановление очереди до фиксации снимка CSV

[English version](../../requirements/SD-SMB-02.md) · [Конвенция](../../../conventions/ru/security-engineering-convention.md) · [Реестр](../../requirements/README.md)

| Поле | Значение |
|---|---|
| Проект | Черновик · предложена редакция 1 · 12.12.2026 |
| Владелец | Управляемый импорт в `ioc-application` |
| Основание | `6c6906d85c1e2112a37db2cd86b654fe3b042a5c` · [шаблон установки](../../../../packaging/templates/application.yml) |
| Реализация | Частичная. Вернуться после утверждения проекта и сверки с SD-SMB-03. |
| Источники | [Ревью](../verification/smb-import-queue-review.md) · [цели](../SECURITY-OBJECTIVES.md#queue) · [риски](../RISK-REGISTER.md#queue) |
| Ограничения | [ADR 0024](../../../ADR/ru/0024-managed-dataframe-import.md) · [ADR 0025](../../../ADR/ru/0025-managed-import-smb-service-namespace-and-terminal-retention.md). Исключений нет. |

<a id="scope"></a>
## 1. Область и границы доверия

[Управляемый импорт](../../../dev/ru/dataframe-import.md) · [Потоки](../THREAT-MODEL.md#queue)

Импорт по умолчанию выключен. Рассматриваем демон с двумя хранилищами JDBC, фиксированным сроком действия, проверенными каталогами, одним SMB и одним локальным источником. Границы идут от регистрации через переход владения до фиксации снимка или отказа. Учтены повторный импорт из CLI и восстановление. Последующую запись проверяем для контроля порядка и последствий. Загрузка документов обособлена. Бюджеты копирования и отмена относятся к SD-SMB-03.

В секции `ioc.dataframe-import.runtime` шаблон задаёт `limits.maximum-snapshot-bytes` (M) в 268435456 байт, `retry.delay` в 2 с, `detect.reconcile-interval` в 2 с и `limits.recovery-batch-size` в 100. Учитывать действующие проверенные переопределения. Задержка повтора не задаёт срок завершения.

<a id="requirements"></a>
## 2. Гарантия безопасности

Каждая зарегистрированная поставка должна получить закреплённый снимок, доказанный окончательный отказ либо наблюдаемую остановку с сохранением владения и порядка FIFO без неправомерных изменений данных. Для всех пунктов предложена обязательность MUST. Номер риска относится к RISK-SMB.

| Пункт | Категория · приоритет | Риск | Проверяемое требование | Владелец |
|---|---|---|---|---|
| SD-SMB-02.1 | DATA · High | 08, 10 | На повторах сохранять действующую регистрацию и ранг. К обработке бизнес-данных допускается только первая незавершённая поставка, даже при отсрочке. | Импорт и JDBC |
| SD-SMB-02.2 | TRUST · Critical | 09 | Перед принятием сверить источник, поставку, кандидата и частный объект. При конфликте сохранить оба объекта и остановиться. Не перезаписывать чужой файл. | Адаптеры источников |
| SD-SMB-02.3 | REC · High | 08, 10 | Различать доказанный постоянный отказ, временный сбой и неясное владение. Повторять временную ошибку по наступлении срока. Числа попыток недостаточно для отказа. | Импорт |
| SD-SMB-02.4 | REC · High | 08, 11 | На первой позиции завершать доказанный постоянный отказ через долговечный отчёт и подтверждённое размещение файла до TERMINAL / REJECTED. Исключить новую регистрацию той же отклонённой поставки. | Импорт и адаптеры |
| SD-SMB-02.5 | DATA · Critical | 10, 11 | До фиксации снимка допустимы только координация, регистрация и сохранение свидетельств. Запрещены подготовка строк, запись, продление и смена ревизии. После записи сверять подтверждение без повторного применения. | Хранилище |
| SD-SMB-02.6 | REC · High | 08, 12 | До срока эскалации показать безопасную причину и возраст ожидания. После завершения рассмотреть следующую допустимую поставку при первом успешном проходе обработки. | Bootstrap и эксплуатация |
| SD-SMB-02.7 | TRUST · High | 09, 12, 13 | Ограничить доступ к свидетельствам. Без сохранённых проверенных байтов отказать в повторном импорте до регистрации. Защитить байты при повторе и удалять только подтверждённые остатки завершённой поставки. | Повторный импорт и очистка |

<a id="owners"></a>
## 3. Ответственность

Приложение отвечает за классификацию и порядок. Адаптеры передают типизированные сведения, защищают частные каталоги и проверяют версию при переходах. Эксплуатация настраивает права, проверяет поведение сервера, контролирует возраст ожидания и согласует переподачу. Поставщики закрывают файлы и дают исправлениям новые имена. Изменений API общих библиотек не предлагается. До миграции проверить совместимость отчётов, незавершённых поставок и повторного импорта.

<a id="failure"></a>
## 4. Отказ и восстановление

| Этап | Предложенный исход и основание |
|---|---|
| До переименования | Сверить объявленный размер с M. При равенстве продолжить проверки. Выше M исключить копирование. Для зарегистрированного подтверждённого кандидата допускается захват только для карантина. При небезопасном переходе сохранить регистрацию. |
| После переименования | Принимать только совпадающий частный объект. Подтверждённое стабильное превышение ведёт в карантин. Расхождение или неясный исход перемещения требуют сверки. Частичную копию не публиковать. |
| Разрыв связи или недоступное хранилище | Сохранить идентификатор, позицию и срок повтора. Перед продолжением сверить долговечные данные. Недостаток сведений не разрешает удаление или продвижение. |
| Сбой отчёта или карантина | Продолжить недостающий шаг с прежним идентификатором. Сохранить источник, позицию, причину, лимит, известный размер, расположение и явное отсутствие снимка. Освободить очередь только после фиксации конечного состояния. |

Предложение по .6. Отсчитывать T секунд от первого неразрешённого отказа поставки, сохраняя время при повторах и перезапуске. При возрасте ≥ T нужен сигнал, если отказ сохраняется. О конфликте владения сообщать сразу. Эксплуатация отдельно контролирует потерю демона или канала статуса. Владелец сервиса и эксплуатация согласуют T и период мониторинга до утверждения. Сигнал не разрешает обход очереди.

<a id="trace"></a>
## 5. Реализация и тесты

| Пункты | Мера | Свидетельство | Пробел до подтверждения реализации |
|---|---|---|---|
| .1, .3 | [DataframeImportAdmissionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionService.java) · [JdbcImportDeliveryLedger](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportDeliveryLedger.java) | [DataframeImportAdmissionServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportAdmissionServiceTest.java) · [ImportDeliveryLedgerContractTest](../../../../core/ioc-application-tck/src/main/java/com/iocextractor/application/tck/dataframeimport/ImportDeliveryLedgerContractTest.java) | Импорт · классификация постоянного отказа и восстановление двух источников |
| .2, .4 | [SmbManagedImportSourceLifecycle](../../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportSourceLifecycle.java) · [LocalManagedImportSourceLifecycle](../../../../adapters/adapter-ingest/src/main/java/com/iocextractor/adapter/in/ingest/LocalManagedImportSourceLifecycle.java) | [SmbManagedImportSourceLifecycleIT](../../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportSourceLifecycleIT.java) · [LocalManagedImportSourceLifecycleIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalManagedImportSourceLifecycleIT.java) · [LocalFilesystemImportSnapshotStoreIT](../../../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/LocalFilesystemImportSnapshotStoreIT.java) | Адаптеры · ранний карантин и [OPS-8](../../../ru/KNOWN-ISSUES.md#ops-8) |
| .4, .5 | [DataframeImportProcessingService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportProcessingService.java) · [JdbcCanonicalImportWriter](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriter.java) | [DataframeImportProcessingServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportProcessingServiceTest.java) · [JdbcCanonicalImportWriterContractIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriterContractIT.java) | Хранилище · отчёт без снимка и отсутствие изменений базы IOC |
| .6 | [DataframeImportRuntimeConfiguration](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportRuntimeConfiguration.java) · [JdbcImportStatusReader](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java) | [DataframeImportHealthIndicatorTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DataframeImportHealthIndicatorTest.java) · [OPS-10](../../../ru/KNOWN-ISSUES.md#ops-10) | Эксплуатация · возраст и сигнал при перезапуске |
| .7 | [DataframeImportReplayService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportReplayService.java) · [DataframeImportRetentionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportRetentionService.java) | [SmbManagedImportHardeningContractIT](../../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbManagedImportHardeningContractIT.java) | Импорт · допустимость повторного импорта и конкуренция с очисткой |

<a id="acceptance"></a>
## 6. Критерии приёмки

Использовать ограниченные синтетические данные, управляемое время и изолированные хранилища. Раздельно фиксировать журнал, оба расположения файла, снимки, отчёты, ранг, подтверждения и канонические строки. Для B поставить допустимую локальную поставку после SMB, затем по возможности поменять источники местами. Сверить конфликтующие значения с независимо рассчитанным порядком. Проверить очистку после каждого прогона.

| Проверка | Пункты | Действие и ожидаемый результат |
|---|---|---|
| A-01 | .1, .3 | Повтор обнаружения и конкуренция версий. Остаются одна регистрация и один ранг. Устаревший переход не влияет на состояние. |
| A-02 | .2–.4 | При M−1 и M допустить корректные снимки. При стабильном M+1 завершить отказ без копирования. Смена идентичности требует остановки. Повторить с переопределениями. |
| A-03 | .3, .6 | Проверить моменты до и при наступлении срока повтора и T. Раннего повтора нет. Перезапуск сохраняет возраст. К T сигнал содержит безопасные идентификаторы без входных данных и секретов. |
| B-01 | .1–.6 | [SD-SMB-03 B-02](../verification/smb-import-copy-review.md#joint) · Совместно с SD-SMB-03 остановить копирование после захвата при подтверждённом превышении (например, после снижения M при перезапуске с уже захваченным файлом), перезапустить и пересканировать. Один отказ, один объект карантина. Нет фиксации части, зависшего резерва, продления IOC или смены ревизии от первой поставки. Вторая записана один раз. |
| B-02 | .1–.3, .5, .6 | Прервать связь до и после переименования. После восстановления сохраняется идентификатор, вторая поставка ждёт, обе записаны по порядку. Потеря уведомления не меняет порядок. |
| B-03 | .2–.6 | Оба файла есть, оба отсутствуют либо данные противоречивы. Сохранить свидетельства, сразу сообщить, исключить запись и обход. Продолжить только после проверенной сверки. |
| B-04 | .1, .4, .5 | Перезапуск после копирования до фиксации, после отчёта, после карантина и после допустимой записи до подтверждения. Восстановить каждый эффект однократно. Допустить отдельное исправление. |
| B-05 | .6, .7 | Совместить повторный импорт с очисткой. Без байтов нет новой регистрации. Допустимый повтор получает связанный новый идентификатор и сохраняет оригинал при копировании. Проверить статус со сроком повтора и без него. |
| C-01 | .2, .4, .7 | На каждом поддерживаемом типе тестового сервера проверить переименование без замены, запрет поставщику доступа в частные каталоги и точечную очистку. |
| C-02 | .1, .3, .5, .6 | Повторить B-01–03 на поставляемом демоне. Измерить возраст ожидания, доставку сигнала и продвижение после восстановления. Записать хеш архива, JDK, SMBJ, сервер, профиль и очистку. |

<a id="release"></a>
## 7. Решения по выпуску и CI

После принятия предлагается проверять для затронутых PR и кандидатов свежие отчёты `make verify`, включая Surefire, Failsafe и SpotBugs. Владелец импорта проверяет успешные применимые A/B и отдельные C для заявленной среды. Отсутствие, устаревание, пропуск или отмена обязательной проверки блокируют подтверждение. Установленное нарушение MUST блокирует утверждение. Действуют [правила принятия решений](../../../conventions/ru/security-engineering-convention.md#gates). SEC-GOV-3 выполняется вручную. Специальный контроль очереди в CI не заявлен.

<a id="history"></a>
## 8. Пересмотр и решения

12.12.2026 · Черновик 1 на рассмотрение сопровождающему. Пересмотреть при изменении порядка, сроков, свидетельств, повторного импорта, хранения или прав источников. [Открытые решения](../verification/smb-import-queue-review.md#decision).
