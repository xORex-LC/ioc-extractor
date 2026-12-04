# Известные проблемы и технический долг

[English version](../KNOWN-ISSUES.md)

Реестр разделяет действующие дефекты и недостающую квалификацию, сознательно
отложенные расширения и завершённые работы. ID стабильны и не используются
повторно. Устройство возможностей описывается в capability docs, решения — в ADR,
результаты конкретных кандидатов — в release records; этот документ определяет
оставшуюся проблему, последствия и условие завершения.

Статусы сверены **2026-12-03** по исходникам `0.3.0-SNAPSHOT` и сохранённым
свидетельствам квалификации. Проверка кода, точечный тест или исторический
нагрузочный результат не подтверждают свежий полный релизный gate либо другое
развёртывание.

## Как пользоваться реестром

| Состояние | Значение |
|---|---|
| `open` | Остаётся доказанный дефект или принятая задача реализации |
| `partial` | Часть реализована; указанный остаток ещё открыт |
| `qualification` | Реализация есть, но нет названной проверки цели или приёмки |
| `deferred` | Сознательно отложенное улучшение; начинать по указанному триггеру |
| `closed` | Исходный объём реализован и подтверждён; последующие ограничения учитываются отдельно |
| `out-of-scope` | Предложение явно исключено из текущего объёма продукта |

Владельцы обозначают ответственность, а не новые назначения или сроки.
Прежние оценки трудоёмкости не являются текущим расписанием. Не закрывайте пункт
только по успеху постороннего gate или наличию интерфейса. При закрытии сохраните
ID и перенесите результат со свидетельствами в архив. Ссылка на пункт использует
его ID строчными буквами, например `KNOWN-ISSUES.md#ops-11`.

