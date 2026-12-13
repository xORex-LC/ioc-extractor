---
id: CODE-6
---
# Отложенное объединение механизмов и рефакторинг orchestration

[English](../CODE-6.md) · [Реестр](../../ru/KNOWN-ISSUES.md#code-6)

## Проблема

**Deferred · владельцы: сопровождающие capabilities ниже, координация через
code-health review.** 2026-11-18 владелец перенёс следующие предложенные
рефакторинги за пределы 0.3.0 из-за большого объёма реализации и повторной
квалификации. Findings остаются долгом; уменьшение analyzer counts не является
критерием приёмки. Scope конечный, не общий контейнер будущей уборки.
Организация bootstrap отдельно закреплена в [ARCH-6](../../ru/KNOWN-ISSUES.md#arch-6).

| Сохранённый intake / владелец | Оставшийся долг | Граница возврата и приёмки |
|---|---|---|
| `QUAL-CPD-14` / JDBC storage | Повторяемые schema-name index и ordered public-header knowledge | Общий package-private owner после characterization null/duplicate/order/error; reuse `JdbcSql`; сохранить SQL, transactions и migrations |
| `QUAL-CPD-16` / application lifecycle | Повторяемая unique/nonblank validation artifact catalogs в projection, history и reconciliation | Сравнить три contracts перед объединением; сохранить copy/order и разные invalid-input outcomes; cadence/work/clock owners остаются отдельными |
| `QUAL-CPD-08` / daemon lifecycle | Повторяемый shutdown/await/interrupt protocol при разных состояниях schedulers | Local stop helper после timeout/interruption/stop-versus-follow-up tests; timer/admission/cancellation остаются локальными; без универсального scheduler base |
| `QUAL-CPD-02/03` / IOC observability и bootstrap | Повторяемые diagnostic-summary fields и общая event metadata MDC | Объединить только общее mapping; сохранить handler-specific fields, восстановление scope и поведение отказов; application result types и IOC schema не попадают в reusable libraries |
| `QUAL-CPD-12` / CSV import | Повторяемое открытие parser/Reader stack для header/full read | Локальный owned scope после cleanup tests частичной инициализации; сохранить charset/separator/limit order, exception/cause/messages и consumer failures |
| `QUAL-PMD-03/04/06/14` / export, ingest, extraction и import composition | Длинные списки конструкторов смешивают явные ports и operational settings | Рассмотреть cohesive immutable settings при обосновании; сохранить validation; не вводить dependency bundle/builder только ради arity |
| `QUAL-PMD-01/02/05/07/10/11/15/16/17/19` / ingest, sync, import, storage и bootstrap | Сложные durable workflows и fingerprint serialization | Отдельная таблица поведения и characterization на метод, затем ограниченные typed/private steps; сохранить commit/recovery/idempotency, primary/suppressed failures и fingerprint bytes |

## Условия завершения

Возврат к выбранному срезу — изменение его capability либо отдельно принятая
итерация сопровождения. До изменения зафиксировать invariant, owner,
compatibility boundary и meaningful tests. Принятая enum/model duplication,
compatibility constructors и явная port wiring не становятся автоматически
новыми задачами. Отсрочка не меняет analyzer rules, suppressions, coverage floors,
test integrity checks и security-обязательства релиза. Runtime-дефекты сохраняют
свои ID и dispositions.

См. [storage](../../dev/ru/storage.md), [lifecycle](../../dev/ru/canonical-record-lifecycle.md),
[ingestion](../../dev/ru/ingestion.md), [observability](../../dev/ru/observability.md) и
[политику тестирования](../../ru/TESTING.md) для поведения, сохраняемого будущими срезами.
