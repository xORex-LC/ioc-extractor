---
id: ARCH-6
---
# Границы возможностей bootstrap и связность сборки

[English](../ARCH-6.md) · [Реестр](../../ru/KNOWN-ISSUES.md#arch-6)

## Проблема

**Deferred · владелец: архитектура bootstrap/composition.** 2026-11-18 владелец
перенёс `QUAL-BOOT-1` и связанный структурный рефакторинг за пределы 0.3.0.
Долг сохранён здесь независимо от временных релизных планов; версия реализации
и срок завершения не назначены.

Плоский composition package объединяет проверку конфигурации, processing,
storage, lifecycle, import, sync/export и health. Более существенная связь:
`IocRouterConfiguration` вызывает `AppConfig.artifactDefinitions/artifactPreparers`,
а `DataframeImportRuntimeConfiguration` — его identity/schema/allocator
factories. Preflight, compilers и router consumers используют общие
package-private типы. Эти связи затрудняют изоляцию изменений возможностей;
простой перенос файлов сохранит связность либо потребует расширить public visibility.

`ProcessingPolicyFingerprint.addValue` включает имена классов records и
идентичность компонентов. Перенос configuration records может изменить durable
policy identity при прежнем YAML. Сохраняйте существующие model FQCN и байты
fingerprint до отдельного compatibility решения. Это ограничение сопровождения
и relocation, не доказательство нового runtime-сбоя.

## Условия завершения

Возврат — выбранный срез сопровождения bootstrap либо изменение capability,
требующее этих границ. Закрытие выполняется отдельно проверяемыми изменениями:

- До relocation зафиксировать текущие fingerprint bytes, restart/admission
  behavior, Spring conditions/bean names и package-private collaborators.
- Использовать существующие catalogs/factories для выделения связной сборки
  artifact schema/identity/preparation из соседних configuration objects.
- Организовать cohesive capabilities с минимальной visibility и соответствующими
  тестами; health indicators оставить рядом со своей capability. Отделить moves
  от algorithm/public API/Maven boundary и fingerprint-version изменений.
- Проверить resource/reflection/Spring FQCN, lifecycle/recovery, затронутую
  документацию и обычные reactor/analyzer gates.

См. [AppConfig](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/AppConfig.java),
[router composition](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/IocRouterConfiguration.java),
[import composition](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/DataframeImportRuntimeConfiguration.java),
[fingerprint](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/ProcessingPolicyFingerprint.java)
и [карту bootstrap](../../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/README.md).
