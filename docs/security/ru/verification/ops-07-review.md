# SD-OPS-07 · Обновление, восстановление и удаление

[English](../../verification/ops-07-review.md) · [SD-OPS-07](../requirements/SD-OPS-07.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-07)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Сопровождающий выпуска и эксплуатация

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#ops-07) · [THREAT-REGISTER](../THREAT-REGISTER.md#ops-07) · [RISK-REGISTER](../RISK-REGISTER.md#ops-07)

4–6 · [Варианты решения](../requirements/SD-OPS-07.md#owners) · [Восстановление](../requirements/SD-OPS-07.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Локальное развёртывание блокирует активацию и настройку, архивирует остановленные БД и сохраняет по умолчанию пять завершённых копий. У установщика нет такого отката БД. Удаление сохраняет данные без явного purge.

[install.sh](../../../../packaging/install.sh), [deploy-local-root.sh](../../../../packaging/deploy-local-root.sh), [uninstall.sh](../../../../packaging/uninstall.sh), [README.md](../../../../packaging/README.md)

Стендовые сценарии проверяют порядок восстановления и сохранение прерванных комплектов. Тесты маркера отклоняют иного пользователя. Защита purge при сбое остановки не подтверждена.

[deploy-local-activation-test.sh](../../../../packaging/tests/deploy-local-activation-test.sh), [packaging-contract-test.sh](../../../../packaging/tests/packaging-contract-test.sh)

Проверка кода 13.12.2026 · `deploy-local-root.sh` (353–358, 384–386) сохраняет комплекты отката в `${PREFIX}/backups`. Даже при успешной остановке они входят в дерево, которое удаляет `uninstall.sh` (77–81). Скрипт не проверяет наличие пригодной для восстановления копии вне этого дерева. Удаление и восстановление на действующей установке не проводили.

**FIND-OPS-71** · High · Сопровождающий выпуска и эксплуатация · Подтверждённое расхождение по .2 в uninstall.sh, строки 67–81. Скрипт допускает очистку с верным маркером после ошибки остановки. Возможна потеря рабочего состояния. До удаления независимо подтвердить остановку и резервную копию. Исключить автоматическое полное удаление до исправления и проверок B-02 и C-01. [Результаты проверки](service-review.md#ops-07) · [Условия возврата](../requirements/SD-OPS-07.md#acceptance)

<a id="decision"></a>
## 6 и 9. Частичное согласование требований

2026-12-13 · Владелец проекта [согласовал пункт .2](../requirements/SD-OPS-07.md#history) (MUST · High). Пункт .1 открыт.

Design Gate · **FAIL · SD-OPS-07.2**. FIND-OPS-71 открыт до исправления на этапе устранения несоответствий SSDLC и проверок [B-02 и C-01](../requirements/SD-OPS-07.md#acceptance). Владелец не принимал [RISK-OPS-72](../RISK-REGISTER.md#ops-07). Исключение, слияние и выпуск не согласованы.
