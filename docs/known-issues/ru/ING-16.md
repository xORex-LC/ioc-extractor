---
id: ING-16
---
# Расхождение UTC и долговечного high-water

[English](../ING-16.md) · [Реестр](../../ru/KNOWN-ISSUES.md#ing-16)

## Проблема

**Partial · владелец: service coordination/canonical clock/operations.** Admission,
import retry, terminalization и retention progress теперь ограничивают timestamps
сохранённым `updatedAt`; обратный UTC больше не ломает эти переходы. Независимая
canonical safe-clock всё ещё отвергает небезопасный skew. Причина исторического
расхождения raw UTC/high-water не установлена; логи не доказывают перевод часов
хоста. Исходный отказ 2.061 s и последующие 2.073–2.363 s остаются историческими
неуспешными результатами.

## Условия завершения

Закрытие остатка: свидетельства clock/progress, disposition причины и нагрузочная
проверка принятой clock policy. Исправление координации не разрешает ослаблять
canonical safety. См. [ingestion](../../dev/ru/ingestion.md#receipts-и-повторы)
и [lifecycle](../../dev/ru/canonical-record-lifecycle.md).
