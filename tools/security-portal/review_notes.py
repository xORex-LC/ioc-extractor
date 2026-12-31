"""Locate reviewed passages that do not use the case-heading convention.

Only the owning documents contain observations. Each selector identifies
a passage in both editions and the part of the acceptance plan it addresses.
An empty tuple links a partial exercise to a case without attributing it to
any individual clause. No selector grants a verdict or supplies a revision.
"""

import re

import data_reviews
import review_sections
import service_reviews
from review_sections import Span


_EPISODES = data_reviews.EPISODES | service_reviews.EPISODES
_SHARED = data_reviews.SHARED | service_reviews.SHARED
_CONTEXT = data_reviews.CONTEXT | service_reviews.CONTEXT
_SUPPORT = data_reviews.SUPPORT + service_reviews.SUPPORT


def check_index(records):
    """Refuse to silently drop a reviewed subject when both editions change."""
    for owner, anchor in review_sections.numbered_sections() | _EPISODES.keys() | _SHARED.keys():
        item = records.get(f"RESULT-{owner}.{anchor}", {})
        if not item:
            raise ValueError(f"Missing reviewed section for {owner}.{anchor}")
        for locator in _SHARED.get((owner, anchor), ()):
            if "SD-" + locator.case not in item.get("caseNotes", {}):
                raise ValueError(f"Missing shared observation for {locator.case}")
    sources = _CONTEXT.keys() | {owner for owner, *_ in _SUPPORT}
    if not sources <= {key.removeprefix("REVIEW-") for key in records if records[key]["kind"] == "Evidence"}:
        raise ValueError("Missing context for a reviewed section")


def _excerpt(spec, source, translation):
    key = "SD-" + spec.case
    operation = key.partition(".")[0]
    note = dict(en=review_sections.excerpt(source, spec.english, key),
                ru=review_sections.excerpt(translation, spec.russian, key),
                clauses=[f"{operation}.{n}" for n in spec.clauses])
    if spec.reference:
        note["reference"] = "RESULT-SD-" + spec.reference
    if spec.reference_case:
        note["referenceCase"] = "SD-" + spec.reference_case
    for finding in spec.deviations:
        for language, text in (("en", source), ("ru", translation)):
            scope = text.splitlines()[0] + "\n" + note[language]
            if not re.search(r"(?<![\w-])" + re.escape(finding) + r"(?![\w-])", scope):
                raise ValueError(f"Missing observation for {finding}")
        note.setdefault("deviations", []).append(finding)
        if spec.affected:
            clause = f"{operation}.{spec.affected}"
            if clause not in note["clauses"] or not all(
                    re.search(re.escape(finding) + r"[^\n]*" + re.escape(clause) + r"\b", note[k])
                    for k in ("en", "ru")):
                raise ValueError("Ambiguous subject of the partial deviation")
            note["deviationClause"] = clause
    return key, note


def recovery_assessment(op, anchor, notes, source, translation):
    """Keep written findings separate from later observations of the same condition."""
    if op != "SD-OPS-07" or anchor not in ("restart", "removal"):
        return
    if anchor == "restart":
        case, clause, finding = "B-01", "1", "FIND-OPS-72"
        section, level = "installer-recovery", 3
        selectors = (
            (Span("FIND-OPS-72 · High · Confirmed", require=("gap against draft SD-OPS-07.1.",)),
             Span("errors restoring the link, unit or daemon",
                  require=("try to start it without confirming", "No such\nstart was observed on a host."))),
            (Span("FIND-OPS-72 · High · Подтверждено", require=("расхождение с проектом SD-OPS-07.1.",)),
             Span("пропуск ошибок возврата ссылки, файла службы",
                  require=("запросить запуск без подтверждения", "на хосте не наблюдали."))))
    else:
        case, clause, finding = "B-02", "2", "FIND-OPS-71"
        section, level = "evidence", 2
        selectors = (
            Span("Confirmed design gap for .2", stop="Live state could be lost.",
                 require=("**FIND-OPS-71**", "failed stop", "can still purge")),
            Span("Подтверждённое расхождение по .2", stop="Возможна потеря рабочего состояния.",
                 require=("**FIND-OPS-71**", "очистку с верным маркером после ошибки остановки")))
    note = notes[op + "." + case]
    if note["clauses"] != [op + "." + clause]:
        raise ValueError("Reconcile the subject of recovery or removal")
    for field, text, selector in zip(("assessmentEn", "assessmentRu"), (source, translation), selectors, strict=True):
        assessment = review_sections.section(text, section, level)
        note[field] = review_sections.excerpt(assessment, selector, finding)
    note["deviations"] = [finding]


def shared(op, anchor, source, translation):
    entries = _SHARED.get((op, anchor), ())
    return _notes(entries, source, translation)


# A report may give a verdict and also support a different case. Index
# the original experiment separately from discussion of other cases.
_VERDICTS = {
    ("SD-OUT-03", "binding"): ("Prefer a single destination check", "Предпочтительно одинаково проверять"),
    ("SD-STATE-05", "replay"): ("Apply [SD-SMB-02.7]", "Применить [SD-SMB-02.7]"),
    ("SD-OPS-02", "profile"): ("Prefer validating a protected candidate", "Предпочтительно проверять защищённый"),
    ("SD-OPS-05", "outputs"): ("Keep credentials out of arguments", "Исключить секреты из аргументов"),
    ("SD-CSV-04", "ops-10-verification"): ("**9 · Recommendation.", "**9 · Рекомендация.")
}


