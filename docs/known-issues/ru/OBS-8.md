---
id: OBS-8
---
# Результаты доставки и наблюдения

[English](../OBS-8.md) · [Реестр](../../ru/KNOWN-ISSUES.md#obs-8)

## Результат и подтверждения

E2 разделяет delivery/success observation и ограничивает fallback WARN RuntimeException; Error выходит наружу. Синтетический отказ провайдера не является production Logback incident. [Spring publisher](../../../adapters/adapter-events-spring/src/main/java/com/iocextractor/adapter/out/events/spring/SpringControlEventPublisher.java)
