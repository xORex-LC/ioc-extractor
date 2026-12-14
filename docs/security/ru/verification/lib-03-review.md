# SD-LIB-03 · API инспекции настроек

[English](../../verification/lib-03-review.md) · [SD-LIB-03](../requirements/SD-LIB-03.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-03)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Библиотека конфигурации и вызывающий код

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#lib-03) · [THREAT-REGISTER](../THREAT-REGISTER.md#lib-03) · [RISK-REGISTER](../RISK-REGISTER.md#lib-03)

4–6 · [Варианты решения](../requirements/SD-LIB-03.md#owners) · [Восстановление](../requirements/SD-LIB-03.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

PropertyInspector исследует имена. PropertyInspection копирует списки и сообщает пробелы. MigrationInspector находит старые имена. IOC использует проверку при запуске и отчёте о переопределениях. Связывание и проверка смысла остаются у клиента.

[PropertyInspector](../../../../adapters/adapter-config-spring-boot/src/main/java/com/iocextractor/config/boot/PropertyInspector.java), [PropertyInspection](../../../../adapters/adapter-config-spring-boot/src/main/java/com/iocextractor/config/boot/PropertyInspection.java), [MigrationInspector](../../../../adapters/adapter-config-spring-boot/src/main/java/com/iocextractor/config/boot/MigrationInspector.java), [IocUnknownConfigurationPreflight](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocUnknownConfigurationPreflight.java), [IocConfigurationOverrideReporter](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocConfigurationOverrideReporter.java)

Проверены рекурсивные схемы, перекрытые пустые объявления и миграции с индексом. Клиенту проверить реальные профили Spring и диагностику.

[PropertyInspectionTest](../../../../adapters/adapter-config-spring-boot/src/test/java/com/iocextractor/config/boot/PropertyInspectionTest.java), [PropertySchemaTest](../../../../adapters/adapter-config-spring-boot/src/test/java/com/iocextractor/config/boot/PropertySchemaTest.java), [MigrationInspectionTest](../../../../adapters/adapter-config-spring-boot/src/test/java/com/iocextractor/config/boot/MigrationInspectionTest.java)

**FIND-LIB-31** · Medium · Библиотека конфигурации и вызывающий код · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#lib-03) · [Условия возврата](../requirements/SD-LIB-03.md#acceptance)

В [G08](ops-01-review.md#g08) результат библиотеки сопоставлен с привязкой Spring и отчётом IOC. Каждый поддерживаемый источник проверить у вызывающей стороны.

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
