# SD-OPS-05 · Раскрытие данных в диагностике

[English](../../verification/ops-05-review.md) · [SD-OPS-05](../requirements/SD-OPS-05.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-05)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Наблюдаемость, источники событий и эксплуатация

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#ops-05) · [THREAT-REGISTER](../THREAT-REGISTER.md#ops-05) · [RISK-REGISTER](../RISK-REGISTER.md#ops-05)

4–6 · [Варианты решения](../requirements/SD-OPS-05.md#owners) · [Восстановление](../requirements/SD-OPS-05.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

SEC-LOG-1 заменяет зарегистрированные indicator, value и item отпечатками начиная с INFO. LoggingDiagnosticSink передаёт причины. Logback ротирует ежедневно и по 10MB при maxHistory 14 и totalSizeCap 512MB.

[LoggingDiagnosticSink](../../../../platform/platform-diagnostics-logging/src/main/java/com/iocextractor/observability/diagnostics/LoggingDiagnosticSink.java), [RedactingDiagnosticContextFormatter](../../../../platform/platform-diagnostics-logging/src/main/java/com/iocextractor/observability/diagnostics/RedactingDiagnosticContextFormatter.java), [LoggingPipelineDecisionTracer](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/LoggingPipelineDecisionTracer.java), [logback-spring.xml](../../../../bootstrap/ioc-app/src/main/resources/logback-spring.xml)

Тесты покрывают вложенные значения, URL и оба условия трассировки. Владельцам проверить итоговые логи, цепочки исключений и отчёты.

[RedactingDiagnosticContextFormatterTest](../../../../platform/platform-diagnostics-logging/src/test/java/com/iocextractor/observability/diagnostics/RedactingDiagnosticContextFormatterTest.java), [LoggingPipelineDecisionTracerTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/LoggingPipelineDecisionTracerTest.java), [LoggingDiagnosticSinkTest](../../../../platform/platform-diagnostics-logging/src/test/java/com/iocextractor/observability/diagnostics/LoggingDiagnosticSinkTest.java)

**FIND-OPS-51** · Medium · Наблюдаемость, источники событий и эксплуатация · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#ops-05) · [Условия возврата](../requirements/SD-OPS-05.md#acceptance)

**FIND-OPS-53** · Medium · Наблюдаемость, источники событий и эксплуатация · Тесты маскирования и журналирования не подтверждают сквозную доступность аудита и личность инициатора. [G08](coverage-review.md#g08) · [B-03, C-01](../requirements/SD-OPS-05.md#acceptance)

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
