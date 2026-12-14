# SD-OPS-04 · Сигналы работоспособности

[English](../../verification/ops-04-review.md) · [SD-OPS-04](../requirements/SD-OPS-04.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-04)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Bootstrap и эксплуатация

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#ops-04) · [THREAT-REGISTER](../THREAT-REGISTER.md#ops-04) · [RISK-REGISTER](../RISK-REGISTER.md#ops-04)

4–6 · [Варианты решения](../requirements/SD-OPS-04.md#owners) · [Восстановление](../requirements/SD-OPS-04.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Шаблон открывает health и info на 127.0.0.1 порту 8081 с постоянной детализацией. DEGRADED даёт HTTP 200. HealthCommand.call использует Java HttpClient с 5 с по умолчанию. O2 задаёт 10 с.

[HealthCommand](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/HealthCommand.java), [SyncHealthIndicator](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/SyncHealthIndicator.java), [application.yml](../../../../packaging/templates/application.yml), [ioc-config](../../../../packaging/templates/ioc-config), [DataframeImportHealthIndicator](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportHealthIndicator.java), [JdbcImportStatusReader](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java)

HealthCommandTest проверяет UP, DOWN, вывод компонентов и ответы без статуса. Эксплуатации проверить реальные слушающие адреса. Открытая OPS-10 затрагивает статус CLI и здоровье импорта. Чтение NULL next_attempt_at_ms как Long может завершиться ошибкой. Проверить на SQLite пустую очередь, NULL и заданный срок. Сбой чтения не доказывает исход записи.

[HealthCommandTest](../../../../adapters/adapter-cli-picocli/src/test/java/com/iocextractor/adapter/in/cli/HealthCommandTest.java), [SyncHealthIndicatorTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/SyncHealthIndicatorTest.java), [DataframeImportHealthIndicatorTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DataframeImportHealthIndicatorTest.java)

**FIND-OPS-41** · Medium · Bootstrap и эксплуатация · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#ops-04) · [Условия возврата](../requirements/SD-OPS-04.md#acceptance)

14.12.2026 · [C4 B-03](csv-04-review.md#status) воспроизвёл OPS-10 в ответе локального HTTP-компонента и CLI на одном журнале. Общий ответ, адрес установленной службы и контроль доступа требуют отдельной проверки.

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
