# SD-LIB-02 · Контракты диагностики и логирования

[English](../../verification/lib-02-review.md) · [SD-LIB-02](../requirements/SD-LIB-02.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-02)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Владельцы библиотек диагностики и логирования

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#lib-02) · [THREAT-REGISTER](../THREAT-REGISTER.md#lib-02) · [RISK-REGISTER](../RISK-REGISTER.md#lib-02)

4–6 · [Варианты решения](../requirements/SD-LIB-02.md#owners) · [Восстановление](../requirements/SD-LIB-02.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Бюджет ELEMENT и RUN допускает дополнительно до двух примеров (error и fatal). OPERATION не ограничен. fullMask возвращает константу. urlComponents может сохранить путь и фрагмент. MdcScope восстанавливает затронутые ключи при закрытии. Наблюдатели приложения также получают контекст потока.

[BoundedDiagnosticCollector](../../../../platform/platform-diagnostics-api/src/main/java/com/iocextractor/platform/diagnostics/result/BoundedDiagnosticCollector.java), [LogRedaction](../../../../platform/platform-logging-slf4j/src/main/java/com/iocextractor/platform/logging/redaction/LogRedaction.java), [MdcScope](../../../../platform/platform-logging-slf4j/src/main/java/com/iocextractor/platform/logging/MdcScope.java), [LoggingPipelineObserver](../../../../platform/platform-observability/src/main/java/com/iocextractor/observability/logging/LoggingPipelineObserver.java)

BoundedNotificationTest проверяет бюджет один и сбой получателя. MdcScopeTest проверяет вложенность и исключения. Для O5 нужны реальные обработчики вывода.

[BoundedNotificationTest](../../../../platform/platform-diagnostics-api/src/test/java/com/iocextractor/platform/diagnostics/result/BoundedNotificationTest.java), [LogRedactionTest](../../../../platform/platform-logging-slf4j/src/test/java/com/iocextractor/platform/logging/LogRedactionTest.java), [MdcScopeTest](../../../../platform/platform-logging-slf4j/src/test/java/com/iocextractor/platform/logging/MdcScopeTest.java)

**FIND-LIB-21** · Medium · Владельцы библиотек диагностики и логирования · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#lib-02) · [Условия возврата](../requirements/SD-LIB-02.md#acceptance)

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
