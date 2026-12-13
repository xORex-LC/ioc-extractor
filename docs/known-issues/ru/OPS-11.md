---
id: OPS-11
---
# Учёт источника при обнаружении

[English](../OPS-11.md) · [Реестр](../../ru/KNOWN-ISSUES.md#ops-11)

## Результат и подтверждения

ID источника входит в ключ детектора, in-flight и JDBC. Равные метаданные с параллельных endpoint дают отдельные файлы. Миграция v17 удаляет прежнюю историю без ID источника и сохраняет записи с ID. [Регрессия с перезапуском](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/RemoteFetchSourceIsolationIT.java) · [Переход](../../guides/ru/remote-storage-sync.md#переход-с-прежнего-журнала-fetch)
