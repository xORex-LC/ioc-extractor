# SD-OUT-03 · Публикация SMB и доверие получателя

[English](../../verification/out-03-review.md) · [SD-OUT-03](../requirements/SD-OUT-03.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#out-03)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Публикация, транспорт и получатель

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#out-03) · [THREAT-REGISTER](../THREAT-REGISTER.md#out-03) · [RISK-REGISTER](../RISK-REGISTER.md#out-03)

4–6 · [Варианты решения](../requirements/SD-OUT-03.md#owners) · [Восстановление](../requirements/SD-OUT-03.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Синхронизация отключена, шаблон задаёт три попытки. publishAtomically загружает маркер последним, проверяет размеры, переименовывает и сверяет маркер. Его совпадение позволяет восстановить успех без проверки всех удалённых байтов.

[ArtifactPublishService](../../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/ArtifactPublishService.java), [JdbcPublishLedger](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcPublishLedger.java), [SmbFileTransport](../../../../adapters/adapter-transport-smb/src/main/java/com/iocextractor/adapter/out/transport/smb/SmbFileTransport.java), [PublishLedgerSliceRetentionGuard](../../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/PublishLedgerSliceRetentionGuard.java), [sync.md](../../../../docs/dev/sync.md)

Проверены пробный запуск, сбой после удалённой записи, устаревшие переходы и расхождения размеров или маркера на имитации. Эксплуатации проверить реальный ресурс и получателя.

[ArtifactPublishServiceTest](../../../../core/ioc-application/src/test/java/com/iocextractor/application/sync/ArtifactPublishServiceTest.java), [JdbcPublishLedgerIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcPublishLedgerIT.java), [SmbFileTransportIT](../../../../adapters/adapter-transport-smb/src/test/java/com/iocextractor/adapter/out/transport/smb/SmbFileTransportIT.java)

**FIND-OUT-31** · Medium · Публикация, транспорт и получатель · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#out-03) · [Условия возврата](../requirements/SD-OUT-03.md#acceptance)

**FIND-OUT-33** · Medium · Публикация, транспорт и получатель · Совпадение маркера не доказывает независимого происхождения и последней применённой получателем версии. [G05](coverage-review.md#g05) · [B-03, C-01](../requirements/SD-OUT-03.md#acceptance)

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **NOT VERIFIED**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
