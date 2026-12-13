# SD-STATE-01 · Каноническая запись

[English](../../requirements/SD-STATE-01.md) · [Ревью](../verification/state-01-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-01)

| Поле | Значение |
| --- | --- |
| Проект | Черновик · 2026-12-13 · SI-2 · 6899d35d |
| Владелец всех пунктов | Хранение и обработка |
| Основания | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#state-01) · [RISK-REGISTER](../RISK-REGISTER.md#state-01) |
| Состояние | Ревью действующего пути. Исключения и изменения API не предложены. |

<a id="scope"></a>
## 1. Область

B1 B5 B6 · CLI extract или демон → запись документа по артефактам. Импорт демона, включая допущенный повтор → единая транзакция. Оба пути ведут в SQLite и E1/E2. CLI validate и status не выполняют продвижение.

<a id="requirements"></a>
## 2. Гарантии

| Пункт | Обязательство | Риск | Ожидаемый результат |
| --- | --- | --- | --- |
| SD-STATE-01.1 | DATA · MUST · High | RISK-STATE-11 | JDBC связывает значения, проверяет имена и отклоняет неоднозначный ключ до изменения. |
| SD-STATE-01.2 | REC · MUST · Critical | RISK-STATE-12 | Писатель выдаёт только зафиксированные изменения и исключает успех неполного плана. |

<a id="owners"></a>
## 3. Ответственность и выбор

Владельцу хранения сохранить разные границы записи либо оценить длительные блокировки единой транзакции документа.

<a id="failure"></a>
## 4. Отказ и восстановление

Откатывать сбойные транзакции. Резервирование ID допускает пропуски. Восстанавливать записанные части документа через P2.

<a id="trace"></a>
## 5. Реализация и подтверждения

| Пункт | Мера или зависимость | Связанные тесты | Открытые случаи |
| --- | --- | --- | --- |
| .1 | [JdbcCanonicalArtifactRepository](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalArtifactRepository.java), [JdbcSql](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcSql.java), [JdbcCanonicalMatchPlanner](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalMatchPlanner.java) | [SqlTrustBoundaryTest](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/SqlTrustBoundaryTest.java) | B-01, C-01 |
| .2 | [JdbcCanonicalLifecycleWriter](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalLifecycleWriter.java), [JdbcCanonicalImportWriter](../../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriter.java) | [JdbcCanonicalLifecycleWriterIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalLifecycleWriterIT.java), [JdbcCanonicalImportWriterContractIT](../../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriterContractIT.java) | B-02, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-01) · [Меры, тесты и ограничения](../verification/state-01-review.md#evidence)

<a id="acceptance"></a>
## 6. Проект приёмочных проверок

| Проверка | Пункт | Действие и результат |
| --- | --- | --- |
| B-01 | .1 | Сверить текст с кавычками после чтения. При неверной колонке или неоднозначности проверить отказ, неизменность схемы и прочих ключей. Составить перечень семейств запросов обеих БД, включая схему, миграции, журналы, здоровье и диагностику. Для каждого имени и типа SQL подтвердить закрытый набор допустимых вариантов, для внешнего значения — связывание. Проверить отказ до выполнения при недопустимой структуре. |
| B-02 | .2 | Прервать последний артефакт. Сохранить ранее записанные части документа. До фиксации импорта исключить строки и квитанцию. Повторить и сверить ID. Проверить происхождение и квитанции на отсутствие дублей. Допустить пропуски зарезервированных ID. После восстановления сверить происхождение, TTL, ревизии и однократность эффекта каждой принятой операции. |
| C-01 | Все | Эксплуатация проверяет конкурентных писателей на отдельном томе. После восстановления сверяет строки с квитанциями. |

<a id="release"></a>
## 7. Выпуск и CI

[Решение](../verification/state-01-review.md#decision) · [Правила проверки](../verification/service-review.md#gates)

<a id="history"></a>
## 8. История

2026-12-13 · Первый проект. Пересмотреть при изменении потока, полномочий, поведения зависимостей или условий восстановления.
