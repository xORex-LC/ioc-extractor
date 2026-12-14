# SD-OPS-04 · Сигналы работоспособности

[English](../../verification/ops-04-review.md) · [SD-OPS-04](../requirements/SD-OPS-04.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-04)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-14 · 440b1d51 · Bootstrap и эксплуатация

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#ops-04) · [THREAT-REGISTER](../THREAT-REGISTER.md#ops-04) · [RISK-REGISTER](../RISK-REGISTER.md#ops-04)

4–6 · [Варианты решения](../requirements/SD-OPS-04.md#owners) · [Восстановление](../requirements/SD-OPS-04.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Шаблон открывает health и info на 127.0.0.1 порту 8081 с постоянной детализацией. DEGRADED даёт HTTP 200. HealthCommand.call использует Java HttpClient с 5 с по умолчанию. O2 задаёт 10 с.

[HealthCommand](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/HealthCommand.java), [SyncHealthIndicator](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/SyncHealthIndicator.java), [application.yml](../../../../packaging/templates/application.yml), [ioc-config](../../../../packaging/templates/ioc-config), [DataframeImportHealthIndicator](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportHealthIndicator.java), [JdbcImportStatusReader](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java)

HealthCommandTest проверяет UP, DOWN, вывод компонентов и ответы без статуса. Эксплуатации проверить реальные слушающие адреса. Открытая OPS-10 затрагивает статус CLI и здоровье импорта. Чтение NULL next_attempt_at_ms как Long может завершиться ошибкой. Проверить на SQLite пустую очередь, NULL и заданный срок. Сбой чтения не доказывает исход записи.

[HealthCommandTest](../../../../adapters/adapter-cli-picocli/src/test/java/com/iocextractor/adapter/in/cli/HealthCommandTest.java), [SyncHealthIndicatorTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/SyncHealthIndicatorTest.java), [DataframeImportHealthIndicatorTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DataframeImportHealthIndicatorTest.java)

**FIND-OPS-41** · Medium · Bootstrap и эксплуатация · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#ops-04) · [Условия возврата](../requirements/SD-OPS-04.md#acceptance)

<a id="aggregate"></a>
### B-01, B-02 · Какой сигнал определяет готовность при активации?

14.12.2026 · `440b1d51` · Два изолированных запуска демона с синтетическими данными SQLite. В обоих случаях служба слушала только локальный адрес IPv4 на динамическом порту. Локальный запрос без аутентификации получил сведения о компонентах и сборке. При старте до UP наблюдался HTTP 200 DEGRADED. Эксплуатации проверить установленный профиль, права локальных читателей и отказ из недопущенных сетей.

| Наблюдение | Общий ответ и dataframeImport | CLI `health --json` |
| --- | --- | --- |
| Исходная доставка завершена | Оба 200 UP | 0 |
| Повторная доставка в SNAPSHOT_PINNED, срок повтора NULL | Оба 500 с числовым `status` 500. Ping по-прежнему вернул 200 UP, info доступен. | 1 |
| Успешная повторная доставка после перезапуска, две квитанции | Оба 200 UP | 0 |

**[OPS-10 и C4](csv-04-review.md#status).** Вызов из [DataframeImportHealthIndicator](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportHealthIndicator.java#L48) дошёл до [JdbcImportStatusReader](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportStatusReader.java#L61). Сервер записал ошибку типизированного чтения. Тело ошибки HTTP содержало только время, статус, ошибку и путь. Проверка состояния оставила без изменений исследованные записи журнала, регистрации, строки и квитанции. Перед восстановлением сверять квитанции. Отсутствие наблюдений отслеживать отдельно от доступности процесса.

**Контракт CLI.** На локальном HTTP-стенде [HealthCommand](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/HealthCommand.java#L102) вернул 1 для 200 DEGRADED с вложенным UP и для 503 DOWN, 0 для 200 UP и 2 при отсутствии статуса или повреждённом JSON. Противоречивый ответ 503 с верхнеуровневым UP тоже дал 0. Успех определяло только тело ответа. Последнее сочетание задано искусственно. Ошибочной активации на демоне не наблюдали.

**[O2](ops-02-review.md#rollback).** Шаблон требовал активной службы и запрашивал общее состояние по хосту и порту с тайм-аутом 10 с. При воспроизведении измеренных кодов CLI в сценарии оболочки UP на 40-й попытке позволил принять настройки. После 40 отказов сценарий вернул прежний файл и проверил его один раз. Управление службой и валидацию имитировали. FIND-OPS-41 открыт. Проверить принадлежность порта нужной службе, требовать успешный HTTP-ответ вместе с общим UP и повторить возврат при устойчивой деградации на целевой установке.

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
