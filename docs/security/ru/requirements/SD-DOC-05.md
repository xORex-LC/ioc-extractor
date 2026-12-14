# SD-DOC-05 · Исполнение плана и допуск к записи

[English](../../requirements/SD-DOC-05.md) · [Ревью](../verification/doc-05-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-05)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-14 · SI-2 · 440b1d51 |
| Ответственные | По .1 и .2 — приложение, адаптер Camel и bootstrap. По .3 — владельцы приложения, bootstrap и жизненного цикла. |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#doc-05) · [RISK-REGISTER](../RISK-REGISTER.md#doc-05) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B1 B5 B6 · CLI или демон → представления D4 и план оператора → зарегистрированные локальные назначения → частная подготовка → политика → P1. Операции задают доверенные реестры.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-DOC-05.1 | TRUST · MUST · High | RISK-DOC-51 | До приёма отклонять неизвестные операции, циклы и неразрешённые назначения. Изолировать состояние вызова. |
| SD-DOC-05.2 | DATA · MUST · High | RISK-DOC-52 | Проверить политику до выделения ID и изменения канонических строк. Сообщать о частичном успехе. При остановке или пробном запуске запретить запись документа и обновление проекций. Применять .3 ко всей пробной команде. |
| SD-DOC-05.3 | DATA · MUST · High | RISK-DOC-53 | Распространить гарантию пробного режима на запуск и допуск жизненного цикла. Пробный запуск не должен активировать БД, переносить строки в историю, резервировать ID или обновлять проекции. Если подготовка требует перехода, отказать до этих изменений. |

<a id="owners"></a>
## 3. Ответственность и выбор

Владельцу данных выбрать по профилям неполную выдачу или остановку fail-fast и описать допустимые пропуски для E1.

<a id="failure"></a>
## 4. Отказ и восстановление

Изолировать параллельные вызовы. Передать неожиданный сбой один раз. Восстановить допущенную работу через D1 при совпадении политики, при противоречии остановить.

До проверки [изоляции пробного режима](../verification/doc-05-review.md#preview) использовать отдельную копию. При начатой активации соблюдать [порядок восстановления](../../../guides/canonical-record-lifecycle.md). Изменение YAML не отменит зафиксированные пакеты.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [CamelPlanCompiler](../../../../adapters/adapter-processing-camel/src/main/java/com/iocextractor/adapter/processing/camel/compile/CamelPlanCompiler.java), [CamelRouteRuntime](../../../../adapters/adapter-processing-camel/src/main/java/com/iocextractor/adapter/processing/camel/runtime/CamelRouteRuntime.java), [ProcessingPlanCatalog](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/ProcessingPlanCatalog.java) | [CamelPlanCompilerTest](../../../../adapters/adapter-processing-camel/src/test/java/com/iocextractor/adapter/processing/camel/CamelPlanCompilerTest.java), [CamelRuntimeLifecycleTest](../../../../adapters/adapter-processing-camel/src/test/java/com/iocextractor/adapter/processing/camel/CamelRuntimeLifecycleTest.java) | B-01, C-01 |
| .2 | [DocumentProcessingPolicyAdmission](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DocumentProcessingPolicyAdmission.java), [FailurePolicy](../../../../platform/platform-diagnostics-api/src/main/java/com/iocextractor/platform/diagnostics/result/FailurePolicy.java), [IocExtractionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/service/IocExtractionService.java) | [FailurePolicyTest](../../../../platform/platform-diagnostics-api/src/test/java/com/iocextractor/platform/diagnostics/result/FailurePolicyTest.java) | B-02, B-03, C-01 |
| .3 | [ExtractCommand](../../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ExtractCommand.java#L55), [AppConfig](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/AppConfig.java#L483), [LifecycleAdmissionService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/artifact/lifecycle/LifecycleAdmissionService.java#L47), [WriteArtifactsStage](../../../../core/ioc-application/src/main/java/com/iocextractor/application/pipeline/stage/WriteArtifactsStage.java#L91) | [FIND-DOC-53](../verification/doc-05-review.md#preview) | B-03, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#doc-05) · [Меры, тесты и ограничения](../verification/doc-05-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | Запустить с неверной ветвью и затем с утверждённым планом. Сначала нет поставок, затем одновременные входы достигают своих назначений. |
| B-02 | .2 | Сверить строки и счётчики при ERROR и FATAL в обоих режимах. При ERROR только режим сбора допускает оставшиеся корректные строки. Повторить с заполненным буфером диагностик и неожиданным отказом. Сверить ревизии и вызовы проекции, затем обработать корректный документ. |
| B-03 | .2, .3 | Сверить заполненную копию до пробного запуска, после выхода и повторного открытия. Охватить совместимость, отказ и разрешение активации, истёкшие и будущие сроки, ожидающую проекцию. Сравнить активные строки, историю, активацию, счётчики ID, поколения и байты CSV. Отдельно учесть служебные записи. Проверить сверку при штатном приёме. |
| C-01 | Все | Эксплуатация проверяет планы и лимиты при совместной работе CLI и демона. Подтвердить разделение результатов и ограниченное завершение. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/doc-05-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.

14.12.2026 · Предложены .3 и B-03 по итогам [локальной проверки](../verification/doc-05-review.md#preview). Решение открыто.
