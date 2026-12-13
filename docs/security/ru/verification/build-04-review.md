# SD-BUILD-04 · Идентичность выпуска приложения

[English](../../verification/build-04-review.md) · [SD-BUILD-04](../requirements/SD-BUILD-04.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#build-04)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Владелец выпуска

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#build-04) · [THREAT-REGISTER](../THREAT-REGISTER.md#build-04) · [RISK-REGISTER](../RISK-REGISTER.md#build-04)

4–6 · [Варианты решения](../requirements/SD-BUILD-04.md#owners) · [Восстановление](../requirements/SD-BUILD-04.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

release.yml выбирает теги v* или ручной ввод. Черновик требует build, doc-links и packaging-contracts и получает contents write. Скрипт проверяет контрольную сумму и прежний черновик. Свидетельства BLD3 требуются отдельно.

[release.yml](../../../../.github/workflows/release.yml), [prepare-release-artifacts.sh](../../../../packaging/prepare-release-artifacts.sh), [publish-release-draft.sh](../../../../packaging/publish-release-draft.sh), [RELEASE-PROCESS.md](../../../../docs/RELEASE-PROCESS.md)

Локальные сценарии проверяют повторное получение аннотированного тега и выбор ревизии восстановления. Права и реальные байты проверяет владелец выпуска.

[tools-contract-test.sh](../../../../tools/tests/tools-contract-test.sh), [packaging-contract-test.sh](../../../../packaging/tests/packaging-contract-test.sh)

**FIND-BUILD-41** · Medium · Владелец выпуска · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#build-04) · [Условия возврата](../requirements/SD-BUILD-04.md#acceptance)

**FIND-BUILD-43** · Medium · Владелец выпуска · Локальные имитации выпуска не подтверждают получение уведомления и прекращение доверия у установленных клиентов. [G09](coverage-review.md#g09) · [B-03, C-01](../requirements/SD-BUILD-04.md#acceptance)

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **FAIL · RISK-BUILD-41**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
