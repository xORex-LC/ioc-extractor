# SD-OUT-01 · Изменяемая проекция CSV

[English](../../verification/out-01-review.md) · [SD-OUT-01](../requirements/SD-OUT-01.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#out-01)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-14 · `440b1d51` · Адаптер CSV и хранилище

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

<a id="generation"></a>
### B-01 · Один файл и три поколения

2026-12-14 · `440b1d51` · Один владелец, один артефакт, SQLite, фиксированные часы и локальная ext4. [GenerationOwnedArtifactProjection](../../../../core/ioc-application/src/main/java/com/iocextractor/application/artifact/lifecycle/GenerationOwnedArtifactProjection.java#L65) удерживает блокировку артефакта на время установки и подтверждения. [CsvArtifactProjection](../../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/out/sink/csv/CsvArtifactProjection.java#L182) создаёт временный файл рядом с целевым. [JdbcArtifactProjectionWorkStore](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcArtifactProjectionWorkStore.java#L60) получает установленное поколение.

| Наблюдение | Требуемое поколение | Строк данных в файле | Подтверждённое поколение |
| --- | --- | --- | --- |
| Первая полная проекция | 1 | 1 | 1 |
| Во время чтения второго снимка поступило третье подтверждение IOC. После замены файла искусственное исключение прервало подтверждение проекции | 3 | 2 | 1 |
| Новая JVM до сверки | 3 | 2 | 1 |
| Сверка без новых подтверждений IOC | 3 | 3 | 3 |

Каждое подтверждение IOC в этом опыте добавляло одну уникальную строку. На каждом этапе независимо сопоставили записи и байты. Одного количества строк для определения поколения недостаточно. В отдельной серии из 128 замен файла на 256 строк параллельный читатель 1234 раза получил полную старую или новую версию. Права чтения и записи файла были только у владельца. В C-01 остаются права, свойства файловой системы и доступ реального потребителя. Одновременную запись из разных процессов, атомарность набора файлов и отказ питания не проверяли.

<a id="dialect"></a>
### B-02 · Контракт читателя

При несовместимом поле источника запись без кавычек завершилась отказом до замены. Прежние байты и подтверждение поколения 3 сохранились, поколение 4 осталось в ожидании, временный файл удалён. Повтор с кавычками завершился успешно. Для шести итоговых строк независимая проверка подтвердила точное соответствие байтов данным SQLite с учётом UTF-8, разделителя, CRLF, кириллицы, кавычек, переноса строки и текста, похожего на формулу.

[CsvRecordFormat](../../../../adapters/adapter-csv/src/main/java/com/iocextractor/adapter/out/sink/csv/CsvRecordFormat.java#L48) различает текст `"NULL"` и отсутствие значения `NULL` в файле. Стандартный читатель CSV в Python вернул одну и ту же строку в обоих случаях. Если различие существенно, нужен читатель, сохраняющий его. Кавычки также сохраняют текст, похожий на формулу. Оставить этот профиль для машинного чтения. Отдельно оценить [интерпретацию табличным редактором](https://owasp.org/www-community/attacks/CSV_Injection). В редакторе файлы не открывали.

**Общий объём E1 и E3** · JDK 21.0.11, выборочно без сети прошли 195 проверок Surefire и 146 Failsafe в 39 классах без пропусков. Дополнительные временные проверки использовали синтетические файлы и изолированные базы. Полный реактор и целевую среду не проверяли.

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
