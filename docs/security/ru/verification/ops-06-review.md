# SD-OPS-06 · Граница установленной службы

[English](../../verification/ops-06-review.md) · [SD-OPS-06](../requirements/SD-OPS-06.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-06)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Поставка и эксплуатация хоста

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#ops-06) · [THREAT-REGISTER](../THREAT-REGISTER.md#ops-06) · [RISK-REGISTER](../RISK-REGISTER.md#ops-06)

4–6 · [Варианты решения](../requirements/SD-OPS-06.md#owners) · [Восстановление](../requirements/SD-OPS-06.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

ioc_verify_archive проверяет SHA-256. Установщик фиксирует Temurin 21.0.11+10 по архитектуре либо принимает свой хеш или системную Java. ExecStart закрепляет выпуск. При ProtectSystem=strict разрешена запись в var и dataframe, MemoryMax=1G.

[install.sh](../../../../packaging/install.sh), [install-layout.sh](../../../../packaging/install-layout.sh), [ioc-extractor.service](../../../../packaging/templates/ioc-extractor.service)

Скрипт проверяет службу и каталоги. ParserBundleIT проверяет наличие парсера и контрольный пример. Эксплуатации подтвердить лимиты и идентичность Java.

[packaging-contract-test.sh](../../../../packaging/tests/packaging-contract-test.sh), [ParserBundleIT](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/ParserBundleIT.java)

**FIND-OPS-61** · Medium · Поставка и эксплуатация хоста · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#ops-06) · [Условия возврата](../requirements/SD-OPS-06.md#acceptance)

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **FAIL · RISK-OPS-61**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
