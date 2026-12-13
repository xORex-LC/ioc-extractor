# SD-BUILD-01 · Входы сборки и исполняемые зависимости

[English](../../verification/build-01-review.md) · [SD-BUILD-01](../requirements/SD-BUILD-01.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#build-01)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Сопровождающие сборки

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#build-01) · [THREAT-REGISTER](../THREAT-REGISTER.md#build-01) · [RISK-REGISTER](../RISK-REGISTER.md#build-01)

4–6 · [Варианты решения](../requirements/SD-BUILD-01.md#owners) · [Восстановление](../requirements/SD-BUILD-01.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Оболочка выбирает Maven 3.9.9. Родительский POM задаёт Java 21. build.sh запускает параллельный verify и фиксирует состояние дерева. BLD4 получает библиотеки в пакете. Деревья зависимостей не описывают выполнение плагинов и состав фактических байтов поставки.

[pom.xml](../../../../pom.xml), [maven-wrapper.properties](../../../../.mvn/wrapper/maven-wrapper.properties), [build.sh](../../../../tools/ci/build.sh), [release-licenses.py](../../../../tools/ci/release-licenses.py)

ArchitectureTest проверяет границы модулей, тесты лицензий проверяют учёт компонентов. Нужны независимые свидетельства происхождения плагинов и каждого архива.

[ArchitectureTest](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/ArchitectureTest.java), [release-licenses-test.py](../../../../tools/tests/release-licenses-test.py)

**FIND-BUILD-11** · Medium · Сопровождающие сборки · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#build-01) · [Условия возврата](../requirements/SD-BUILD-01.md#acceptance)

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **FAIL · RISK-BUILD-11**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
