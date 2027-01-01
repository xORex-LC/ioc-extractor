"""Bilingual passage locators for SMB, document, CSV and persistence reviews.

Each entry names the subject of an observation or its context. The source
owns the facts, any verdict and the version that was actually checked.
"""


from review_sections import Passage, Span


_PREVIEW = (
    ("Rows and CSV contents stable", "Legacy rows with activation refused",
     "Explicitly authorised legacy retirement", "Three projections changed",
     "missing masks CSV was restored", "No preview IOC was committed"),
    ("Строки и содержимое CSV сохранились", "Активация с отказом при старых записях",
     "Явно разрешённое завершение старых записей", "При переносе истёкших строк",
     "Отсутствующий CSV масок воссоздан", "IOC пробного документа"))

_RESTART = (
    ("Each case then started two fresh JVMs", "Write failed before `import_commit`",
     "Service acknowledgement failed after commit", "Registration acknowledgement failed",
     Span("All four cases reached SUCCEEDED", require=("deadlines", "second restart"))),
    ("дважды запускали новую JVM", "Ошибка до записи `import_commit`",
     "Ошибка подтверждения в служебной БД", "Ошибка подтверждения регистрации",
     Span("Во всех четырёх случаях", require=("сроки действия", "Второй перезапуск"))))


_HELD_VERSION = (
    (Span("held version 10", require=("Two local JVMs", "A barrier")),
     Span("a stale version returned 1", start="a stale version", stop="Named status"),
     Span("In the race one command succeeded", require=("version 11 retained rank 1", "parser retry")),
     Span("advanced the hold first", stop="A successful command", require=("newer reason survived",))),
    (Span("версии 10 удержанной заявки", require=("Две локальные JVM", "дождались друг друга")),
     Span("устаревшая версия вернули 1", start="устаревшая версия", stop="Статус по ID"),
     Span("В гонке одна команда прошла", require=("версия 11 сохранила ранг 1", "повторной попытки парсера")),
     Span("первой обновила удержание", stop="Успех команды", require=("новая причина сохранилась",))))

_REPLAY_CHILD = (
    Span("It left a child in CLAIMING", start="An independent replay check", require=("without a retained unit",)),
    Span("Дочерняя поставка осталась в CLAIMING", start="В отдельной проверке",
         require=("без сохранённых файлов",)))

_COPY_RECOVERY = (
    (Span("Eleven local cases", start="Eleven local cases", stop="Simulated SMB also",
          require=("synthetic 13-byte file", "Each source type")),
     Span("Complete file published before", stop="Simulated SMB performed",
          require=("ID and sequence", "SHA-256", "one pin event"))),
    (Span("11 локальных сценариев", start="В [проверке S2]", stop="Для имитации SMB",
          require=("из 13 байт", "каждого типа источника")),
     Span("Полная копия опубликована до", stop="В имитации SMB",
          require=("ID и номер поставки", "SHA-256", "одно событие закрепления"))))

# S3 records one transfer on restart. The two-attempt trial in the next
# row says nothing about cleanup on restart, even at final inspection.
_PUBLISHED_COPY = (
    Span("Complete file published before either CLAIMED or SNAPSHOT_PINNED |",
         require=("On both paths recovery retained the ID and sequence, pinned the expected size and SHA-256",
                  "and emitted one pin event across all passes.", "performed one rename and one download.")),
    Span("Полная копия опубликована до перехода в CLAIMED либо до SNAPSHOT_PINNED |",
         require=("На обоих путях при восстановлении сохранились ID и номер поставки, закреплены ожидаемый размер",
                  "и SHA-256. За все проходы поступило одно событие закрепления.",
                  "было одно переименование и одно скачивание.")))

_DRY_RUN = (
    Span("Dry run created no business rows, receipts or registrations.",
         start="The packaged CLI", stop="The uninterrupted control",
         require=("read synthetic HTML in isolated directories with fixed 12-hour validity and ordered registration.",)),
    Span("При `--dry-run` не появилось бизнес-строк, квитанций и регистраций.",
         start="В изолированных каталогах", stop="Контрольный запуск",
         require=("на синтетическом HTML с регистрацией порядка и сроком действия 12 часов.",)))

_TRANSFER = (
    Span("Interruptions after atomic transfer", stop="With a 64-byte trial limit",
         require=("after copying but before pinning", "one delivery ID", "registration order")),
    Span("Обе базы SQLite открывали", stop="При пробном лимите",
         require=("после копирования до закрепления", "ID поставки", "порядок регистрации")))

_WRITER = (
    Span("An injected failure after commit", stop="Other cases check",
         require=("PROMOTING", "one IOC row and one receipt")),
    Span("После имитации сбоя сразу после фиксации", stop="Отдельно проверены",
         require=("PROMOTING", "одна строка IOC и одна квитанция")))

_TWO_DATABASES = (
    Span("B-04 partial evidence", stop="`JdbcCanonicalImportWriterContractIT`",
         require=("before and after canonical commit", "one `import_commit`", "validity deadlines",
                  "without the stage", "unavailable receipt store")),
    Span("Частичная проверка B-04", stop="В `JdbcCanonicalImportWriterContractIT`",
         require=("до и после канонической фиксации", "одна квитанция `import_commit`", "сроки действия",
                  "без промежуточного набора строк", "недоступном хранилище квитанций")))

