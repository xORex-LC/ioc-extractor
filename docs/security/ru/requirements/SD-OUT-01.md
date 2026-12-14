# SD-OUT-01 · Изменяемая проекция CSV

[English](../../requirements/SD-OUT-01.md) · [Ревью](../verification/out-01-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#out-01)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-14 · SI-2 · `440b1d51` |
| Владелец всех пунктов | Адаптер CSV и хранилище |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#out-01) · [RISK-REGISTER](../RISK-REGISTER.md#out-01) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B1 B6 · Принятые документы, импорт или истечение → канонические строки → временный CSV → локальный машинный потребитель. Требуется исключительное владение выходом.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-OUT-01.1 | DATA · MUST · High | RISK-OUT-11 | Проекция заменяется атомарно без подтверждения поколения выше установленного. |
| SD-OUT-01.2 | DATA · MUST · High | RISK-OUT-12 | Сохранять заявленный диалект. Исключить допуск к табличной обработке непроверенного свободного текста. |

<a id="owners"></a>
## 3. Ответственность и выбор

Владельцу выдачи сохранить машинный формат либо выделить табличный экспорт по OUT-2. Автозамена изменит IOC для потребителей E2.

<a id="failure"></a>
## 4. Отказ и восстановление

До замены сохранять старый файл. Пропущенные подтверждения восстанавливать по P1 без новой канонической записи. Неотслеживаемые поколения строить заново.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [GenerationOwnedArtifactProjection](../../../../core/ioc-application/src/main/java/com/iocextractor/application/artifact/lifecycle/GenerationOwnedArtifactProjection.java), [JdbcArtifactProjectionWorkStore](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcArtifactProjectionWorkStore.java), [LifecycleProjectionScheduler](../../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/LifecycleProjectionScheduler.java) | [MutableProjectionOwnershipIT](../../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/MutableProjectionOwnershipIT.java), [GenerationOwnedArtifactProjectionTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/artifact/lifecycle/GenerationOwnedArtifactProjectionTest.java) | B-01, C-01 |
| .2 | [CsvArtifactProjection](../../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/out/sink/csv/CsvArtifactProjection.java) | [CsvArtifactProjectionIT](../../../../adapters/adapter-csv/src/test/java/com/iocextractor/adapter/out/sink/csv/CsvArtifactProjectionIT.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#out-01) · [Меры, тесты и ограничения](../verification/out-01-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | Совместить два поколения и прервать после замены. Сверить строки файла и подтверждённое поколение после восстановления. При перезапуске сопоставить точные строки до и после сверки без новых данных. |
| B-02 | .2 | Проверить Unicode, разделители и текст вида формул независимым машинным парсером. Отклонить несовместимые значения без кавычек до замены. Сохранить точные машинные значения. Исключить открытие в таблицах до квалификации отдельного профиля в целевой программе, включая преобразованный свободный текст. Проверить, что целевой читатель различает текст маркера в кавычках и отсутствие значения. |
| C-01 | Все | Эксплуатация проверяет права каталога и видимость только полного старого либо нового файла при конкурентном чтении на целевой ФС. Использовать реальные учётные записи писателя и читателя. Проверять права файла после каждой замены. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/out-01-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.

2026-12-14 · [Проверки восстановления и читателя](../verification/out-01-review.md#generation).
