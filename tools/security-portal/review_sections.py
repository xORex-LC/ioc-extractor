"""Read the supported editorial forms of bilingual verification reports.

The index identifies the review subject. A design recommendation, a finding
verdict and a passage about a case have different subjects and authority.
Unknown or ambiguous forms require review before building a new snapshot.
"""

from datetime import date
import re
from typing import NamedTuple


_HEADING = re.compile(r"^(#{1,6})[ \t]+")
_MARK = re.compile(r'^<a id="[\w-]+"></a>$')
_OUTCOME = r"(NOT VERIFIED|FAIL|PASS WITH EXCEPTIONS|PASS)(?=\.| · |$)"
_GATE = re.compile(r"^Design Gate(?: (?:for adopting the draft on|для принятия черновика на) "
                   r"(\d{4}-\d\d-\d\d))? · " + _OUTCOME)
_LIMITED_FAIL = re.compile(r"^Design Gate · FAIL (?:for new approval under the present assumptions|"
                           r"для нового утверждения при текущих допущениях|"
                           r"for the proposed activation design at ([a-f0-9]{8,40}) on (\d{4}-\d\d-\d\d)|"
                           r"по проекту активации на ([a-f0-9]{8,40}) от (\d\d\.\d\d\.\d{4}))\.")
_CONDITIONAL = re.compile(r"(?:^|\. )(?:A design approval today would fail|"
                          r"Design approval would receive FAIL|Утверждение (?:сейчас )?получило бы FAIL)\b")
_ACTIVATION = re.compile(r"^(?:Production activation|Включение в рабочем репозитории —) " + _OUTCOME)
_FINDING = re.compile(r"^(FIND-[A-Z]+-\d+) · (\w+) · (RISK-[A-Z]+-\d+) · "
                      r"(SD-[A-Z]+-\d{2}\.\d+)(?: · (FAIL|PASS))?$")
_DATE = r"(\d{4}-\d\d-\d\d|\d\d\.\d\d\.\d{4})"


def prose(text):
    """Exclude examples and comments before recognising structural lines."""
    lines = []
    fence = None
    in_item = False
    comment = False
    for line in text.splitlines():
        if fence:
            if re.fullmatch(r" {0,3}" + fence[0] + "{" + str(len(fence)) + r",}\s*", line):
                fence = None
            continue
        if not comment and (opening := re.match(r" {0,3}(`{3,}|~{3,})", line)):
            fence = opening[1]
            continue
        while comment or "<!--" in line:
            if not comment:
                prefix, _, line = line.partition("<!--")
                comment = True
            else:
                prefix = ""
            _, end, line = line.partition("-->")
            line = prefix + line
            if not end:
                break
            comment = False
        # Up to three spaces can precede a Markdown heading, quote or paragraph.
        if not line.startswith("    ") and not line.lstrip(" ").startswith(("\t", ">")):
            # Keep continuation lines of list items verbatim for source excerpts.
            continuation = in_item and line.startswith("  ") and not _HEADING.match(line.lstrip(" "))
            lines.append(line if continuation else line.lstrip(" "))
            in_item = bool(line.strip()) and (continuation or line.lstrip(" ").startswith("- "))
    if fence or comment:
        raise ValueError("Unclosed review example or comment")
    return "\n".join(lines)


def _anchor(text, anchor):
    marker = f'<a id="{anchor}"></a>'
    lines = text.splitlines()
    if lines.count(marker) != 1:
        raise ValueError("Missing or repeated review anchor")
    return lines, lines.index(marker) + 1


def section(text, anchor, level=None):
    """Read an anchored ATX section including child headings, excluding peers."""
    return _from_heading(*_anchor(text, anchor), level)


def anchored_note(text, anchor):
    """Read an inline note up to the next anchor or heading, without consuming its peers."""
    lines, start = _anchor(text, anchor)
    end = next((i for i in range(start, len(lines)) if _MARK.fullmatch(lines[i]) or _HEADING.match(lines[i])),
               len(lines))
    result = "\n".join(lines[start:end]).strip()
    if not result:
        raise ValueError("Missing inline note")
    return result


