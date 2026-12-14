# SD-OUT-01 · Изменяемая проекция CSV

[English](../../verification/out-01-review.md) · [SD-OUT-01](../requirements/SD-OUT-01.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#out-01)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Адаптер CSV и хранилище

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#out-01) · [THREAT-REGISTER](../THREAT-REGISTER.md#out-01) · [RISK-REGISTER](../RISK-REGISTER.md#out-01)

4–6 · [Варианты решения](../requirements/SD-OUT-01.md#owners) · [Восстановление](../requirements/SD-OUT-01.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

projectOwned сериализует запись артефакта внутри процесса. После замены возвращается фактическое поколение снимка. Положительное поколение требует устойчивого подтверждения. В шаблоне UTF-8, поля в кавычках и CRLF.

[GenerationOwnedArtifactProjection](../../../../core/ioc-application/src/main/java/com/iocextractor/application/artifact/lifecycle/GenerationOwnedArtifactProjection.java), [CsvArtifactProjection](../../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/out/sink/csv/CsvArtifactProjection.java), [JdbcArtifactProjectionWorkStore](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcArtifactProjectionWorkStore.java), [LifecycleProjectionScheduler](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/LifecycleProjectionScheduler.java), [application.yml](../../../../packaging/templates/application.yml)

Проверены сбой замены, потеря подтверждения, пустой CSV при истечении и потери кодировки. Владельцу проверить реальных потребителей.

[MutableProjectionOwnershipIT](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/MutableProjectionOwnershipIT.java), [CsvArtifactProjectionIT](../../../../adapters/adapter-csv/src/test/java/com/iocextractor/adapter/out/sink/csv/CsvArtifactProjectionIT.java), [GenerationOwnedArtifactProjectionTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/artifact/lifecycle/GenerationOwnedArtifactProjectionTest.java)

**FIND-OUT-11** · Medium · Адаптер CSV и хранилище · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#out-01) · [Условия возврата](../requirements/SD-OUT-01.md#acceptance)

В [G03](csv-02-review.md#g03) две локальные проекции сверены с каноническими полями. Машинный разбор сохранил разрешённые значения. Доступ читателей и интерпретация в электронных таблицах остаются открытыми.

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