_G01_DOCUMENT = (
    Span("[D1 B-03]", stop="| Complete D1", require=("stopping before hashes", "one complete receipt")),
    Span("[D1 B-03]", stop="| Довести D1", require=("остановка перед записью хешей", "одна полная квитанция")))

_G01_DEADLINES = (
    Span("[P1 B-02]", stop="| Exercise competing writers", require=("12 hours", "No repeat confirmation")),
    Span("[P1 B-02]", stop="| Проверить конкурирующих писателей", require=("12 часов", "Повторного подтверждения не было")))

_G01_IMPORT = (
    Span("[C3 B-02]", stop="Combine registration",
         require=("Before commit", "reused the receipt", "slot 7", "12-hour deadlines", "without ordered registration")),
    Span("[C3 B-02]", stop="Совместить регистрацию",
         require=("До фиксации", "использовало квитанцию", "слот 7", "срока в 12 часов", "без регистрации порядка")))

_PLAN_CONFLICT = (
    Span("conflicting JDBC plan token", stop="With the dataframe pool closed",
         require=("hashes stayed absent", "STARTED", "allowed completion")),
    Span("несовпадении идентификатора плана", stop="При закрытом пуле",
         require=("хешей не было", "STARTED", "позволил завершить работу")))

_RECEIPT_RECOVERY = (
    Span("import stayed PROMOTING", start="With the dataframe pool closed", stop="| Verify mixed recovery",
         require=("A readable absence", "Matching proof prevented another")),
    Span("импорт остался в PROMOTING", start="При закрытом пуле", stop="| Проверить совместное восстановление",
         require=("отсутствие квитанции", "Совпавшая квитанция исключила повторную")))

_IMPORT_RESTART = (
    (Span("at `STAGED`", require=("before any canonical receipt", "both databases", "A new JVM")),
     Span("The single receipt", stop="[G01]", require=("two accepted masks", "12-hour", "one pre-commit restart"))),
    (Span("в состоянии `STAGED`", require=("до появления квитанции", "обеими БД", "Новая JVM")),
     Span("В единственной квитанции", stop="Задержка подтверждения",
          require=("двух принятых масок", "12 часов", "один перезапуск до фиксации"))))


def _paired(*parts):
    """Keep the same ordered subchecks in both editions of a shared comparison."""
    return tuple(zip(*parts, strict=True))


