# SD-OPS-01 · Фактическая конфигурация

[English](../../verification/ops-01-review.md) · [SD-OPS-01](../requirements/SD-OPS-01.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-01)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Bootstrap и эксплуатация

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#ops-01) · [THREAT-REGISTER](../THREAT-REGISTER.md#ops-01) · [RISK-REGISTER](../RISK-REGISTER.md#ops-01)

4–6 · [Варианты решения](../requirements/SD-OPS-01.md#owners) · [Восстановление](../requirements/SD-OPS-01.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

SEC-CFG-1 проверяет перечислимые имена ioc.*, включая перекрытые до привязки. validate проверяет политики парсера и синхронизации. Обычно CLI выше JVM, окружения и YAML. JSON Boot также выше JVM. reportOverrides скрывает значения.

[IocUnknownConfigurationPreflight](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocUnknownConfigurationPreflight.java), [IocConfigPreflight](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocConfigPreflight.java), [IocSemanticConfigurationCheck](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocSemanticConfigurationCheck.java), [IocConfigurationOverrideReporter](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocConfigurationOverrideReporter.java)

IocConfigurationContextIT проверяет выход 78 при неполном списке и индексированных источниках бинов до их создания. Эксплуатации сверить переопределения хоста.

[IocConfigurationContextIT](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/IocConfigurationContextIT.java)

**FIND-OPS-11** · Medium · Bootstrap и эксплуатация · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#ops-01) · [Условия возврата](../requirements/SD-OPS-01.md#acceptance)

<a id="g08"></a>
### G08 · Полнота отчёта о переопределениях

14.12.2026 · `440b1d51` · SI-2. В изолированном окружении Spring тестовый источник без перечисления имён имел приоритет над картой с другим значением того же известного ключа. [PropertyInspector](../requirements/SD-LIB-03.md#acceptance) сообщил о неполноте. При привязке выбрано первое значение. Отчёт указал перечислимую карту. Отдельный неизвестный ключ перечислимого источника отклонён. В опыте использован нестандартный источник. Его наличие на установке не установлено.

`IocUnknownConfigurationPreflight` 54–74 и `IocConfigurationOverrideReporter` 55–73 работают с объявлениями. При неполном перечислении считать указанный источник предварительным. Рекомендация для bootstrap — отдельно показывать полноту и сверять действующие входы при проверке и запуске без записи значений. Права на источники контролирует эксплуатация. Действующий контракт библиотеки уже сообщает о неопределённости.

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **FAIL · RISK-OPS-12**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
