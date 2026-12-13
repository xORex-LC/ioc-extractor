---
id: ING-9
---
# Относительные пути архива

[English](../ING-9.md) · [Реестр](../../ru/KNOWN-ISSUES.md#ing-9)

## Результат и подтверждения

Retention archive сохраняет относительные пути через baseDir вместо схлопывания имён. [тесты retention](../../../core/ioc-application/src/test/java/com/iocextractor/application/maintenance/RetentionServiceTest.java)
