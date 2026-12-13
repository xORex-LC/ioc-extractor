---
id: ING-17
---
# Сравнение конечного состояния

[English](../ING-17.md) · [Реестр](../../ru/KNOWN-ISSUES.md#ing-17)

## Результат и подтверждения

Эквивалентный terminal CAS принимает только неизменные authority/evidence и проверяет registration даже при finalized retry. Регрессии и записанный исправленный прогон 100 DOCX подтверждают закрытие; неуспешные load windows остаются неуспешными. [тесты completion](../../../core/ioc-application/src/test/java/com/iocextractor/application/ingest/admission/DocumentAdmissionCompletionTest.java) [история](../../dev/ru/native-capacity.md)
