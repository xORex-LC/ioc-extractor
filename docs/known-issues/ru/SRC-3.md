---
id: SRC-3
---
# Совпадения с advisories требуют security disposition

[English](../SRC-3.md) · [Реестр](../../ru/KNOWN-ISSUES.md#src-3)

## Проблема

**Open · владелец: зависимости/security review и затронутые адаптеры.** JAR из
проверки 7 ноября содержал Jackson core/databind 2.21.5 и 3.1.5, Junrar 7.6.0, Guava 33.3.1-jre
и jsoup 1.23.1. Обновлённый OSV screen 2026-11-07 по его 171 внешней координате
вернул 11 advisory ID для этих семи координат. Это проверка затронутых версий,
не доказательство достижимости каждого уязвимого API в IOC.
Примеры: [Guava](https://github.com/advisories/GHSA-xxph-c9ww-hj94),
[jsoup](https://github.com/advisories/GHSA-65r4-943x-97jj),
[Jackson](https://github.com/advisories/GHSA-cxp5-3px4-pw24).

[Датированная матрица затронутых версий](../../../.github/release-evidence/ru/0.3.0.md#src-3-датированная-проверка-затронутых-версий)
сохраняет все одиннадцать advisory ID, семь координат зависимостей и идентичность
проверенного JAR.

В исходниках релиза для этих находок выбраны Jackson 2.21.7 и 3.1.7, Junrar
7.6.1, Guava 33.7.2-jre и jsoup 1.23.2. В [ноябрьском отчёте Dependency-Check
по main](https://github.com/xORex-LC/ioc-extractor/actions/runs/43816366946) также
есть находки по SQLite. В исходниках релиза выбран sqlite-jdbc 3.54.1.0 с движком
SQLite 3.54.1, который включает исправления для десяти CVE из отчёта.
CVE-2026-119586 относится к отдельной утилите восстановления `sqlite3`.
Приложение использует встроенную библиотеку JDBC и не вызывает `.recover`.
[Таблица CVE SQLite](https://www.sqlite.org/cves.html)

Релиз `0.3.0` прошёл свежую проверку на коммите `b98072e2`. Для всех шести
совпадений уровня Medium проверена применимость к зависимостям в архиве.
Повторить разбор при изменении зависимостей, маршрутов или данных бюллетеней.
[Проверка релиза](../../../.github/release-evidence/ru/0.3.0.md#published-release-2026-12-05)

## Условия завершения

Закрытие: рассмотрение достижимости/disposition каждого совпадения владельцем
либо совместимые обновления, regression/consumer checks и свежий релизный security
gate. Health развёртывания не является security-результатом; бессрочный suppression
не заменяет disposition. См. [политику безопасности](../../SECURITY-ENGINEERING.md)
и [зависимости развёртывания](../../guides/ru/deployment.md).