def unanchored(text, title):
    """Some historical headings have no HTML anchor in the source."""
    lines = text.splitlines()
    if lines.count(title) != 1:
        raise ValueError("Missing or repeated review heading")
    return _from_heading(lines, lines.index(title), None)


def _from_heading(lines, start, level):
    heading = _HEADING.match(lines[start]) if start < len(lines) else None
    if not heading or (level and len(heading[1]) != level):
        raise ValueError("Missing section heading")
    level = len(heading[1])
    end = len(lines)
    for i in range(start + 1, end):
        heading = _HEADING.match(lines[i])
        if heading and len(heading[1]) <= level:
            end = i - int(bool(_MARK.fullmatch(lines[i - 1])))
            break
    passage = "\n".join(lines[start:end]).strip()
    if not passage.partition("\n")[2].strip():
        raise ValueError("Empty review section")
    return passage


class Span(NamedTuple):
    """A passage inside a paragraph containing more than one experiment."""
    token: str
    start: str = ""
    stop: str = ""
    require: tuple[str, ...] = ()

    def select(self, fragment, subject):
        if any(fragment.count(boundary) != 1 for boundary in (self.start, self.stop) if boundary):
            raise ValueError(f"Unclear observation boundary for {subject}")
        left = fragment.index(self.start) if self.start else 0
        right = fragment.index(self.stop) if self.stop else len(fragment)
        value = fragment[left:right].strip()
        if not value or any(term not in value for term in (self.token, *self.require)):
            raise ValueError(f"Incomplete observation for {subject}")
        return left, right, value


Selector = str | Span | tuple[str | Span, ...]


class Passage(NamedTuple):
    case: str
    clauses: tuple[int, ...]
    english: Selector
    russian: Selector
    deviations: tuple[str, ...] = ()
    affected: int | None = None
    reference: str = ""
    reference_case: str = ""


def excerpt(text, selector: Selector, subject):
    """Select reviewed paragraphs, delimited passages, list items or rows in source order.

    An explicit separator represents skipped material. In particular, keep
    unrelated conclusions between two observations out of both excerpts.
    """
    fragments = []
    for part in text.partition("\n")[2].strip().split("\n\n"):
        part = re.sub(r'^<a id="[\w-]+"></a>\n', "", part)
        if part.startswith("|"):
            # A lost line break can silently append a different experiment
            # to the selected row. Compare every row with its own header.
            rows = part.splitlines()
            widths = {len(re.findall(r"(?<!\\)\|", line)) for line in rows}
            if len(widths) != 1 or any(not (line.startswith("|") and line.endswith("|")) for line in rows):
                raise ValueError(f"Unclear observation table for {subject}")
            fragments.extend(rows)
        elif part.startswith("- "):
            fragments.extend(re.split(r"\n(?=- )", part))
        else:
            fragments.append(part)
    selected, previous = [], (-1, 0)
    for locator in (selector,) if isinstance(selector, (str, Span)) else selector:
        span = locator if isinstance(locator, Span) else Span(locator)
        hits = [i for i, part in enumerate(fragments) if span.token in part]
        if len(hits) != 1:
            raise ValueError(f"Missing or repeated observation for {subject}")
        pos = hits[0]
        left, right, value = span.select(fragments[pos], subject)
        if (pos, left) < previous:
            raise ValueError(f"Missing, repeated or reordered observation for {subject}")
        previous = (pos, right)
        selected.append(value)
    return "\n[…]\n".join(selected)


def _day(stamp):
    iso = "-".join(reversed(stamp.split("."))) if "." in stamp else stamp
    return date.fromisoformat(iso).isoformat()


