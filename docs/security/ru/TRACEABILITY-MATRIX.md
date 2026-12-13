# Матрица прослеживаемости требований безопасности

[English version](../TRACEABILITY-MATRIX.md)

Действующие требования · [SD-SMB-01, редакция 3](requirements/SD-SMB-01.md#requirements).
От [активов и целей](SECURITY-OBJECTIVES.md) перейдите к [угрозам B2](THREAT-REGISTER.md#b2)
и [предварительным оценкам](RISK-REGISTER.md). [Карта реализации](requirements/SD-SMB-01.md#trace)
ведёт к коду и тестам. [Таблица проверок](requirements/SD-SMB-01.md#acceptance)
задаёт точные наблюдения для каждого пункта.

| Актив и цель | Угроза и риск | Пункты | Место применения мер | План проверок |
|---|---|---|---|---|
| ASSET-SMB-01 → OBJ-SMB-01 | THR-SMB-01 → RISK-SMB-01 | .1–.3, .6, .7 | Приложение, адаптеры SMB и рабочих областей | A-01–09, B-01–04, B-06–07, C-01–02 |
| ASSET-SMB-02 → OBJ-SMB-02 | THR-SMB-02 → RISK-SMB-02 | .1, .4–.7 | Частный каталог, допуск и SQLite | A-01–06, A-10, B-01–02, B-04–05, B-07 |
| ASSET-SMB-02/04 → OBJ-SMB-02/04 | THR-SMB-03 → RISK-SMB-03 | .4, [SD-SMB-01.8](requirements/SD-SMB-01.md#requirements) | Приём, адаптер локальной файловой системы и эксплуатация, OPS-12 | [B-08, B-09, C-03](requirements/SD-SMB-01.md#acceptance) |
| ASSET-SMB-03 → OBJ-SMB-03 | THR-SMB-04 → RISK-SMB-04 | .4–.6, .8, граница отказа | Журнал загрузки и подтверждения записи | B-04 до перемещения, B-09 после него |
| ASSET-SMB-04 → OBJ-SMB-04 | THR-SMB-05 → RISK-SMB-05 | Условие поставки | SEC-DATA-4, владелец источника | Сверить роль поставщика, параметры сеанса и передачу закрытого файла |
| ASSET-SMB-04 → OBJ-SMB-04 | THR-SMB-06 → RISK-SMB-06 | Условие эксплуатации | SEC-OPS-3, SEC-LOG-1 | Сверить права и доступность диагностики по ролям |
| ASSET-SMB-01/03 → OBJ-SMB-01/03 | THR-SMB-07 → RISK-SMB-07 | .7, .8, [SD-SMB-01.9](requirements/SD-SMB-01.md#requirements) | Источник, приём и журнал загрузки · [FIND-SMB-11](verification/smb-fetch-review.md#fixed-name) | [B-10, B-11, B-12, C-04](requirements/SD-SMB-01.md#acceptance) |

[Результаты ревью](verification/smb-fetch-review.md#decision) · [Решения](../adr/README.md) · [Исключения](SECURITY-EXCEPTIONS.md)

Номера указывают необходимые проверки. Подтверждения частичные. FIND-SMB-01
по отмене на стенде и FIND-SMB-02 по отказу и восстановлению остаются открытыми. См. [результаты по всем путям](verification/service-review.md).

[Общее ревью и план реализации](verification/smb-pilot-review.md) · [Проверка общей ёмкости](verification/smb-pilot-review.md#shared)

<a id="queue"></a>
## SD-SMB-02 · [Черновик](requirements/SD-SMB-02.md#requirements)

[Активы](SECURITY-OBJECTIVES.md#queue) · [Угрозы](THREAT-REGISTER.md#queue) · [Риски](RISK-REGISTER.md#queue) · [Свидетельства](verification/smb-import-queue-review.md#decision)

| Актив и цель | Угроза и риск | Пункты | Мера | [План проверок](requirements/SD-SMB-02.md#acceptance) |
|---|---|---|---|---|
| ASSET-SMB-05 → OBJ-SMB-05 | THR-SMB-08 → RISK-SMB-08 | .1, .3, .4, .6 | [Ранний отказ](verification/smb-import-queue-review.md#rejection) · Допуск и завершение | A-01–03, B-01–04, C-02 |
| ASSET-SMB-06 → OBJ-SMB-06 | THR-SMB-09 → RISK-SMB-09 | .2, .3, .6, .7 | [Владение файлом и восстановление](verification/smb-import-queue-review.md#ownership) | A-02, B-02–03, B-05, C-01–02 |
| ASSET-SMB-07 → OBJ-SMB-07 | THR-SMB-10 → RISK-SMB-10 | .1, .3, .5, .8 | FIFO источника и политика слияния | A-01, B-01–04, B-07–08, C-02 |
| ASSET-SMB-06/07 → OBJ-SMB-06/07 | THR-SMB-11 → RISK-SMB-11 | .4, .5 | [Ранний отказ](verification/smb-import-queue-review.md#rejection) · [Подтверждение записи](verification/smb-import-queue-review.md#receipt) | B-01, B-03–05, B-08 |
| ASSET-SMB-05/06 → OBJ-SMB-05/06 | THR-SMB-12 → RISK-SMB-12 | .6, .7 | SEC-LOG-1, OPS-10 | A-03, B-05, C-02 |
| ASSET-SMB-05/06 → OBJ-SMB-05/06 | THR-SMB-13 → RISK-SMB-13 | .7 | Повторный импорт и очистка | B-05, C-01 |
| ASSET-SMB-05/07 → OBJ-SMB-05/07 | THR-SMB-20 → RISK-SMB-20 | .1, .6, .8 | Привязка источника и сверка | B-06, B-08 |

<a id="copy"></a>
## [SD-SMB-03](requirements/SD-SMB-03.md#requirements)

[DFD](THREAT-MODEL.md#copy) · [STRIDE](THREAT-REGISTER.md#copy) · [RISK](RISK-REGISTER.md#copy) · [A/B/C](requirements/SD-SMB-03.md#acceptance) · [FIND](verification/smb-import-copy-review.md#decision)

| Актив и цель | Сценарий | Пункты | План проверок | Ревью |
|---|---|---|---|---|
| ASSET-SMB-08 → OBJ-SMB-08 | THR-SMB-14 → RISK-SMB-14 | .1 | A-01, B-01, C-01 | FIND-SMB-06 |
| ASSET-SMB-08 → OBJ-SMB-08 | THR-SMB-15 → RISK-SMB-15 | .2 | A-02, B-01 | FIND-SMB-07 |
| ASSET-SMB-09/10 → OBJ-SMB-09/10 | THR-SMB-16 → RISK-SMB-16 | .3, .6, .7 | A-03, B-02, B-04 | FIND-SMB-08 |
| ASSET-SMB-09 → OBJ-SMB-09 | THR-SMB-17 → RISK-SMB-17 | .4, .7 | A-04, B-03, B-05, C-01–02 | FIND-SMB-08 |
| ASSET-SMB-09 → OBJ-SMB-09 | THR-SMB-18 → RISK-SMB-18 | .5, .7 | A-05, B-02–05, C-02 | FIND-SMB-09 |
| ASSET-SMB-10 → OBJ-SMB-10 | THR-SMB-19 → RISK-SMB-19 | .6, .7 | B-04, C-02 | FIND-SMB-10 |
