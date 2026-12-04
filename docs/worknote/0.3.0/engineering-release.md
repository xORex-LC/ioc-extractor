---
title: "Roadmap инженерного релиза 0.3.0"
version: "0.3.0"
status: "Accepted"
source_of_truth: false
language: "ru"
---

# Roadmap инженерного релиза 0.3.0

## Назначение и границы

0.3.0 — engineering/hardening-релиз существующего IOC Extractor. Этот комплект
содержит только принятый scope, оставшуюся работу и условия закрытия релиза.
Постоянные правила находятся в [RELEASE-PROCESS](../../RELEASE-PROCESS.md),
[CONVENTIONS](../../CONVENTIONS.md), [TESTING](../../TESTING.md) и архитектурных
картах. Roadmap не заменяет эти документы и принятые ADR.

Кроме hardening приняты и реализованы DATA-TTL-01, DATA-IMPORT-01 и
DATA-AGGREGATE-01. Они меняют lifecycle, управляемый импорт и aggregate artifact;
их границы и квалификация сведены в [R030-DATA](goals/R030-DATA-data-capabilities.md).
Сервис feeds-collector, новые внешние IOC integrations, RabbitMQ runtime,
микросервисы, смена языка/build system и спекулятивные abstractions в scope не
входят. Новые возможности требуют отдельного принятого scope change.

## Цели и условия закрытия

Все одиннадцать целей MUST в принятом scope с явными исключениями ниже.
Полное модульное ревью оставшихся scopes исключено из 0.3.0 решением
2026-12-02; обязательные проверки изменений и кандидата сохраняются.
`verified` глобального инструментария не закрывает модульные cells.
Текущие состояния и очередь находятся в
[матрице](status-matrix.md); порядок — в [модели выполнения](execution-model.md).

| ID | Outcome / release contract |
|---|---|
| R030-BASE | [Воспроизводимая исходная точка и comparison boundary](goals/R030-BASE-baseline.md) |
| R030-DATA | [TTL, managed import и aggregate, безопасная активация](goals/R030-DATA-data-capabilities.md) |
| R030-QUAL | [Конечный code-health review](goals/R030-QUAL-code-health.md) |
| R030-RETIRE | [Контролируемое устранение dead code/compatibility](goals/R030-RETIRE-retirement.md) |
| R030-ARCH | [Maven-границы и package organization](goals/R030-ARCH-architecture.md) |
| R030-TEST | [Эффективные тесты и coverage без имитации качества](goals/R030-TEST-test-quality.md) |
| R030-BUILD | [Actionable quality gates и принятые ratchets](goals/R030-BUILD-build-quality.md) |
| R030-LIB | [Проверенный shared layer и реальная публикация](goals/R030-LIB-shared-libraries.md) |
| R030-SEC | [Repository, CI и publication security](goals/R030-SEC-security.md) |
| R030-DOC | [Актуальная English-first документация и переводы](goals/R030-DOC-documentation.md) |
| R030-REL | [Воспроизводимый и квалифицированный выпуск](goals/R030-REL-release-readiness.md) |

## Поддерживаемое поведение

Необъяснённое изменение CLI/exit codes, конфигурации/precedence, SQL migrations,
канонической и внешней identity, dedup, CSV/manifest, diagnostics/ECS, daemon,
health, maintenance, sync и packaging считается регрессией. Intentional bug fix,
retirement либо DATA scope change требует явного объяснения и regression /
contract / golden / integration / smoke evidence.

Отсутствие usages, нулевое покрытие, совпадение токенов или высокая complexity
сами по себе не разрешают удаление/абстракцию. Поддерживаемые альтернативные
engines, внешние adapters, migration history и compatibility сохраняются до
контролируемого retirement. Новый найденный долг получает owner/disposition;
он не становится автоматически новой задачей релиза.

## Release gate

Перед кандидатом выполняются standing gates из RELEASE-PROCESS и TESTING:
clean reactor verification, coverage floors/ratchets, SpotBugs no-new-findings,
CPD/PMD ratchets, dependency/security policy и library consumer qualification.
Существующие aggregate 75/80 и domain/application 85/90 floors не ослабляются.
Принятые PIT/stability/dependency-analysis pilots не превращаются в обязательный
полный запуск на каждый PR: нужны их dispositions и сохранённая evidence.

Дополнительно закрываются:

- все применимые goal/module cells либо явно принятое исключение;
- compatibility и controlled retirement, representative performance/resource
  comparison с исходной точкой, объяснение регрессий/недоступных проверок;
- packaging, upgrade, coordinated rollback и целевые deployment qualification;
- документация, остаточная очередь, curate release notes и identities артефактов;
- current security disposition, включая SRC-3; старый scan не заменяет новый.

Пропущенная внешняя проверка получает named skip/defer и ограничивает support
claim. Общий release остаётся открытым до выполнения всех обязательств;
зелёная сборка или шесть опубликованных библиотек его не закрывают.

## Принятые изменения scope

| Изменение | Принятые последствия |
|---|---|
| DATA-TTL-01, 2026-08-15 | MUST R030-DATA; явная активация существующей БД, lifecycle/identity/projection, upgrade/rollback и capacity evidence; ADR 0020–0023 |
| DATA-IMPORT-01 | Managed import, delivery/receipt authority, SMB ownership и qualification; ADR 0024–0025 |
| DATA-AGGREGATE-01 | Многотипный aggregate artifact и порядок наблюдений; ADR 0030; не автоматический backfill |
| DATA-IMPORT-H5-DEFER, 2026-09-01 | ADR 0025 H5 не пройден: target-specific two-identity qualification перенесена в OPS-8; default import disabled и ограниченный support claim сохраняются |
| Библиотечные решения | Шесть RC опубликованы; независимые версии приняты ADR 0048, Maven/CI transition ещё TOOL-9; ETL остаётся внутренним |
| DOC-SEC-OUT-OF-SCOPE, 2026-11-16 | По явному решению пользователя полный аудит, переработка и перевод SECURITY-ENGINEERING/THREAT-MODEL исключены из baseline 0.3.0; SDLC и модель угроз — отдельная работа одной из следующих версий. Две inventory строки сохраняются как N/A и не блокируют DOC/release closure; применимые security gates и отдельные findings не закрываются этим исключением |
| OPS-10/12/15-DEFER, 2026-11-17 | Владелец перенёс исправления в следующие релизы. OPS-10 и OPS-12 остаются открытыми с эксплуатационными ограничениями и критериями приёмки. OPS-15 позже исправлен в рамках OUT-3 для версионируемых миграций |
| ARCH/QUAL-REFACTOR-DEFER, 2026-11-18 | Пользователь отложил весь предложенный архитектурный/технический рефакторинг: QUAL-BOOT-1 из fix-now в deferred, bootstrap assembly/package moves, catalog/shutdown/logging/CSV consolidation, constructor и durable-workflow decomposition. Постоянные записи ARCH-6/CODE-6 в KNOWN-ISSUES сохраняют причины/риски/owners/return criteria. Реализация не блокирует 0.3.0; module review/dispositions, уже выполненные изменения, security и final candidate gates не исключаются |
| MODULE-REVIEW-DEFER, 2026-12-02 | Пользователь перенёс оставшееся полное модульное ревью QUAL/RETIRE/ARCH/TEST в один из патчевых релизов без назначения номера. Инвентарь расширен до 29 функциональных JAR: шесть ранее зачтённых scopes и 23 deferred, включая три parser-модуля; их полный DOC-аудит тоже deferred. Постоянная запись [QUAL-REVIEW-1](../../KNOWN-ISSUES.md#qual-review-1) сохраняет риск, owners и условия возврата. Это исключение из 0.3.0, не успешный аудит; регрессии реальных изменений, enforced checks, security/известные блокеры и final source/binary/target gates не отменяются |
| ING-15-LOAD-CI-DEFER, 2026-12-03 | Владелец перенёс сравнение профилей SQLite и определение минимальной, рекомендуемой и предельной нагрузки за 0.3.0 в отдельную работу по нагрузочному CI по TOOL-3. ING-15 сохраняет статус отложенного исследования и измеренный конечный профиль SRC-2. ING-16, OUT-4 и финальные проверки выбранного кандидата сохраняют отдельные критерии |
| ING-16-FINAL-ARCHIVE, 2026-12-04 | Владелец назначил стендовую проверку Trusted Time на точном архиве IOC после merge в `main`, перед публикацией приложения. Trusted Time 0.3.0 опубликован, предварительная проверка проводилась на SNAPSHOT. Зафиксировать SHA-256 финального архива, целевой профиль времени, результат нагрузки и восстановления. Причина исторического расхождения UTC и сохранённой отметки остаётся открытой по [ING-16](../../KNOWN-ISSUES.md#ing-16) |
| OUT-4-FINAL-ARCHIVE, 2026-12-04 | Владелец перенёс ресурсную приёмку выбранных маршрутов обработки в тот же предрелизный стендовый запуск на точном архиве IOC после merge в `main`. Применить критерии [OUT-4](../../KNOWN-ISSUES.md#out-4) и сохранить результаты вместе с идентичностью архива и профилем нагрузки. Текущая очередь продолжается с TOOL-11 |

Изменение MUST-goal, compatibility/retirement, architecture, coverage, CI либо
DoD оформляется review с причиной, affected goals, влиянием на evidence и новым
disposition. MUST нельзя молча перенести в backlog.

## Остаток после принятых переносов — 2026-12-02

BASE, DATA в принятом scope, BUILD, общие TEST controls, шесть RC publications
и DOC baseline завершены. Зачтены также QUAL/RETIRE/ARCH/TEST шести библиотек;
RETIRE-APP-11 удалён. Повторное внедрение инструментов, перевод документации,
повторная публикация исходных RC и реализация ARCH-6/CODE-6 не являются
оставшейся обязательной работой этого релиза.

| Остаток | Что ещё не подтверждено / результат закрытия |
|---|---|
| Module review/dispositions | Исключены из 0.3.0 по QUAL-REVIEW-1: полное ревью 23 scopes перенесено в патчевый релиз. Сохранены шесть прежних зачётов и partial evidence выполненных исправлений; при возврате сверить актуальный inventory и остаток |
| SEC | Завершить repository/workflow/publication control review, current dependency/advisory applicability SRC-3 и SEC-LOG-1. Исключение двух security docs не исключает эти obligations; текущие external settings и fresh scan не подтверждаются старым run или текстом policy |
| Known operational/resource risks | ING-11/13, OUT-3, SRC-2, OPS-11/13/14/15 исправлены в согласованном объёме. ING-18 и EXP-7 также закрыты. Сохраняются ограничения для старых запусков ING-11, измеренный профиль SRC-2 и отдельная приёмка ING-15/16 и OUT-4. Исправление OPS-10/12 отложено |
| Library/tooling evidence | Согласован выпуск только приложения. TOOL-8 закрыт восстановлением `46845953175`, TOOL-6 квалифицирован в CI `46920546939`. TOOL-7 остаётся открытым до повторного сбоя, остаточный риск принят владельцем для 0.3.0. TOOL-9 нужен перед первым независимым выпуском библиотеки. [Решение по релизу](../../../.github/release-evidence/ru/0.3.0.md#library-tooling-disposition-2026-12-03) |
| Measurements/targets | ING-15 отложен в нагрузочный CI по TOOL-3. Сохраняются отдельные критерии ING-16 и OUT-4, проверки выбранного кандидата в принятом объёме, пороги нагрузки lifecycle и ограничение подтверждения исходников по TOOL-11 |
| R030-REL | Выбрать clean source/version/toolchain/targets; fresh source gates, один bundle/digest, compatibility, install/upgrade/coordinated rollback, curated notes, residual risks и final go/no-go. Publication — отдельная авторизация |

Сверка scope выполняется от чистого merge-коммита
`1093ffe24ab5eadb0c42572ce6365197af7f3715` на `release-0.3.0-preparation`.
SRC-2 имеет собственные engineering source/archive/target evidence; финальная
продуктовая версия, архив для публикации и go/no-go остаются отдельными.
Эта правка documentation/scope не обновляет результаты Maven/PMD/security
проверок нового рабочего дерева. Подробная очередь — в [матрице](status-matrix.md).

## Сохранённая evidence

[Постоянная запись квалификации 0.3.0](../../../.github/release-evidence/ru/0.3.0.md)
сохраняет исходные identities, сравнения, принятые ограничения, failed attempts
и ссылки на immutable Git snapshot. [Запись 0.2.0](../../../.github/release-evidence/ru/0.2.0.md)
сохраняет опубликованные bytes и recovery, ранее существовавшие только локально.
[Компонентные release records](../../../.github/release-notes/README.md) остаются
источником фактов публикации. Ни одна историческая запись не означает fresh pass
для текущего HEAD.
