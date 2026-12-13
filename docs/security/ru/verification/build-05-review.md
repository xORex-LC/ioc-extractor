# SD-BUILD-05 · Публикация библиотек и восстановление

[English](../../verification/build-05-review.md) · [SD-BUILD-05](../requirements/SD-BUILD-05.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#build-05)

1 · Ретроспективное ревью действующих мер · SI-2 · 2026-12-13 · 6899d35d · Владельцы выпусков библиотек

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#build-05) · [THREAT-REGISTER](../THREAT-REGISTER.md#build-05) · [RISK-REGISTER](../RISK-REGISTER.md#build-05)

4–6 · [Варианты решения](../requirements/SD-BUILD-05.md#owners) · [Восстановление](../requirements/SD-BUILD-05.md#failure)

<a id="evidence"></a>
## 7–8. Источники и проверка

Процесс использует LIBRARY PUBLISHING и сохраняет signed-library до записи в репозиторий. Возобновление выбирает данные по ID запуска. read_bundle проверяет identity.json и состав файлов. Адаптер событий требует соответствующего ядра. Потребитель отдельно проверяет удалённые артефакты.

[library-publication.yml](../../../../.github/workflows/library-publication.yml), [library-publication.py](../../../../tools/ci/library-publication.py), [library-api.py](../../../../tools/ci/library-api.py), [library-api-baselines.json](../../../../tools/ci/library-api-baselines.json)

Фикстуры проверяют изменения байтов, лишние файлы и несоответствие компонента. Проверки API охватывают несовместимость. Владельцам подтвердить защиту среды, реальные байты и потребление.

[library-publication-test.py](../../../../tools/tests/library-publication-test.py), [library-api-test.py](../../../../tools/tests/library-api-test.py)

**FIND-BUILD-51** · Medium · Владельцы выпусков библиотек · Подтверждён пробел в свидетельствах. Пределы проверок указаны выше. [Результаты проверки](service-review.md#build-05) · [Условия возврата](../requirements/SD-BUILD-05.md#acceptance)

<a id="decision"></a>
## 6 и 9. Ожидается решение

Design Gate · **FAIL · RISK-BUILD-51**. До утверждения рассмотреть открытое замечание и остаточные оценки.

Решения по рискам остаются за владельцем проекта. Слияние и выпуск не оценивались.
