# SD-OPS-03 · Общая политика SMB

[English](../../verification/ops-03-review.md) · [SD-OPS-03](../requirements/SD-OPS-03.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-03)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Транспорт и эксплуатация

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#ops-03) · [THREAT-REGISTER](../THREAT-REGISTER.md#ops-03) · [RISK-REGISTER](../RISK-REGISTER.md#ops-03)

4–6 · [Варианты решения](../requirements/SD-OPS-03.md#owners) · [Восстановление](../requirements/SD-OPS-03.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Обе фабрики вызывают authenticate до connectShare. SEC-DATA-4 по умолчанию требует required с проверкой SMB3 и shouldEncryptData. preferred и disabled допускают ослабление.

[SmbjShareClientFactory](../../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbjShareClientFactory.java), [SmbjChangeNotifySessionFactory](../../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbjChangeNotifySessionFactory.java), [SmbSessionPool](../../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbSessionPool.java), [remote-storage-sync.md](../../../../docs/guides/remote-storage-sync.md)

Тесты фабрик проверяют отказ без шифрования и обработку таймаута уведомления. SmbEncryptionContractIT требует сервера. Эксплуатации отдельно проверить идентичность узла и ACL.

[SmbjShareClientFactoryTest](../../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbjShareClientFactoryTest.java), [SmbjChangeNotifySessionFactoryTest](../../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbjChangeNotifySessionFactoryTest.java), [SmbEncryptionContractIT](../../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbEncryptionContractIT.java)

**FIND-OPS-31** · Medium · Транспорт и эксплуатация · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#ops-03) · [Условия возврата](../requirements/SD-OPS-03.md#acceptance)

**FIND-OPS-33** · Medium · Транспорт и эксплуатация · Проверка шифрования сама по себе не подтверждает настройки разрешения имён, сетевого экрана, привязку узла и смену полномочий. [G05](coverage-review.md#g05) · [B-03, C-01](../requirements/SD-OPS-03.md#acceptance)

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **FAIL · RISK-OPS-32**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