def _statements(text):
    for line in text.splitlines():
        line = line.replace("**", "").replace("__", "").strip()
        if line.count("Design Gate") > 1:
            raise ValueError("Ambiguous design recommendation")
        if line.startswith("Design Gate"):
            gate = _GATE.match(line)
            if gate:
                yield "Design Gate", gate[2], _day(gate[1]) if gate[1] else None, None
            elif limited := _LIMITED_FAIL.match(line):
                stamp = limited[2] or limited[4]
                yield "Design Gate", "FAIL", _day(stamp) if stamp else None, limited[1] or limited[3]
            else:
                raise ValueError("Unrecognised design recommendation")
        for _ in _CONDITIONAL.finditer(line):
            yield "Conditional design", "FAIL", None, None
        if activation := _ACTIVATION.match(line):
            yield "Activation", activation[1], None, None


def decision(source, translation, scope):
    """Read exactly one recommendation of the indexed kind in both versions."""
    statements = list(_statements(source))
    if len(statements) != 1 or statements != list(_statements(translation)):
        raise ValueError("Missing, ambiguous or inconsistent review decision")
    kind, result, day, version = statements[0]
    if scope == "joint" and kind == "Design Gate":
        kind = "Joint design"
    elif not ((scope == "operation" and kind in {"Design Gate", "Conditional design"})
              or (scope == "activation" and kind == "Activation")):
        raise ValueError("Unexpected review decision scope")
    fields = {}
    if day:
        fields["decisionDate"] = day
    if version:
        fields["decisionBaseline"] = version
    return kind + " · " + result, fields


class Finding(NamedTuple):
    key: str
    severity: str
    risk: str
    clause: str
    outcome: str | None


def findings(text):
    """Read the same structured subject for links and for optional verdicts."""
    for line in text.splitlines():
        if not (line.startswith("**FIND-") and " · RISK-" in line):
            continue
        label, end, _ = line[2:].partition("**")
        match = _FINDING.fullmatch(label)
        if not match or not end:
            raise ValueError("Invalid finding subject or verdict")
        yield Finding(*match.groups())


def _stamp(passage, verdict):
    """Use only the heading, lead or a verdict's own dated observation."""
    heading, _, body = passage.partition("\n")
    stamps = []
    if match := re.search(" · " + _DATE + r"(?: · ([0-9a-f]{8,40}))?$", heading):
        stamps.append(match.groups())
    pattern = r"^" + _DATE + r" · (?:`([0-9a-f]{8,40})` · )?"
    if match := re.match(pattern, body.strip()):
        stamps.append(match.groups())
    elif stamps and (version := re.match(r"(?:At|На|Isolated checkout of|Изолированная копия) "
                                         r"`([0-9a-f]{8,40})`", body.strip())):
        stamps.append((stamps[0][0], version[1]))
    if verdict:
        stamps.extend((day, sha) for day, sha in re.findall(pattern, body, re.M) if sha)
    dates = {_day(day) for day, _ in stamps}
    versions = {sha for _, sha in stamps if sha}
    if len(dates) > 1 or len(versions) > 1:
        raise ValueError("Ambiguous observation date or revision")
    fields = {}
    if dates:
        fields["date"] = dates.pop()
    if versions:
        fields["baseline"] = versions.pop()
    return fields


def case_fields(source, translation):
    """Keep the one attested verdict separate from the set of observed cases."""
    subjects = list(findings(source))
    verdicts = [subject for subject in subjects if subject.outcome]
    if len(verdicts) > 1 or subjects != list(findings(translation)):
        raise ValueError("Ambiguous or inconsistent observation subject")
    fields = _stamp(source, verdicts)
    if fields != _stamp(translation, verdicts):
        raise ValueError("Observation date or revision differs in translation")
    if verdicts:
        result, = verdicts
        fields.update(outcome=result.outcome, checkedRequirement=result.clause, scope=result.key)
    return fields, subjects


