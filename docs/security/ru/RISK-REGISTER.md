# Реестр рисков

[English version](../RISK-REGISTER.md)

<a id="smb-fetch"></a>
## Загрузка документов по SMB

Предварительные оценки [ревью](verification/smb-fetch-review.md) от 12.12.2026
по [матрице вероятности и последствий](../../conventions/ru/security-engineering-convention.md#risk).
Оба риска требуют снижения. Фактический остаточный риск не подтверждён.
Принятие владельцем проекта и [исключения](SECURITY-EXCEPTIONS.md) здесь не оформлены.

| Риск и владелец | [Угроза](THREAT-REGISTER.md#b2) | Текущая оценка и причина | Снижение и ожидаемый остаток |
|---|---|---|---|
| RISK-SMB-01 · приём | THR-SMB-01 | Medium × High = High. Даже при проверке числа байтов передача может остановиться. Заполнение общего тома может остановить несколько источников. Задержка отмены неизвестна. | Ограничить работу суммарно по попыткам и резервировать место до копирования. Low × High = Medium при подтверждении отмены, проверки места и восстановления между источниками. Пересмотреть при изменении хранилища или клиента. |
| RISK-SMB-02 · приём вместе с хранилищем | THR-SMB-02 | Low × Critical = High. При одном писателе частный каталог делает попадание неполного файла маловероятным. Ложное продление нарушило бы фундаментальную гарантию целостности. | Проверять файл до атомарного перемещения и отделить допуск. Даже с этими мерами осторожная оценка остаётся Low × Critical = High. До принятия остаточного риска перепроверить владение и свойства файловой системы. |

## Прежние оценки

Для исторических оценок Low/Medium/High сохранена исходная область.
Перед переходом на новую шкалу пересмотрите предпосылки. Состояние мер
проверяйте в [реестре](../../SECURITY-ENGINEERING.md). Решение о выпуске
определяет [релизная политика](../../ru/RELEASE-PROCESS.md).

| # | Остаточный риск | STRIDE | Risk | Disposition / запись |
|---|---|---|---|---|
| 1 | Исторический пробел в ограничении парсера | D | Medium | Закрыт в пределах [SRC-2](../../ru/KNOWN-ISSUES.md#src-2). Для других нагрузок требуется пересмотр. |
| 2 | CSV formula injection латентен по конфигу маркеров | T/E | Low для default profile | not applicable для shipped defaults; seam `SEC-OUT-1`/`OUT-2` |
| 3 | Maven dependencies/plugins не проверяются по independently trusted digest | T/E | Medium | reduce: `SEC-SCA-5` (Planned), механизм выбирается отдельным design spike |
| 4 | Нет систематического negative/fuzz-корпуса вокруг parsing/paths/manifests | T/D | Medium | reduce: `SEC-VER-3` (Planned) |
| 5 | Scheduled security-скан public repository может тихо отключиться | D | Low | candidate gate — backstop; project-owned monitoring Planned |
| 6 | Secret scanning не распознаёт все возможные форматы секретов | I | Medium | reduce: `SEC-CI-5` включён для поддерживаемых patterns; maintainer разбирает alerts и отзывает/ротирует раскрытые secrets |
| 7 | Ряд remote/config/host-контролей — Manual | T/I/E | Low–Medium | operator-owned; `SEC-OPS-3`, guides и release evidence |
| 8 | Release artifact не имеет signature/provenance | S/T/R | Medium | Planned Level 2; SHA-256 + trusted release channel — текущий контроль |
