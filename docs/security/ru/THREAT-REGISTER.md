# Реестр угроз

[English version](../THREAT-REGISTER.md) · [Модель](THREAT-MODEL.md) · [Риски](RISK-REGISTER.md)

Сценарии исходной модели сгруппированы по границам. Номера присвоены
детализированным сценариям. Ссылки на разделы и статусы мер относятся
к [политике безопасности](../../SECURITY-ENGINEERING.md). Прочерк означает,
что отдельное ограничение в исходной записи не указано.

<a id="b1"></a>
## B1 · недоверенные документы и IOC

| Угроза | Вектор | Контроль | Остаточный риск |
|---|---|---|---|
| **T** — вредоносный regex-ввод (ReDoS) | подача строк с катастрофическим backtracking | `SEC-INP-1`: RE2/J по умолчанию, линейное время, RE2-совместимые паттерны | JDK-fallback движок теоретически уязвим — активируется только явным `engine: jdk`, оператор берёт риск осознанно |
| **D** — исчерпание ресурсов парсера | крупные, вложенные и сжатые документы | SEC-INP-2 ограничивает допуск и работу отдельной JVM, SEC-OPS-1 ограничивает сервис | [SRC-2](../../ru/KNOWN-ISSUES.md#src-2) закрыт для проверенного профиля |
| **T/D** — corrupted input → неверный durable write | битый документ проходит частично | `SEC-DATA-1`: atomic protocols, prepare→checkpoint→commit, failure-policy; parser failure → controlled diagnostic | нет частичного durable write по контракту; экстремальные ресурсные кейсы см. GAP выше |
| **T/D/E** — hostile managed CSV либо превышение source authority | oversized field/row, ambiguous schema, formula payload или contract пытается изменить запрещённый artifact/field | `SEC-INP-4`: private bounded snapshot, strict streaming parse/exact-one recognition, formula policy, versioned mapping и startup-compiled source authority ceiling; `SEC-DATA-2` не допускает partial canonical apply | per-file cryptographic producer signature не поддерживается; доступ на запись в inbox остаётся trust decision источника |
| **T/I** — SQL injection из IOC/metadata | недоверенное значение меняет структуру durable query | `SEC-INP-3`: business values bind'ятся через `JdbcClient`/`PreparedStatement`; configured/internal identifiers проходят отдельные allow-list validators + quoting; health PRAGMA ограничены typed enum и literal execute-sites; известные границы закреплены regression-тестами | новые non-constant JDBC entry points видны в raw SpotBugs report и блокируются exact-baseline gate до исправления или явного reviewed disposition |
| **I** — утечка содержимого документа или credentials в логи | значение попадает в поля, сообщение или стек исключения | `SEC-LOG-1`: маскирование зарегистрированных IOC-полей при INFO и выше, контролируемый контекст ошибок чтения и отклонения строки | Видимые пути источников и явно разрешённые per-item DEBUG/TRACE. Для свободного текста, `cause` и `suppressed` защита зависит от producer. [Граница маскирования](../../dev/ru/observability.md#раскрытие-данных-и-redaction) |
| **T** — CSV formula injection в downstream spreadsheet | operator расширяет marker-regex так, что совпавший заголовок недоверенного документа после нормализации получает spreadsheet-dangerous prefix и попадает в `source` | `SEC-OUT-1`: для shipped default profile путь **not applicable** — marker matches начинаются с `БИБ`/`Письмо`, остальные колонки ограничены indicator/value/const contract | **Латентный:** универсальной output-neutralization нет; безопасность default profile держится на конфиге маркеров. `OUT-2`; будущий фикс должен учитывать machine-consumer semantics, а не безусловно менять значения |
| **S** — подмена атрибуции source | документ подставляет ложный marker-заголовок | атрибуция детерминирована по ближайшему предшествующему маркеру; источник — сам документ (по дизайну доверяем содержимому в вопросе provenance) | не является security-границей: source — descriptive provenance, не authz-решение |

Spreadsheet behavior зависит от consumer и включает больше случаев, чем четыре
ASCII-символа; поэтому будущий output contract должен опираться на явно выбранный
consumer, а не на универсальную «экранирующую» замену
([OWASP CSV Injection](https://owasp.org/www-community/attacks/CSV_Injection)).

<a id="b2"></a>
## B2 · удалённое SMB-хранилище

[Цели](SECURITY-OBJECTIVES.md) · [Ревью загрузки](verification/smb-fetch-review.md) · [Требование](requirements/SD-SMB-01.md#requirements)

| Цель | Сценарий загрузки |
|---|---|
| OBJ-SMB-01 | THR-SMB-01 (D) · Поставщик может изменить длину файла, связь может прерваться. Повторы способны занять исполнителя передачи или исчерпать место. |
| OBJ-SMB-02 | THR-SMB-02 (T) · Если при сбое передачи станут видны неполные данные, демон может допустить их и продлить IOC по отклонённому документу. |
| OBJ-SMB-02, OBJ-SMB-04 | THR-SMB-03 (T/D) · Другой писатель претендует на то же конечное имя. Возможна потеря независимого входа по [OPS-12](../../ru/KNOWN-ISSUES.md#ops-12). |
| OBJ-SMB-03 | THR-SMB-04 (R/T) · Сбой после перемещения оставляет исход доставки неопределённым. Следующее наблюдение может привести к повторной обработке. |
| OBJ-SMB-04 | THR-SMB-05 (S/T) · На доверенном ресурсе может оказаться документ с неподтверждённым происхождением. Размер и маркер источника не удостоверяют автора. |
| OBJ-SMB-04 | THR-SMB-06 (I/E) · Избыточные права сервиса или читателя открывают доступ к секретам, путям или частным данным за пределами назначенной роли. |
| OBJ-SMB-01, OBJ-SMB-03 | THR-SMB-07 (T/D) · Допущенный поставщик заменяет документ с уже обработанным ключом, сохраняя все поля ключа. При обнаружении сервис может пропустить исправление, и оно не дойдёт до потребителя. |

| Угроза | Вектор | Контроль | Остаточный риск |
|---|---|---|---|
| **T** — path traversal через враждебные remote-имена | `../` или абсолютные пути в listing | safe-leaf extraction + null-safe normalized inbox-containment в fetch path; transport остаётся за портом; regression-корпус отклоняет dot, parent и trailing-separator имена до download | fuzz-корпус hostile remote names пока отсутствует (`SEC-VER-3`) |
| **I** — утечка SMB credentials | вывод в лог/диагностику/health | `SEC-OPS-3`: redacted settings, host-owned secret config. `SEC-LOG-1`: адаптер преобразует ошибки SMBJ в контролируемую категорию и контекст операции | Логический endpoint и путь операции могут быть видимы. Собственные сообщения библиотек проходят через их логгеры. [Граница маскирования](../../dev/ru/observability.md#раскрытие-данных-и-redaction) |
| **E** — избыточные права remote-аккаунта | over-privileged SMB user | `SEC-OPS-3`: operator guide минимальных прав (Manual) | Manual-контроль: зависит от дисциплины оператора |
| **D** — недоступность/retry storm | сервер отдаёт ошибки/таймауты | keyed single-flight, bounded retry/backoff, reconcile backstop; `SEC-OPS-1` cgroup | — |
| **T** — подмена fetched-контента | MITM или подменённый файл на шаре | SEC-DATA-4, secure default `encryption: required` допускает только SMB3 и fail-closed проверяет effective session encryption до первого share request; downstream повторно применяет input controls границы 1 | `preferred`/`disabled` являются явным принятием доверия к сети; per-file signature источника не поддерживается |
| **T/R** — гонка producer/consumer при managed import | файл меняется после listing либо disconnect происходит после claim rename | `SEC-DATA-2`: evidence compare, server-side rename в private namespace, read без concurrent write sharing, before/after evidence, hashed fsync local snapshot и idempotent orphan adoption | гарантия rename/share modes зависит от конкретного SMB server family; каждый supported family требует live contract qualification (`OPS-8`) |
| **T/I/E** — producer либо лишняя identity входит в private managed-import namespace | неверная share/filesystem ACL открывает processing/terminal/quarantine | `SEC-DATA-3`: operator-provisioned fixed namespace, distinct producer/service identities, service positive capability gate и operator-run producer-denial test | приложение не может полноценно аудировать effective ACL другого principal. Проверка запрета для поставщика на каждой цели входит в OPS-8 |
| **I/D/R** — remote terminal/quarantine evidence остаётся бессрочно или теряет cleanup authority | existing retention удаляет local/ledger evidence без source-side purge | `SEC-DATA-3`: exact regular-file remote purge первым, idempotent absence, contradiction fail-closed, terminal ledger row последним; replay source-detached | OPS-9 закрыт в своей области. Проверка конкретной среды остаётся в OPS-8 |

<a id="b3"></a>
## B3 · dependencies и build tooling

| Угроза | Вектор | Контроль | Остаточный риск |
|---|---|---|---|
| **T** — известная уязвимость в dependency | vulnerable transitive/direct artifact | `SEC-SCA-1..4`: centralized versions, Enforcer, Dependabot, Dependency-Check через день + на candidate | сила зависит от operational activation и свежести отчёта для выбранного source |
| **S/T** — компрометация Maven-артефакта/плагина | artifact с ожидаемыми coordinates/version содержит иные байты | версии закреплены, transport checksums проверяют целостность загрузки | **GAP:** нет project-owned independently trusted digest/provenance verification. `SEC-SCA-5` = `Planned`; механизм выбирается отдельно |
| **T** — компрометация GitHub Action | mutable tag ref переезжает на вредоносный коммит | `SEC-CI-3`: full-SHA pinning + version comment, tools contract отклоняет tag refs, Dependabot обновляет | — |
| **D/E** — сторонний build code истощает runner или использует его права | dependency/plugin выполняется во время build | pinning версий/SHA, read-only permissions, isolated hosted runner | Maven artifacts/plugins пока не имеют independent trusted digest verification (`SEC-SCA-5`) |
| **I** — false green из-за скрытого suppression | широкое подавление прячет applicable finding | `SEC-SCA-4`: узкие selectors, `failBuildOnUnusedSuppressionRule=true`, suppression contract §7 | — |
| **R** — недоказуемая disposition finding'а | «проверено» без evidence | `SEC-VER-*` + §11: workflow URL, report artifact, applicability rationale | Manual-дисциплина |

<a id="b4"></a>
## B4 · GitHub Actions

| Угроза | Вектор | Контроль | Остаточный риск |
|---|---|---|---|
| **E** — избыточные права токена | workflow-wide write | `SEC-CI-3`: default `contents: read`, write только на release job | — |
| **I** — утечка secret в лог/artifact | echo секрета, широкий scope | `SEC-CI-2`/§9: step-local `NVD_API_KEY`, Environment `SECURITY CHECKS`, secret не выводится | — |
| **T** — untrusted checkout через privileged trigger | `pull_request_target`, chained `workflow_run` | §9 п.6: privileged triggers не выполняют недоверенный код без threat review; release использует `persist-credentials: false` | — |
| **T** — release-integrity: подмена опубликованных байтов | rerun заменяет asset иными байтами | build-once + byte-equality gate в publish-draft; digest promotion | — |
| **D** — тихая смерть scheduled security-скана | для public repository GitHub может отключить scheduled workflow после 60 дней без repository activity | — | **GAP:** оператор не получает project-owned сигнал о пропуске scheduled scan. Roadmap L0; обязательный candidate scan остаётся release backstop |

<a id="b5"></a>
## B5 · операторская конфигурация

| Угроза | Вектор | Контроль | Остаточный риск |
|---|---|---|---|
| **T/E** — неизвестное/несогласованное значение продолжает работу | опечатка в `ioc.*`/`IOC_*`, устаревший ключ | `SEC-CFG-1`: strict startup preflight на всех каналах, typed binding, `CONFIG.*` failure analysis | — |
| **I** — секрет в POM/YAML defaults/Git | commit credential | §9 п.1: secret только в Environment/host-owned config. `SEC-CI-5`: GitHub secret scanning и push protection включены, maintainer обрабатывает alerts | detection ограничено поддерживаемыми patterns; отсутствие alerts не доказывает отсутствие всех секретов |
| **I** — ввод или secret в сообщении config failure | parser alias, converter exception, validator message/arguments, DEBUG cause | `SEC-LOG-1`: [контролируемые отчёты](../../dev/ru/configuration-failure-reports.md), schema paths без dynamic map keys, fixed categories, typed name transport, owned analyses без исходного cause; regression tests | filenames и unknown names видимы по IOC policy; произвольные framework startup/DEBUG-логи и appenders вне этой гарантии |
| **E** — daemon от привилегированного пользователя | запуск от root | `SEC-OPS-1`: dedicated non-root user, `NoNewPrivileges`, systemd sandbox | — |
| **E** — actuator наружу | публичный bind health/info | `SEC-OPS-2`: loopback bind, health/info only, без shutdown endpoint | появление публичного HTTP — изменение attack surface, требует отдельного review (`SEC-VER-2` пересматривается) |

<a id="b6"></a>
## B6 · release delivery, локальный host и output consumers

| Угроза | Вектор | Контроль | Остаточный риск |
|---|---|---|---|
| **S/T** — подмена release artifact | jar/checksum загружены не из ожидаемого release либо заменены после build | build-once identity chain: tag + commit + embedded build-info + published SHA-256; byte-equality gate | checksum доказывает bytes только при доверенном expected digest; signature/provenance остаются Planned |
| **R** — невозможно доказать происхождение deployment | неизвестно, какой commit/jar запущен | version/build-info, deployment ID, release evidence и checksum verification | operator evidence пока Manual |
| **T/I/E** — локальный пользователь меняет config/DB/artifacts или читает secrets | небезопасные ownership/mode либо запуск от root | dedicated service user, host-owned config, systemd sandbox, least privilege | host/root compromise вне application scope; host hardening и backups остаются обязанностью оператора |
| **D** — заполнение диска runtime/output данными | входы, ledgers, exports или logs растут без внешнего quota | maintenance/retention policies, bounded diagnostics, systemd resource controls | filesystem quota и capacity monitoring не принадлежат приложению; operator control |
| **T/E** — CSV исполняется как формула downstream consumer'ом | machine artifact открыт в spreadsheet после активации свободного text path | default-profile applicability contract `SEC-OUT-1`; CSV structural quoting | универсальная spreadsheet-neutralization отсутствует; `OUT-2` |

<a id="fetch-stride"></a>
## SD-SMB-01 · STRIDE по точкам принятия решений

См. [схему потока](THREAT-MODEL.md#fetch-flow) и [реестр рисков](RISK-REGISTER.md#smb-fetch).
Номера уточняют сценарии B2 для документов. Проверки относятся к настроенной
учётной записи сервиса и каждому поддерживаемому входу.

| Граница или хранилище | STRIDE и сценарий | Меры и проверка |
|---|---|---|
| Оператор → запуск и ресурс | S/E/I · 05, 06 | SEC-CFG-1, SEC-DATA-4, SEC-OPS-3. Оператор сверяет адрес назначения, права ролей и сетевой доступ. Владелец транспорта проверяет действие шифрования до обращения к ресурсу. |
| Поставщик → список и отбор | S/T/D · 01, 05 | Передача закрытого файла, безопасное имя и ограничение списка. Проверить фильтры, неизменные метаданные и dry run. Уведомление не даёт полномочий. |
| Передача → резерв и временный файл | D/T · 01, 02 | Учитывать реальные байты и время по всем попыткам. Сверить ёмкость на общем и отдельных томах. Отклонить расхождение до публикации. |
| Временный каталог → inbox | T/E/D · 02, 03, 06 | Ограничить писателей каталогов. Проверить отдельно атомарность и владение именем. Отказ для уже занятого имени оставляет OPS-12 открытым. |
| Журнал → восстановление и демон | R/T · 04, 02 | SEC-DATA-1. Сверить ключ загрузки с учётом источника, состояние запуска и подтверждения канонической записи после перезапуска. Различать независимые допустимые наблюдения. |
| Листинг → журнал | T/D · 07 | После перезапуска сравнить замену по завершённому ключу и отдельную допустимую поставку. Проверить правила именования и учёт исправлений у поставщика. |
| Сервис → логи и состояние | I/R · 06, 04 | SEC-LOG-1. На синтетических данных сверить категории отказов и видимость путей. Оператор ограничивает доступ и срок хранения журналов. |

<a id="queue"></a>
## SD-SMB-02 · STRIDE по точкам принятия решений

[DFD](THREAT-MODEL.md#queue) · [SD-SMB-02](requirements/SD-SMB-02.md#requirements) · [RISK](RISK-REGISTER.md#queue)

| Цель и сценарий | Граница, участник и последствие | Что проверить |
|---|---|---|
| OBJ-SMB-05 · THR-SMB-08 (D) | Поставщик → допуск. Стабильный объект вне лимита каждый раз отклоняется до фиксации снимка. Другие источники ждут. | Распознать постоянную причину, исключить повторную регистрацию того же объекта и ограничить время до эскалации. |
| OBJ-SMB-06 · THR-SMB-09 (S/T/E) | Вход → processing. Поставщик повторно использует имя при восстановлении либо сохраняет доступ на запись в частную область. Возможны приём или удаление чужого объекта. | Проверить возможности сервиса, отдельно права поставщика, сверить сведения о кандидате и захваченном объекте. |
| OBJ-SMB-07 · THR-SMB-10 (T/D) | Разные источники присылают конфликтующие обновления. Порядок завершения влияет на результат либо обработчик обходит отложенную поставку своего источника. | Выбирать минимум внутри источника. Проверять приоритет слияния в обоих порядках завершения. |
| OBJ-SMB-06/07 · THR-SMB-11 (R/T) | Снимок → базы. После частичной фиксации процесс перезапускается. Другой обработчик может связать старые байты с новой поставкой или повторить запись. | Независимо сверить снимок, отчёт, судьбу файла и подтверждение транзакции. Отличать повторный импорт от восстановления. |
| OBJ-SMB-05/06 · THR-SMB-12 (I/R/D) | Сервис → оператор. Отсутствие статуса скрывает остановку. Избыточная диагностика может раскрыть пути или содержимое читателям. | Проверить наличие и отсутствие срока повтора, ограничить доступ и сохранить безопасную связь событий после перезапуска. |
| OBJ-SMB-05/06 · THR-SMB-13 (E/T/D) | Повторный импорт и очистка → допуск. Оператор запрашивает повтор раннего отказа без сохранённых байтов либо очистка совпадает с созданием копии. Новая поставка может остановить очередь или потерять свидетельства. | Проверить допустимость повтора, защитить байты от очистки и сверять только свой объект. |
| OBJ-SMB-05, OBJ-SMB-07 · THR-SMB-20 (S/T/D) | Устаревшее, повторное или неверно адресованное событие запускает чужой обработчик. Потеря события задерживает готовый источник. | Сверять источник, версию и первую позицию по журналу. Выполнять сверку независимо от событий и восстанавливать результат по подтверждению. |

<a id="copy"></a>
## SD-SMB-03 · STRIDE

[DFD](THREAT-MODEL.md#copy) · [SD-SMB-03](requirements/SD-SMB-03.md#requirements) · [RISK](RISK-REGISTER.md#copy)

| Сценарий | Участник, предпосылка и последствие | Что проверить |
|---|---|---|
| THR-SMB-14 (D) | Накопление файлов поставщика или длинные имена увеличивают список до фильтрации, задерживают обнаружение или исчерпывают память. | Ограничить обход и хранение наблюдений. Отбрасывать неполный обход. |
| THR-SMB-15 (T/D) | Параллельные обработчики меняют общие наблюдения при сверке. Возможны сбой обнаружения или противоречивая история стабильности. | Изолировать состояние и заменять полный набор наблюдений одного источника. |
| THR-SMB-16 (T/D) | При недостоверных метаданных сервера или изменении объекта поток может превысить ожидаемый размер до итоговой сверки. Под угрозой место для временных файлов. | До записи проверять остаток, после неё сверять объект. |
| THR-SMB-17 (D) | Медленный или остановившийся сервер удерживает поток и может задержать приём документов или публикацию через общий сеанс. | Раздельно измерять ожидание, прогресс, отмену и повторное использование. |
| THR-SMB-18 (D/R) | Несколько поставщиков, повторный импорт и оставшиеся части файлов расходуют общий том даже при допустимых размерах. Незарегистрированные ошибки очистки скрывают расход. | Учитывать владельцев по томам, сверять после перезапуска и сообщать о нехватке места. |
| THR-SMB-19 (S/T/I/E) | Конкурирующая запись или лишние локальные права допускают чтение части файла либо подмену при восстановлении. В обработку может попасть чужая поставка. | Разделить права сервиса и поставщика, сверять идентичность до фиксации и ограничить диагностику. |

<a id="doc"></a>
## B1, B5, B6 · [Приём документов](THREAT-MODEL.md#doc)

| Сценарий | Условия и последствия | Меры |
|---|---|---|
| THR-DOC-01 · S/T | Поставщик заменяет одноимённый файл между наблюдением и восстановлением. Чужой документ может унаследовать запуск. | RISK-DOC-01 · привязка снимка к запуску и проверка при повторном использовании. |
| THR-DOC-02 · D | Затратный документ или зависший процесс удерживает общие слоты и диск между попытками. Останавливается другой приём. | RISK-DOC-02 · допуск, сроки, очистка и устойчивый учёт повторов. |
| THR-DOC-03 · I/E | При избыточных правах или подробной диагностике парсер либо читатель логов получает закрытые данные сверх необходимого обмена. | RISK-DOC-03 · минимум наследуемых данных, ограничение прав и диагностики. |
| THR-DOC-04 · T/R | Парсер завершается после выдачи части текста либо демон перезапускается во время записи. Приём неполного или неоднозначного результата грозит изменением канонических данных или повтором операции. | RISK-DOC-04 · проверка завершения и сверка с сохранёнными подтверждениями. |

<!-- service-review -->
<a id="doc-02"></a>
## [SD-DOC-02](requirements/SD-DOC-02.md) · Просмотр и возобновление приёма документов

| Угроза | STRIDE | Сценарий | Риск |
| --- | --- | --- | --- |
| THR-DOC-21 | T/D | Оператор действует по устаревшему статусу во время продвижения регистрации демоном. Второй допуск может повторить работу или затереть подтверждения. | RISK-DOC-21 |
| THR-DOC-22 | I/R | Общий сеанс операторов может раскрыть метаданные или скрыть автора возобновления. | RISK-DOC-22 |

<a id="doc-03"></a>
## [SD-DOC-03](requirements/SD-DOC-03.md) · Владение файлом и завершение приёма

| Угроза | STRIDE | Сценарий | Риск |
| --- | --- | --- | --- |
| THR-DOC-31 | T | Пауза писателя при копировании допускает попадание фрагмента в базу IOC. | RISK-DOC-31 |
| THR-DOC-32 | S/T | При замене во время перезапуска новый файл может унаследовать прежнюю регистрацию и её исход. | RISK-DOC-32 |

<a id="doc-04"></a>
## [SD-DOC-04](requirements/SD-DOC-04.md) · Извлечение и атрибуция IOC

| Угроза | STRIDE | Сценарий | Риск |
| --- | --- | --- | --- |
| THR-DOC-41 | S | Ошибочный заголовок писателя вводит потребителя списка в заблуждение. | RISK-DOC-41 |
| THR-DOC-42 | D | Дорогие выражения оператора на длинном входе занимают обработчики. | RISK-DOC-42 |

<a id="doc-05"></a>
## [SD-DOC-05](requirements/SD-DOC-05.md) · Исполнение плана и допуск к записи

| Угроза | STRIDE | Сценарий | Риск |
| --- | --- | --- | --- |
| THR-DOC-51 | T | Ошибочная конфигурация может направить значения в чужой артефакт. | RISK-DOC-51 |
| THR-DOC-52 | T/R | При отклонении значений вызывающий принимает частичный успех за полный. | RISK-DOC-52 |

<a id="csv-01"></a>
## [SD-CSV-01](requirements/SD-CSV-01.md) · Захват и снимок локального CSV

| Угроза | STRIDE | Сценарий | Риск |
| --- | --- | --- | --- |
| THR-CSV-11 | S/T | Повтор имени при переносе создаёт неоднозначность выбора поставки. | RISK-CSV-11 |
| THR-CSV-12 | D/T | Растущий файл может занять общий диск или оставить C2 неполный вход. | RISK-CSV-12 |

<a id="csv-02"></a>
## [SD-CSV-02](requirements/SD-CSV-02.md) · Распознавание и проверка CSV

| Угроза | STRIDE | Сценарий | Риск |
| --- | --- | --- | --- |
| THR-CSV-21 | T/E | При пересечении контрактов порядок заголовков может изменить отображение поставщика. | RISK-CSV-21 |
| THR-CSV-22 | D/T | Крупная ошибочная поставка может задержать очередь или незаметно сместить столбцы. | RISK-CSV-22 |
| THR-CSV-23 | T/E | Поставщик передаёт текст, который после преобразования или смены программы чтения становится инструкцией электронной таблицы. | RISK-CSV-23 |

<a id="csv-03"></a>
## [SD-CSV-03](requirements/SD-CSV-03.md) · Полномочия импорта и каноническая запись

| Угроза | STRIDE | Сценарий | Риск |
| --- | --- | --- | --- |
| THR-CSV-31 | E/T | Ошибочный контракт может дать поставщику лишние права очистки или маршрутизации. | RISK-CSV-31 |
| THR-CSV-32 | T/R | Перезапуск между фиксациями в двух базах грозит двойным продлением. | RISK-CSV-32 |

<a id="csv-04"></a>
## [SD-CSV-04](requirements/SD-CSV-04.md) · Статус импорта и повтор по команде оператора

| Угроза | STRIDE | Сценарий | Риск |
| --- | --- | --- | --- |
| THR-CSV-41 | I/E | Общая учётная запись наблюдения может получить право создавать поставки, влияющие на активные IOC. | RISK-CSV-41 |
| THR-CSV-42 | R/T | Оператор повторяет прерванную команду с новым UUID и непреднамеренно продлевает срок. | RISK-CSV-42 |
| THR-CSV-43 | D/R | Штатная поставка без срока повтора мешает операторам и мониторингу отличить остановку очереди от сбоя запроса. | RISK-CSV-43 |

<a id="state-01"></a>
## [SD-STATE-01](requirements/SD-STATE-01.md) · Каноническая запись

| Угроза | STRIDE | Сценарий | Риск |
| --- | --- | --- | --- |
| THR-STATE-11 | T | Поставщик задаёт значения. Ошибка интерпретации полей может изменить чужие строки. | RISK-STATE-11 |
| THR-STATE-12 | T/D | Переполнение диска при наплыве поставок грозит ложным успехом частичной записи. | RISK-STATE-12 |

<a id="state-02"></a>
## [SD-STATE-02](requirements/SD-STATE-02.md) · Восстановление допуска

| Угроза | STRIDE | Сценарий | Риск |
| --- | --- | --- | --- |
| THR-STATE-21 | T/R | Сбой демона между записями в БД может привести к повторной мутации уже принятой строки. | RISK-STATE-21 |
| THR-STATE-22 | T/D | Конкурирующие возобновление и восстановление могут затереть новое состояние и остановить поставки. | RISK-STATE-22 |

<a id="state-03"></a>
## [SD-STATE-03](requirements/SD-STATE-03.md) · Обновление и восстановление БД

| Угроза | STRIDE | Сценарий | Риск |
| --- | --- | --- | --- |
| THR-STATE-31 | T/D | Оператор запускает старую программу после неполного обновления с риском потери данных или простоя. | RISK-STATE-31 |
| THR-STATE-32 | I/T | Администратор смешивает снимки или оставляет WAL доступным, раскрывая IOC или нарушая связь с квитанциями. | RISK-STATE-32 |
| THR-STATE-33 | I/T | Сторонняя локальная учётная запись или читатель копии получает либо подменяет менее защищённый сопутствующий или временный файл. | RISK-STATE-33 |

<a id="state-04"></a>
## [SD-STATE-04](requirements/SD-STATE-04.md) · Срок действия и допуск по времени

| Угроза | STRIDE | Сценарий | Риск |
| --- | --- | --- | --- |
| THR-STATE-41 | S/T | Сбой поставщика времени может преждевременно исключить либо продлить активные IOC. | RISK-STATE-41 |
| THR-STATE-42 | T/D | Ошибка оператора при активации грозит исключением всех прежних записей. | RISK-STATE-42 |

<a id="state-05"></a>
## [SD-STATE-05](requirements/SD-STATE-05.md) · Хранение и очистка свидетельств

| Угроза | STRIDE | Сценарий | Риск |
| --- | --- | --- | --- |
| THR-STATE-51 | T | Медленный потребитель задерживает доставку до очистки с риском преждевременного удаления. | RISK-STATE-51 |
| THR-STATE-52 | D | Поставки могут опережать очистку и остановить запись SQLite. | RISK-STATE-52 |

<a id="state-06"></a>
## [SD-STATE-06](requirements/SD-STATE-06.md) · Управляющие события и сверка

| Угроза | STRIDE | Сценарий | Риск |
| --- | --- | --- | --- |
| THR-STATE-61 | T/R | Сбой слушателя грозит пропуском доставки или повтором при доверии уведомлению. | RISK-STATE-61 |
| THR-STATE-62 | D | Частые уведомления при медленном обходе могут остановить другие источники. | RISK-STATE-62 |

<a id="out-01"></a>
## [SD-OUT-01](requirements/SD-OUT-01.md) · Изменяемая проекция CSV

| Угроза | STRIDE | Сценарий | Риск |
| --- | --- | --- | --- |
| THR-OUT-11 | T | Одновременное истечение при приёме грозит выдачей устаревших данных как актуальных. | RISK-OUT-11 |
| THR-OUT-12 | T | Текст поставщика в дополнительных колонках может стать формулой при открытии таблицы пользователем. | RISK-OUT-12 |

<a id="out-02"></a>
## [SD-OUT-02](requirements/SD-OUT-02.md) · Неизменяемый экспорт и идентичность

| Угроза | STRIDE | Сценарий | Риск |
| --- | --- | --- | --- |
| THR-OUT-21 | T | Прерванная запись или локальные изменения грозят выдачей несогласованного набора. | RISK-OUT-21 |
| THR-OUT-22 | T/R | Потребитель, считающий слот постоянным, может пропустить новый жизненный цикл с совпадающими байтами. | RISK-OUT-22 |

<a id="out-03"></a>
## [SD-OUT-03](requirements/SD-OUT-03.md) · Публикация SMB и доверие получателя

| Угроза | STRIDE | Сценарий | Риск |
| --- | --- | --- | --- |
| THR-OUT-31 | T/R | Получатель, доверяющий лишь маркеру, может принять повреждённые файлы. | RISK-OUT-31 |
| THR-OUT-32 | T/D | При совместном использовании назначения оператор рискует потерять чужие файлы во время очистки. | RISK-OUT-32 |
| THR-OUT-33 | S/T | Писатель предъявляет старый целый срез или меняет содержимое вместе с локальным эталоном. Получатель принимает устаревшие указания. | RISK-OUT-33 |

<a id="out-04"></a>
## [SD-OUT-04](requirements/SD-OUT-04.md) · Допустимость применения IOC по назначению

| Угроза | STRIDE | Сценарий | Риск |
| --- | --- | --- | --- |
| THR-OUT-41 | T/E | Разрешённый поставщик передаёт корректно оформленный ложный IOC. Получатель принимает право на обогащение за разрешение заблокировать легитимный объект. | RISK-OUT-41 |
| THR-OUT-42 | T/R | Получатель продолжает использовать прежний список после исправления или истечения срока без нового среза. Квитанция доставки скрывает расхождение. | RISK-OUT-42 |
