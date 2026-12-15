# Проверка полноты Secure Design и Threat Modeling

[English](../../verification/coverage-review.md) · [Методика](../../../conventions/ru/security-engineering-convention.md#coverage) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md)

13.12.2026 · `6899d35d` · [Исходный обзор](service-review.md) и рабочая редакция требований. Рассмотрены шаблон установки и явно включаемые пути через вызывающий код, хранение, перезапуск и потребителя. Ссылки ниже ведут к планам приёмки. Владелец карточки собирает подтверждения. Решение о риске остаётся за владельцем проекта.

**Решение открыто.** До согласования модели в первую очередь рассмотреть G01–G04. G05–G09 разобрать до допуска соответствующего профиля. При смене инициатора, границы доверия, пути хранения, получателя или канала выпуска перепроверить допущения. К 37 исходным сценариям добавлена сквозная карточка E4. Ревью SI-3 по E4, все дополнения и предложенные пределы открыты.

Дополнения к действующим мерам сохраняют SI-2. Применить SI-3 для E4 и при появлении новой стороны, от которой зависит доверие, включая независимую подпись, допуск по аудиту или новый корень доверия выпуска. Пересмотреть оценки по фактическому профилю. Для каждого нового риска снижение вероятности до Low предполагает успешные B и C и сохранение контроля владельцем. Пока подтверждений нет, текущая оценка остаётся открытой.

<a id="baseline"></a>
## Исходное покрытие до дополнений

По 13 классам и восьми группам П означает наличие плана (40), Ч частичное покрытие (60), Н пропущенное решение (2), прочерк неприменимость (2). Оценена полнота проекта. Ни одна ячейка не удостоверяет работу меры. Библиотеки и сборка не решают вопрос достоверности IOC. Пересмотреть оба исключения при появлении в них решений по содержанию.

[S · SMB, D · документы, C · управляемый CSV, P · состояние, E · выдача, O · эксплуатация, L · библиотеки, BLD · сборка](service-review.md)

| Класс | S | D | C | P | E | O | L | BLD |
|---|---|---|---|---|---|---|---|---|
| Идентичность и происхождение | Ч | Ч | Ч | Ч | Ч | Ч | Ч | П |
| Полномочия | П | Ч | П | Ч | П | Ч | Ч | П |
| Подмена объекта | П | П | П | Ч | П | П | Ч | П |
| Интерпретация данных | Ч | Ч | Ч | Ч | Ч | Ч | Ч | Ч |
| Достоверность IOC | Ч | Н | Н | Ч | Ч | Ч | — | — |
| Потеря данных | П | П | П | Ч | П | П | Ч | Ч |
| Разглашение | Ч | П | Ч | Ч | Ч | П | П | П |
| Ресурсные пределы | П | П | П | Ч | Ч | Ч | Ч | Ч |
| Целостность операций | П | П | П | П | П | Ч | Ч | П |
| Повторы и порядок | П | П | П | П | Ч | Ч | П | П |
| Изоляция | Ч | Ч | Ч | Ч | Ч | П | Ч | Ч |
| Аудит и оповещение | П | Ч | Ч | Ч | Ч | Ч | Ч | Ч |
| Восстановление | П | П | П | Ч | Ч | Ч | Ч | Ч |

<a id="g01"></a>
## G01 · Границы фиксации

[D1](../requirements/SD-DOC-01.md#acceptance) · [P1](../requirements/SD-STATE-01.md#acceptance) · [P2](../requirements/SD-STATE-02.md#acceptance) · [C3](../requirements/SD-CSV-03.md#acceptance)

Исправлены RISK-DOC-04 и RISK-STATE-21 при прежних осях. Medium × Critical даёт Critical. Low × Critical остаётся прогнозом High. Оба решения FAIL сохранены. Приёму и хранению проверить оценки для целевого профиля. Сопоставить сохранившиеся артефакты документа D1 B-03 и P1 B-02 с атомарным импортом C3 B-02 и восстановлением по квитанции P2 B-01/C-01. После перезапуска сверить однократность эффекта, происхождение, сроки и ревизии.

2026-12-13 · Владелец проекта согласовал [гарантии восстановления](../requirements/SD-STATE-02.md#g01) и [действующие границы атомарности](../requirements/SD-STATE-01.md#owners). Решение относится только к проекту. Вероятность ошибочного восстановления оценить отдельно от вероятности прерывания. Остаточные риски не приняты.

13.12.2026 · В [проверке восстановления G01](state-02-review.md#g01) на `440b1d51` локальные сравнения не выявили повторного эффекта. В шаблоне установки наряду с двумя БД используются файловые журналы. Есть основания пересмотреть обе вероятности. Подтверждений для Medium по всем профилям и для снижения до Low пока недостаточно. Открыты независимое ревью, оставшиеся B/C и решения владельца.

<a id="g02"></a>
## G02 · Назначение и достоверность

[S1](../requirements/SD-SMB-01.md#acceptance) · [D4](../requirements/SD-DOC-04.md#acceptance) · [D5](../requirements/SD-DOC-05.md#acceptance) · [C3](../requirements/SD-CSV-03.md#acceptance) · [P4](../requirements/SD-STATE-04.md#acceptance) · [E2](../requirements/SD-OUT-02.md#acceptance) · [E3](../requirements/SD-OUT-03.md#acceptance) · [E4](../requirements/SD-OUT-04.md#acceptance)

По двум пропускам предложено решение в [E4](out-04-review.md). Проследить верный, ложный и исправленный индикаторы от разрешённого поставщика через частичную обработку, слияние полей и истечение срока. Установить фактическое решение получателя. Публикация не подтверждает работу агента. RISK-OUT-41 обусловлен автоматическим применением.

<a id="g03"></a>
## G03 · Пути CSV и программы чтения

[D3](../requirements/SD-DOC-03.md#acceptance) · [D1](../requirements/SD-DOC-01.md#acceptance) · [C1](../requirements/SD-CSV-01.md#acceptance) · [C2](../requirements/SD-CSV-02.md#acceptance) · [C3](../requirements/SD-CSV-03.md#acceptance) · [E1](../requirements/SD-OUT-01.md#acceptance) · [E2](../requirements/SD-OUT-02.md#acceptance) · [E3](../requirements/SD-OUT-03.md#acceptance)

[Локальная сверка G03](csv-02-review.md#g03) · Одни байты прошли по разным путям обработки документа и управляемого импорта. Различать решения по строкам и всей поставке. Помимо E1–E3 учитывать программы чтения сохранённых оригиналов. Для одного отображения локально подтверждена точность полей E1 и E2. Реальная доставка E3 и открытие в таблицах не проверены. Обход не установлен.

<a id="g04"></a>
## G04 · Восстановление и удаление

[P2](../requirements/SD-STATE-02.md#acceptance) · [P3](../requirements/SD-STATE-03.md#acceptance) · [P5](../requirements/SD-STATE-05.md#acceptance) · [C4](../requirements/SD-CSV-04.md#acceptance) · [O2](../requirements/SD-OPS-02.md#acceptance) · [O7](../requirements/SD-OPS-07.md#acceptance) · [E3](../requirements/SD-OUT-03.md#acceptance)

Отработать [согласованное восстановление](../../../guides/daemon-operations.md#backup-and-recovery) после остановки всех писателей. Включить обе БД с сопутствующими файлами и WAL, файловые журналы, принятые исходники, снимки, связанные рабочие области, удерживаемые срезы, соответствующие исполняемые файлы и настройки, включая внешние пути. Отделить перестраиваемые проекции. Проверить целостность и внешние ключи, затем прикладные инварианты и цели восстановления в P3. Исключить автоматическое полное удаление по FIND-OPS-71 до подтверждений O7.

[Локальная проверка G04](state-03-review.md#g04) · Восстановлена одна подготовленная поставка. Пять непригодных комплектов прошли проверки отдельных БД SQLite. Отдельная автономная сверка частично покрывает P3 B-02. Допуск на целевой среде и удаление остаются открытыми.

<a id="g05"></a>
## G05 · Узел и актуальность

[S1](../requirements/SD-SMB-01.md#acceptance) · [O3](../requirements/SD-OPS-03.md#acceptance) · [E2](../requirements/SD-OUT-02.md#acceptance) · [E3](../requirements/SD-OUT-03.md#acceptance) · [P4](../requirements/SD-STATE-04.md#acceptance) · [L4](../requirements/SD-LIB-04.md#acceptance) · [O5](../requirements/SD-OPS-05.md#acceptance)

[O3.3](ops-03-review.md#g05) охватывает сеансы данных и уведомлений. THR-SMB-05/06 связаны с O3 и O5. В [локальном сравнении E2/E3](out-03-review.md#g05) разделены поиск и проверка, после перезапуска сверено целое прошлое поколение. На реальном профиле проверить происхождение по независимому эталону, отзыв доступа, пропуск обновления, неопределённость часов, разрешённый откат и восстановление у получателя. Сохранить ING-16 открытым.

<a id="g06"></a>
## G06 · Общие пределы ресурсов

[S1](../requirements/SD-SMB-01.md#acceptance) · [S2](../requirements/SD-SMB-02.md#acceptance) · [S3](../requirements/SD-SMB-03.md#acceptance) · [D1](../requirements/SD-DOC-01.md#acceptance) · [C1](../requirements/SD-CSV-01.md#acceptance) · [P5](../requirements/SD-STATE-05.md#acceptance) · [P6](../requirements/SD-STATE-06.md#acceptance) · [O6](../requirements/SD-OPS-06.md#acceptance) · [L1](../requirements/SD-LIB-01.md#acceptance) · [L2](../requirements/SD-LIB-02.md#acceptance)

Объединить S1 B-06 и S3 B-05. Снять суммарные байты по тому и JVM, число ключей и исполнителей, задержку отмены и остатки файлов при насыщении. Проверить доставку сигнала до потери резерва, перезапуск и продвижение после очистки. Отдельно оценить текущую общую FIFO и проект очередей по источникам. [Правила оповещения](smb-import-queue-review.md#escalation) согласованы. Конкретные сроки и способ доставки открыты.

[Локальные результаты G06](smb-pilot-review.md#g06) · Поток загрузки документа оставался заблокированным после прерывания. Две JVM учитывали общий резерв документов, снимки CSV учитывались отдельно. Совместная проверка на целевой среде открыта.

<a id="g07"></a>
## G07 · SQL и копии данных

[P1](../requirements/SD-STATE-01.md#acceptance) · [P2](../requirements/SD-STATE-02.md#acceptance) · [P3](../requirements/SD-STATE-03.md#acceptance) · [P5](../requirements/SD-STATE-05.md#acceptance) · [O5](../requirements/SD-OPS-05.md#acceptance)

[G07](state-01-review.md#g07) связывает семейства запросов со сверкой двух схем и посторонних записей. SQL-инъекция не установлена. Для B-01 остаются остальные пути записи. В [P3.3](state-03-review.md#g07) зафиксированы права на локальные копии. Открыты права на установке, независимая сверка целостности, сроки и защита носителя.

<a id="g08"></a>
## G08 · Права оператора и аудит

[O1](../requirements/SD-OPS-01.md#acceptance) · [O2](../requirements/SD-OPS-02.md#acceptance) · [O3](../requirements/SD-OPS-03.md#acceptance) · [O4](../requirements/SD-OPS-04.md#acceptance) · [O5](../requirements/SD-OPS-05.md#acceptance) · [D2](../requirements/SD-DOC-02.md#acceptance) · [C4](../requirements/SD-CSV-04.md#acceptance) · [L2](../requirements/SD-LIB-02.md#acceptance) · [L3](../requirements/SD-LIB-03.md#acceptance) · [O7](../requirements/SD-OPS-07.md#acceptance)

[G08](ops-05-review.md#g08) сопоставляет права чтения, продолжения, повтора, активации и удаления. Сверить [полноту переопределений](ops-01-review.md#g08) и [потерю видимости очереди](csv-04-review.md#g08). OPS-10 открыт. Loopback не идентифицирует пользователя. Проверить права на хосте, сохранность намерения и независимые оповещения.

<a id="g09"></a>
## G09 · Доверие к сборке и распространению

[O6](../requirements/SD-OPS-06.md#acceptance) · [BLD1](../requirements/SD-BUILD-01.md#acceptance) · [BLD2](../requirements/SD-BUILD-02.md#acceptance) · [BLD3](../requirements/SD-BUILD-03.md#acceptance) · [BLD4](../requirements/SD-BUILD-04.md#acceptance) · [BLD5](../requirements/SD-BUILD-05.md#acceptance)

14.12.2026 · `440b1d51` · SI-2 · Сопоставлены [состав сборки](build-01-review.md#g09), [проверки CI](build-02-review.md#g09), [два отчёта](build-03-review.md#g09) и [установка](ops-06-review.md#g09). Для [выпуска](build-04-review.md#g09) и [библиотек](build-05-review.md#g09) доступ к GitHub ограничили чтением. Архив v0.3.0 совпал с записью выпуска. На хосте другая сборка. Сохраняются вопросы к происхождению входов, актуальности бюллетеней, состоянию черновика после отказа и отзыву у получателей. Допуска нет.

## Свидетельства и ориентиры

[Локальный прогон](service-review.md#gates) предшествует дополнениям. Существующие тесты и статический обзор не подтверждают новые B/C. Зафиксировать точную ревизию, профиль, субъекта, вход, состояние до и после, результат, время, очистку и оставшуюся неопределённость. Перед переоценкой разобрать отказы и пропуски. Источники ниже использованы для постановки вопросов. G01–G09 и шкала риска локальны.

- G01–G09 · [OWASP Threat Modeling](https://cheatsheetseries.owasp.org/cheatsheets/Threat_Modeling_Cheat_Sheet.html) · [NIST SSDF 1.1 PW.1, PW.2, PW.8](https://nvlpubs.nist.gov/nistpubs/SpecialPublications/NIST.SP.800-218.pdf)
- G03, G07, G08 · [OWASP ASVS 5.0.0 · 1.2.10, 1.2.4, V14, V16](https://raw.githubusercontent.com/OWASP/ASVS/v5.0.0/5.0/docs_en/OWASP_Application_Security_Verification_Standard_5.0.0_en.csv)
- G04, G09 · [NIST CSF 2.0 · PR.DS-11, RC.RP-03, PR.PS-05](https://nvlpubs.nist.gov/nistpubs/CSWP/NIST.CSWP.29.pdf) · [SQLite WAL](https://www.sqlite.org/wal.html)
- G05 · [Microsoft SMB](https://learn.microsoft.com/en-us/windows-server/storage/file-server/smb-security) · [TUF](https://theupdateframework.github.io/specification/latest/)
- G06 · [MITRE CWE-770](https://cwe.mitre.org/data/definitions/770.html)
- G07 · [OWASP SQL](https://cheatsheetseries.owasp.org/cheatsheets/SQL_Injection_Prevention_Cheat_Sheet.html) · [SQLite WAL](https://www.sqlite.org/wal.html)
- G08 · [OWASP Logging](https://cheatsheetseries.owasp.org/cheatsheets/Logging_Cheat_Sheet.html)
- G09 · [SLSA 1.2](https://slsa.dev/spec/v1.2/verifying-artifacts) · [GitHub](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-protected-branches/about-protected-branches)
