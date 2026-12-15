# SD-OPS-05 · Раскрытие данных в диагностике

[English](../../requirements/SD-OPS-05.md) · [Ревью](../verification/ops-05-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-05)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-14 · SI-2 · 440b1d51 |
| Владелец всех пунктов | Наблюдаемость, источники событий и эксплуатация |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#ops-05) · [RISK-REGISTER](../RISK-REGISTER.md#ops-05) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B1 B2 B5 B6 · Ошибка документа, конфигурации или SMB → источник → обработчик → CLI или логи демона. Отчёты об отказе хранятся отдельно.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-OPS-05.1 | DATA · MUST · High | RISK-OPS-51 | Формировать безопасные причины у источника. Исключить секреты из сообщений, причин, подавленных исключений и отчётов. |
| SD-OPS-05.2 | RES · MUST · Medium | RISK-OPS-52 | Для вывода решения по объекту требовать per-item-trace-enabled, по умолчанию false, и уровень TRACE одновременно. |
| SD-OPS-05.3 | DATA · MUST · High | RISK-OPS-53 | Для привилегированных изменений фиксировать субъекта, роль, время, цель, ID операции и исход в безопасных ограниченных полях. До новой привилегированной записи сохранять намерение в устойчивом журнале. При потере аудита подавать независимый сигнал. |

<a id="owners"></a>
## 3. Ответственность и выбор

Эксплуатации выбрать краткую закрытую диагностику либо меньшую детализацию с замедлением разбора. Сверить O4, D1 и L2.

Инициатор операции отвечает за проверку полномочий и идентификатор. Эксплуатация может предоставить независимый защищённый канал аудита либо проверить локальную устойчивую запись с отдельным мониторингом. Библиотеки журналирования только оформляют события. Оценить влияние на доступность до согласования отказа при потере аудита.

<a id="failure"></a>
## 4. Отказ и восстановление

Сохранять безопасные причины при повторе и перезапуске. Изолировать параллельный контекст и отключать временную трассировку. Успех логирования не разрешает запись.

Оператор → CLI или служба → аудит. При невозможности сохранить намерение отклонить новое привилегированное изменение. Завершённое сверить по квитанции без повтора ради восстановления журнала.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [HealthCommand](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/HealthCommand.java#L93), [LoggingDiagnosticSink](../../../../platform/platform-diagnostics-logging/src/main/java/com/iocextractor/observability/diagnostics/LoggingDiagnosticSink.java), [RedactingDiagnosticContextFormatter](../../../../platform/platform-diagnostics-logging/src/main/java/com/iocextractor/observability/diagnostics/RedactingDiagnosticContextFormatter.java) | [RedactingDiagnosticContextFormatterTest](../../../../platform/platform-diagnostics-logging/src/test/java/com/iocextractor/observability/diagnostics/RedactingDiagnosticContextFormatterTest.java), [LoggingDiagnosticSinkTest](../../../../platform/platform-diagnostics-logging/src/test/java/com/iocextractor/observability/diagnostics/LoggingDiagnosticSinkTest.java) | B-01, C-01 |
| .2 | [LoggingPipelineDecisionTracer](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/LoggingPipelineDecisionTracer.java), [logback-spring.xml](../../../../bootstrap/ioc-app/src/main/resources/logback-spring.xml) | [LoggingPipelineDecisionTracerTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/LoggingPipelineDecisionTracerTest.java) | B-02, C-01 |
| .3 | [G08](../verification/ops-05-review.md#g08) · Предлагаемая мера | Тесты маскирования и журналирования не подтверждают сквозную доступность аудита и личность инициатора. | B-03, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-05) · [Меры, тесты и ограничения](../verification/ops-05-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | Внести тестовые метки при ошибках SMB и конфигурации. Сохранить коды ошибок и подтвердить отсутствие меток во всех каналах. Проверить явный URL команды health в режимах таблицы и JSON при успехе, повреждённом ответе, сбое соединения и ошибке HTTP. Сверить stdout, stderr и сохранённые копии. |
| B-02 | .2 | Проверить четыре сочетания. Только два включённых условия дают вывод со скрытыми чувствительными частями URL. После сброса вывод отсутствует. Проверить данные пользователя, параметры запроса и фрагмент отдельно. |
| B-03 | .3 | Сравнить разрешённый и запрещённый повтор и смену настроек. Прервать журналирование до и после фиксации. Восстановить один исход с инициатором на ID. Проверить многострочные поля, вложенные и подавленные исключения на раскрытие и ложные записи. Различать потерю одного канала и потерю защищённой записи намерения. Проверить разрешённое восстановление после перезапуска. |
| C-01 | Все | Эксплуатация проверяет доступ и хранение отдельно для архивов, журнала и отчётов после ротации и перезапуска. Проверить разные права читателей, ротацию, перезапуск, недоступность приёмника и получение независимого сигнала. Сверить статус D2 и C4 с журналом. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/ops-05-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.

2026-12-13 · Предложены .3 и B-03. Расширена C-01. Согласование открыто.

2026-12-14 · [Учтены прямой вывод CLI и дерево исключений](../verification/ops-05-review.md#outputs).