# Observations outside the numbered case headings.
EPISODES = {
    ("SMB-PILOT-REVIEW", "g06"): (
        # A document allocation was released on close. The harness removed
        # the empty destination. No recovery through daemon ingestion was shown.
        Passage("SMB-01.B-06", (3, 6),
                ("A local harness used three workers", "waiting thread was interrupted", "document call returned",
                 "Next operation |", "The deadline initiated cancellation",
                 Span("Two JVMs shared the document", require=("reservation became available again after close",)),
                 Span("CSV cancellation", start="Still missing are")),
                ("три потока", "Общий срок 200 мс", "отпустил CSV", "Следующая операция",
                 "Срок запустил отмену", Span("Две JVM использовали один корень",
                                              require=("удалось занять повторно",)),
                 Span("отмена CSV", start="Остаются суммарные"))),
        # The completed snapshot lost its partial. The cancellation signal
        # was for a waiting document operation, not the CSV writer.
        Passage("SMB-03.B-05", (5, 7),
                ("A local harness used three workers", "waiting thread was interrupted", "document call returned",
                 Span("Next operation |", require=("its partial was gone",)),
                 "The deadline initiated cancellation", "Two JVMs shared the document",
                 Span("CSV cancellation", start="Still missing are")),
                ("три потока", "Общий срок 200 мс", "отпустил CSV",
                 Span("Следующая операция", require=("промежуточный файл исчез",)),
                 "Срок запустил отмену", "Две JVM использовали один корень",
                 Span("отмена CSV", start="Остаются суммарные")))),
    ("SD-SMB-02", "finding-12"): (
        Passage("SMB-02.B-05", (7,), "Isolated SQLite 3.45.1", "В изолированной SQLite 3.45.1",
                deviations=("FIND-SMB-12",)),),
    ("SD-SMB-02", "current-evidence"): (
        Passage("CSV-04.B-03", (3,), "2 s and then 0 s at the deadline", "2 с, затем 0 с в момент"),
        Passage("CSV-04.B-02", (2,), *_REPLAY_CHILD),
        Passage("SMB-02.B-05", (7,), (_REPLAY_CHILD[0], "check stopped before cleanup"),
                (_REPLAY_CHILD[1], "Проверку остановили до очистки"))),
    ("SD-SMB-02", "targeted"): (
        Passage("SMB-02.B-03", (2,), ("A collision stops the claim", "A claimed destination survives"),
                ("захват останавливается до скачивания", "существующий объект сохранён")),
        Passage("CSV-01.B-01", (1,), Span("A claimed destination survives", require=("LocalManagedImport",)),
                Span("существующий объект сохранён", require=("LocalManagedImport",))),
        Passage("SMB-02.B-04", (5,), *_WRITER),
        Passage("CSV-03.B-02", (2,), *_WRITER),
        Passage("STATE-01.B-02", (2,), *_WRITER),
        Passage("STATE-02.B-01", (1,), *_WRITER)),
    ("SD-SMB-02", "residual"): (
        Passage("SMB-02.B-03", (1, 2), "B-03 partially failed", "B-03 частично не пройдена",
                deviations=("FIND-SMB-13",), affected=2),
        Passage("CSV-01.B-01", (1,),
                (Span("local files or a simulated SMB share", start="Local checks used"),
                 Span("Both adapters stopped", start="Both adapters", require=("`CLAIMED`", "pinned it at the deadline"))),
                (Span("с локальными файлами или имитацией SMB", start="В проверке участвовали"),
                 Span("Оба адаптера остановились", start="Оба адаптера",
                      require=("`CLAIMED`", "в момент наступления срока снимок закрепился")))),
        Passage("SMB-02.B-04", (5,), *_TWO_DATABASES),
        Passage("CSV-03.B-02", (2,), *_TWO_DATABASES),
        Passage("STATE-01.B-02", (2,), *_TWO_DATABASES),
        Passage("STATE-02.B-01", (1,), *_TWO_DATABASES)),
    ("SD-SMB-03", "residual"): (
        Passage("CSV-01.B-01", (1,), *_COPY_RECOVERY),
        Passage("SMB-02.B-04", (1,), *_COPY_RECOVERY),
        Passage("SMB-03.B-04", (6,), *_PUBLISHED_COPY)),
    ("SD-DOC-01", "residual"): (
        Passage("DOC-01.B-01", (4,), *_DRY_RUN),
        Passage("DOC-01.B-03", (5,),
                (Span("The uninterrupted control returned 0 and completed five artifacts.",
                      start="The uninterrupted control"),
                 Span("A handled write failure before hashes returned 1.",
                      require=("SQLite retained three artifact commits", "three of five entries in a `STAGING` receipt")),
                 Span("again on identical bytes returned 0 with a new ID and rank 2.",
                      require=("The old receipt stayed incomplete.", "The new one covered all five artifacts."))),
                (Span("Контрольный запуск завершил пять артефактов и вернул код 0.",
                      start="Контрольный запуск"),
                 Span("При обработанной ошибке записи перед hashes команда вернула 1.",
                      require=("В SQLite остались три зафиксированных артефакта", "три записи из пяти в квитанции `STAGING`")),
                 Span("на тех же байтах вернул 0 с новым ID и рангом 2.",
                      require=("Прежняя квитанция осталась неполной.", "Новая охватила пять артефактов.")))),
        Passage("DOC-05.B-03", (2,), *_DRY_RUN)),
    ("SD-DOC-02", "residual"): (
        Passage("DOC-02.B-01", (1,), *_HELD_VERSION),
        Passage("STATE-02.B-02", (2,), *_HELD_VERSION),
        Passage("DOC-02.B-02", (2,),
                (Span("an empty queue returned 0", stop=" and a stale version", require=("An unknown ID",)),
                 Span("Named status matched the head", start="returned 1.", require=("budget",))),
                (Span("пустая очередь дала код 0", stop=" и устаревшая версия", require=("неизвестный ID",)),
                 Span("Статус по ID совпал", start="вернули 1.", require=("параметры лимита",))))),
    ("SD-DOC-02", "access"): (
        Passage("DOC-02.B-02", (2,), "packaged CLI reported an empty queue", "CLI показал пустую очередь",
                deviations=("FIND-DOC-22",)),),
    ("SD-DOC-03", "residual"): (
        Passage("DOC-03.B-01", (1,), "Both scanner modes excluded", "В обоих режимах сканирования"),
        Passage("DOC-03.B-02", (2,), "Each of eight cases", "В каждом из восьми опытов")),
    ("SD-DOC-03", "disposition"): (
        Passage("DOC-03.B-03", (3,), ("With JDBC one finished and seven remained",
                                       Span("past the held head", require=("restart", "The hold persisted"))),
                ("В файловом журнале все восемь",
                 Span("обойти удержанную голову очереди", require=("перезапуска", "Удержание сохранилось"))),
                deviations=("FIND-DOC-33",)),
        Passage("DOC-01.B-02", (5,), Span("A third launch was refused", start="A separate restart"),
                Span("До третьего запуска дело не дошло", start="В отдельной проверке перезапуска"))),
    ("SD-DOC-04", "local"): (
        Passage("DOC-04.B-01", (1,), "The same synthetic domain", "У одного и того же тестового домена"),
        Passage("DOC-04.B-02", (2,), "Five token positions", "пять положений токена")),
    ("SD-DOC-05", "policy"): (
        Passage("DOC-05.B-01", (1,), Span("B-01 rejected an unknown plan", stop="[CamelRuntimeLifecycleTest]"),
                Span("В B-01 неизвестный план", stop="[CamelRuntimeLifecycleTest]")),
        Passage("DOC-05.B-02", (2,), ("B-02 used the real worker", Span("A subsequent clean run", stop="Partial commits")),
                ("В B-02 работали", Span("Следующий штатный запуск", stop="Частичные изменения"))),
        Passage("DOC-01.B-01", (4,),
                (Span("B-02 used the real worker", stop="Repeating with one detail", require=("fail-fast", "FATAL")),
                 Span("no projection was requested", stop="The injected FATAL", require=("revisions", "wrote both masks"))),
                (Span("В B-02 работали", stop="Повтор с единственным", require=("fail-fast", "FATAL")),
                 Span("вызовов проекции не было", stop="Подстановка FATAL", require=("ревизии", "записал обе маски"))))),
    ("SD-DOC-05", "preview"): (
        Passage("DOC-05.B-03", (2, 3), *_PREVIEW, deviations=("FIND-DOC-53",)),
        Passage("DOC-01.B-01", (4,), *_PREVIEW),
        Passage("STATE-04.B-02", (2,),
                (Span("Legacy rows with activation refused", require=("Exit 1", "Old rows and projections remained")),
                 Span("Explicitly authorised legacy retirement", require=("Exit 0", "moved to history"))),
                (Span("Активация с отказом при старых записях", require=("Код 1", "Прежние строки и проекции сохранились")),
                 Span("Явно разрешённое завершение старых записей", require=("Код 0", "Строки перешли в историю"))))),
    ("SD-CSV-01", "local"): (
        Passage("CSV-01.B-01", (1,),
                (_TRANSFER[0], "Recovery in B-01 violates"), (_TRANSFER[1], "В B-01 служба нарушает"),
                deviations=("FIND-SMB-13",)),
        Passage("CSV-01.B-02", (2,), Span("63 and 64 bytes", start="With a 64-byte trial limit"),
                Span("63 и 64 байта", start="При пробном лимите")),
        Passage("SMB-02.B-04", (1,), *_TRANSFER),
        Passage("SMB-02.B-03", (2,),
                Span("Recovery in B-01 violates", require=("`CLAIMING`", "preserved both", "automatically at the deadline")),
                Span("В B-01 служба нарушает", require=("`CLAIMING`", "сохранил оба", "автоматически закрепила")),
                deviations=("FIND-SMB-13",))),
    ("SD-CSV-01", "queue"): (
        Passage("CSV-01.B-02", (2,), "Processing in B-02 violates", "В B-02 служба нарушает",
                deviations=("FIND-SMB-03",)),
        Passage("SMB-02.B-01", (1,),
                Span("A 65-byte delivery", require=("second local source", "after reopening", "without a receipt")),
                Span("Поставка в 65 байт", require=("Второй локальный источник", "после перезапуска", "без квитанции")),
                deviations=("FIND-SMB-03",))),
    ("SD-CSV-02", "local"): (
        # Per-case fragments mention their own inputs. The mixed cohorts
        # and their totals are quoted once at the level of the protocol.
        Passage("CSV-02.B-01", (1,),
                (Span("reordered or aliased headers", stop=", quoted separator"),
                 Span("two matching plans", stop=", malformed UTF-8", require=("missing header",)),
                 Span("duplicate headers", start="duplicate headers", stop=", malformed encoding"),
                 Span("without masks or commit receipts", start="ended `REJECTED`", stop="This covers")),
                (Span("Обычные заголовки, перестановка", stop=", поле с разделителем"),
                 Span("два подходящих плана", stop=", неверный UTF-8", require=("пропущенный заголовок",)),
                 Span("дубликатом заголовка", start="с дубликатом заголовка", stop=", ошибкой кодировки"),
                 Span("без масок и квитанций", start="завершились как `REJECTED`", stop="Структурный отказ"))),
        Passage("CSV-02.B-02", (2,),
                (Span("1,048,576 ASCII", start="quoted separator", stop=" | "),
                 Span("malformed UTF-8", start="malformed UTF-8", stop=" | ", require=("short or extra",)),
                 Span("either width error", start="malformed encoding",
                      require=("without masks or commit receipts", "next valid delivery"))),
                (Span("1 048 576 символов ASCII", start="поле с разделителем", stop=" | "),
                 Span("неверный UTF-8", start="неверный UTF-8", stop=" | ", require=("нехватка или избыток",)),
                 Span("нарушений ширины", start="ошибкой кодировки",
                      require=("без масок и квитанций", "Следующая корректная поставка"))))),
    ("SD-CSV-02", "preview"): (
        Passage("CSV-02.B-01", (1,),
                (Span("`import validate` returned 0", stop=" and short input", require=("3 for ambiguous",)),
                 Span("matched the daemon", start="The accepted fingerprint"),
                 Span("Five checks on the copy", require=("one after expiry", "all five CSV hashes"))),
                (Span("`import validate` вернул 0", stop=" и короткой строке", require=("3 при неоднозначности",)),
                 Span("совпал с результатом демона", start="Отпечаток принятого контракта"),
                 Span("Пять проверок на копии", require=("одна после истечения", "хеши всех пяти CSV")))),
        Passage("CSV-02.B-02", (2,),
                (Span("`import validate` returned 0", stop="ambiguous and", require=("3 for",)),
                 Span("short input", start="short input", stop="The accepted fingerprint"),
                 Span("Logical dumps of both SQLite", start="Logical dumps of both SQLite")),
                (Span("`import validate` вернул 0", stop="неоднозначности и", require=("3 при",)),
                 Span("короткой строке", start="короткой строке", stop="Отпечаток принятого контракта"),
                 Span("Логические дампы обеих баз", start="Логические дампы обеих баз")))),
    ("SD-CSV-02", "g03"): (
        Passage("CSV-02.B-01", (1,),
                (Span("contract fingerprint and row counts", start="With valid configurations"),
                 Span("Before admission, preview", stop="[Starting the CLI]",
                      require=("input bytes unchanged", "created no delivery", "SQLite headers changed"))),
                (Span("совпали отпечаток контракта", start="Во всех допустимых конфигурациях"),
                 Span("До приёма проверка", stop="[Запуск CLI]",
                      require=("сохранила исходные байты", "поставок, квитанций", "заголовки SQLite изменились")))),
        Passage("CSV-02.C-01", (),
                (Span("identical bytes", require=("host-masks-v1", "no import delivery or receipt")),
                 "Four values began with", "2 / 5 | `COMPLETED_WITH_ERRORS`", "7 / 0 | `SUCCEEDED`",
                 "Before admission, preview", Span("retained all seven original rows", stop="[Publication]"),
                 "did not exercise a spreadsheet"),
                (Span("одинаковыми байтами", require=("host-masks-v1", "Поставок и квитанций импорта нет")),
                 "В четырёх значениях после", "2 / 5 | `COMPLETED_WITH_ERRORS`", "7 / 0 | `SUCCEEDED`",
                 "До приёма проверка", Span("В обоих вариантах `accept-valid`", stop="[Публикация]"),
                 "Табличные программы, живую доставку")),
        Passage("CSV-02.B-03", (3,),
                ("Four values began with", "2 / 5 | `COMPLETED_WITH_ERRORS`", "2 / 5 | `REJECTED`",
                 "7 / 0 | `SUCCEEDED`", "Before admission, preview",
                 Span("retained all seven original rows", stop="We checked membership")),
                ("В четырёх значениях после", "2 / 5 | `COMPLETED_WITH_ERRORS`", "2 / 5 | `REJECTED`",
                 "7 / 0 | `SUCCEEDED`", "До приёма проверка",
                 Span("В обоих вариантах `accept-valid`", stop="Сверили состав"))),
        Passage("OUT-01.B-02", (2,), ("Four values began with", "7 / 0 | `SUCCEEDED`",
                Span("independent strict CSV parser", start="An independent", stop="We checked membership"),
                "did not exercise a spreadsheet"),
                ("В четырёх значениях после", "7 / 0 | `SUCCEEDED`",
                 Span("Независимый строгий разбор", start="Независимый строгий разбор", stop="Сверили состав"),
                 "Табличные программы, живую доставку")),
        Passage("OUT-02.B-01", (1,),
                Span("manifest digest against `_SUCCESS`", start="An independent strict CSV parser",
                     stop="[Publication]", require=("`reputation-lists` slice", "membership, artifact hashes")),
                Span("хеш манифеста с `_SUCCESS`", start="Независимый строгий разбор",
                     stop="[Публикация]", require=("среза `reputation-lists`", "состав, хеши файлов")))),
    ("SD-CSV-03", "residual"): (
        Passage("CSV-03.B-01", (1,),
                (Span("Compiler tests rejected excess authority", start="The [local test catalog]", require=("fill-missing",)),
                 Span("Four distinct deliveries", stop="[Recovery of one delivery]")),
                (Span("Тесты компилятора", start="[Локальный тестовый каталог]", require=("fill-missing",)),
                 Span("В четырёх разных поставках", stop="При [восстановлении одной поставки]"))),
        Passage("CSV-03.B-02", (2,), Span("kept committed deadlines fixed", start="[Recovery of one delivery]",
                                         require=("state-02-review.md#residual",)),
                Span("зафиксированные сроки сохранились", start="При [восстановлении одной поставки]",
                     require=("state-02-review.md#residual",)), reference="STATE-02.residual")),
    ("SD-CSV-04", "g08"): (
        Passage("CSV-04.B-01", (1,),
                (Span("quiescent fixture", stop="A missing table"),
                 Span("private candidate marker", start="Empty and terminal-only", require=("change counts stayed fixed",)),
                 Span("ledger returned the unchanged delivery", stop="This reproduces", require=("DETECTED",))),
                (Span("фиксированные часы", stop="При отсутствии таблицы"),
                 Span("Закрытая метка кандидата", start="Пустая выборка", require=("счётчик изменений SQLite сохранился",)),
                 Span("журнал вернул неизменённую поставку", stop="OPS-10 воспроизведён", require=("DETECTED",)))),
        Passage("CSV-04.B-03", (3,), (Span("same `JdbcImportStatusReader`", stop="The private candidate marker"),
                Span("SQLite change counts", start="SQLite change counts"), "Both calls raised"),
                (Span("фиксированные часы", stop="Закрытая метка кандидата"),
                 Span("счётчик изменений SQLite", start="В случаях со сроком"), "Оба вызова"))),
    ("SD-CSV-04", "ops-10-design"): (
        Passage("CSV-04.B-03", (3,), "exit 1 and HTTP 500", "и HTTP 500, когда"),),
    ("SD-STATE-01", "g07"): (
        Passage("STATE-01.B-01", (1,), "**Local comparison.**", "**Локальная сверка.**"),),
    ("SD-STATE-01", "residual"): (
        Passage("STATE-01.B-02", (2,), "Partial B-02. After rollback", "Частичная проверка B-02. После отката"),),
    ("SD-STATE-02", "g01"): (
        Passage("DOC-01.B-03", (5,), *_paired(_G01_DOCUMENT, _G01_DEADLINES, _PLAN_CONFLICT)),
        Passage("STATE-01.B-02", (2,), *_paired(_G01_DOCUMENT, _G01_DEADLINES, _G01_IMPORT)),
        Passage("CSV-03.B-02", (2,), *_paired(_G01_IMPORT, _RECEIPT_RECOVERY)),
        Passage("SMB-02.B-04", (5,), *_paired(_G01_IMPORT, _RECEIPT_RECOVERY)),
        Passage("STATE-02.B-01", (1,), *_paired(_G01_DOCUMENT, _G01_DEADLINES, _G01_IMPORT,
                                               _PLAN_CONFLICT, _RECEIPT_RECOVERY))),
    ("SD-STATE-02", "residual"): (
        Passage("STATE-02.B-01", (1,), *_RESTART),
        Passage("CSV-03.B-02", (2,), *_RESTART),
        Passage("STATE-01.B-02", (2,), *_RESTART),
        Passage("SMB-02.B-04", (5,), *_RESTART),
        Passage("STATE-02.B-02", (2,), "Separately two JDBC pools", "Отдельно два пула JDBC")),
    ("SD-STATE-03", "g04"): (
        Passage("STATE-02.B-01", (1,), *_IMPORT_RESTART),
        Passage("CSV-03.B-02", (2,), *_IMPORT_RESTART),
        Passage("STATE-03.B-02", (2,),
                (*_IMPORT_RESTART[0], "**Counterexamples.**", "Earlier coherent pair", "Foreign dataframe",
                 "Terminal service DB", "without its snapshot", "Missing export directory"),
                (*_IMPORT_RESTART[1], "**Контрпримеры.**", "Более ранняя согласованная пара",
                 "Чужая БД данных", "Служебная БД после завершения", "Незавершённая поставка без снимка",
                 "Отсутствует каталог экспорта")),),
    ("SD-STATE-03", "g07"): (
        Passage("STATE-03.B-03", (3,),
                ("In separate local runs", "Service and dataframe DBs", "Import snapshots, stage",
                 "Projection, export and backups", "ECS log and rolled archive", "The file modes describe"),
                ("В двух локальных запусках", "Служебная и каноническая БД", "Снимки импорта, рабочая область",
                 "Проекция, экспорт", "Журнал ECS и архив", "Права относятся к новым")),),
    ("SD-STATE-04", "residual"): (
        Passage("STATE-04.B-01", (1,),
                ("Four private SQLite databases", "| T − 1 ms |", "T or T + 1 ms", "| T + 2 ms |",
                 Span("With exact UTC equal", stop="A separate JDBC test"), "An interval wholly behind the floor"),
                ("В четырёх временных БД", "| T − 1 мс |", "T или T + 1 мс", "| T + 2 мс |",
                 Span("При точном UTC", stop="В отдельном тесте JDBC"), "Исходный срок действия 12 часов")),
        Passage("STATE-04.B-02", (2,), Span("paused legacy activation", start="A separate JDBC test"),
                Span("исходная граница перехода", start="В отдельном тесте JDBC"))),
}