# A case number is a reference into the plan. It does not say whether the
# author inspected an implementation, read a setting or exercised behaviour.
_ANALYSES = {
    ("SD-BUILD-02", "policy-change"): ("configuration", {"B-03": "FIND-BUILD-23"}),
    ("SD-DOC-04", "scope-check"): ("inspection", {"B-03": "FIND-DOC-43"}),
    ("SD-OPS-04", "callers"): ("inspection", {"B-02": "FIND-OPS-42", "B-03": "FIND-OPS-43"}),
    ("SD-OPS-06", "advisories"): ("advisory", {"B-03": "FIND-OPS-63"}),
    ("SD-OPS-07", "installer-recovery"): ("inspection", {"B-01": "FIND-OPS-72"}),
    ("SD-OUT-04", "fields"): ("inspection", {"B-03": "FIND-OUT-43"}),
}

# Individually reviewed single-case sections. A new numbered section must
# be classified against its source and plan before it can count.
# A locator must point to a concrete execution detail in both languages.
# Source changes can also require manual review of the surrounding prose.
_NUMBERED = {
    ("SD-BUILD-03", "reports"): ("B-01", "both scan jobs failed", "Оба отчёта CI"),
    ("SD-BUILD-03", "refresh"): ("B-02", "missing database stopped", "Отсутствие явно выбранной базы"),
    ("SD-CSV-04", "replay"): ("B-02", "kept one child", "оставил одну дочернюю поставку"),
    ("SD-CSV-04", "expiry"): ("B-02", "Both created a new active lifecycle", "новый активный жизненный цикл"),
    ("SD-LIB-01", "admission"): ("B-01", "Held A, admitted", "Удержали A, приняли"),
    ("SD-LIB-01", "restart"): ("B-02", "the other four slices survived", "До перезапуска очистка сохранила"),
    ("SD-LIB-02", "counts"): ("B-01", "With 64 item warnings", "При 64 предупреждениях"),
    ("SD-LIB-02", "context"): ("B-02", "A separate caller used", "Отдельный клиент использовал"),
    ("SD-LIB-03", "binding"): ("B-01", "Two enumerable sources yielded", "В двух перечислимых источниках"),
    ("SD-LIB-03", "names"): ("B-02", "The inspection string contained", "В строковом представлении инспекции"),
    ("SD-OPS-02", "profile"): ("B-01", "Same checker returned 78", "CONFIG.UNKNOWN_PROPERTY"),
    ("SD-OPS-07", "restart"): ("B-01", "Candidate link remained", "Ссылка на кандидата при прежней службе"),
    ("SD-OPS-07", "removal"): ("B-02", "recorded service, account", "Сохранены штатные проверки маркера"),
    ("SD-OUT-01", "generation"): ("B-01", "Fresh JVM before reconciliation", "Новая JVM до сверки"),
    ("SD-OUT-01", "dialect"): ("B-02", "failed before replacement", "запись без кавычек завершилась отказом"),
    ("SD-OUT-03", "binding"): ("B-02", "transport received the old path", "Транспорт получил прежний путь"),
    ("SD-OUT-03", "receipt"): ("B-01", "filesystem double copied three slices", "имитатор скопировал три среза"),
    ("SD-OUT-03", "history-check"): ("B-03", "A separate reference model used", "Отдельная эталонная модель"),
    ("SD-STATE-03", "interruption"): ("B-01", "18, no parser attempt", "18, столбцы попыток"),
    ("SD-STATE-05", "slices"): ("B-01", "Of four aged slices", "Из четырёх старых срезов"),
    ("SD-STATE-05", "batches"): ("B-02", "With the oldest 1000", "Защитили первые 1000"),
    ("SD-STATE-05", "replay"): ("B-03", "One millisecond later", "На двух изолированных копиях"),
    ("SD-STATE-06", "delivery"): ("B-01", "probe called listeners directly", "Слушатели вызваны напрямую"),
    ("SD-STATE-06", "shutdown"): ("B-02", "With two workers", "При двух исполнителях"),
}


