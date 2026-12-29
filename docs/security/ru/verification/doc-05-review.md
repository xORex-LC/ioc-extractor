# SD-DOC-05 · Исполнение плана и допуск к записи

[English](../../verification/doc-05-review.md) · [SD-DOC-05](../requirements/SD-DOC-05.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-05)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Приложение, адаптер Camel и bootstrap

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#doc-05) · [THREAT-REGISTER](../THREAT-REGISTER.md#doc-05) · [RISK-REGISTER](../RISK-REGISTER.md#doc-05)

4–6 · [Варианты решения](../requirements/SD-DOC-05.md#owners) · [Восстановление](../requirements/SD-DOC-05.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

В шаблоне original-document, ALL и пропуск при отсутствии совпадения. Camel компилирует локальные ветви. collect-and-continue останавливается на FATAL, fail-fast также на ERROR. Пробный запуск пропускает каноническую запись.

[CamelPlanCompiler](../../../../adapters/adapter-processing-camel/src/main/java/com/iocextractor/adapter/processing/camel/compile/CamelPlanCompiler.java), [CamelRouteRuntime](../../../../adapters/adapter-processing-camel/src/main/java/com/iocextractor/adapter/processing/camel/runtime/CamelRouteRuntime.java), [ProcessingPlanCatalog](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/ProcessingPlanCatalog.java), [DocumentProcessingPolicyAdmission](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DocumentProcessingPolicyAdmission.java), [FailurePolicy](../../../../platform/platform-diagnostics-api/src/main/java/com/iocextractor/platform/diagnostics/result/FailurePolicy.java), [IocExtractionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/service/IocExtractionService.java), [application.yml](../../../../packaging/templates/application.yml)

concurrentCallersKeepTheirViewsAndRepliesSeparate проверяет изоляцию. Тесты компилятора отклоняют неизвестные ссылки. Тесты политик различают ERROR и FATAL. Приложению проверить итоговую запись.

[CamelPlanCompilerTest](../../../../adapters/adapter-processing-camel/src/test/java/com/iocextractor/adapter/processing/camel/CamelPlanCompilerTest.java), [CamelRuntimeLifecycleTest](../../../../adapters/adapter-processing-camel/src/test/java/com/iocextractor/adapter/processing/camel/CamelRuntimeLifecycleTest.java), [FailurePolicyTest](../../../../platform/platform-diagnostics-api/src/test/java/com/iocextractor/platform/diagnostics/result/FailurePolicyTest.java)

**FIND-DOC-51** · Medium · Приложение, адаптер Camel и bootstrap · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#doc-05) · [Условия возврата](../requirements/SD-DOC-05.md#acceptance)

<a id="policy"></a>
### D5 · Допуск плана и проверка перед записью

14.12.2026 · `440b1d51` · SI-2 · Linux, SQLite. В B-01 неизвестный план и ветвь с недоступным артефактом отклонены до обработки документа. После исправления записан только новый вход. Два одновременных вызова одного приложения с двумя слотами парсера сохранили разные метки в CSV масок. [CamelRuntimeLifecycleTest](../../../../adapters/adapter-processing-camel/src/test/java/com/iocextractor/adapter/processing/camel/CamelRuntimeLifecycleTest.java#L125) отдельно проверяет изоляцию вызовов.

В B-02 работали настоящий процесс парсера, план Camel, рабочая область и запись JDBC. Временная обёртка подменяла второй из двух результатов после маршрутизации. Счётчик фиксировал обращения к проекции. Встроенный fail-fast остановил обработку при ERROR. С [политикой шаблона](../../../../packaging/templates/application.yml#L57) записалась первая маска, итог `COMPLETED_WITH_ERRORS`. FATAL и неожиданное исключение остановили оба режима. Повтор с единственным местом для подробностей, уже занятым WARN, сохранил все решения. При частичном успехе учтены обе диагностики, одна подавлена.

При остановке проверенные строки, счётчики ID и ревизии сохранились, вызовов проекции не было. Обычная неудачная попытка оставляла регистрацию наблюдения. Следующий штатный запуск записал обе маски. Подстановка FATAL проверяет решение до записи. Частичные изменения при настоящем отказе хранилища относятся к [P1](state-01-review.md#residual). Для FIND-DOC-51 и C-01 ещё нужны проверки конкуренции и завершения на установке.

<a id="preview"></a>
### FIND-DOC-53 · Изменение данных при пробном извлечении

High · Высокая уверенность в локальном результате · Блокирует .2 и проект .3 · Владельцы приложения, bootstrap и жизненного цикла.

[CLI](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ExtractCommand.java#L55) обещает не записывать артефакты. [Руководство оператора](../../../guides/ioc-processing-routes.md#activate-and-recover) явно исключает запись проекций в пробном режиме. [AppConfig](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/AppConfig.java#L483) запускает допуск жизненного цикла до проверки пробного режима. [LifecycleAdmissionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/artifact/lifecycle/LifecycleAdmissionService.java#L47) может завершить активацию, обработать истечение срока и обновить проекции до чтения источника. Пропуск записи нового документа в [WriteArtifactsStage](../../../../core/ioc-application/src/main/java/com/iocextractor/application/pipeline/stage/WriteArtifactsStage.java#L91) уже не предотвращает эти изменения.

| Локальная проверка | Результат |
| --- | --- |
| Совместимость или активный режим без истёкших строк и ожидающей проекции | Строки и содержимое CSV сохранились. Служебные отметки времени могли измениться. |
| Активация с отказом при старых записях | Код 1. Прежние строки и проекции сохранились. |
| Явно разрешённое завершение старых записей | Код 0. Строки перешли в историю. Все пять CSV перезаписаны, остались только заголовки. Повторено на другой копии. |
| Активный режим с истёкшими строками | Код 0. При переносе истёкших строк в историю изменились три проекции. |
| Активный режим без истечения, смоделирована ожидающая проекция | Код 0. Отсутствующий CSV масок воссоздан до чтения документа, поколение подтверждено. |

IOC пробного документа в базу не попали. Условия истечения срока и явное разрешение перехода по [P4](state-04-review.md#residual) соблюдены. Пробный запуск может изменить списки для других систем. Удалённую доставку не проверяли. До решения использовать отдельную копию. Рекомендуется изолировать подготовку от допуска с изменением данных либо отказать до изменений, если изоляция недоступна. При штатной записи сохранить обязательную активацию и обработку истечения. Повторить [D1 B-01](../requirements/SD-DOC-01.md#acceptance) и B-03 для каждого поддерживаемого профиля.

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **FAIL · FIND-DOC-53**. До утверждения устранить расхождение в пробном режиме и пересмотреть открытые риски.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
