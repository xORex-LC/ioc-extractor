# SD-OPS-04 · Сигналы работоспособности

[English](../../verification/ops-04-review.md) · [SD-OPS-04](../requirements/SD-OPS-04.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-04)

1 · Ретроспективное ревью действующих мер · SI-3 · 2026-12-14 · 398bdba1 · Bootstrap и эксплуатация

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

<a id="callers"></a>
### B-02 и B-03 · Кто принимает решение об активации

2026-12-14 · `440b1d51` · **FIND-OPS-42 · High · Подтверждено** расхождение с проектом .2. [Активация настроек](../../../../packaging/templates/ioc-config#L70) использует общий статус CLI. [Установка](../../../../packaging/install.sh#L459) с запуском под systemd и [развёртывание с откатом активной службы](../../../../packaging/deploy-local-root.sh#L64) требуют активной службы и [проверки компонентов](../../../../packaging/release-bundle.sh#L137). Проверяют три хранилища и при наличии манифеста процесс разбора. Поиск UP в теле успешного ответа curl не учитывает уровень JSON. Сбой общего состояния может остаться незамеченным. Без запуска установщик готовность не проверяет. [Восстановление установщиком](ops-07-review.md#installer-recovery) отдельно требует подтверждения состава. Проект .2 требует общего UP. Требование успешного HTTP из B-02 ещё согласовать. Ошибочная активация на целевом хосте не установлена. Сохранить диагностику компонентов, проверять HTTP и верхнеуровневый общий UP нужной службы при активации, перезапуске и откате.

**FIND-OPS-43 · Low · Подтверждено** отсутствие явного ограничения размера ответа. `HealthCommand.call` читает строку целиком, оболочка сохраняет тело ответа. Тайм-ауты и размер кучи CLI не задают лимит на ответ. Нарушение доступности не подтверждено. B-03 открыт.

<a id="activation"></a>
### O7 · Наблюдения при активации и откате

2026-12-14 · `398bdba1` · Во временном варианте проверки локального развёртывания заглушка curl записывала запросы из [release-bundle.sh](../../../../packaging/release-bundle.sh#L137). Кандидат прошёл по четырём успешным ответам компонентов, хотя заглушка отклонила бы запрос общего состояния. Он прошёл и при успешных ответах с верхнеуровневым DOWN и вложенным UP. При [откате](ops-07-review.md#restart) прежнего выпуска без манифеста запрошены три компонента. Оба пути обошлись без запроса общего состояния. Это подтверждает FIND-OPS-42 для решения оболочки. Фактические ответы и принадлежность порта службе проверить на целевом хосте. CLI использует [HealthCommand](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/HealthCommand.java#L82) и отдельно проверяет верхнеуровневый статус.

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **FAIL по проекту активации** на 440b1d51 от 14.12.2026. По FIND-OPS-42 гарантия .2 не выполняется для всех вызывающих сторон. Эта рекомендация заменяет NOT VERIFIED для данного требования. Проект не утверждён.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
