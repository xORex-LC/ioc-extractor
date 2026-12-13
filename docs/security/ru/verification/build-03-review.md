# SD-BUILD-03 · Оценка зависимостей

[English](../../verification/build-03-review.md) · [SD-BUILD-03](../requirements/SD-BUILD-03.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#build-03)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Сопровождающие CI и безопасности

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#build-03) · [THREAT-REGISTER](../THREAT-REGISTER.md#build-03) · [RISK-REGISTER](../RISK-REGISTER.md#build-03)

4–6 · [Варианты решения](../requirements/SD-BUILD-03.md#owners) · [Восстановление](../requirements/SD-BUILD-03.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Ручной выбор ограничен ветками main и release-*. Обновление использует SECURITY CHECKS. Автономная проверка отключает autoUpdate, Assembly и OSS Index, запрашивает HTML/JSON с порогом CVSS 7.0. JDK относится к O6. Maven может обращаться к репозиториям сборки.

[dependabot.yml](../../../../.github/dependabot.yml), [dependency-security.yml](../../../../.github/workflows/dependency-security.yml), [dependency-security.sh](../../../../tools/ci/dependency-security.sh), [consumer-security.py](../../../../tools/ci/consumer-security.py), [pom.xml](../../../../pom.xml)

Проверены условия отсутствия базы и ключа. Владельцу CI отдельно подтвердить актуальность данных, охват и исключения.

[tools-contract-test.sh](../../../../tools/tests/tools-contract-test.sh)

**FIND-BUILD-31** · Medium · Сопровождающие CI и безопасности · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#build-03) · [Условия возврата](../requirements/SD-BUILD-03.md#acceptance)

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
