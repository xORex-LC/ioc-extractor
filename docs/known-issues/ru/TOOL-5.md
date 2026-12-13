---
id: TOOL-5
---
# Расширение мутационных тестов

[English](../TOOL-5.md) · [Реестр](../../ru/KNOWN-ISSUES.md#tool-5)

## Проблема

PIT pilot намеренно domain-only; нет рассмотренной adoption matrix остальных production scopes

## Условия завершения

Отдельная test-quality работа или доказанный критичный assertion gap; критерии ниже

## Владение и ссылки

Качество тестов/владельцы модулей; [mutation pilot](../../ru/TESTING.md#диагностические-пилоты)

## Дополнительные условия

### Критерии расширения mutation для TOOL-5

Берите текущие production scopes из build configuration, не устаревшее число
21 модуля; TCK не входит в production mutation denominators. Начинайте с чистых
application/platform scopes; integration-heavy adapters/bootstrap не допускаются
по умолчанию. Для каждого scope
фиксируйте adopt/defer/reject, критичное поведение/потребителей тестов и причину.
Допущенные packages/consumers требуют воспроизводимых команд, HTML/XML reports,
commit/tree identity, отсутствия тихих пересечений/пробелов. Измеряйте время,
память, mutation/test-strength signal, NO_COVERAGE и шум survivors; каждому
survivor нужны владелец/disposition. Cadence/gates принимаются после стабильных
pilots и рассмотренной политики. Differential analysis решается отдельно,
включая корректность кеша и лицензирование; pilot не становится безусловной
оценкой каждого PR.
