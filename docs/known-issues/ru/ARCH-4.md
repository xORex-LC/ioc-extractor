---
id: ARCH-4
---
# Передача ошибок

[English](../ARCH-4.md) · [Реестр](../../ru/KNOWN-ISSUES.md#arch-4)

## Результат и подтверждения

E2 распознаёт Spring Error wrapper и передаёт исходный Error; проверены реальный annotated listener и прямой Error. Сервис владеет listeners/executors. [Events Spring](../../guides/ru/libraries/events-spring.md)