_POOL_RECOVERY = (
    Span("two consecutive retries", start="After removing the database page limit",
         stop="The checks found", require=("failed during transaction completion", "A fresh pool recovered")),
    Span("две последовательные попытки", start="После снятия ограничения размера базы",
         stop="Ложного успеха", require=("завершились ошибкой", "Новый пул позволил восстановить")))

_DELIVERY = (
    (Span("omit one completion", require=("full two-slot queue", "Two more hints per slice",
                                        "three transport calls", "four successful ledger entries")),
     Span("probe called listeners directly", require=("transport double", "Spring dispatch"))),
    (Span("пропустили одно событие", require=("заполнении очереди на два места", "двух дополнительных сигналов",
                                            "три обращения к транспорту", "четыре успешные записи")),
     Span("Слушатели вызваны напрямую", require=("имитацией транспорта", "Диспетчеризация Spring"))))

_STATUS_RECOVERY = (
    Span("A targeted read failure", stop="See [monitoring]",
         require=("CLI exit 1", "HTTP 503", "aggregate on loopback", "readable after recovery", "DOWN and HTTP 200")),
    Span("При адресном отказе", stop="См. [порядок наблюдения]",
         require=("выход 1", "общем ответе", "HTTP 503", "та же очередь читается", "HTTP 200 и статус DOWN")))

