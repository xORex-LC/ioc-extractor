# SD-OPS-02 · Применение конфигурации

[English](../../verification/ops-02-review.md) · [SD-OPS-02](../requirements/SD-OPS-02.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-02)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Сопровождающий установки и эксплуатация

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#ops-02) · [THREAT-REGISTER](../THREAT-REGISTER.md#ops-02) · [RISK-REGISTER](../RISK-REGISTER.md#ops-02)

4–6 · [Варианты решения](../requirements/SD-OPS-02.md#owners) · [Восстановление](../requirements/SD-OPS-02.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

stage_candidate назначает root и режим 0640. systemd-run загружает окружение службы. Только apply берёт неблокирующий flock, проверяет отдельный файл, сохраняет копию, переименовывает и перезапускает.

[ioc-config](../../../../packaging/templates/ioc-config), [IocSemanticConfigurationCheck](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocSemanticConfigurationCheck.java)

Сценарий проверяет наличие этапов подготовки, оценки состояния и отката в скрипте. Тесты JVM проверяют привязку. Эксплуатации проверить перезапуск и прерывание.

[packaging-contract-test.sh](../../../../packaging/tests/packaging-contract-test.sh), [IocConfigurationContextIT](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/IocConfigurationContextIT.java)

**FIND-OPS-21** · Medium · Сопровождающий установки и эксплуатация · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#ops-02) · [Условия возврата](../requirements/SD-OPS-02.md#acceptance)

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