def analysis(op, anchor, cases, source, translation):
    """Keep the original address and evidence even if it supplies no execution data."""
    spec = _ANALYSES.get((op, anchor))
    if not spec:
        return {}
    mode, subjects = spec
    if list(subjects) != cases or not all(token in source and token in translation for token in subjects.values()):
        raise ValueError("Unrecognised scope of a case analysis")
    result = {}
    for case, token in subjects.items():
        key = op + "." + case
        note = result[key] = dict(mode=mode)
        for language, text in (("en", source), ("ru", translation)):
            part = excerpt(text, token, key) if len(subjects) > 1 else text
            if any(other in part for other in subjects.values() if other != token):
                raise ValueError("Ambiguous analysis of multiple cases")
            note[language] = part
    return result


# A shared heading alone is insufficient. Locate distinct, reviewed passages
# per case in each language. These selectors carry neither results nor counts.
# A changed plan or missing passage must be reconciled with the primary reports.
_GROUPS = {
    ("SD-CSV-04", "status"): {
        "B-01": (("Terminal only |", Span("SNAPSHOT_PINNED", require=("Exit 1", "HTTP 500")),
                  "Both terminal after restart", Span("on the same head", stop="**FIND-CSV-41"),
                  Span("The test marker stayed out", start="Delivery, registration", stop="A separate",
                       require=("commit rows stayed equal",))),
                 ("Только завершённая поставка", Span("SNAPSHOT_PINNED", require=("Код 1", "HTTP 500")),
                  "После перезапуска обе", Span("на одной и той же первой поставке", stop="**FIND-CSV-41"),
                  Span("Контрольная метка не попала", start="При парной проверке", stop="Отдельно для",
                       require=("квитанции остались прежними",)))),
        "B-03": (("Terminal only |", "SNAPSHOT_PINNED", "Both terminal after restart",
                  Span("Both failures reached", stop="The test marker stayed out"),
                  Span("retry with a deadline", start="A separate")),
                 ("Только завершённая поставка", "SNAPSHOT_PINNED", "После перезапуска обе",
                  Span("Оба сбоя произошли", stop="Контрольная метка не попала"),
                  Span("с назначенным повтором", start="Отдельно для")))},
    ("SD-OPS-02", "rollback"): {
        "B-01": ("Check left the live digest", "После check хеш"),
        "B-02": (("UP on poll 40", "FIND-OPS-23", "no live YAML"),
                 ("UP на попытке 40", "FIND-OPS-23", "Рабочий YAML отсутствовал"))},
    ("SD-OPS-04", "aggregate"): {
        "B-01": ("bound only to IPv4", "локальный адрес IPv4"),
        "B-02": (("Terminal parent |", "Both 500", "Restart and successful child", "OPS-10 and C4",
                  "1 for 200 DEGRADED", "Replaying the measured CLI exit codes"),
                 ("Исходная доставка завершена", "Оба 500", "Успешная повторная доставка",
                  "OPS-10 и C4", "1 для 200 DEGRADED", "При воспроизведении измеренных кодов"))},
    ("SD-OPS-05", "outputs"): {
        "B-01": (("printed the marker", "AUTH_FAILED", "CONFIG.YAML_INVALID"),
                 ("напечатал метку", "AUTH_FAILED", "CONFIG.YAML_INVALID")),
        "B-02": ("Only enabled + TRACE among four combinations", "Из четырёх сочетаний"),
        "B-03": ("CR/LF produced multiple console lines", "CR/LF дали несколько строк")},
    ("SD-STATE-01", "local"): {
        "B-01": (Span("Quoted multilingual text", stop="A separate write lock", require=("unrelated row",)),
                 Span("многоязычный текст с кавычками", stop="Блокировка записи", require=("Посторонняя строка",))),
        "B-02": ((Span("file-backed WAL databases", stop="Quoted multilingual text"),
                  Span("An independent reader", start="We compared schema", require=("write lock", "prior rows and receipts")),
                  "Document, second artifact", "CSV in [JdbcCanonicalImportWriter]", "FIND-STATE-12"),
                 (Span("файловые базы WAL", stop="Оба пути сохранили"),
                  Span("независимый читатель", start="С контрольными прогонами",
                       require=("Блокировка записи", "прежние строки и квитанции")),
                  "Документ, второй артефакт", "CSV в [JdbcCanonicalImportWriter]", "FIND-STATE-12"))},
    ("SD-STATE-03", "restore-set"): {
        "B-02": (("nonempty service WAL", "The next JVM sent", "without WAL and SHM", "Missing held slice",
                  "Changed destination", Span("Changed CSV of equal length", require=("payload digest differed",)),
                  "Only the complete copy was admitted"),
                 ("непустой WAL служебной БД", "Новая JVM отправила", "без WAL и SHM", "Отсутствует защищённый срез",
                  "Изменено назначение", Span("Заменён CSV с сохранением длины", require=("Хеш содержимого отличается",)),
                  "Только полную копию допустили")),
        "B-03": ((Span("original hashes", start="A local comparison used"),
                  "Changed CSV of equal length", "Only the complete copy was admitted"),
                 (Span("хеши остановленного комплекта", start="Для локального сравнения"),
                  "Заменён CSV с сохранением длины", "Только полную копию допустили"))},
}


