# Матрица прослеживаемости требований безопасности

[English version](../TRACEABILITY-MATRIX.md)

Первый разбор охватывает [SD-SMB-01, редакция 1](requirements/SD-SMB-01.md#requirements).
От [активов и целей](SECURITY-OBJECTIVES.md) перейдите к [угрозам B2](THREAT-REGISTER.md#b2)
и [предварительным оценкам](RISK-REGISTER.md). [Карта реализации](requirements/SD-SMB-01.md#trace)
ведёт к коду и тестам. [Таблица проверок](requirements/SD-SMB-01.md#acceptance)
задаёт точные наблюдения для каждого пункта.

| Актив и цель | Угроза и риск | Пункты | Место применения мер | План проверок |
|---|---|---|---|---|
| ASSET-SMB-01 → OBJ-SMB-01 | THR-SMB-01 → RISK-SMB-01 | .1–.3, .6, .7 | Приложение, адаптеры SMB и рабочих областей | A-01–09, B-01–04, B-06–07, C-01–02 |
| ASSET-SMB-02 → OBJ-SMB-02 | THR-SMB-02 → RISK-SMB-02 | .1, .4–.7 | Частный каталог, допуск и SQLite | A-01–06, A-10, B-01–02, B-04–05, B-07 |
| ASSET-SMB-02/04 → OBJ-SMB-02/04 | THR-SMB-03 → RISK-SMB-03 | .4, допущение о писателях | Владелец inbox, OPS-12 | Проверить конкуренцию за одно имя отдельно от B-06 |
| ASSET-SMB-03 → OBJ-SMB-03 | THR-SMB-04 → RISK-SMB-04 | .4–.6, граница отказа | Журнал загрузки и подтверждения записи | B-04 до перемещения, отдельная сверка после него |
| ASSET-SMB-04 → OBJ-SMB-04 | THR-SMB-05 → RISK-SMB-05 | Условие поставки | SEC-DATA-4, владелец источника | Сверить роль поставщика, параметры сеанса и передачу закрытого файла |
| ASSET-SMB-04 → OBJ-SMB-04 | THR-SMB-06 → RISK-SMB-06 | Условие эксплуатации | SEC-OPS-3, SEC-LOG-1 | Сверить права и доступность диагностики по ролям |
| ASSET-SMB-01/03 → OBJ-SMB-01/03 | THR-SMB-07 → RISK-SMB-07 | Условие допуска для .7 | Владелец источника и журнал загрузки | [Сравнить совпадающие и разные ключи](verification/smb-fetch-review.md#identity). В B-01 ключи разные. |

[Результаты ревью](verification/smb-fetch-review.md#decision) · [Решения](../adr/README.md) · [Исключения](SECURITY-EXCEPTIONS.md)

Номера указывают необходимые проверки. Подтверждения частичные. FIND-SMB-01
по отмене на стенде и FIND-SMB-02 по отказу и восстановлению остаются открытыми. По остальным границам
зафиксированы исходные сценарии, разбор требований ещё предстоит.

<a id="queue"></a>
## SD-SMB-02 · [Черновик](requirements/SD-SMB-02.md#requirements)

[Активы](SECURITY-OBJECTIVES.md#queue) · [Угрозы](THREAT-REGISTER.md#queue) · [Риски](RISK-REGISTER.md#queue) · [Свидетельства](verification/smb-import-queue-review.md#decision)

| Актив и цель | Угроза и риск | Пункты | Мера | [План проверок](requirements/SD-SMB-02.md#acceptance) |
|---|---|---|---|---|
| ASSET-SMB-05 → OBJ-SMB-05 | THR-SMB-08 → RISK-SMB-08 | .1, .3, .4, .6 | Допуск и завершение | A-01–03, B-01–04, C-02 |
| ASSET-SMB-06 → OBJ-SMB-06 | THR-SMB-09 → RISK-SMB-09 | .2, .7 | Владение файлом | A-02, B-02–03, C-01 |
| ASSET-SMB-07 → OBJ-SMB-07 | THR-SMB-10 → RISK-SMB-10 | .1, .3, .5 | FIFO | A-01, B-01–04, C-02 |
| ASSET-SMB-06/07 → OBJ-SMB-06/07 | THR-SMB-11 → RISK-SMB-11 | .4, .5 | Подтверждение записи | B-01, B-03–04 |
| ASSET-SMB-05/06 → OBJ-SMB-05/06 | THR-SMB-12 → RISK-SMB-12 | .6, .7 | SEC-LOG-1, OPS-10 | A-03, B-05, C-02 |
| ASSET-SMB-05/06 → OBJ-SMB-05/06 | THR-SMB-13 → RISK-SMB-13 | .7 | Повторный импорт и очистка | B-05, C-01 |