Сначала устраняйте возможную потерю/пропуск входа и несогласованную активацию
([OPS-12](#ops-12)),
параллельно рассматривая безопасность [SRC-3](#src-3). Затем — отказы повторов/
статуса и оставшуюся ресурсную/эксплуатационную квалификацию. Новое обогащение,
форматы и инструменты не заменяют эту работу.

## Дефекты sync, статуса и развёртывания

<a id="7-экспорт--упаковка--ops-exp--ops"></a>
<a id="ops-10"></a>
### OPS-10 — Import status падает на NULL retry deadline

**Решение по релизу, 2026-11-17:** владелец перенёс исправление за пределы
0.3.0. Дефект остаётся открытым; его последствия и критерии закрытия ниже актуальны.

**Open · владелец: JDBC status/bootstrap health.** `JdbcImportStatusReader` читает
SQL NULL через `getObject("next_attempt_at_ms", Long.class)`, что отвергает выбранный
SQLite driver. Реальный CLI после replay в `SNAPSHOT_PINNED` получил
`Bad value for type Long`. `DataframeImportHealthIndicator` использует тот же
reader; этот отказ статуса не доказывает неуспешность canonical commit.

Закрытие: nullable read и регрессии для пустой очереди, головы с NULL/ненулевым
deadline и реальных CLI/health на nonterminal work. Не подменяйте timestamps
в БД для сокрытия ошибки. См. [reader](../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java)
и [эксплуатацию import](../guides/ru/dataframe-import.md).

<a id="ops-12"></a>
### OPS-12 — Fetch landing может заменить конкурентный вход

**Решение по релизу, 2026-11-17:** владелец перенёс исправление за пределы
0.3.0. Дефект остаётся открытым; согласуйте всех писателей inbox и сохраняйте
ограничения landing ниже. Отсрочка не обеспечивает no-replace ownership.

**Open · владелец: fetch/local landing.** До OPS-11 две синхронизированные
загрузки с разных источников на Linux дали две записи FETCHED и один файл в
inbox. Сейчас хеш конечного имени учитывает ID источника, поэтому одинаковые
метаданные разных источников дают разные имена. Риск сохраняется, если другой
писатель создаст файл по тому же пути после проверки в `finalPathFor` и до
`Files.move(ATOMIC_MOVE)`. Перемещение может заменить этот файл.

Используйте различные конечные имена и согласуйте всех inbox writers; отдельный
CLI не разделяет полосу демона. Закрытие: атомарное владение/no-replace landing,
детерминированные регрессии endpoint/внешнего writer и сохранение crash-window
идемпотентности. См. [fetch service](../../core/ioc-application/src/main/java/com/iocextractor/application/sync/RemoteFetchService.java)
и [remote operations](../guides/ru/remote-storage-sync.md).

## Ресурсы, безопасность и квалификация цели

<a id="8-source-parsing--dependency-surface-src"></a>
<a id="src-3"></a>
### SRC-3 — Совпадения с advisories требуют security disposition

**Open · владелец: зависимости/security review и затронутые адаптеры.** JAR из
проверки 7 ноября содержал Jackson core/databind 2.21.5 и 3.1.5, Junrar 7.6.0, Guava 33.3.1-jre
и jsoup 1.23.1. Обновлённый OSV screen 2026-11-07 по его 171 внешней координате
вернул 11 advisory ID для этих семи координат. Это проверка затронутых версий,
не доказательство достижимости каждого уязвимого API в IOC.
Примеры: [Guava](https://github.com/advisories/GHSA-xxph-c9ww-hj94),
[jsoup](https://github.com/advisories/GHSA-65r4-943x-97jj),
[Jackson](https://github.com/advisories/GHSA-cxp5-3px4-pw24).

[Датированная матрица затронутых версий](../../.github/release-evidence/ru/0.3.0.md#src-3-датированная-проверка-затронутых-версий)
сохраняет все одиннадцать advisory ID, семь координат зависимостей и идентичность
проверенного JAR.

В исходниках релиза для этих находок выбраны Jackson 2.21.7 и 3.1.7, Junrar
7.6.1, Guava 33.7.2-jre и jsoup 1.23.2. В [ноябрьском отчёте Dependency-Check
по main](https://github.com/xORex-LC/ioc-extractor/actions/runs/43816366946) также
есть находки по SQLite. В исходниках релиза выбран sqlite-jdbc 3.54.1.0 с движком
SQLite 3.54.1, который включает исправления для десяти CVE из отчёта.
CVE-2026-119586 относится к отдельной утилите восстановления `sqlite3`.
Приложение использует встроенную библиотеку JDBC и не вызывает `.recover`.
Свежая проверка безопасности кандидата остаётся открытой. См.
[таблицу CVE SQLite](https://www.sqlite.org/cves.html).

Закрытие: рассмотрение достижимости/disposition каждого совпадения владельцем
либо совместимые обновления, regression/consumer checks и свежий релизный security
gate. Health развёртывания не является security-результатом; бессрочный suppression
не заменяет disposition. См. [политику безопасности](../SECURITY-ENGINEERING.md)
и [зависимости развёртывания](../guides/ru/deployment.md).

<a id="ing-15"></a>
### ING-15 — Ресурсная приёмка полного цикла больших документов

**Отложено владельцем 2026-12-03 · владелец: source/ingestion/private reducer/canonical storage и инструментарий нагрузочного CI.** Потоковая
обработка устранила исторический source OOM миллионных HTML/DOCX; фатальный отказ
dispatcher видим и восстанавливаем. На прежнем профиле 512 MiB миллионные прогоны
затем исчерпали квоту приватного SQLite до canonical commit; 100k превысили бюджеты
времени/writer. Поздние миллионный DOCX/серия 100 документов Native завершились
на явно расширенном профиле: heap 2 GiB, workspace 8 GiB, cgroup 6 GiB.

2026-12-02 [инженерный кандидат SRC-2](../../.github/release-evidence/ru/0.3.0.md#src-2-candidate-f661de51)
доставил в Windows SMB пять документов по миллиону вхождений каждый.
Для принятой конечной пачки использовали два воркера подготовки, пакеты по 1024
строки, heap 2 GiB, ограничения памяти cgroup 5/6 GiB и квоты workspace 8/32 GiB.
Доставка заняла от 119,10 до 881,25 секунды на документ. Для более широкой
приёмки нужно согласовать ресурсные и временные пределы полного цикла и
проверить заявленные сценарии нагрузки и параллельной обработки.
Результаты прежних неуспешных прогонов сохраняются.
См. [измерения](../dev/ru/native-capacity.md) и [sizing](../guides/ru/bulk-resource-sizing.md).

Владелец перенёс оставшееся исследование ING-15 за пределы 0.3.0 в отдельную
работу по нагрузочному CI в рамках [TOOL-3](#tool-3) с
[отдельной записью backlog](#performance-ci-backlog). В неё входят сравнение
профилей SQLite в одинаковых условиях, определение минимальных и рекомендуемых
ресурсов, устойчивой интенсивности поступления и времени обработки и доставки.
Сохранённые результаты SRC-2 служат исходными замерами. Возврат при планировании
этого CI. Для завершения нужны воспроизводимые прогоны с идентичностью бинарных
файлов, конфигурации, корпуса и хоста, согласованные пределы нагрузки, проверки
корректности и восстановления и сохранённые отчёты. Объём текущего релиза
ограничен измеренной конечной пачкой.

<a id="ing-16"></a>
### ING-16 — Расхождение UTC и долговечного high-water

**Partial · владелец: service coordination/canonical clock/operations.** Admission,
import retry, terminalization и retention progress теперь ограничивают timestamps
сохранённым `updatedAt`; обратный UTC больше не ломает эти переходы. Независимая
canonical safe-clock всё ещё отвергает небезопасный skew. Причина исторического
расхождения raw UTC/high-water не установлена; логи не доказывают перевод часов
хоста. Исходный отказ 2.061 s и последующие 2.073–2.363 s остаются историческими
неуспешными результатами.

Закрытие остатка: свидетельства clock/progress, disposition причины и нагрузочная
проверка принятой clock policy. Исправление координации не разрешает ослаблять
canonical safety. См. [ingestion](../dev/ru/ingestion.md#receipts-и-повторы)
и [lifecycle](../dev/ru/canonical-record-lifecycle.md).

<a id="out-4"></a>
### OUT-4 — Ресурсный бюджет selected processing не принят

**Qualification · владелец: processing/application.** Исторические измерения
selected path сохранили корректность, но превысили бюджеты allocations/heap:
около 4.04× caller allocations на 100k/20 keys и около 1.255×/1.294× sampled heap
при 50%/0% повторов против границы 1.25×. Поздняя URL→host/IP нагрузка сохранила
occurrence-proportional mapping и около 3.67 GB caller allocations. Это датированные
измерения, не свежее сравнение каждого последующего cleanup.

Закрытие: согласованные пределы нагрузок/ресурсов и измеренное улучшение
с сохранением diagnostics, ID, provenance и import participants, включая SLO
конкурентного приложения. Зелёных build gates недостаточно.
См. [обработку](../dev/ru/processing.md) и [историю измерений](../dev/ru/native-capacity.md).

<a id="ops-8"></a>
### OPS-8 — Managed SMB import требует квалификации каждой цели

**Qualification · владелец: SMB import/целевое развёртывание.** Исторический P8
на Samba не подтверждает поздний двухпользовательский контракт ADR-0025 для любого
семейства серверов. Каждая заявленная цель требует разных producer/service
identities, capability gate, producer-denial, server no-replace rename/share modes,
stable file ID, disconnect recovery, exact terminal purge и `CHANGE_NOTIFY`.
Polling заменяет потерянные notifications, но не ownership/retention checks.

Сохраняйте managed SMB import выключенным до квалификации настроенного источника.
Закрытие — по каждому заявленному семейству с полными свидетельствами; offline skip
или один family не квалифицирует другой. Этот ID заменил ошибочно повторно
использованный active OPS-7; исторический fast-path OPS-7 остаётся закрытым отдельно.
См. [эксплуатацию import](../guides/ru/dataframe-import.md) и
[ADR 0025](../ADR/0025-managed-import-smb-service-namespace-and-terminal-retention.md).

## Действующие задачи библиотек и инструментария

<a id="9-developer-tooling--build-tool"></a>
<a id="tool-7"></a>
### TOOL-7 — Необъяснённый исторический отказ временного GPG-ключа

**Partial · владелец: publication tooling.** В E4 2026-10-25 logging signing fixture
получил код 2 из `--quick-generate-key`, stderr был потерян. Сохранённый отказ
набора из 176 тестов подтверждает операцию и код, но не причину. Сейчас helper
выводит stderr при ненулевом коде; тест проверяет отсутствие stdin/закрытого stdout.

Повторная проверка 2026-12-02 на `1093ffe2`: неизменённый offline-набор прошёл
все 231 тест за 28.789s, включая шесть сценариев реальной подписи временными
ключами, на WSL2, Python 3.12.3 и GnuPG 2.4.4/libgcrypt 1.10.3. Повторов после
отказа и исключений не было; исходный сбой генерации не повторился. Это не
устанавливает его причину и не доказывает дефект опубликованных подписей.

Пробелы диагностики/очистки, найденные подстановкой отказов, затем исправлены:
fixture и release signer используют общие отчёты ограниченных по времени операций
и проверку остановки агента. Сохраняются stderr таймаута, операция/результат,
длительность, версии и разрешённый контекст, без stdout/полного stdin и известных
секретов. Самостоятельный отказ очистки завершает операцию ошибкой; при первичном
отказе добавляется видимое примечание без замены исключения. Регрессии покрывают
оба пути и CLI; реальная подпись временными ключами сохраняется в полном наборе.
Retries и изменения релизных артефактов не добавлены. Итоговые числа/хеши —
в датированном отчёте.

2026-12-03 владелец согласовал перенос расследования для выпуска только
приложения 0.3.0. Вопрос об исторической причине остаётся открытым. К нему
возвращаются при повторном сбое создания временного ключа.
См. [решение по релизу](../../.github/release-evidence/ru/0.3.0.md#library-tooling-disposition-2026-12-03)
и [офлайн-тесты](../../tools/tests/library-publication-test.py).


<a id="tool-9"></a>
### TOOL-9 — Активация независимых версий в Maven и CI

**Open · владелец: Maven/publication tooling.** [ADR 0048](../ADR/0048-independent-library-versions-and-reuse.md)
принимает отдельные версии concurrency/diagnostics/logging/configuration
и одну версию семейства events core/adapter. Текущие POM dependencies и допуск
по `release-X.Y.Z` ещё используют общую revision; глобальный `-Drevision`
не обеспечивает независимости.

Закрытие — все [критерии активации](RELEASE-PROCESS.md#активация-независимых-версий):
раздельные источники версий, product/library-only сценарии, неизменяемая source/tag/
recovery identity, точная версия events family и потребление сервисом без подмены
локальным кодом реактора. Триггер — до первого независимо версионированного
выпуска. Одной правки политики недостаточно.

<a id="tool-11"></a>
### TOOL-11 — Local deploy сравнивает Git status вместо содержимого

**Open · владелец: local deployment/build identity.** `deploy-local.sh` сохраняет
начальный commit и сравнивает только `git status --porcelain --untracked-files=all`
до/после Maven. Повторная правка уже изменённого пути сохраняет status; commit
может изменить `HEAD` без изменения итогового status. Изолированная Git-fixture
2026-11-15 воспроизвела оба случая. Guard может принять неоднозначное дерево
исходников; проверки checksum/staging JAR не подтверждают его source provenance.

Не меняйте checkout во время verification и activation. `--allow-dirty` помечает
артефакт как dirty, но не закрепляет входы. Закрытие: content fingerprints исходников
и неизменный source commit на протяжении сборки, включая staged/unstaged/untracked
входы, плюс регрессии для same-status edits и изменения HEAD. Точные immutable
байты, переданные root activation, должны оставаться связаны с этим evidence.
См. [local build](../../packaging/deploy-local.sh) и
[packaging reference](../../packaging/README.md#deploy-localsh).

## Отложенные улучшения и расширения

Эти пункты не обещают реализацию или дату выпуска. Само наличие порта, маленького
модуля или настройки не является дефектом. При активации сохраняйте направление
зависимостей внутрь и владение политиками у сервиса.

<a id="3-экстракция--корпус-ext"></a>
<a id="4-наблюдаемость-obs"></a>
<a id="5-код-смелл-code"></a>
<a id="6-архитектура--модульность-arch"></a>

| ID | Состояние и остаток | Триггер / завершение | Владелец и ссылка |
|---|---|---|---|
| <a id="ing-7"></a>ING-7 | `deferred`: При обновлении мутабельная проекция ещё перечитывает и переписывает весь активный артефакт, O(N); immutable export имеет отдельный cadence | Измеренная стоимость оправдывает incremental/cache или generation policy; сохранить snapshot/expiry/recovery consistency | Хранение/проекция; [экспорт](../dev/ru/artifact-export.md) |
| <a id="ing-8"></a>ING-8 | `deferred`: HTTP driving-adapter use cases; loopback actuator не является REST ingest/TAXII/BFF | Реальный API-потребитель; отдельный адаптер, корреляция запросов и аутентификация non-loopback health/details | Application/web; [архитектура](ARCHITECTURE.md) |
| <a id="out-1"></a>OUT-1 | `deferred`: Общих enrichment providers нет; shipped metadata по умолчанию NULL, но constants/import могут заполнять настроенные поля | Контракт обогащения для потребителя; публичные first/last-seen нельзя смешивать с внутренней lifecycle validity | Processing/domain; [контракт CSV](../dev/ru/csv-output-format.md) |
| <a id="out-2"></a>OUT-2 | `deferred`: CSV quoting не нейтрализует spreadsheet formulas; штатные source markers ограничивают опасные префиксы, будущий произвольный текст может их допустить | Расширенная marker/free-text policy; validate/reject либо явное spreadsheet encoding без скрытого изменения machine-feed values | Вывод/безопасность; [threat model](../THREAT-MODEL.md) |
| <a id="ext-1"></a>EXT-1 | `deferred`: Типов IPv6/email и их сквозных контрактов нет; одного regex недостаточно | Нужен поддерживаемый потребитель; определить тип, нормализацию, классификацию, carrier/export/import и тесты | Domain/processing; [processing](../dev/ru/processing.md) |
| <a id="ext-2"></a>EXT-2 | `partial`: Общий поиск доменов может выделять `.onion`, но точные границы v3 из 56 base32-символов не проверяются | Принять строгую onion validation с положительными/отрицательными границами на обоих regex engines | Извлечение/классификация; [контракт паттернов](../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/PatternEngineConfigurationTest.java) |
| <a id="ext-3"></a>EXT-3 | `partial`: Есть golden, boundary и engine-parity корпуса; представительные provider/non-PSL ожидания неполны | Независимые ожидаемые результаты и явная host/provider semantics; ручные примеры вариантов 1/3 не являются oracle варианта 2 | Domain/fixtures; [тестирование](TESTING.md) |
| <a id="obs-4"></a>OBS-4 | `deferred`: Долговечные diagnostic occurrences/report/quarantine сверх синхронной best-effort доставки | Реальная потребность audit/reprocess; определить identity/retention/влияние report failure на outcome; не выводить durable ID из MDC | Diagnostics/application; [наблюдаемость](../dev/ru/observability.md) |
| <a id="obs-5"></a>OBS-5 | `deferred`: Генерируемые Elasticsearch mappings и rollover/reindex migration | Первый поддерживаемый ES/data-stream consumer; mappings из field metadata до индексации, producer fix не исправляет прежний mapping | Observability/consumer; [журналирование](../guides/ru/libraries/logging-slf4j.md) |
| <a id="obs-6"></a>OBS-6 | `deferred`: Неверный тип поля намеренно бросает исключение до проверки уровня; отказоустойчивая logging policy не выбрана | Потребность сервиса в изоляции: видимый ограниченный отказ без рекурсии/раскрытия значения. Текущая строгость — поддерживаемый контракт | Logging/service integration; [тесты LogEvent](../../platform/platform-logging-slf4j/src/test/java/com/iocextractor/platform/logging/LogEventTest.java) |
| <a id="code-1"></a>CODE-1 | `partial`: Convenience constructors удалены; factory/production constructor extraction ещё имеют длинный список зависимостей | Осмысленная связная граница композиции, не объект-параметр ради уменьшения числа аргументов | Composition root; [модули](MODULARIZATION.md) |
| <a id="code-5"></a>CODE-5 | `deferred`: Нет единого явного nullness-контракта/build analyzer; JDT automatic выбирает аннотации по classpath модуля | Принять один постепенный контракт/анализатор с явной nullable-границей; сохранить полезные IDE diagnostics | Java/build; [настройки JDT](../../tools/eclipse-jdt.prefs) |
| <a id="arch-1"></a>ARCH-1 | `deferred`: Рассматривать гранулярность platform-модулей только при доказанной цене зависимостей/выпусков; малый размер не нарушение | Измеренная стоимость сопровождения и сохранение границ; не сливать независимые интеграционные семейства по числу строк | Архитектура/platform; [карта модулей](MODULARIZATION.md) |
| <a id="arch-2"></a>ARCH-2 | `deferred`: PatternEngine остаётся внутренним domain port, не общим platform regex API | Реальный общий внешний потребитель; framework dependencies остаются снаружи | Domain/platform; [архитектура](ARCHITECTURE.md) |
| <a id="arch-3"></a>ARCH-3 | `deferred`: Spring Modulith/canvas — вариант оценки, не установленный seam | Конкретная потребность анализа и полезный сигнал сверх существующих reactor/ArchUnit проверок | Архитектура/build; [тестирование](TESTING.md) |
| <a id="exp-1"></a>EXP-1 | `deferred`: STIX/OpenIOC adapter отсутствует; stixType() metadata не является полной wire model | Реальный потребитель обмена; mapping, identity, version и независимые consumer fixtures | Экспорт/domain; [архитектура](ARCHITECTURE.md) |
| <a id="exp-2"></a>EXP-2 | `deferred`: Нет lifecycle `.deb`; shell installer/deployment поддерживаются | Требование распространения; upgrade/config/permissions/rollback semantics и package tests | Упаковка; [развёртывание](../guides/ru/deployment.md) |
| <a id="ops-2"></a>OPS-2 | `deferred`: Нет поставляемой проектом OS logrotate policy; packaged daemon использует Logback rolling files и journald | Требование host retention; исключить конкурирующих владельцев ротации, проверить permissions/reopen | Эксплуатация/упаковка; [наблюдаемость](../dev/ru/observability.md) |
| <a id="exp-3"></a>EXP-3 | `deferred`: Активные appliance/API-коннекторы сверх файловой SMB-публикации срезов | Конкретный appliance; delivery ledger/retention view потребителя, AND-композиция guards и отдельный driven-adapter | Экспорт/delivery; [ADR 0014](../ADR/0014-event-driven-ingest-to-delivery.md) |
| <a id="exp-4"></a>EXP-4 | `deferred`: DuckDB/Parquet analytics — вариант, не принятый движок | Columnar/analytics consumer и измеренная польза; canonical write authority остаётся у SQLite | Read/export adapters; [хранение](../dev/ru/storage.md) |
| <a id="exp-5"></a>EXP-5 | `deferred`: Immutable export исполняет только complete; append/update требуют больше, чем словарь модели | Durable watermark и явный consumer contract; неподдерживаемый режим отвергается до I/O | Экспорт; [экспорт артефактов](../dev/ru/artifact-export.md) |
| <a id="ops-3"></a>OPS-3 | `partial`: Generic sync не имеет полного capability gate; managed import уже имеет blocking per-source probes/health | Потребность расширить generic preflight; share/ACL принадлежат оператору, producer-denial qualification остаётся OPS-8 | SMB/sync; [import](../dev/ru/dataframe-import.md) |
| <a id="ops-4"></a>OPS-4 | `deferred`: Базовая event/reconcile/keyed координация есть; durable outbox/broker и high/low-water hysteresis нет | Реальная межпроцессная доставка или измеренное давление; события остаются подсказками, ledgers/reconcile — источником истины | Sync/events; [координация](../dev/ru/event-coordination.md) |
| <a id="ops-5"></a>OPS-5 | `deferred`: Retention истории fetch и targeted discovery | Ограничить рост ledger с рассмотренным idempotency retention; оптимизировать listing только по detection-duration evidence | Fetch/storage; [sync](../dev/ru/sync.md) |
| <a id="ops-6"></a>OPS-6 | `deferred`: Внутри endpoint fetch последовательный; параллельность между endpoint есть | Измеренное нарушение SLO batch одной шары; bounded sessions/admission/health, сначала OPS-12. Полная parallel safety не доказана | SMB/concurrency; [sync](../dev/ru/sync.md) |
| <a id="src-1"></a>SRC-1 | `deferred`: Tika umbrella parser set шире квалифицированных HTML/PDF/DOCX/XLSX | Измеренная польза размера/безопасности оправдывает потерю best-effort форматов; сравнить явные modules и качество extraction | Source/packaging; [чтение источника](../../adapters/adapter-source-tika/src/main/java/com/iocextractor/adapter/out/source/TikaDocumentParser.java) |
| <a id="tool-1"></a>TOOL-1 | `deferred`: Безопасный affected-test accelerator; taxonomy/module targets уже работают | Измеренная цена локального цикла; staged/unstaged/untracked и upstream/downstream closure, полный gate для unknown/shared изменений | Сборка; [тестирование](TESTING.md) |
| <a id="tool-2"></a>TOOL-2 | `deferred`: Нет детерминированного Java formatter/fmt-check; SpotBugs/CPD/PMD существуют отдельно | Отдельный mechanical-change срез после review formatter/diff; включать check после чистого baseline | Сборка/стиль; [качество сборки](../dev/ru/build-quality.md) |
| <a id="tool-3"></a>TOOL-3 | `partial`: генераторы и изолированные инструменты smoke/load уже есть. Воспроизводимый нагрузочный CI и общий отчёт по производительности остаются будущей работой, включая отложенное исследование ING-15 | Выбрать отдельную итерацию CI с контролируемым стендом, версионируемыми корпусами, сравнением профилей SQLite и ресурсов, проверками корректности и восстановления. Сохранять идентичности бинарных файлов, конфигурации, корпуса и хоста. Расписание и пороги регрессии определить при проектировании | Инструментарий и владельцы возможностей; [backlog](#performance-ci-backlog), [ING-15](#ing-15), [инструменты](../../tools/dev/README.md) |
| <a id="tool-4"></a>TOOL-4 | `deferred`: External suites ещё требуют fixtures оператора; общего capability/provisioning/evidence control нет | До следующего семейства интеграций или обязательного external CI status; критерии ниже | Инфраструктура интеграционных тестов; [внешние тесты](TESTING.md#внешние-и-медленные-проверки) |
| <a id="tool-5"></a>TOOL-5 | `deferred`: PIT pilot намеренно domain-only; нет рассмотренной adoption matrix остальных production scopes | Отдельная test-quality работа или доказанный критичный assertion gap; критерии ниже | Качество тестов/владельцы модулей; [mutation pilot](TESTING.md#диагностические-пилоты) |

<a id="qual-review-1"></a>
### QUAL-REVIEW-1 — Завершить оставшееся модульное ревью в патчевом релизе

**Отложено владельцем 2026-12-02 · владелец: maintainer и владельцы модулей.**
Оставшиеся полные проверки QUAL/RETIRE/ARCH/TEST исключены из 0.3.0 и выбираются
для одного из следующих патчевых релизов; номер патча не назначен. Инвентарь —
29 функциональных JAR-модулей: у шести есть ранее зачтённые scoped reviews,
у 23 сохраняется отложенное ревью. В эти 23 включены новые внутренние модули
`source-parser-protocol`, `adapter-source-process` и `ioc-parser-worker`.
Их полный аудит модульной документации также отложен; текущие карты и README
продолжают сопровождаться.

Риск — неполнота доказательств всестороннего ревью, а не 23 доказанных дефекта.
Сохраняйте исходники, тесты, findings и принятые ограничения для зачёта при
возврате. Решение не отменяет регрессии реальных изменений, обязательные проверки
анализаторов/покрытия/границ, security disposition, известные релизные блокеры
и итоговую квалификацию исходников/архива/окружения. Оно не разрешает удалять
поддерживаемую совместимость, миграции или историю. Отсрочки реализации
ARCH-6/CODE-6 сохраняют собственные границы.

Возврат — выбор владельцем объёма патчевого релиза. Сверить актуальный инвентарь
POM/README/кода/тестов с сохранёнными результатами, проверить оставшиеся риски
поведения/ресурсов/конкурентности/API/зависимостей/retirement и назначить каждому
finding владельца и решение fix/accepted/deferred/not-applicable. Закрывать
проверенный scope именованными доказательствами и применимыми проверками;
зелёная сборка или статус deferred сами по себе не завершают ревью.
См. [карту модулей](MODULARIZATION.md) и [политику тестирования](TESTING.md).

<a id="arch-5"></a>
### ARCH-5 — Пересмотр внутренних ETL-контрактов до внешнего использования

**Deferred · владелец: ETL/platform architecture.** До использования вне приложения
нужен отдельный пересмотр потребительских контрактов внутреннего runner и прямого
создания `Pipeline`. Конструктор не проверяет цепочку типов payload; пользовательские
failure policies видят сохранённые после сокращения детали, а не полную историю.
Политика проверяется после стадий: исходный FATAL не предотвращает первую стадию,
а у пустой цепочки нет checkpoint. Ошибки observer/cleanup могут возникнуть после
эффектов стадии; `stageFailed` не охватывает все отказы. Runner не владеет
транзакциями, rollback, повторами, timeout или протоколом отмены.

Сохраняйте ядро внутренним, используйте типизированную композицию, а владение
эффектами и восстановлением оставляйте приложению. Observers и sinks, которые не
выбрасывают исключений, помогают избежать дополнительных отказов после эффектов,
но не подтверждают долговечное завершение. Ограничения закреплены в Javadoc и README модуля; это
документирование не исправляет поведение и не допускает библиотеку к публикации.
Отложенный пересмотр не является блокером релиза.

Триггер — внешнее использование/публикация. Закрытие: явные поддерживаемые контракты
и потребительские регрессии для прямой композиции типов, пользовательской политики
после сокращения диагностик, исходных диагностик/пустых цепочек, ошибок callbacks/
scopes и владения ресурсами. См. [описание модуля](../../platform/platform-etl/README.md),
[Pipeline](../../platform/platform-etl/src/main/java/com/iocextractor/platform/etl/Pipeline.java),
[runner](../../platform/platform-etl/src/main/java/com/iocextractor/platform/etl/PipelineRunner.java)
и [observer](../../platform/platform-etl/src/main/java/com/iocextractor/platform/etl/PipelineObserver.java).

<a id="arch-6"></a>
### ARCH-6 — Границы возможностей bootstrap и связность сборки

**Deferred · владелец: архитектура bootstrap/composition.** 2026-11-18 владелец
перенёс `QUAL-BOOT-1` и связанный структурный рефакторинг за пределы 0.3.0.
Долг сохранён здесь независимо от временных релизных планов; версия реализации
и срок завершения не назначены.

Плоский composition package объединяет проверку конфигурации, processing,
storage, lifecycle, import, sync/export и health. Более существенная связь:
`IocRouterConfiguration` вызывает `AppConfig.artifactDefinitions/artifactPreparers`,
а `DataframeImportRuntimeConfiguration` — его identity/schema/allocator
factories. Preflight, compilers и router consumers используют общие
package-private типы. Эти связи затрудняют изоляцию изменений возможностей;
простой перенос файлов сохранит связность либо потребует расширить public visibility.

`ProcessingPolicyFingerprint.addValue` включает имена классов records и
идентичность компонентов. Перенос configuration records может изменить durable
policy identity при прежнем YAML. Сохраняйте существующие model FQCN и байты
fingerprint до отдельного compatibility решения. Это ограничение сопровождения
и relocation, не доказательство нового runtime-сбоя.

Возврат — выбранный срез сопровождения bootstrap либо изменение capability,
требующее этих границ. Закрытие выполняется отдельно проверяемыми изменениями:

- До relocation зафиксировать текущие fingerprint bytes, restart/admission
  behavior, Spring conditions/bean names и package-private collaborators.
- Использовать существующие catalogs/factories для выделения связной сборки
  artifact schema/identity/preparation из соседних configuration objects.
- Организовать cohesive capabilities с минимальной visibility и соответствующими
  тестами; health indicators оставить рядом со своей capability. Отделить moves
  от algorithm/public API/Maven boundary и fingerprint-version изменений.
- Проверить resource/reflection/Spring FQCN, lifecycle/recovery, затронутую
  документацию и обычные reactor/analyzer gates.

См. [AppConfig](../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/AppConfig.java),
[router composition](../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocRouterConfiguration.java),
[import composition](../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportRuntimeConfiguration.java),
[fingerprint](../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/ProcessingPolicyFingerprint.java)
и [карту bootstrap](../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/README.md).

<a id="code-6"></a>
### CODE-6 — Отложенное объединение механизмов и рефакторинг orchestration

**Deferred · владельцы: сопровождающие capabilities ниже, координация через
code-health review.** 2026-11-18 владелец перенёс следующие предложенные
рефакторинги за пределы 0.3.0 из-за большого объёма реализации и повторной
квалификации. Findings остаются долгом; уменьшение analyzer counts не является
критерием приёмки. Scope конечный, не общий контейнер будущей уборки.
Организация bootstrap отдельно закреплена в [ARCH-6](#arch-6).

| Сохранённый intake / владелец | Оставшийся долг | Граница возврата и приёмки |
|---|---|---|
| `QUAL-CPD-14` / JDBC storage | Повторяемые schema-name index и ordered public-header knowledge | Общий package-private owner после characterization null/duplicate/order/error; reuse `JdbcSql`; сохранить SQL, transactions и migrations |
| `QUAL-CPD-16` / application lifecycle | Повторяемая unique/nonblank validation artifact catalogs в projection, history и reconciliation | Сравнить три contracts перед объединением; сохранить copy/order и разные invalid-input outcomes; cadence/work/clock owners остаются отдельными |
| `QUAL-CPD-08` / daemon lifecycle | Повторяемый shutdown/await/interrupt protocol при разных состояниях schedulers | Local stop helper после timeout/interruption/stop-versus-follow-up tests; timer/admission/cancellation остаются локальными; без универсального scheduler base |
| `QUAL-CPD-02/03` / IOC observability и bootstrap | Повторяемые diagnostic-summary fields и общая event metadata MDC | Объединить только общее mapping; сохранить handler-specific fields, восстановление scope и поведение отказов; application result types и IOC schema не попадают в reusable libraries |
| `QUAL-CPD-12` / CSV import | Повторяемое открытие parser/Reader stack для header/full read | Локальный owned scope после cleanup tests частичной инициализации; сохранить charset/separator/limit order, exception/cause/messages и consumer failures |
| `QUAL-PMD-03/04/06/14` / export, ingest, extraction и import composition | Длинные списки конструкторов смешивают явные ports и operational settings | Рассмотреть cohesive immutable settings при обосновании; сохранить validation; не вводить dependency bundle/builder только ради arity |
| `QUAL-PMD-01/02/05/07/10/11/15/16/17/19` / ingest, sync, import, storage и bootstrap | Сложные durable workflows и fingerprint serialization | Отдельная таблица поведения и characterization на метод, затем ограниченные typed/private steps; сохранить commit/recovery/idempotency, primary/suppressed failures и fingerprint bytes |

Возврат к выбранному срезу — изменение его capability либо отдельно принятая
итерация сопровождения. До изменения зафиксировать invariant, owner,
compatibility boundary и meaningful tests. Принятая enum/model duplication,
compatibility constructors и явная port wiring не становятся автоматически
новыми задачами. Отсрочка не меняет analyzer rules, suppressions, coverage floors,
test integrity checks и security-обязательства релиза. Runtime-дефекты сохраняют
свои ID и dispositions.

См. [storage](../dev/ru/storage.md), [lifecycle](../dev/ru/canonical-record-lifecycle.md),
[ingestion](../dev/ru/ingestion.md), [observability](../dev/ru/observability.md) и
[политику тестирования](TESTING.md) для поведения, сохраняемого будущими срезами.

<a id="performance-ci-backlog"></a>

### Performance Engineering и планирование мощности — backlog TOOL-3

**Planned / Backlog, принято 2026-12-03 · владельцы: инструментарий разработки
и сопровождающие возможности.** Возврат при выборе отдельной итерации
нагрузочного CI. Инициатива включает отложенное исследование ING-15.
Инструмент должен запускаться локально в Linux, на GitHub-hosted и выделенных
или self-hosted runners. GitHub Actions управляет прогонами по требованию и
перед релизами. Состав предрелизных проверок, расписание и обязательность
определяются при планировании реализации.

Ожидаемые результаты — воспроизводимые отчёты и сравнения, минимальные и
рекомендуемые ресурсы, допустимая интенсивность поступления, пределы
масштабирования, рекомендации по настройке и описание узких мест.
Существующие замеры сохраняют привязку к бинарным файлам, нагрузке и хосту.

| Исследование | Планируемый объём |
|---|---|
| Эталон и регрессии | Фиксированная конфигурация и корпус, повторные сравнения с выбранным эталонным выпуском |
| Конфигурация и масштабирование | Профили SQLite, CPU, общая память, Java heap и параллельность воркеров с проверкой перспективных сочетаний |
| Нагрузка и пропускная способность | Одиночные документы, пачки, непрерывное поступление с заданной интенсивностью, всплески и стресс |
| Стабильность и восстановление | Длительные прогоны, недоступность цели и восстановление доставки, освобождение очереди, TTL, retention и обслуживание БД |

Версионировать корпуса с фиксированным seed, форматами, размерами, числом
вхождений и уникальных IOC и разными объёмами существующих БД. Совмещать
обработку, экспорт, обслуживание и операторские команды. Определить моменты
начала приёма и завершения доставки. Учитывать завершённые, отклонённые,
отложенные и незавершённые входы. Независимо проверять канонические данные,
происхождение, квитанции и доставленные артефакты.

Сначала зафиксировать эталон и сравнить SQLite в одинаковых условиях, затем
исследовать CPU, память и параллельность ограниченным набором экспериментов.
Повышать интенсивность поступления, наблюдая рост очереди и время доставки.
Проверять выбранные сочетания в смешанной нагрузке. Учитывать холодный запуск
и прогрев отдельно, восстанавливать одинаковые БД, чередовать порядок сравнений
и сохранять независимые повторения. Фиксировать версии генератора и инструмента,
точные бинарные файлы, конфигурацию, зависимости, образ runner и хост.
Проверять действующие ограничения ресурсов и PRAGMA для каждой роли SQLite.

Собирать пропускную способность, распределения задержек, возраст и размер
очереди, выделения памяти JVM и GC, память процессов и cgroup, CPU и throttling,
дисковый I/O и объёмы, транзакции SQLite/BUSY/WAL, экспорт, доставку и отказы.
Кандидаты инструментов — Actuator/Micrometer, Prometheus/Grafana, JFR/JMC, NMT,
cgroups v2/systemd, sysstat, JMH и оркестрация на Python. Выбирать инструмент
под измерение и оценивать его накладные расходы. Учитывать дочерний парсер
и нативную память SQLite вместе с основной JVM.

Передавать готовый комплект приложения тестовым jobs. По возможности сравнивать
эталон и кандидата на одном runner. Независимые сценарии могут использовать
matrix. Описания сценариев и анализ результатов должны работать вне Actions.
Сохранять машиночитаемые результаты, визуальные отчёты и диагностику.
Продумать подготовку и очистку стенда, вариативность хоста, место на диске
и длительность jobs. Для более долгих и крупных прогонов нужна подходящая
выделенная инфраструктура. Имена и разделение workflows остаются вариантами дизайна.

До приёмочного прогона согласовать пределы ресурсов и времени доставки для
конкретной нагрузки. Пороги регрессии выбрать после калибровки эталона.
Устойчивая нагрузка предполагает корректный результат, ограниченный рост
очередей и памяти, своевременный lifecycle, доступность операторских команд
и измеренный запас для всплесков. Требования относятся к проверенным нагрузкам
и классам оборудования. Отказ инфраструктуры и недостаточные данные получают
собственный результат проверки.

Перед реализацией изучить текущую архитектуру и существующие инструменты.
Нагрузочный контур принадлежит tools и CI. Необходимое расширение существующей
библиотеки явно обсуждать и планировать в её зоне ответственности.
Инициатива сохраняется в backlog за пределами обязательных проверок 0.3.0.

### Критерии внешнего harness для TOOL-4

Нужны единый registry suites с lifecycle, capabilities, ожидаемыми counts, timeout,
владельцем, cadence и gate policy; secret-free descriptor подготовленной цели;
readiness/capability checks; изолированный namespace/lease; проверяемая безопасная
очистка при отказе и ограниченный janitor. Credentials поступают только через
secret boundary, не Maven properties или retained reports. Verifier доказывает
равенство ожидаемого и исполненного, отвергает тихие provisioned skips и различает
product/environment/capability/cleanup/inconclusive outcomes. Evidence связывает
commit, версии suite/runner/provider, обезличенную цель, отчёты, diagnostics
и cleanup. Стабильный Make/CI facade должен перевести SMB и второе реальное
семейство интеграций; одних абстракций недостаточно. Offline verify независим.

### Критерии расширения mutation для TOOL-5

Берите текущие production scopes из build configuration, не устаревшее число
21 модуля; TCK не входит в production mutation denominators. Начинайте с чистых
application/platform scopes; integration-heavy adapters/bootstrap не допускаются
по умолчанию. Для каждого scope
фиксируйте adopt/defer/reject, критичное поведение/потребителей тестов и причину.
Допущенные packages/consumers требуют воспроизводимых команд, HTML/XML reports,
commit/tree identity, отсутствия тихих пересечений/пробелов. Измеряйте время,
память, mutation/test-strength signal, NO_COVERAGE и шум survivors; каждому
survivor нужны владелец/disposition. Cadence/gates принимаются после стабильных
pilots и рассмотренной политики. Differential analysis решается отдельно,
включая корректность кеша и лицензирование; pilot не становится безусловной
оценкой каждого PR.

## Закрытые и исключённые пункты

<a id="архив-закрытых-долгов"></a>

Архив сохраняет исходный объём; он не утверждает завершённость соседних
возможностей или ресурсных бюджетов. Датированная квалификация остаётся
датированной.

| ID | Решение | Выполненный результат и свидетельства |
|---|---|---|
| <a id="tool-6"></a>TOOL-6 | `closed` | Библиотечный CI и сборка для новой публикации сравнивают точные подготовленные JAR с закреплёнными выпусками через Roseau. [CI 46920546939](https://github.com/xORex-LC/ioc-extractor/actions/runs/46920546939) подтвердил совместимость всех шести библиотек. Для каждого нового выпуска сохраняется отчёт для точного комплекта до подписи. [ADR 0050](../ADR/ru/0050-library-api-compatibility.md) · [Локальный запуск](../guides/ru/library-publication.md#library-api-check) |
| <a id="tool-8"></a>TOOL-8 | `closed` 2026-12-02 | Publication tooling: защищённое [восстановление 46845953175](https://github.com/xORex-LC/ioc-extractor/actions/runs/46845953175) использовало исходные тег configuration RC, подписанные файлы, validation `40087127800` и Central deployment; сборка/подпись пропущены, среда подтверждена владельцем. Оба потребителя с пустыми кешами прошли API/рецепт, зависимости и маршруты; рассмотрены реальные хеши логов/receipt, четыре основных хеша/origins и совпадение исходного/recovered комплектов. Исходный отказ Central, скрытый `tee`, и исправленное локальное восстановление сохраняются отдельно как история. [Запись компонента](../../.github/release-notes/ru/ioc-config-spring-boot-0.3.0-rc.1.md#protected-ci-recovery-2026-12-02). |
| <a id="tool-10"></a>TOOL-10 | `closed` | Lifecycle runner находит архив по имени и SHA-256 исходного файла, включая запечатанный формат. Изолированный smoke на 1000 строк подтвердил истечение, хранение истории и неповторное выделение канонических ID. У нагрузочного профиля отдельные пороги приёмки. [Скрипт](../../tools/dev/lifecycle-smoke.sh) · [Эксплуатация lifecycle](../guides/ru/canonical-record-lifecycle.md) |
| <a id="src-2"></a>SRC-2 | `closed` | Ограниченный приём/снапшоты, отдельная парная JVM парсера, типизированные бюджеты/отклонение, долговечные повторы и восстановление после паузы. Чистый `f661de51` / архив `d8120a01…154e4` прошёл исходники/CI/security, полную доставку пяти документов и проверку содержимого, живой Windows SMB и настоящие root install/upgrade/откат после отказа. Объём ограничен измеренным конечным профилем и инженерным кандидатом; итоговый/пересобранный архив и другие targets требуют собственных применимых гейтов. [Конфигурация](../guides/ru/configuration.md), [отказ/восстановление](../dev/ru/ingestion.md), [квалификация](../../.github/release-evidence/ru/0.3.0.md#src-2-candidate-f661de51). |
| <a id="exp-7"></a>EXP-7 | `closed` | Ожидающий экспорт сравнивает канонические/покрытые ревизии каждого артефакта; время управляет только расписанием. Регрессии без события при записи во время среза и чистый архив `f661de51` доставили пять документов с итоговым покрытием 6/1/1/6/6. [Расписание](../dev/ru/artifact-export.md#расписание-и-retention), [датированная квалификация](../../.github/release-evidence/ru/0.3.0.md#src-2-candidate-f661de51). |
| <a id="ing-1"></a>ING-1 | `closed` | Декларативная retention done/failed, delete/archive ports; устаревшая partition retention удалена. [retention](../dev/ru/ingestion.md) |
| <a id="ing-2"></a>ING-2 | `out-of-scope` | Tail/offset/rotation исключён для дискретных документов. Будущему streaming source нужен новый контракт режима, не скрытое обещание. [обработка](../dev/ru/processing.md) |
| <a id="ing-3"></a>ING-3 | `closed` | Actuator/health только в daemon на loopback; REST use-case adapter остаётся ING-8. [эксплуатация демона](../guides/ru/daemon-operations.md) |
| <a id="ing-4"></a>ING-4 | `closed` | Service ledger и canonical JDBC dataframe truth, per-artifact identity и mutable CSV projection; partition staging удалён. [хранение](../dev/ru/storage.md) |
| <a id="ing-4a"></a>ING-4a | `closed` | Долговечные STARTED→DB_COMMITTED→PROJECTION_COMPLETED→COMPLETED и run recovery; восстановление связанных записей описано в ING-11. [ingestion](../dev/ru/ingestion.md) |
| <a id="ing-5"></a>ING-5 | `closed` | Отдельный aggregation trigger удалён с partition staging; ingestion идёт прямо в canonical storage. [ingestion](../dev/ru/ingestion.md) |
| <a id="ing-6"></a>ING-6 | `closed` | Partition-wrapper boundary удалён; source identity принадлежит application/adapters. [архитектура](ARCHITECTURE.md) |
| <a id="ing-9"></a>ING-9 | `closed` | Retention archive сохраняет относительные пути через baseDir вместо схлопывания имён. [тесты retention](../../core/ioc-application/src/test/java/com/iocextractor/application/maintenance/RetentionServiceTest.java) |
| <a id="ing-10"></a>ING-10 | `closed` | Recovery до poller, source-key guard и монотонные переходы; один daemon, не distributed fencing. Checkpoints f4f011e/c3a03e2/a44d10f/7ce5f8f. [ingestion](../dev/ru/ingestion.md) |
| <a id="1-демон--ингест-ing"></a><a id="ing-11"></a>ING-11 | `closed` для связанных с наблюдением запусков | Принятый план и сохранённые результаты позволяют продолжить запись, проекцию, архивирование и подтверждение завершения. Незавершённые запуски старого формата без идентичности принятого плана нужно завершить или разобрать вручную перед переходом. [Тесты восстановления](../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DocumentPromotionRecoveryIT.java) · [Руководство оператора](../guides/ru/daemon-operations.md#интерпретация-результата) |
| <a id="ing-12"></a>ING-12 | `closed` | Ограниченные hash retries и типизированная terminal-диагностика нечитаемого источника; физические исходы покрывает ING-13. [ingestion](../dev/ru/ingestion.md) |
| <a id="ing-13"></a>ING-13 | `closed` | Проверенные файлы до хеширования и файлы сверх лимита отклоняются по ID наблюдения. Неоднозначное владение удерживается до возобновления по версии. [Ingestion](../dev/ru/ingestion.md#receipts-и-повторы) |
| <a id="ing-18"></a>ING-18 | `closed` | Отказ при подготовке завершает перенос запечатанного файла, запись `.error` и журнал по сохранённому намерению. [Ingestion](../dev/ru/ingestion.md#receipts-и-повторы) |
| <a id="ing-14"></a>ING-14 | `closed` | Отказы quiet-period возвращаются в WatchService retry set; полный polling остаётся штатным correctness path. [интеграционный тест фильтра](../../adapters/adapter-ingest/src/test/java/com/iocextractor/adapter/in/ingest/IngestFileListFilterIT.java) |
| <a id="ing-17"></a>ING-17 | `closed` | Эквивалентный terminal CAS принимает только неизменные authority/evidence и проверяет registration даже при finalized retry. Регрессии и записанный исправленный прогон 100 DOCX подтверждают закрытие; неуспешные load windows остаются неуспешными. [тесты completion](../../core/ioc-application/src/test/java/com/iocextractor/application/ingest/admission/DocumentAdmissionCompletionTest.java) [история](../dev/ru/native-capacity.md) |
| <a id="2-обогащение-вывода-out"></a><a id="out-3"></a>OUT-3 | `closed` | Режим fixed подтверждает один жизненный цикл на итоговый ключ, сохраняет все принятые наблюдения KEEP_FIRST и воспроизводит их в порядке квитанции. Конфликт с другой активной записью откатывает транзакцию артефакта. Миграция dataframe v14 сохраняет типизированные квитанции. [Хранилище](../dev/ru/storage.md) |
| <a id="ops-1"></a>OPS-1 | `closed` | Исходная проверка нескольких/новых файлов покрыта записанным intake 100 DOCX; deterministic running-daemon/watch тесты заново прошли 2026-11-07. Полный polling по умолчанию, watcher — ускоритель. Multi-endpoint identity/landing остаются OPS-12. [тесты демона](../../bootstrap/ioc-app/src/test/java/com/iocextractor/DaemonIngestE2EIT.java) [история batch](../dev/ru/native-capacity.md) |
| <a id="ops-11"></a>OPS-11 | `closed` | ID источника входит в ключ детектора, in-flight и JDBC. Равные метаданные с параллельных endpoint дают отдельные файлы. Миграция v17 удаляет прежнюю историю без ID источника и сохраняет записи с ID. [Регрессия с перезапуском](../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/RemoteFetchSourceIsolationIT.java) · [Переход](../guides/ru/remote-storage-sync.md#переход-с-прежнего-журнала-fetch) |
| <a id="ops-13"></a>OPS-13 | `closed` | Локальное развёртывание держит unit и оба CLI-скрипта в staging до успешной проверки. При сбое активации восстанавливаются активная ссылка и предыдущие файлы. После попытки запуска восстанавливается снимок остановленных баз из этой попытки. [Регрессия активации](../../packaging/tests/deploy-local-activation-test.sh) · [Ручное восстановление](../guides/ru/deployment.md#ручной-application-rollback) |
| <a id="ops-14"></a>OPS-14 | `closed` | Отсутствие, явный NULL и пробельная строка сохраняют значение и происхождение упорядоченного поля. CSV и документы используют одно правило пустоты для `last-nonempty`. Запечатанные стадии v2/v3 сохраняют выбранные строки. [Контракт SQLite](../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriterContractIT.java) · [Семантика импорта](../dev/ru/dataframe-import.md) |
| <a id="ops-15"></a>OPS-15 | `closed` для версионируемых миграций | Мигратор откатывает DDL и версию схемы при SQL-сбоях и непроверяемых исключениях, включая `Error`, перед восстановлением auto-commit. Диагностика успеха выходит после фиксации транзакции. Это исправляет частичную фиксацию DDL, наблюдавшуюся 2026-11-12. [Регрессия миграции](../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/DataframeSchemaReconcilerIT.java) |
| <a id="obs-d1"></a>OBS-D1 | `closed` | Диагностики ADR-0017, bounded outcomes, exactly-once runner delivery и prepare→checkpoint→commit; producer ratchet пуст. [наблюдаемость](../dev/ru/observability.md) |
| <a id="obs-d3"></a>OBS-D3 | `closed` | Локальные scalar fields события передаются типизированными SLF4J key/value; ambient correlation принадлежит MDC. Boot 4 encoder сохраняет контракт. [наблюдаемость](../dev/ru/observability.md) |
| <a id="obs-1"></a>OBS-1 | `closed` | Шесть severity→log-level описаны/проверены, включая FATAL/ERROR→error. [наблюдаемость](../dev/ru/observability.md) |
| <a id="obs-2"></a>OBS-2 | `closed` | Непредставимые mutable projection values дают counted value-free OPERATION/WARN в completion; immutable export сохраняет REPORT. [контракт CSV](../dev/ru/csv-output-format.md) |
| <a id="obs-3"></a>OBS-3 | `closed` | Generated log catalog, актуальный action/reference ratchet и doc-sync. [каталог](../LOGGING-CATALOG.md) |
| <a id="obs-7"></a>OBS-7 | `closed` | E2 сохраняет publication failure основной, distinct observer failure — suppressed, включая self/suppression-disabled случаи. [Spring publisher](../../adapters/adapter-events-spring/src/main/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisher.java) |
| <a id="obs-8"></a>OBS-8 | `closed` | E2 разделяет delivery/success observation и ограничивает fallback WARN RuntimeException; Error выходит наружу. Синтетический отказ провайдера не является production Logback incident. [Spring publisher](../../adapters/adapter-events-spring/src/main/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisher.java) |
| <a id="obs-9"></a>OBS-9 | `closed` | L3-2 перенёс внутренние имена в ioc.event.type, skipped — в ioc.operation.disposition; scalar profile исключает ECS event.type/category. Реальные encoder branches проверены. [migration IT](../../bootstrap/ioc-app/src/test/java/com/iocextractor/observability/LoggingMigrationIT.java) |
| <a id="obs-10"></a>OBS-10 | `closed` | L3-2 удалил явный error.type из Throwable-ветки; реальный encoder проверен по bytes/JSON/отсутствию внутренних ошибок, type-only остаётся отдельно. [migration IT](../../bootstrap/ioc-app/src/test/java/com/iocextractor/observability/LoggingMigrationIT.java) |
| <a id="cfg-1"></a>CFG-1 | `closed` | Типизированный auto/explicit-long ID-start заменил тихий numeric fallback. [конфигурация](../dev/ru/configuration.md) |
| <a id="cfg-2"></a>CFG-2 | `closed` | Startup cross-validation identity↔sink/schema/registry/id-policy. [конфигурация](../dev/ru/configuration.md) |
| <a id="cfg-3"></a>CFG-3 | `closed` | Legacy сообщение с номером stage удалено со старым aggregation/storage; операторская диагностика использует словарь конфигурации. [отчёты об отказах](../dev/ru/configuration-failure-reports.md) |
| <a id="cfg-4"></a>CFG-4 | `closed` | Strict unknown-key для YAML/CLI/system/env, schema-aware IOC_* matcher и value-free overrides; migration hints сохранены без tombstones. [конфигурация](../dev/ru/configuration.md) |
| <a id="cfg-5"></a>CFG-5 | `closed` | Контролируемые YAML/semantic/Boot reports не раскрывают rejected values/raw causes; произвольный framework DEBUG вне гарантии. [контракт отчётов](../dev/ru/configuration-failure-reports.md) |
| <a id="code-2"></a>CODE-2 | `closed` | Дублирование legacy CSV lookup удалено; поведение принадлежит domain classification и canonical row keys. [обработка](../dev/ru/processing.md) |
| <a id="code-3"></a>CODE-3 | `closed` | Один materialized ClassificationDecision на NETWORK IOC используется providers/filter/TRACE. [обработка](../dev/ru/processing.md) |
| <a id="code-4"></a>CODE-4 | `closed` | Catalog discovery/doc-sync заменили хрупкое утверждение фиксированного числа диагностик. [каталог диагностик](../DIAGNOSTICS-CATALOG.md) |
| <a id="arch-4"></a>ARCH-4 | `closed` | E2 распознаёт Spring Error wrapper и передаёт исходный Error; проверены реальный annotated listener и прямой Error. Сервис владеет listeners/executors. [Events Spring](../guides/ru/libraries/events-spring.md) |
| <a id="exp-6"></a>EXP-6 | `closed` | Publish ledger удерживает unfinished/missing deliveries; только SUCCEEDED/ABANDONED разрешают удаление среза. [экспорт](../dev/ru/artifact-export.md) |
| <a id="ops-7"></a>OPS-7 | `closed` | После completion CanonicalArtifactsChanged вызывает coalesced quiet-period export; interval/reconcile остаются источником истины. ADR-0014 R2. [координация](../dev/ru/event-coordination.md) |
| <a id="ops-9"></a>OPS-9 | `closed` | Exact remote terminal/quarantine purge предшествует CAS local/receipt/ledger cleanup; replay отделён, recursive delete запрещён. Live family breadth остаётся OPS-8. [import](../dev/ru/dataframe-import.md) |

Завершённый контекст также включает framework-free pipeline contracts в
platform-etl, исполнение настроенных source/sink charset и пустой source label
с SOURCE.MARKERS_UNMATCHED вместо старого UNKNOWN.
