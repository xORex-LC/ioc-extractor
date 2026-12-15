# SD-LIB-03 · API инспекции настроек

[English](../../verification/lib-03-review.md) · [SD-LIB-03](../requirements/SD-LIB-03.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#lib-03)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-14 · 398bdba1 · Библиотека конфигурации и вызывающий код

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

<a id="binding"></a>
### B-01 · Охват и действующие настройки

2026-12-14 · `398bdba1` · В отдельной JVM с локальным JAR `ioc-config-spring-boot` 0.3.0 и Spring Boot 4.0.8 без приложения IOC выполнены пример клиента и пример из руководства. Отдельно в Maven по L3 и O1 прошли 92 проверки Surefire и 27 Failsafe без пропусков.

- [PropertyInspector](../../../../adapters/adapter-config-spring-boot/src/main/java/com/iocextractor/config/boot/PropertyInspector.java#L41) раскрыл составной источник. При инспекции он ни разу не запросил значения у первого дочернего источника без перечисления имён. Объявления второго получили номер 2. Охват неполный. Spring Binder всё же получил скаляр из первого источника.
- В двух перечислимых источниках обнаружено семь объявлений, включая один скаляр под номерами источников 0 и 1. Binder выбрал первый скаляр и заменил нижний список одним правилом. Пропущенная метка и второе правило исчезли согласно [правилам Spring](https://docs.spring.io/spring-boot/reference/features/external-config.html). [Отчёт IOC о переопределениях](ops-01-review.md#g08) описывает объявления. Действующие поля нужно сверять после связывания.
- [PropertyInspection](../../../../adapters/adapter-config-spring-boot/src/main/java/com/iocextractor/config/boot/PropertyInspection.java#L34) вернул `complete()` одновременно с `AMBIGUOUS` и `UNKNOWN`. Одно имя переменной окружения подходило и к `fooBar`, и к вложенному `foo.bar`. Исключение при перечислении дошло до клиента. При таком отказе проверку следует прервать. До допуска отдельно оценить охват и статус имён.

<a id="names"></a>
### B-02 · Вывод и пределы C-01

В строковом представлении инспекции сохранился синтетический ключ словаря. Метки источников и маркеры значений отсутствовали. При выводе только номеров источников и статусов исчез и ключ. Фильтровать имена нужно до передачи в диагностику. [Отчётность IOC](ops-01-review.md#residual) и вывод других клиентов требуют отдельной проверки.

При прямом вызове `IocConfigurationOverrideReporter` с синтетическим файловым источником инспектор распознал имя в `recognition.aliases` как `KNOWN`. В INFO попало имя с ключом словаря, маркер значения отсутствовал. Полный запуск и чувствительность реальных псевдонимов не проверены. До допуска определить, какие имена разрешено журналировать.

FIND-LIB-31 открыт. Повторить на опубликованном артефакте для каждого поддерживаемого клиента, профиля и порядка источников. Сверить связанные поля, подсказки миграции и фактический вывод при успехе и отказе. Библиотека отвечает за сведения об объявлениях. Политику допуска и вывода определяет клиент.

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