_STATUS_READS = (
    Span("218 observations", require=("14 failures", "only SELECTs", "six tables", "receipts and artifact rows",
                                     "Reading status initiated no replay")),
    Span("218 строк", require=("14 отказов", "только SELECT", "шесть таблиц", "квитанции и данные артефакта",
                              "Чтение не запустило повтор")))


# Excerpts within numbered cases and verification records.
SHARED = {
    ("SD-STATE-01", "local"): (
        Passage("DOC-01.B-03", (5,),
                ("SQLite capacity failure", Span("Document, second artifact",
                                                  require=("`STAGING`", "Only the missing artifact", "`COMPLETE`")),
                 _POOL_RECOVERY[0]),
                ("Исчерпание ёмкости SQLite", Span("Документ, второй артефакт",
                                                   require=("`STAGING`", "только недостающий артефакт", "`COMPLETE`")),
                 _POOL_RECOVERY[1])),
        Passage("CSV-03.B-02", (2,),
                ("SQLite capacity failure", Span("CSV in [JdbcCanonicalImportWriter]",
                                                  require=("Neither branch", "committed together", "ALREADY_COMMITTED")),
                 _POOL_RECOVERY[0]),
                ("Исчерпание ёмкости SQLite", Span("CSV в [JdbcCanonicalImportWriter]",
                                                   require=("Нет обеих новых ветвей", "вместе", "ALREADY_COMMITTED")),
                 _POOL_RECOVERY[1]))),
    ("SD-STATE-05", "slices"): (
        Passage("STATE-05.B-01", (1,),
                Span("Of four aged slices", require=("without ledger entries", "state-06-review.md#delivery")),
                Span("Из четырёх старых срезов", require=("без записи журнала", "state-06-review.md#delivery"))),),
    ("SD-STATE-06", "delivery"): (
        Passage("STATE-06.B-01", (1,), *_DELIVERY),
        Passage("LIB-01.B-02", (2,), *_DELIVERY),
        Passage("STATE-05.B-01", (1,),
                Span("preserved all three", require=("state-05-review.md#slices", "no blocked slices")),
                Span("сохранила все три среза", require=("state-05-review.md#slices", "ни одного заблокированного среза")),
                reference="STATE-05.slices")),
    ("SD-CSV-04", "ops-10-verification"): (
        Passage("CSV-04.B-01", (1,),
                (_STATUS_READS[0], Span("A targeted read failure", stop="A concurrent DOWN",
                                        require=("CLI exit 1", "HTTP 503", "readable after recovery"))),
                (_STATUS_READS[1], Span("При адресном отказе", stop="При другом DOWN",
                                        require=("выход 1", "HTTP 503", "та же очередь читается")))),
        Passage("OPS-04.B-02", (2,), *_STATUS_RECOVERY)),
    ("SD-CSV-04", "replay"): (
        Passage("CSV-04.B-02", (2,), ("This confirms [FIND-SMB-04]", "98,670 ms"),
                ("Это подтверждает [FIND-SMB-04]", "98 670 мс"), deviations=("FIND-SMB-04", "FIND-CSV-42")),
        Passage("SMB-02.B-05", (7,), "Restoring the unit and repeating the ID",
                "После возврата архива", deviations=("FIND-SMB-04",)),
        Passage("SMB-02.B-07", (8,), "98,670 ms", "98 670 мс", deviations=("FIND-CSV-42",))),
    ("SD-CSV-04", "expiry"): (
        Passage("CSV-04.B-02", (2,), "15-second lifecycle", "15-секундного срока действия",
                deviations=("FIND-CSV-42",)),
        Passage("SMB-02.B-07", (8,), "15-second lifecycle", "15-секундного срока действия",
                deviations=("FIND-CSV-42",))),
    ("SD-STATE-05", "replay"): (
        Passage("SMB-02.B-05", (7,), "On two isolated copies", "На двух изолированных копиях"),),
}


