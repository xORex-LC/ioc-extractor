# SD-LIB-02 · Контракты диагностики и логирования

[English](../../verification/lib-02-review.md) · [SD-LIB-02](../requirements/SD-LIB-02.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-02)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-14 · 398bdba1 · Владельцы библиотек диагностики и логирования

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#lib-02) · [THREAT-REGISTER](../THREAT-REGISTER.md#lib-02) · [RISK-REGISTER](../RISK-REGISTER.md#lib-02)

4–6 · [Варианты решения](../requirements/SD-LIB-02.md#owners) · [Восстановление](../requirements/SD-LIB-02.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Бюджет ELEMENT и RUN допускает дополнительно до двух примеров (error и fatal). OPERATION не ограничен. fullMask возвращает константу. urlComponents может сохранить путь и фрагмент. MdcScope восстанавливает затронутые ключи при закрытии. Наблюдатели приложения также получают контекст потока.

[BoundedDiagnosticCollector](../../../../platform/platform-diagnostics-api/src/main/java/com/iocextractor/platform/diagnostics/result/BoundedDiagnosticCollector.java), [LogRedaction](../../../../platform/platform-logging-slf4j/src/main/java/com/iocextractor/platform/logging/redaction/LogRedaction.java), [MdcScope](../../../../platform/platform-logging-slf4j/src/main/java/com/iocextractor/platform/logging/MdcScope.java), [LoggingPipelineObserver](../../../../platform/platform-observability/src/main/java/com/iocextractor/observability/logging/LoggingPipelineObserver.java)

BoundedNotificationTest проверяет бюджет один и сбой получателя. MdcScopeTest проверяет вложенность и исключения. Для O5 нужны реальные обработчики вывода.

[BoundedNotificationTest](../../../../platform/platform-diagnostics-api/src/test/java/com/iocextractor/platform/diagnostics/result/BoundedNotificationTest.java), [LogRedactionTest](../../../../platform/platform-logging-slf4j/src/test/java/com/iocextractor/platform/logging/LogRedactionTest.java), [MdcScopeTest](../../../../platform/platform-logging-slf4j/src/test/java/com/iocextractor/platform/logging/MdcScopeTest.java)

**FIND-LIB-21** · Medium · Владельцы библиотек диагностики и логирования · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#lib-02) · [Условия возврата](../requirements/SD-LIB-02.md#acceptance)

<a id="counts"></a>
### B-01 · Решение при лимите в одну деталь

14.12.2026 · `398bdba1` · Внешний клиент, локальные JAR 0.3.0. Для всех 1 296 последовательностей из четырёх уровней важности два пакета стадий с чередованием ELEMENT и RUN совпали с полным потоком по счётчикам каждого уровня. Обе встроенные политики сохранили решение об остановке или продолжении на выборке как без маркера подавления, так и с ним. Выбранная причина может отличаться.

При 64 предупреждениях по элементам, 64 предупреждениях OPERATION и поздних ERROR и FATAL [BoundedDiagnosticCollector](../../../../platform/platform-diagnostics-api/src/main/java/com/iocextractor/platform/diagnostics/result/BoundedDiagnosticCollector.java#L58) сохранил 67 деталей. [BoundedNotification](../../../../platform/platform-diagnostics-api/src/main/java/com/iocextractor/platform/diagnostics/result/BoundedNotification.java#L93) сохранил 65 и учёл 65 подавленных из 130. Оба отклонили синтетический маркер на входе. Замены дали две дополнительные попытки передачи. Клиенту нужен отдельный лимит OPERATION.

Исключение обычного обработчика прервало объединение после первого учтённого сообщения. Такую сводку считать неполной. С устойчивым приёмником все 67 попыток передачи и вызовов обработчика отказа завершились исключениями, полная сводка и решения об остановке сохранились. Сверить [PipelineRunner](../../../../platform/platform-etl/src/main/java/com/iocextractor/platform/etl/PipelineRunner.java#L271) и [AppConfig](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/AppConfig.java#L383). Доставку записей аудита по-прежнему необходимо подтверждать отдельно.

<a id="context"></a>
### B-02 · Повторное использование потока с Logback

Отдельный клиент использовал классы и библиотеки из локального JAR приложения с конфигурацией ECS демона, SLF4J 2.0.18 и Logback 1.5.38. На уровнях TRACE, DEBUG, INFO, WARN и ERROR явно замаскированное поле события заменило одноимённое синтетическое значение MDC. [LogEvent](../../../../platform/platform-logging-slf4j/src/main/java/com/iocextractor/platform/logging/LogEvent.java#L132) восстановил исходное значение после записи. При исключении [MdcScope](../../../../platform/platform-logging-slf4j/src/main/java/com/iocextractor/platform/logging/MdcScope.java#L97) восстановил внешний контекст. Следующая задача в том же потоке не унаследовала ни одного из двух проверяемых ключей. В пяти записях ECS ключи JSON уникальны, меток нет.

В отдельной контрольной пробе [LogRedaction](../../../../platform/platform-logging-slf4j/src/main/java/com/iocextractor/platform/logging/redaction/LogRedaction.java#L37) скрыл данные пользователя и параметры запроса URL. Метки пути и фрагмента остались в ECS. Метка приложенного исключения попала в ECS и консоль. Это документированное поведение при значениях, заданных клиентом. Исключать чувствительные поля либо маскировать их полностью и формировать безопасные исключения до передачи.

**FIND-LIB-21 · C-01 открыт.** Проверить опубликованные библиотеки с реальными провайдерами потребителя, ограничениями объёма и обработкой отказов доставки. За прямой вывод CLI отвечает [O5](ops-05-review.md#outputs). Авторство и потерю аудита рассматривает [G08](ops-05-review.md#g08).

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