_EXTERNAL_RESTORE = ("SD-OPS-07", "external")


def numbered_sections():
    """Both editions can lose a case heading together. Check the reviewed set too."""
    return _ANALYSES.keys() | _GROUPS.keys() | _NUMBERED.keys() | {_EXTERNAL_RESTORE}


def grouped_notes(op, anchor, cases, source, translation):
    """Key excerpts by the observed case, independently of any checked clause."""
    selectors = _GROUPS.get((op, anchor))
    if (op, anchor) == _EXTERNAL_RESTORE:
        # C-01 has a single restore exercise for compatibility and recovery
        # of the independent backup. Both aspects need their own evidence.
        if (cases != ["C-01"] or "All four restores passed" not in source
                or "Only the complete set ran" not in source or "Все четыре варианта прошли" not in translation
                or "Только на полном комплекте" not in translation):
            raise ValueError("Review the scope of the restore exercise")
        return {op + ".C-01": dict(en=source, ru=translation, clauses=[op + ".1", op + ".2"])}
    if numbered := _NUMBERED.get((op, anchor)):
        case, english, russian = numbered
        if cases != [case] or english not in source or russian not in translation:
            raise ValueError(f"Unrecognised numbered observation for {op}.{case}")
        return {}
    if not selectors or set(selectors) != set(cases):
        raise ValueError("Review the scope of the grouped observation")
    notes = {op + "." + case: {} for case in cases}
    for language, text in (("en", source), ("ru", translation)):
        used = set()
        for case, (english, russian) in selectors.items():
            token = english if language == "en" else russian
            passage = excerpt(text, token, op + "." + case)
            if passage in used:
                raise ValueError(f"Shared observation without distinct evidence for {op}.{case}")
            used.add(passage)
            notes[op + "." + case][language] = passage
    if (op, anchor) == ("SD-OPS-05", "outputs"):
        # The closing paragraph names two open questions. Their subjects
        # follow the matrix, independently of the CLI failure above.
        for field, text, start in (("assessmentEn", source, "[G08](#g08)"),
                                   ("assessmentRu", translation, "По [G08](#g08)")):
            channels = excerpt(text, Span("FIND-OPS-51", stop="[L2]"), op)
            audit = excerpt(text, Span("FIND-OPS-53", start=start), op)
            for case in ("B-01", "B-02"):
                notes[f"{op}.{case}"][field] = channels
            notes[f"{op}.B-03"][field] = audit
    for key, finding in (("SD-OPS-02.B-02", "FIND-OPS-23"), ("SD-STATE-01.B-02", "FIND-STATE-12")):
        if key in notes and anchor in ("rollback", "local"):
            note = notes[key]
            if not all(finding in note[lang] for lang in ("en", "ru")):
                raise ValueError("Missing failure branch of the grouped observation")
            note["deviations"] = [finding]
    return notes