# These support reading the plan without credit towards its execution.
CONTEXT = {
    "SD-SMB-01": ("decision", "assertions", (
        Passage("SMB-01.A-03", (1,), "checks listed oversize", "проверяет превышение при листинге"),
        Passage("SMB-01.A-05", (1, 4), "length mismatch, status", "расхождение длины, статус"),
        Passage("SMB-01.A-06", (1,), "uses exactly 5 + 4", "проверяет ровно 5 + 4"),
        Passage("SMB-01.A-07", (2,), "A zero read leaves", "Нулевое чтение сохраняет"),
        Passage("SMB-01.A-08", (2,), "elapsed-time checks cover", "проверки длительности охватывают"),
        Passage("SMB-01.A-09", (3,), "cover capacity deferral", "охватывают отсрочку"),
        Passage("SMB-01.A-10", (4, 6), "deferral and pre-move failure", "сбой до перемещения"),
        Passage("SMB-01.B-04", (6,), "preserve active leases during orphan", "сохраняют активные резервы"))),
    "SD-SMB-02": ("current-evidence", "readout", (
        Passage("SMB-02.A-03", (3, 6), ("admission recovery at the retry deadline", "2 s and then 0 s at the deadline"),
                ("После повторного открытия журнала", "2 с, затем 0 с в момент")),
        Passage("SMB-02.B-05", (6,), "2 s and then 0 s at the deadline", "2 с, затем 0 с в момент"))),
}


