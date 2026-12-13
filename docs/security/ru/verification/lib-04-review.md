# SD-LIB-04 · API свидетельств времени и восстановления

[English](../../verification/lib-04-review.md) · [SD-LIB-04](../requirements/SD-LIB-04.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-04)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Сопровождающие Trusted Time и клиент

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#lib-04) · [THREAT-REGISTER](../THREAT-REGISTER.md#lib-04) · [RISK-REGISTER](../RISK-REGISTER.md#lib-04)

4–6 · [Варианты решения](../requirements/SD-LIB-04.md#owners) · [Восстановление](../requirements/SD-LIB-04.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

confirm проверяет возраст и неопределённость по политике клиента. clock разрешает ограниченное продолжение без обновления. Существенная коррекция может отозвать доверие. У rebase есть вариант со сверкой доказательства. IOC отвечает за допуск TTL и SQLite отдельно от FileCheckpointStore.

[TrustedTime](../../../../platform/platform-trusted-time/src/main/java/com/iocextractor/platform/time/TrustedTime.java), [TimePolicy](../../../../platform/platform-trusted-time/src/main/java/com/iocextractor/platform/time/TimePolicy.java), [FileCheckpointStore](../../../../platform/platform-trusted-time/src/main/java/com/iocextractor/platform/time/FileCheckpointStore.java), [TrustedTimeRuntime](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/TrustedTimeRuntime.java)

Проверены коррекции, повреждение состояния и перезапуск JVM. Достоверность источника и восстановление SQLite остаются в P4.

[TrustedTimeTest](../../../../platform/platform-trusted-time/src/test/java/com/iocextractor/platform/time/TrustedTimeTest.java), [LinuxCheckpointIT](../../../../platform/platform-trusted-time/src/test/java/com/iocextractor/platform/time/LinuxCheckpointIT.java)

**FIND-LIB-41** · Medium · Сопровождающие Trusted Time и клиент · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#lib-04) · [Условия возврата](../requirements/SD-LIB-04.md#acceptance)

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **FAIL · RISK-LIB-41**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
