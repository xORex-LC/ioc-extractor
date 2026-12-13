# SD-STATE-04 · Срок действия и допуск по времени

[English](../../verification/state-04-review.md) · [SD-STATE-04](../requirements/SD-STATE-04.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-04)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Жизненный цикл и эксплуатация

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#state-04) · [THREAT-REGISTER](../THREAT-REGISTER.md#state-04) · [RISK-REGISTER](../RISK-REGISTER.md#state-04)

4–6 · [Варианты решения](../requirements/SD-STATE-04.md#owners) · [Восстановление](../requirements/SD-STATE-04.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Встроенный TTL отключён. В шаблоне 12 ч и отказ при старых записях. JdbcLifecycleClock проверяет откат с пределами 2 с смещения и 30 с удержания времени. Trusted Time по умолчанию отключён, при работе хранит контрольную точку. TrustedTimeRuntime обновляет сведения из настроенного файла ежесекундно. HostTimeEvidenceFile проверяет тип файла и права записи, L4 сверяет временную основу и возраст. Отдельно защитить каталог издателя.

[JdbcLifecycleClock](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleClock.java), [JdbcLifecycleActivationStore](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleActivationStore.java), [JdbcTrustedTimeCheckpoint](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcTrustedTimeCheckpoint.java), [LifecycleTimeWindow](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/LifecycleTimeWindow.java), [trusted-time-chrony.py](../../../../packaging/trusted-time-chrony.py), [canonical-record-lifecycle.md](../../../../docs/dev/canonical-record-lifecycle.md), [HostTimeEvidenceFile](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/HostTimeEvidenceFile.java), [TrustedTimeRuntime](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/TrustedTimeRuntime.java)

Проверены пределы отката, сохранение длительности удержания и достижение нижнего порога свежим свидетельством. Источник часов проверяет эксплуатация.

[JdbcLifecycleRuntimeIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcLifecycleRuntimeIT.java), [DocumentPromotionRecoveryIT](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DocumentPromotionRecoveryIT.java), [HostTimeEvidenceFileTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/HostTimeEvidenceFileTest.java)

**FIND-STATE-41** · Medium · Жизненный цикл и эксплуатация · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#state-04) · [Условия возврата](../requirements/SD-STATE-04.md#acceptance)

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