SUPPORT = (
    ("SD-SMB-03", "residual", "dependency",
     Passage("SMB-03.B-04", (6, 7),
             Span("Ownership disputed", require=("smb-import-queue-review.md#finding-13",
                                                 "even when the file is intact")),
             Span("Спор о владении", require=("smb-import-queue-review.md#finding-13", "при целой копии")),
             reference="SMB-02.residual", reference_case="SMB-02.B-03")),
    ("SD-DOC-04", "local", "comparison",
     Passage("DOC-04.B-03", (3,),
             Span("Both engines produced byte-identical sets of five CSVs", stop="[PslHostClassifierTest]",
                  require=("exact host matching", "no host code")),
             Span("оба движка дали побайтово одинаковые пять CSV", stop="[PslHostClassifierTest]",
                  require=("код точного совпадения", "без кода хоста")))),
    ("SD-CSV-01", "local", "comparison",
     Passage("SMB-02.A-02", (2, 3),
             Span("63 and 64 bytes", start="With a 64-byte trial limit", stop="No admission-only case",
                  require=("65 bytes", "change during copying", "no published snapshot or pin")),
             Span("63 и 64 байта", start="При пробном лимите", stop="Ни один опыт",
                  require=("65 байтах", "изменении файла", "не публиковался и не закреплялся")))),
    ("SD-CSV-02", "g03", "fixture",
     Passage("DOC-03.C-01", (),
             (Span("identical bytes", require=("Local Spring contexts", "separate roots", "extracted seven masks",
                                               "no import delivery or receipt")),
              Span("For managed import", stop="Four values began"),
              "2 / 5 | `COMPLETED_WITH_ERRORS`", "2 / 5 | `REJECTED`", "7 / 0 | `SUCCEEDED`"),
             (Span("одинаковыми байтами", require=("Локальные запуски Spring", "отдельными каталогами",
                                                   "извлёк семь масок", "Поставок и квитанций импорта нет")),
              Span("При управляемом импорте", stop="В четырёх значениях"),
              "2 / 5 | `COMPLETED_WITH_ERRORS`", "2 / 5 | `REJECTED`", "7 / 0 | `SUCCEEDED`"))),
    ("SD-DOC-02", "residual", "fixture",
     Passage("OPS-05.C-01", (),
             Span("Named status matched the head", start="Named status", require=("budget",)),
             Span("Статус по ID совпал", start="Статус по ID", require=("параметры лимита",)))),
    ("SD-DOC-02", "access", "fixture",
     Passage("OPS-05.C-01", (),
             (Span("local access denied", start="With a held record", stop="This can hide",
                   require=("empty queue and exit 0", "both heads showed the original hold")),
              Span("Local mode changes", start="Local mode changes")),
             (Span("закрытом локальном доступе", start="При закрытом локальном доступе", stop="Оператор может",
                   require=("пустую очередь и код 0", "снова видно исходное удержание")),
              Span("под одной учётной записью", start="Изменение прав")))),
    ("SD-CSV-04", "g08", "fixture",
     Passage("OPS-05.C-01", (),
             (Span("quiescent fixture", require=("ten pending entries", "rendering only")),
              Span("ledger returned the unchanged delivery", stop="B-03 still needs", require=("DETECTED",))),
             (Span("фиксированные часы", require=("десять ожидающих", "только представление данных")),
              Span("журнал вернул неизменённую поставку", stop="Для B-03", require=("DETECTED",))))),
    ("SD-CSV-04", "status", "fixture",
     Passage("OPS-05.C-01", (),
             (Span("local synthetic data", start="We ran the JAR directly"),
              "Terminal only |", "SNAPSHOT_PINNED", "Both terminal after restart",
              Span("commit rows stayed equal", start="Delivery, registration", stop="A separate")),
             (Span("синтетических локальных данных", start="Запускали JAR напрямую"),
              "Только завершённая поставка", "SNAPSHOT_PINNED", "После перезапуска обе",
              Span("квитанции остались прежними", start="При парной проверке", stop="Отдельно для")))),
    ("SD-CSV-04", "ops-10-verification", "fixture", Passage("OPS-05.C-01", (), *_STATUS_READS)),
    ("SD-STATE-03", "g07", "fixture",
     Passage("OPS-05.C-01", (),
             (Span("ECS log and rolled archive", stop="| Separate log readers",
                   require=("0640", "ops-05-review.md#g08")), "The file modes describe new fixtures"),
             (Span("Журнал ECS и архив", stop="| Разделить читателей",
                   require=("0640", "ops-05-review.md#g08")), "Права относятся к новым тестовым файлам"))),
    ("SD-SMB-02", "residual", "summary",
     Passage("SMB-02.B-05", (7,),
             Span("registration before evidence availability", stop=" and a deadline extension",
                  require=("csv-04-review.md#replay", "under .7")),
             Span("регистрацию до проверки наличия доказательств", stop=" и продление срока",
                  require=("csv-04-review.md#replay", "по .7")), reference="CSV-04.replay")),
    ("SD-SMB-02", "residual", "summary",
     Passage("SMB-02.B-07", (8,),
             (Span("csv-04-review.md#replay", stop="registration before evidence availability"),
              Span("a deadline extension on active replay", start="a deadline extension",
                   require=("under .8", "SMB path remains open"))),
             (Span("csv-04-review.md#replay", stop="регистрацию до проверки наличия доказательств"),
              Span("продление срока действующей строки", start="продление срока",
                   require=("по .8", "Проверка пути SMB остаётся открытой"))), reference="CSV-04.replay")),
)