def verdict_text(op, anchor, clause, source, translation):
    """Keep the text of a scoped verdict searchable in both editions."""
    bounds = _VERDICTS.get((op, anchor))
    if not bounds:
        raise ValueError("Check the search scope of the shared verdict")
    result = {}
    for language, text, end in zip(("en", "ru"), (source, translation), bounds, strict=True):
        body = text.partition("\n")[2]
        boundary = "\n\n" + end
        if body.count(boundary) != 1 or clause not in body.partition(boundary)[0]:
            raise ValueError("Ambiguous shared verdict")
        # Section 9 explicitly limits the local B-03 pass. Keep the listed
        # open issues searchable as mentions on that verification record.
        result[language] = (body if anchor == "ops-10-verification" else body.partition(boundary)[0]).strip()
    return result


def _notes(entries, source, translation):
    notes = dict(_excerpt(spec, source, translation) for spec in entries)
    if len(notes) != len(entries):
        raise ValueError("Duplicate case in a review section")
    return notes


_HEADINGS = {
    ("SERVICE-REVIEW", "local-execution"): ("## Local execution", "## Локальные проверки"),
    ("SD-SMB-02", "targeted"): ("### Targeted verification · 2026-12-13",
                                "### Целевая проверка · 13.12.2026")
}


def fragment(text, anchor):
    """Keep the original address while excluding neighbouring findings or proposals."""
    if anchor == "ops-10-design":
        heading, _, body = review_sections.section(text, anchor, 2).partition("\n")
        return heading + "\n\n" + body.strip().partition("\n\n")[0]
    if anchor == "finding-12":
        block = review_sections.anchored_note(text, anchor)
        if not block.startswith("**FIND-SMB-12 · "):
            raise ValueError("Unexpected selection experiment")
        return block
    return review_sections.section(text, anchor, 3)


def _replay_assessment(notes, source, translation):
    """The decision table interprets the component probe. It is not a second run."""
    key = "SD-SMB-02.B-05"
    note = notes[key]
    for language, text, failed in (("assessmentEn", source, "B-05 fails this condition"),
                                   ("assessmentRu", translation, "условие B-05 не выполнено")):
        table = review_sections.section(text, "current-findings", 2)
        line = review_sections.excerpt(table, "[04](#finding-04)", key)
        if failed not in line or ".7" not in line:
            raise ValueError("Reconcile replay admission with the component probe")
        note[language] = line
    note["deviations"] = ["FIND-SMB-04"]


def episodes(review, source, translation):
    """Match an indexed review, never all reviews for the same operation."""
    name = review.removeprefix("REVIEW-")
    for (owner, anchor), entries in _EPISODES.items():
        if name != owner:
            continue
        titles = _HEADINGS.get((name, anchor))
        if titles:
            passage, paired = (review_sections.unanchored(text, title)
                               for text, title in zip((source, translation), titles))
            address = dict(sourceHeading=titles[0], translationHeading=titles[1])
        else:
            passage, paired = (fragment(text, anchor) for text in (source, translation))
            address = dict(anchor=anchor)
        cases = re.compile(r"\b[ABC]-\d\d\b")
        if sorted(cases.findall(passage)) != sorted(cases.findall(paired)):
            raise ValueError("Inconsistent case references in a partial review")
        fields, _ = review_sections.case_fields(passage, paired)
        if anchor == "finding-12":
            versions = re.findall(r"Conditional design gap at `([0-9a-f]{8,40})`", passage)
            if len(versions) != 1 or versions != re.findall(r"Расхождение с требованием на `([0-9a-f]{8,40})`", paired):
                raise ValueError("Unpaired selection baseline")
            fields["baseline"] = versions[0]
        if anchor == "ops-10-design":
            revisions = re.findall(r"`[0-9a-f]{8,40}`", passage)
            if len(revisions) != 2 or revisions != re.findall(r"`[0-9a-f]{8,40}`", paired):
                raise ValueError("Unpaired reproduction scope")
        if "outcome" in fields:
            raise ValueError("Review the scope of the new verdict")
        notes = _notes(entries, passage, paired)
        if (name, anchor) == ("SD-CSV-02", "local"):
            fields["series"] = dict(
                en=review_sections.excerpt(passage, (
                    Span("Five accepted", require=("reordered or aliased headers", "quoted separator")),
                    Span("Seven refused", require=("missing header", "malformed UTF-8")),
                    Span("Four separate managed deliveries", require=("duplicate headers", "encoding", "REJECTED"))
                ), name),
                ru=review_sections.excerpt(paired, (
                    Span("В пяти примерах", require=("перестановка", "поле с разделителем")),
                    Span("Семь отказов", require=("пропущенный заголовок", "неверный UTF-8")),
                    Span("Четыре отдельные поставки", require=("дубликатом заголовка", "кодировки", "REJECTED"))
                ), name))
        if (name, anchor) == ("SERVICE-REVIEW", "inventory"):
            inventory = notes["SD-BUILD-01.C-01"]
            pattern = r"`(ioc-[^\s`]+\.jar)` · `([a-f0-9]{64})`"
            files = re.findall(pattern, inventory["en"])
            if len(files) != 2 or files != re.findall(pattern, inventory["ru"]):
                raise ValueError("Unpaired application and parser inventory")
        if (name, anchor) == ("SD-SMB-02", "current-evidence"):
            _replay_assessment(notes, source, translation)
        yield anchor, passage, notes, fields | address


def materials(review, source, translation):
    """Attach related text to the case, never to the observation numerator."""
    name = review.removeprefix("REVIEW-")
    groups = []
    if name in _CONTEXT:
        groups.append(_CONTEXT[name])
    groups.extend((anchor, kind, (locator,)) for owner, anchor, kind, locator in _SUPPORT if owner == name)
    for anchor, kind, entries in groups:
        passage, paired = (review_sections.section(text, anchor) for text in (source, translation))
        for locator in entries:
            case, note = _excerpt(locator, passage, paired)
            yield case, dict(note, mode=kind, review=review, anchor=anchor)
