# Инженерная безопасность

Этот документ задаёт проектную политику Security Engineering и Secure Software
Development Lifecycle (Secure SDLC) для `ioc-extractor`. Он описывает, что
защищается, какие контроли действуют, где проходят security-gates, какое
evidence подтверждает их выполнение и как развивается security-контур проекта.

Политика является живым правилом для всего проекта. Она не является
сертификацией соответствия стандарту и не обещает отсутствие уязвимостей.
Задача политики — сделать security-решения явными, проверяемыми и
воспроизводимыми для разработчиков, операторов и автоматизации.

Согласованные стандарты SSDLC вступают в силу сразу, если при утверждении
владелец проекта прямо не установил иной порядок. Выполнение требований
и фактическую работу автоматических проверок подтверждают отдельно.

[Процесс выпуска](ru/RELEASE-PROCESS.md#support-line) определяет границы
поддержки версий. Конфиденциальный канал и порядок раскрытия указаны
в [политике сообщения об уязвимостях](../.github/SECURITY.md).

Организация документа опирается на четыре outcome-группы
[NIST SSDF](https://csrc.nist.gov/projects/ssdf): подготовить процесс, защитить
software artifacts, производить защищённое ПО и реагировать на найденные
уязвимости. [OWASP SAMM](https://owaspsamm.org/model/) используется как карта
областей зрелости — Governance, Design, Implementation, Verification и
Operations, а не как заявленный compliance level.

## Связь с остальной документацией

- [Стандарт безопасного проектирования](conventions/ru/security-engineering-convention.md) задаёт порядок
  оценки влияния изменения, [ревью](security/ru/verification/review-template.md)
  и ведения [карточек требований](security/requirements/README.md).
  Принятие требования `SD-*` и подтверждение меры `SEC-*` учитываются отдельно.
- [Стандарт безопасного программирования](conventions/ru/secure-coding-convention.md)
  определяет обязательные правила и условия их применения.
  [Решение о введении](security/ru/secure-coding/adoption.md#scope) устанавливает
  область и момент вступления редакции в силу, а также порядок
  [квалификации новых автоматических проверок](security/ru/secure-coding/adoption.md#automation).
- [PRINCIPLES.md](PRINCIPLES.md) задаёт общие инженерные принципы;
- [ARCHITECTURE.md](ARCHITECTURE.md) и [BOUNDARIES.md](BOUNDARIES.md) описывают
  архитектурные границы и их автоматическое enforcement;
- [RELEASE-PROCESS.md](RELEASE-PROCESS.md) потребляет security-gates при выборе,
  сборке, публикации и deployment release candidate;
- [Модель угроз](security/ru/THREAT-MODEL.md) описывает границы и потоки.
  [Реестр угроз](security/ru/THREAT-REGISTER.md) связывает сценарии с мерами,
  [реестр рисков](security/ru/RISK-REGISTER.md) хранит оценки и решения,
  [матрица](security/ru/TRACEABILITY-MATRIX.md) ведёт к подтверждениям.
- [KNOWN-ISSUES.md](KNOWN-ISSUES.md) регистрирует конкретные обнаруженные gaps и
  осознанные seams, но не каждую возможную идею из roadmap;
- [ADR/](ADR/) фиксирует значимые и труднообратимые security-решения;
- локальные scratch-notes могут хранить временный triage и исследование, но не
  входят в публикуемую документацию и не заменяют tracked policy, issue или
  release evidence.

## 1. Область действия и активы

Политика распространяется на весь путь от source до эксплуатации:

- исходный код, Git history, Maven reactor и GitHub Actions workflows;
- сторонние Maven dependencies, Maven plugins и GitHub Actions;
- bootable jar, release metadata, checksums и deployment tooling;
- операторскую конфигурацию и secrets, включая SMB credentials и NVD API key;
- входные документы, извлечённые IOC, SQLite business/service state, CSV/export
  projections и manifests;
- daemon process, локальный actuator и удалённые SMB integrations;
- diagnostics, logs, health и security evidence.

Основные защищаемые свойства:

| Свойство | Что недопустимо |
|---|---|
| Конфиденциальность | утечка credentials, query tokens, чувствительных IOC или operator data в Git, logs и reports |
| Целостность | незаметная подмена source, dependency, release artifact, manifest, checksum или durable state |
| Доступность | неограниченное потребление CPU/RAM/disk/threads, бесконечные retries или parser bombs |
| Прослеживаемость | release/deployment без связи с commit, version, digest и проверочным evidence |
| Управляемость | скрытые suppressions, неизвестная конфигурация, необъяснённый finding или незафиксированный accepted risk |

### 1.1. Границы доверия

Следующие входы считаются недоверенными или частично доверенными:

1. **Документы и IOC.** Файл может быть повреждённым, намеренно сложным или
   содержать данные, опасные для parser/regex/logging paths.
2. **Удалённое SMB-хранилище.** Имена, metadata, содержимое и доступность
   контролируются внешней системой; credentials являются секретом.
3. **Dependencies и build tooling.** Maven artifacts, plugins и Actions — код
   третьих сторон, исполняемый при build или runtime.
4. **GitHub Actions boundary.** Workflow code, runner, caches, artifacts,
   `GITHUB_TOKEN` и environment secrets имеют разные уровни доверия и должны
   получать минимально необходимые права.
5. **Операторская конфигурация.** Она привилегирована, но может содержать
   ошибки. Неизвестное или несогласованное `ioc.*` значение должно приводить к
   понятному startup failure до полезной работы.
6. **Release delivery, локальный host и output consumers.** Published bytes
   переходят из CI к оператору, runtime state живёт в host filesystem, а
   CSV/export покидает приложение. Checksum, host permissions и безопасность
   downstream consumer являются разными контролями и проверяются отдельно.

Actuator по умолчанию слушает loopback. Публичный HTTP API, web UI,
authentication/authorization boundary и multi-tenant execution в текущий
supported contract не входят. Их появление является изменением attack surface
и требует отдельного security review до реализации.

## 2. Принципы

1. **Risk before tool.** Сначала фиксируются актив, угроза и требуемый outcome;
   затем выбирается scanner, test или runtime control.
2. **Defense in depth.** Один scanner, framework default или сетевой периметр
   не считаются достаточной защитой.
3. **Least privilege.** Процессы, users, tokens, secrets и remote accounts
   получают только необходимые права и только на необходимое время.
4. **Secure and explicit defaults.** Неизвестная конфигурация, нарушенная
   integrity и отсутствие обязательного evidence не должны тихо продолжать
   release или полезную работу.
5. **Untrusted data stays at the boundary.** Core не зависит от parser,
   transport и storage frameworks; внешние библиотеки изолируются adapters.
6. **No secret in source or telemetry.** Secrets запрещены в исходном коде,
   literal-аргументах и выводе приложения. Producer отвечает за допустимый
   контекст, текст и исключения, включая причины и suppressed exceptions.
   Правила маскирования зарегистрированных полей и видимости исходных путей
   описаны в [observability](dev/observability.md#disclosure-and-redaction).
7. **CVSS is a signal, not a verdict.** Версия и score определяют приоритет
   исследования, но applicability подтверждается dependency path, scope,
   vendor advisory, используемым API и фактической exposure.
8. **Exceptions are reviewable.** Suppression и accepted risk имеют узкий
   scope, rationale, owner, срок или trigger пересмотра.
9. **Build once, promote the same bytes.** Published version связывается с
   immutable tag, commit и digest; production artifact не пересобирается между
   средами.
10. **Evidence over memory.** Зелёный статус подтверждается tests, reports,
    checksums и ссылками на workflow runs, а не устным воспоминанием.

## 3. Модель состояния контролей

Наличие конфигурации ещё не означает действующий контроль. Реестр (§4) — самая
изменяемая часть этого документа; принципы (§2), lifecycle (§6) и правила (§13)
стабильны. В реестре используются следующие состояния:

| Состояние | Значение |
|---|---|
| **Enforced** | автоматизировано и останавливает нарушающий build/start/release path |
| **Monitored** | автоматически обнаруживает сигнал, но disposition принимает человек |
| **Manual** | обязательный процесс существует, но выполняется по checklist |
| **Configured** | implementation готова, но operational activation/evidence ещё не подтверждены |
| **Designed** | контракт принят, automation ещё не реализована полностью |
| **Planned** | направление известно и имеет activation trigger, но обязательства реализации пока нет |
| **Not applicable** | контроль неприменим к текущей attack surface; причина и trigger пересмотра зафиксированы |
| **Accepted risk** | риск признан применимым и временно принят с owner и review condition |

`Planned` и `Not applicable` не являются «зелёными» контролями. `Accepted risk`
не превращает vulnerability в false positive.

## 4. Реестр текущих контролей

### 4.1. Governance, architecture и data boundaries

| ID | Контроль | Состояние | Enforcement / evidence |
|---|---|---|---|
| `SEC-GOV-1` | Project-wide security policy и control registry | Manual | этот tracked документ, карта в [README.md](README.md), обязательный review вместе с изменением security boundary |
| `SEC-GOV-2` | Baseline threat model (risk-based STRIDE per boundary), asset×threat×control трассировка | Manual | [THREAT-MODEL.md](security/ru/THREAT-MODEL.md); living baseline пересматривается при новой границе доверия или изменении supported deployment/output consumer |
| `SEC-GOV-3` | Ревью требований безопасного проектирования | Manual | [Порядок работы](conventions/ru/security-engineering-convention.md#workflow), [реестр](security/requirements/README.md), ссылки на пункты и проверки в PR. Автоматизация оценивается отдельно. |
| `SEC-ARC-1` | Inward dependency rule и изоляция внешних libraries в adapters | Enforced | module graph, ArchUnit и Maven reactor; [BOUNDARIES.md](BOUNDARIES.md) |
| `SEC-CFG-1` | Strict `ioc.*` startup boundary | Enforced | unknown-key preflight, typed binding, semantic validation и `CONFIG.*` failure analysis; semantic check отклоняет scalar/indexed `spring.main.sources` до создания дополнительных бинов, фиксирует lifecycle и отделяет разрешённые Boot imports от ограниченного состава контекста; [ADR-0016](ADR/0016-config-preflight-strict-binding.md), [configuration](dev/configuration.md) |
| `SEC-INP-1` | RE2-safe regex contract | Enforced | RE2/J по умолчанию, JDK fallback и RE2-compatible patterns; [processing.md](dev/processing.md) |
| `SEC-INP-2` | Ограничение ресурсов при разборе документов | Enforced в пределах профиля | Допуск, частная копия, изолированная JVM и контроль ресурсов по [ADR-0049](ADR/ru/0049-isolated-document-parser.md). [SRC-2](ru/KNOWN-ISSUES.md#src-2) закрыт для проверенного профиля. Пределы хоста проверяет оператор. |
| `SEC-INP-3` | Параметризованный durable-write contract | Enforced + Monitored | шесть regression-тестов останавливают build при ослаблении известных trust boundaries: business values bind'ятся, configured identifiers соответствуют `[A-Za-z][A-Za-z0-9_]*`, internal identifiers — `[A-Za-z_][A-Za-z0-9_]*` и quote-ятся, SQL types allowlisted; health PRAGMA закрыты typed enum + literal execute-sites. SpotBugs автоматически сигнализирует о новых non-constant JDBC entry points, а exact-baseline gate блокирует их до исправления или явного reviewed disposition |
| `SEC-INP-4` | Bounded managed CSV intake и source authority ceiling | Enforced | strict charset/dialect/header recognition, snapshot/field/record/row/column bounds, проверка формул после преобразований по политике `reject` либо `machine-only-preserve` при явном разрешении источнику ([границы проверки](security/ru/verification/coverage-review.md#g03)), declarative artifact/routing/merge ceiling и safe row diagnostics; [dataframe import](dev/dataframe-import.md) |
| `SEC-OUT-1` | CSV spreadsheet formula-injection applicability contract | Manual + Enforced defaults | для shipped default profile path `not_applicable`: marker matches начинаются с `БИБ`/`Письмо`, остальные колонки ограничены indicator/value/const contract; универсальной output-neutralization нет, configuration-dependent seam отслеживается как `OUT-2`; будущий фикс обязан учитывать machine-consumer semantics |
| `SEC-LOG-1` | Маскирование зарегистрированных IOC-полей и контролируемые сообщения об ошибках | Enforced для описанных путей | Форматтер заменяет `indicator`/`value`/`item` на отпечатки при INFO и выше, URL-helper обрабатывает распознанные user-info/query. Контролируемые отчёты и диагностики ошибок конфигурации, чтения документов, отклонения строки при маппинге и SMB ограничивают вывод на стороне producer. Область действия и проверки описаны в [observability](dev/observability.md#disclosure-and-redaction) и [configuration failure reports](dev/configuration-failure-reports.md). |
| `SEC-DATA-1` | Atomic durable protocols и checksummed immutable export slices | Enforced | ledgers, manifests, `_SUCCESS`, checksum verification и recovery contracts; [sync.md](dev/sync.md) |
| `SEC-DATA-2` | Managed-import ownership, immutable evidence и exactly-once promotion | Enforced | local atomic move либо SMB server-side rename, private hashed snapshot, sealed stage, one-transaction promotion и dataframe receipt; protected source/report terminal unit |
| `SEC-DATA-3` | Пространство SMB и очистка управляемого импорта | Enforced в приложении + Manual в среде | [Проверка возможностей и очистка](dev/ru/dataframe-import.md) выполняются сервисом. [OPS-9](ru/KNOWN-ISSUES.md#ops-9) закрыт. Права поставщика и семантика сервера требуют проверки на каждой цели по [OPS-8](ru/KNOWN-ISSUES.md#ops-8). |
| `SEC-DATA-4` | Fail-closed SMB transport encryption policy | Enforced; live qualification pending | `encryption=required` по умолчанию ограничивает negotiation SMB3 dialects и проверяет effective session encryption до share I/O; `preferred`/`disabled` требуют явной настройки; ADR-0026 и opt-in live contract |

### 4.2. Dependencies, CI и supply chain

| ID | Контроль | Состояние | Enforcement / evidence |
|---|---|---|---|
| `SEC-SCA-1` | Централизованные dependency versions и build hygiene | Enforced | root [dependencyManagement и Maven Enforcer](../pom.xml), `./mvnw verify` |
| `SEC-SCA-2` | Dependabot dependency/malware alerts, security updates и weekly version updates для Maven/Actions | Monitored | Alerts #105–109 закрыты после merge maintenance patch в `main` 2026-09-09; [релиз 0.2.1](https://github.com/xORex-LC/ioc-extractor/releases/tag/v0.2.1). Версии перенесены в 0.3.0; GitHub API на 2026-09-12 не показывает открытых alerts; [dependabot.yml](../.github/dependabot.yml) |
| `SEC-SCA-3` | OWASP Dependency-Check для Maven reactor и standalone consumers | Enforced для reactor, расширение реализовано для consumers | Reactor и разрешённые runtime JAR потребителей проверяются по одной базе NVD с порогом CVSS ≥ 7.0. Правила подавления reactor действуют только на его отчёт. Отрицательные Maven-сценарии создаются в отдельном временном POM. [Команды и отчёты](../tools/ci/README.md#security-data-boundary) |
| `SEC-SCA-4` | Узкие Dependency-Check suppressions без stale rules | Enforced | tracked [dependency-check-suppressions.xml](../dependency-check-suppressions.xml), `failBuildOnUnusedSuppressionRule=true` |
| `SEC-SCA-5` | Independently trusted artifact verification для Maven dependencies/plugins | Planned | desired outcome — проверять resolved bytes по project-owned trusted digest/provenance, а не только repository-provided checksum ([Maven Resolver distinction](https://maven.apache.org/resolver/expected-checksums.html)); механизм и безопасный update workflow выбираются отдельным design spike. Trigger — trusted CI release builder, публикация reactor-модулей или внешний supply-chain requirement |
| `SEC-CI-1` | Tests, golden E2E, boundaries и docs links на push/PR | Enforced | [Branch ruleset](../.github/repository-controls/branch-ruleset.json) требует PR без reviewer approval, strict `build`/`packaging-contracts`/`doc-links` от GitHub Actions, запрещает force-push/delete для `main` и всех `release-*`, без bypass actors. Создание новой ветки не ждёт первоначальных checks. Classic protection сохраняет дополнительные `pmd-source-policy` и `library-consumer` для `release-0.3.0`; [ci.yml](../.github/workflows/ci.yml) выполняет gates, `Codecov advisory` остаётся non-required signal |
| `SEC-CI-2` | NVD secret isolation и read-only security job | Enforced | job явно привязан к Environment `SECURITY CHECKS`, `NVD_API_KEY` доступен только explicit update step; следующий offline scan не получает secret, token permissions ограничены `contents: read`. Environment разрешает `main` и branches `release-*` без reviewer approval независимо от их branch-protection status; автоматические проверки не ждут ручного подтверждения. Исторический update/cache/scan/report path подтверждён [запуском 34374294199](https://github.com/xORex-LC/ioc-extractor/actions/runs/34374294199); он не подтверждает свежесть текущего candidate |
| `SEC-CI-3` | Явные минимальные workflow permissions и immutable full-SHA pinning Actions | Enforced | все workflows default к `contents: read`, права публикации выпуска ограничены заданиями выпуска. Для [синхронизации Issues](security/ru/verification/github-issues-review.md) предусмотрено отдельное задание с `issues: write`, отключённое до квалификации и решения владельца. Remote Actions закреплены полным SHA с version comment. [Repository setting](../.github/repository-controls/actions-permissions.json) требует full SHA до выполнения Actions; tools contract также отклоняет tag refs. Dependabot сохраняет update path; отдельный reusable-workflow или Maven integrity contract этим не устанавливается |
| `SEC-CI-4` | Dependency Review на PR dependency changes | Planned | В [проверках PR](../.github/workflows/contribution-checks.yml) подготовлен пилот с `warn-only`. Для обязательной проверки нужны результаты на целевой ветке и решение владельца |
| `SEC-CI-5` | Secret scanning и push protection | Monitored + Enforced для поддерживаемых patterns | GitHub settings проверены 2026-11-20: secret scanning и push protection включены. Maintainer разбирает alerts по §6; при раскрытии отзывает/ротирует secret и проверяет logs/history по §9. Контроль не обнаруживает все возможные форматы секретов; отсутствие alerts не является полным secrets audit |
| `SEC-CI-6` | Внешний Codecov coverage reporting | Operational upload; external status publication unavailable | run `33980664036` подтвердил least-privilege OIDC job, verified artifact handoff и обработанный aggregate upload; auto-search/plugins/telemetry выключены, PR comment выключен, три informational context настроены и не required, но `codecov/*` contexts не опубликованы в GitHub — owner/admin должен проверить GitHub App integration; отсутствие внешнего status не блокирует PR/release |
| `SEC-VER-1` | Java/GitHub Actions SAST | Planned | сначала non-blocking baseline и noise triage; blocking policy вводится отдельно; generic SpotBugs из build-quality контура не закрывает этот security control без отдельно принятого security ruleset |
| `SEC-VER-2` | Generic web DAST | Not applicable | нет публичного HTTP/auth surface; пересмотреть при появлении внешнего network API/UI |
| `SEC-VER-3` | Негативный/fuzz/property корпус вокруг document parsing, paths, manifests и resource budgets | Planned | минимальные malformed fixtures хранятся в test resources, крупные/ресурсоёмкие случаи генерируются test builders/scripts; resource assertions и hostile-path cases связывают evidence с `SEC-INP-2`/`SRC-2` и §10 |

### 4.3. Release и runtime

| ID | Контроль | Состояние | Enforcement / evidence |
|---|---|---|---|
| `SEC-REL-1` | Версия → тег → коммит → метаданные сборки → SHA-256 | Enforced для проверок идентичности в процессе выпуска | [Публикация 0.3.0](../.github/release-evidence/0.3.0.md#published-release-2026-12-05) подтверждает сборку тега и сверку публичных файлов. Защиту ссылок и происхождение следующей поставки проверять отдельно. |
| `SEC-REL-2` | Проверка зависимостей точного кандидата до создания тега | Manual | [Порядок выпуска](RELEASE-PROCESS.md) требует проверки точного коммита. Для выпущенного 0.3.0 на `b98072e2` зафиксирован [запуск 47514860115](https://github.com/xORex-LC/ioc-extractor/actions/runs/47514860115). При изменении коммита проверку повторить. |
| `SEC-REL-3` | SBOM как release asset | Planned | trigger — выбран consumer/use case; формат и retention фиксируются до включения |
| `SEC-REL-4` | Build provenance/attestation | Planned | trigger — доверенная CI release build и consumer verification; ориентир — [SLSA](https://slsa.dev/spec/v1.2/) |
| `SEC-OPS-1` | Dedicated non-root daemon и systemd sandbox/resource limits | Enforced для packaged deployment | `NoNewPrivileges`, filesystem/device/kernel/namespace restrictions, `LimitCORE`, memory/CPU/task limits; [packaging README](../packaging/README.md#systemd-hardening) |
| `SEC-OPS-2` | Actuator не публикуется наружу по умолчанию | Enforced defaults | loopback bind, health/info only, без shutdown endpoint; [application.yml](../bootstrap/ioc-app/src/main/resources/application.yml) |
| `SEC-OPS-3` | Least-privilege SMB operation и credential redaction | Manual + Enforced parts | operator guides минимальных прав, host-owned secret config, redacted settings/log context; [remote sync](guides/remote-storage-sync.md), [managed import](guides/dataframe-import.md) |

Редактируемые запросы настроек и границы применения находятся в
[repository controls](../.github/repository-controls/README.md). Их наличие в Git
не доказывает remote enforcement: после применения требуется API read-back.

В составе `SEC-REL-1` active [tag ruleset](https://github.com/xORex-LC/ioc-extractor/rules/19423734)
защищает `v*` и `<artifactId>-v*` всех допущенных библиотек от update/delete.
Шаблоны выбирают защищаемые теги; допустимые версии и соответствие source
проверяются publication tooling. Administrative bypass остаётся разрешённым,
поэтому ruleset не является запретом подмены для самого администратора и не
подтверждает всю цепочку release qualification.

## 5. Dependency security contract

Dependabot и Dependency-Check решают разные задачи и применяются вместе:

- **Dependabot** использует GitHub dependency graph/advisory data, создаёт
  alerts и предлагает security/version update PR;
- **Dependency-Check** анализирует effective Maven graph через NVD/CPE,
  формирует воспроизводимый HTML/JSON report и применяет project suppression
  contract;
- **Maven Enforcer и dependency tree** обнаруживают build hygiene/conflict
  проблемы, но не заменяют vulnerability database;
- ни один инструмент не доказывает runtime applicability автоматически.

### 5.1. Где запускается проверка

| Контур | Trigger | NVD dependency | Роль |
|---|---|---|---|
| Обычный PR/branch CI | push / pull request | нет | быстрый deterministic feedback: tests, boundaries, docs |
| Dependabot | GitHub service | управляется GitHub | непрерывные alerts и update proposals |
| Scheduled security | через день, 08:17 Asia/Irkutsk; `main` + выбранный активный release | да, key + cache | обнаружить новый advisory/CPE drift |
| Release candidate | manual на exact commit | да, обязательна | blocker перед final version/tag |
| Tag release | `v*` | не должен впервые обращаться к NVD | build/publish уже проверенного candidate |

PR CI намеренно не зависит от live NVD: outage, rate limit или повреждённый
cache не должны останавливать обычную разработку. Недоступность NVD во время
release candidate gate является отсутствием обязательного evidence, а не
доказательством безопасности.

Workflow ежедневно проверяет чётность UTC-дня от Unix epoch; scan выполняется
через день без сброса интервала на границе месяца. Manual candidate run не
пропускается по этому календарю. Изменения расписания действуют после попадания
workflow в default branch; GitHub может задержать или пропустить scheduled run,
поэтому расписание не является гарантией запуска строго каждые 48 часов.

Default-branch workflow проверяет `main` и явно выбранную активную release-ветку
последовательно, с отдельными cache keys и report artifacts. При смене активного
релиза обновляется список в [workflow](../.github/workflows/dependency-security.yml).
Manual dispatch проверяет только выбранную `main`/`release-*` ветку. Report
содержит отдельные commit identities проверенного source и workflow; failure
одной цели не отменяет проверку другой. Новая cadence/матрица требует первого
успешного remote run после интеграции в default branch; локальные contracts не
являются такой operational qualification.

### 5.2. Update policy

Dependabot PR не merge'ится автоматически только потому, что создан ботом.
Перед merge применяются те же правила, что для ручного dependency change:

1. определить direct/transitive path и затронутые modules;
2. прочитать vendor release/security notes;
3. отделить security remediation от несвязанных maintenance upgrades;
4. проверить compatibility и изменения transitive graph;
5. выполнить targeted tests и полный `verify` пропорционально риску;
6. для security change повторить Dependency-Check или подтвердить advisory
   disposition другим воспроизводимым evidence.

Major/minor update не считается безопасным только из-за отсутствия CVE. Patch
update не считается безрисковым только из-за размера номера версии.

## 6. Vulnerability lifecycle

Каждый finding проходит один и тот же процесс:

```text
detect
  → identify dependency path and scope
  → verify affected versions and advisory
  → assess applicability and exposure
  → choose disposition
  → remediate or record exception
  → verify tests/tree/scan
  → retain evidence
  → prevent recurrence where practical
```

### 6.1. Triage

Минимальный набор вопросов:

1. Какой exact artifact/version и dependency path найден?
2. Это runtime, build plugin, test/TCK или unused surface?
3. Совпадает ли finding по PURL/package либо только по эвристическому CPE?
4. Подтверждает ли vendor advisory эту версию и компонент?
5. Содержится ли уязвимый class/API/feature в shipped artifact?
6. Использует ли проект уязвимый путь?
7. Доступен ли путь недоверенному input или внешнему actor?
8. Существует ли patched version и каков migration radius?

### 6.2. Disposition

Допустимые результаты:

| Disposition | Когда применяется | Где фиксируется |
|---|---|---|
| `remediated` | dependency/code/config обновлены, повторная проверка зелёная | commit/PR + scan evidence |
| `false_positive` | scanner ошибочно сопоставил artifact/CPE/CVE | узкая suppression с evidence |
| `not_applicable` | компонент затронут, но уязвимый path отсутствует в supported deployment | triage note/issue; suppression только если finding иначе остаётся |
| `accepted_risk` | vulnerability применима, но временно не исправляется | tracked issue с owner/review condition; при необходимости release notes |

`deferred` без owner, причины и trigger не является disposition.

### 6.3. Severity и release policy

- Critical/High runtime findings являются release blockers, пока не получат
  проверенный disposition.
- Candidate scan падает на `CVSS >= 7.0`; threshold обеспечивает enforcement,
  но не заменяет applicability review.
- Medium findings triage'ятся до релиза и либо исправляются, либо получают
  явный disposition и follow-up.
- Low findings рассматриваются в maintenance cadence, если exposure не повышает
  их фактический риск.
- Активно эксплуатируемая или доступная через недоверенный input vulnerability
  имеет приоритет над формальной очередью score categories.

Фиксированных календарных SLA документ пока не обещает. При появлении команды
или внешнего support contract сроки реакции добавляются вместе с owner/escalation
моделью, а не копируются из чужой политики.

## 7. Suppression и accepted-risk contract

Suppression предназначена только для доказанного scanner mismatch или
зафиксированной неприменимости. Она не используется, чтобы сделать build
зелёным при реально применимой уязвимости.

Каждое правило в `dependency-check-suppressions.xml` обязано содержать:

- точный PURL/hash/artifact selector вместо широкой group regex, когда это
  возможно;
- конкретные CVE/vulnerability identifiers;
- disposition и краткое техническое rationale;
- ссылку на vendor advisory или эквивалентное evidence;
- `until` либо ясный review trigger;
- условие досрочного пересмотра при upgrade, изменении CPE mapping или
  supported usage.

`failBuildOnUnusedSuppressionRule=true` делает stale rule ошибкой security
scan. Глобальные подавления по score, vendor family или всему group без
поартефактного обоснования запрещены.

Если риск применим, он регистрируется как issue/known issue с owner и review
condition. Suppression может технически скрыть повторяющийся scanner finding,
но не должна переименовывать `accepted_risk` в `false_positive`.

## 8. Security gates по жизненному циклу

| Этап | Обязательные действия | Блокирующее условие | Evidence |
|---|---|---|---|
| Проектирование и пересмотр границы | определить [уровень влияния](conventions/ru/security-engineering-convention.md#impact), проверить цели, риски, требования, меры и отказы | нет требуемого [решения по проекту](conventions/ru/security-engineering-convention.md#gates) | обоснование SI, применимые пункты, запись ревью и при необходимости ADR |
| Code/PR | тесты, границы, настройки, документация и [приёмка](conventions/ru/security-engineering-convention.md#gates) | провал `verify`, нарушение границы, секрет в изменениях или отсутствие обязательных подтверждений | запуск CI и решение по PR |
| Dependency change | tree, advisory/release notes, compatibility tests | необработанный новый Critical/High или непонятный graph drift | PR + scan/tree summary |
| Scheduled security | Dependabot weekly + aggregate Dependency-Check через день | job failure требует triage, но не ломает обычный PR CI | GitHub alert/run/report |
| Release candidate | fresh exact-commit scan, unused suppression check, full release gate | нет отчёта либо есть untriaged Critical/High | workflow URL + HTML/JSON artifact |
| Publication | tag/version/commit identity, build once, SHA-256 | identity mismatch или изменившиеся bytes | GitHub Release assets |
| Deployment | checksum, host-owned config/secrets, sandbox, health | digest mismatch, invalid config, failed storage health | deployment log/health/digest |
| Incident | contain, preserve evidence, rotate exposed secret, remediate, review recurrence | incident не имеет owner/status | issue/advisory/postmortem |

## 9. Secrets и GitHub Actions

Текущая модель ответственности — один maintainer. Изменения в защищённые
`main` и все `release-*` проходят через PR с обязательным CI, без требования
одобрения вторым человеком. Maintainer проверяет diff и принимает решение о
merge. Публикация требует его отдельного подтверждения: protected environment
`LIBRARY PUBLISHING` для библиотек либо ручное продвижение application draft.
Успешный CI и создание draft сами по себе не являются разрешением публикации.

1. Secret хранится в GitHub Environment/repository secret либо в host-owned
   runtime config, но не в POM, YAML defaults, shell history example или Git.
2. Workflow явно передаёт secret только тому step/input, которому он нужен.
3. `NVD_API_KEY` доступен только explicit Dependency-Check update step через
   Environment `SECURITY CHECKS`; offline scan и другие steps job не получают
   его как environment variable.
4. `GITHUB_TOKEN` получает явные минимальные `permissions`. Расширение прав
   задаётся на минимальном job, а не на весь workflow.
5. Значение secret не выводится для диагностики. При подозрении на раскрытие
   secret отзывается/ротируется, а logs и workflow history проверяются.
6. Privileged triggers (`pull_request_target`, chained `workflow_run`) не
   выполняют недоверенный checkout/code без отдельного threat review.
7. Remote Actions рассматриваются как исполняемые dependencies и закрепляются
   полным commit SHA; version comment сохраняет читаемую release identity, а
   Dependabot обновляет обе части. `SEC-CI-3` автоматически отклоняет tag refs:
   GitHub называет full-length SHA единственным immutable способом закрепить
   Action в [Secure use reference](https://docs.github.com/en/actions/reference/security/secure-use).
8. Если внешняя платформа поддерживает OIDC, short-lived credentials
   предпочтительнее долгоживущего cloud secret. Этот механизм активируется
   только вместе с реальной cloud integration.
9. Неавторитетный внешний reporting service не становится единственным
   носителем blocking gate. Его outage не блокирует PR/release, если
   project-owned локально воспроизводимый check прошёл; иная enforcement policy
   требует отдельной registry decision и documented outage behavior.

## 10. Недоверенные документы, runtime и DAST applicability

Основная текущая attack surface — не web UI, а parsing недоверенных документов,
file/SMB boundaries и long-running daemon:

- regex идёт через RE2/J по умолчанию, а patterns остаются RE2-compatible;
- Tika выполняется в отдельной JVM с контролем допуска и ресурсов.
  Ошибки разбора преобразуются в диагностику в пределах SEC-INP-2.
- daemon ограничен systemd sandbox и cgroup resource controls;
- actuator bind'ится на loopback и не включает shutdown endpoint;
- SMB credentials редактируются, а оператору предписываются минимальные remote
  permissions.

Поэтому generic web DAST сейчас имеет состояние `Not applicable`: публичного
HTTP/authentication surface нет. До появления такого boundary полезнее
negative/fuzz/resource testing для:

- oversized, nested, malformed и decompression-heavy documents;
- parser timeout/cancellation и memory/disk budgets;
- path traversal и hostile remote names;
- corrupted manifests/checksums и interrupted atomic protocols;
- log injection и утечки credential/query data;
- retry storms и resource exhaustion.

DAST пересматривается при появлении внешнего REST API, web UI, authentication,
multi-tenant endpoint или иной удалённо вызываемой business operation. Тогда до
enforcement фиксируются staging target, authentication method, test data,
reset/cleanup contract и допустимый scan impact.

## 11. Evidence, metrics и retention

Security evidence должно позволять восстановить решение без локального cache:

- GitHub alert или workflow run URL;
- exact commit SHA и effective dependency version/path;
- HTML/JSON Dependency-Check report как workflow artifact;
- vendor advisory и applicability rationale;
- targeted/full test results;
- suppression/accepted-risk record;
- release tag, build metadata и SHA-256 для опубликованных bytes.

Heavy generated reports не коммитятся в Git без отдельной причины. Scheduled
workflow хранит reports ограниченное время; release evidence связывается с
candidate run и GitHub Release, чтобы временный worknote не был единственным
источником.

Полезные показатели, когда появится необходимость в trend review:

- число и возраст untriaged Critical/High alerts;
- время от alert до первого disposition;
- число active/expired/unused suppressions;
- backlog Dependabot PR и доля failed security runs;
- повторное появление одного root cause;
- доля release candidates с полным identity/security evidence.

Метрика не должна стимулировать скрытие findings или массовые suppressions.

## 12. Roadmap развития

Roadmap определяет порядок и triggers, но не выдаёт будущий контроль за
реализованный.

### Уровень 0 — удержать текущий baseline

- активировать Dependabot/workflow в default branch;
- выполнить первый manual Dependency Security run;
- проверить report/cache artifacts и автоматическую cadence через день;
- учесть хрупкость: для public repository GitHub автоматически отключает
  scheduled workflows после 60 дней без repository activity
  ([GitHub Docs](https://docs.github.com/en/actions/how-tos/manage-workflow-runs/disable-and-enable-workflows));
  scheduled scan может перестать идти без project-owned сигнала, поэтому candidate
  scan остаётся обязательным release gate;
- продолжать exact-candidate scan перед release;
- поддерживать suppression contract и актуальность этой политики.

### Уровень 1 — защитить изменения dependencies и workflows

- квалифицировать Dependency Review на PR в режиме наблюдения;
- добавить ownership/review для `.github/workflows`, release и suppression
  boundaries;
- поддерживать включённые secret scanning/push protection и обработку alerts
  maintainer'ом по §6/§9; учитывать ограничения поддерживаемых patterns.

### Уровень 2 — release supply chain

- развивать два независимых outcome: проверяемую authenticity
  (signature/provenance + реальный verifier и trust-root у consumer) и composition
  transparency (SBOM/CycloneDX + выбранный consumer/VEX path); наличие одного не
  заменяет второе, а порядок активации определяется реальным consumer contract;
- публиковать SBOM рядом с jar/checksum после выбора формата, consumer и retention;
- добавлять artifact signing только вместе с key/identity lifecycle и проверкой
  подписи при получении/deployment, чтобы подпись не была декоративным asset;
- завершить build-once identity chain из [RELEASE-PROCESS.md](RELEASE-PROCESS.md);
- оценить provenance/attestation по SLSA после появления trusted CI release
  builder и стороны, которая действительно проверяет attestations.

### Уровень 3 — SAST и threat-informed verification

- запустить Java/GitHub Actions SAST в non-blocking режиме;
- получить baseline и разобрать noise до введения blocking policy;
- блокировать только согласованные severity/confidence classes;
- поддерживать [THREAT-MODEL.md](security/ru/THREAT-MODEL.md) baseline и расширять его при
  новом parser, transport, network API, auth boundary или durable/wire format;
- реализовать `SEC-VER-3`: negative/fuzz/property корпус прежде всего вокруг
  document parsing, paths, manifests и resource budgets.

### Уровень 4 — DAST и operational response

- активировать DAST после появления поддерживаемой внешней network attack
  surface;
- определить incident ownership, containment и communication runbook;
- поддерживать [политику сообщения об уязвимостях](../.github/SECURITY.md) и
  закрытый канал GitHub Private Vulnerability Reporting;
- добавить runtime alerting/use cases только вместе с supported log consumer.

## 13. Правила изменения security-контура

Для разработчика или автоматизированного агента действуют правила:

1. Перед dependency, workflow, release, parser, transport, secret или network
   boundary change прочитать этот документ и затронутые capability docs.
2. Не ослаблять gate, threshold, redaction или validation только ради зелёного
   build.
3. Не добавлять suppression до проверки dependency path, artifact content,
   vendor advisory и supported usage.
4. Не смешивать security remediation с несвязанным массовым upgrade без
   согласованного scope.
5. Новый действующий контроль обновляет реестр и связанные docs в том же
   change. Если контроль только спроектирован, его state остаётся `Designed` или
   `Planned`.
6. Конкретный выявленный gap получает issue/`KNOWN-ISSUES` entry; общая идея без
   текущей applicability остаётся roadmap item с activation trigger.
7. Труднообратимое решение или новый compatibility promise оформляется ADR.
8. Security report не считается итогом без human applicability disposition.

Политика пересматривается перед каждым release, после существенного изменения
attack surface или security incident. Если релизов и таких изменений долго нет,
maintainer выполняет периодический review не реже одного раза в квартал.

## 14. Нормативные ориентиры

- [NIST SP 800-218 — Secure Software Development Framework](https://csrc.nist.gov/projects/ssdf)
- [OWASP SAMM model](https://owaspsamm.org/model/)
- [OWASP Dependency-Check Maven configuration](https://jeremylong.github.io/DependencyCheck/dependency-check-maven/configuration.html)
- [OWASP Dependency-Check suppression guidance](https://jeremylong.github.io/DependencyCheck/general/suppression.html)
- [GitHub Actions Secure use reference](https://docs.github.com/en/actions/reference/security/secure-use)
- [SLSA specification](https://slsa.dev/spec/v1.2/)

Эти документы являются ориентирами, а не заявлением о полном соответствии.
Project policy, threat model и фактическое evidence остаются определяющими для
конкретного решения.
