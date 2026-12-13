---
id: OBS-7
---
# Приоритет ошибок наблюдателя

[English](../OBS-7.md) · [Реестр](../../ru/KNOWN-ISSUES.md#obs-7)

## Результат и подтверждения

E2 сохраняет publication failure основной, distinct observer failure — suppressed, включая self/suppression-disabled случаи. [Spring publisher](../../../adapters/adapter-events-spring/src/main/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisher.java)
