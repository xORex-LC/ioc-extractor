# SD-BUILD-02 · Полномочия CI и передача отчётов

[English](../../verification/build-02-review.md) · [SD-BUILD-02](../requirements/SD-BUILD-02.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#build-02)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Владельцы репозитория и CI

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#build-02) · [THREAT-REGISTER](../THREAT-REGISTER.md#build-02) · [RISK-REGISTER](../RISK-REGISTER.md#build-02)

4–6 · [Варианты решения](../requirements/SD-BUILD-02.md#owners) · [Восстановление](../requirements/SD-BUILD-02.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

ci.yml по умолчанию разрешает чтение contents. У отдельного coverage-reporting есть id-token write для Codecov. Локальная проверка и общая проверка потребителей дают разные свидетельства. Файлы репозитория описывают ожидаемые правила.

[ci.yml](../../../../.github/workflows/ci.yml), [test-pilots.yml](../../../../.github/workflows/test-pilots.yml), [codecov.sh](../../../../tools/ci/codecov.sh), [branch-ruleset.json](../../../../.github/repository-controls/branch-ruleset.json), [tag-ruleset.json](../../../../.github/repository-controls/tag-ruleset.json)

Сценарии проверяют команды покрытия и информационные настройки. Владельцу CI сверить фактические права PR, правила и идентичность запусков.

[tools-contract-test.sh](../../../../tools/tests/tools-contract-test.sh)

**FIND-BUILD-21** · Medium · Владельцы репозитория и CI · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#build-02) · [Условия возврата](../requirements/SD-BUILD-02.md#acceptance)

<a id="g09"></a>
### G09 · Какие проверки обязательны?

14.12.2026 · `440b1d51` · SI-2 · В ci.yml только задание отправки отчёта запрашивает право записи OIDC. Остальные задания объявляют доступ к содержимому на чтение. В 16 локальных сочетаниях успеха, ошибки, отмены и пропуска команда итоговой проверки потребителей прошла только при двух успехах. Она использует два результата одного запуска. Выбор коммита и проверка происхождения отчёта остаются за пределами команды.

При чтении настроек GitHub для main и ветки выпуска подтверждены строгие проверки `build`, `packaging-contracts` и `doc-links` от GitHub Actions. Классическая защита `release-0.3.0` дополнительно требовала `pmd-source-policy` и `library-consumer`. Переносить эти два требования на все защищённые ветки нельзя. Набор правил тегов охватывал приложение и семь библиотек и содержал запись о праве обхода.

Запросы по push и pull request не вернули запусков для этого SHA. Владельцам репозитория проверить реальные полномочия заданий и обхода правил, точный процесс и коммит, пропуск и устаревание результатов на защищённом изменении. Отдельно оценить [полномочия выпуска](build-04-review.md#g09).

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **FAIL · RISK-BUILD-21**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
