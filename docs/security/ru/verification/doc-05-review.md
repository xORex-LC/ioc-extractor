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

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
