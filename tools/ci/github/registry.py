"""Read bilingual issue cards and render the public catalog without network access."""
from dataclasses import dataclass
from remote import PROJECT, REPO
from pathlib import Path
import re

import yaml

ROOT = Path(__file__).resolve().parents[3]
BASE = f"https://github.com/{PROJECT}"
ID = re.compile(r"[A-Z]+(?:-[A-Z]+)*-[A-Z]*[0-9]+[a-z]?")
STATES = {
    "open": ("Open", "Открытые проблемы"),
    "partial": ("Partially implemented", "Частично выполнено"),
    "qualification": ("Awaiting qualification", "Ожидают квалификации"),
    "deferred": ("Deferred", "Отложено"),
    "closed": ("Closed", "Закрытые задачи"),
    "out-of-scope": ("Excluded", "Вне области проекта"),
}
TERMINAL = {"closed", "out-of-scope"}
AUTO = {"bug", "documentation", "compatibility"}
TYPES = AUTO | {"technical-debt", "refactoring", "enhancement", "dependencies", "security"}
PUBLIC = ("Problem", "Impact", "Reproduction", "Workaround", "Completion criteria")
RUSSIAN = dict(zip(PUBLIC, ("Проблема", "Последствия", "Воспроизведение",
                             "Обходной путь", "Условия завершения")))
RUSSIAN.update({"Verification evidence": "Результат и подтверждения", "History": "История"})
MARKER = "<!-- ioc-extractor:"
LINKS = {
    "ops-10": ["7-экспорт--упаковка--ops-exp--ops"],
    "src-3": ["8-source-parsing--dependency-surface-src"],
    "tool-7": ["9-developer-tooling--build-tool"],
    "ext-1": ["3-экстракция--корпус-ext"],
    "obs-4": ["4-наблюдаемость-obs"],
    "code-1": ["5-код-смелл-code"],
    "arch-1": ["6-архитектура--модульность-arch"],
    "tool-3": ["performance-ci-backlog"],
    "ing-11": ["1-демон--ингест-ing"],
    "out-3": ["2-обогащение-вывода-out"],
}


# Retain automatic heading links from both pre-migration indexes as well as explicit IDs.
OLD_HEADINGS = (
    ("ops-10", "sync-status-and-deployment-defects",
     "дефекты-sync-статуса-и-развёртывания"),
    ("ops-10", "ops-10--import-status-fails-on-a-null-retry-deadline",
     "ops-10--import-status-падает-на-null-retry-deadline"),
    ("ops-12", "ops-12--fetch-landing-can-overwrite-a-concurrent-input",
     "ops-12--fetch-landing-может-заменить-конкурентный-вход"),
    ("src-3", "resource-security-and-target-qualification",
     "ресурсы-безопасность-и-квалификация-цели"),
    ("src-3", "src-3--runtime-advisory-matches-need-security-disposition",
     "src-3--совпадения-с-advisories-требуют-security-disposition"),
    ("ing-15", "ing-15--large-document-end-to-end-resource-acceptance",
     "ing-15--ресурсная-приёмка-полного-цикла-больших-документов"),
    ("ing-16", "ing-16--utc-versus-durable-high-water-discrepancy",
     "ing-16--расхождение-utc-и-долговечного-high-water"),
    ("ops-8", "ops-8--managed-smb-import-needs-per-target-qualification",
     "ops-8--managed-smb-import-требует-квалификации-каждой-цели"),
    ("tool-7", "active-library-and-developer-tooling-work",
     "действующие-задачи-библиотек-и-инструментария"),
    ("tool-7", "tool-7--unexplained-historical-temporary-gpg-key-failure",
     "tool-7--необъяснённый-исторический-отказ-временного-gpg-ключа"),
    ("tool-9", "tool-9--activate-independent-library-versions-in-maven-and-ci",
     "tool-9--активация-независимых-версий-в-maven-и-ci"),
    ("deferred", "deferred-improvements-and-extension-options",
     "отложенные-улучшения-и-расширения"),
    ("qual-review-1", "qual-review-1--complete-the-remaining-module-reviews-in-a-patch-release",
     "qual-review-1--завершить-оставшееся-модульное-ревью-в-патчевом-релизе"),
    ("arch-5", "arch-5--review-internal-etl-contracts-before-external-reuse",
     "arch-5--пересмотр-внутренних-etl-контрактов-до-внешнего-использования"),
    ("arch-6", "arch-6--bootstrap-capability-boundaries-and-assembly-coupling",
     "arch-6--границы-возможностей-bootstrap-и-связность-сборки"),
    ("code-6", "code-6--deferred-consolidation-and-orchestration-refactoring",
     "code-6--отложенное-объединение-механизмов-и-рефакторинг-orchestration"),
    ("tool-3", "performance-engineering-and-capacity-planning--tool-3-backlog",
     "performance-engineering-и-планирование-мощности--backlog-tool-3"),
    ("tool-4", "external-harness-acceptance-for-tool-4",
     "критерии-внешнего-harness-для-tool-4"),
    ("tool-5", "mutation-expansion-acceptance-for-tool-5",
     "критерии-расширения-mutation-для-tool-5"),
    ("closed", "closed-and-excluded-items",
     "закрытые-и-исключённые-пункты"),
)


def legacy_anchors(target, ru):
    return "".join(f'<a id="{r if ru else e}"></a>' for key, e, r in OLD_HEADINGS if key == target)


def require(condition, message):
    if not condition:
        raise ValueError(message)


class StrictLoader(yaml.SafeLoader):
    """Reject implicit merges, aliases and duplicate keys instead of overwriting them."""

    def compose_node(self, parent, index):
        event = self.peek_event()
        require(not getattr(event, "anchor", None), "YAML anchors and aliases are forbidden")
        return super().compose_node(parent, index)

    def construct_mapping(self, node, deep=False):
        result = {}
        for key_node, value_node in node.value:
            key = self.construct_object(key_node)
            require(isinstance(key, str) and key not in result, "Invalid or duplicate key")
            result[key] = self.construct_object(value_node, deep=deep)
        return result


def read_yaml(text):
    require(len(text) <= 65536, "Oversized metadata")
    try:
        data = yaml.load(text, Loader=StrictLoader)
    except (yaml.YAMLError, RecursionError, TypeError) as error:
        raise ValueError("Invalid YAML") from error
    require(isinstance(data, dict), "Expected a mapping")
    return data


def labels(root=ROOT):
    data = read_yaml((root / ".github/repository-controls/issue-labels.yml").read_text())
    for name, spec in data.items():
        require(re.fullmatch(r"[a-z0-9:-]+", name) and isinstance(spec, list)
                and len(spec) == 2 and all(isinstance(s, str) for s in spec)
                and re.fullmatch("[0-9a-f]{6}", spec[0]) and 0 < len(spec[1]) <= 100,
                "Invalid label definition")
    return data


@dataclass(frozen=True)
class Card:
    meta: dict
    title: str
    sections: dict
    translation: str

    @property
    def key(self):
        return self.meta["id"]

    @property
    def github(self):
        return self.meta["github"]

    @property
    def state(self):
        return self.meta["status"]

    def public_text(self):
        # Only the named sections are eligible. Never fall back to the full card.
        require(all(self.sections.get(s) for s in ("Problem", "Impact", "Completion criteria")),
                f"{self.key} needs public problem, impact and completion criteria")
        for name in PUBLIC:
            text = self.sections.get(name, "")
            require(not re.search(r"^\s*#{1,6}\s|\]\((?!https://)", text, re.M),
                    "Use plain sections and absolute HTTPS links in summaries")
        parts = [f"## {s}\n\n{self.sections[s]}" for s in PUBLIC if self.sections.get(s)]
        path = f"https://github.com/{REPO}/blob/main/docs/known-issues"
        parts.append(f"[{self.key}]({path}/{self.key}.md) · [RU]({path}/ru/{self.key}.md)")
        body = "\n\n".join(parts)
        require("<!--" not in body and len(body) < 64000, "Invalid managed body")
        return f"[{self.key}] {self.title}", body


def parse_text(path):
    require(not path.is_symlink() and path.stat().st_size <= 262144, "Invalid card file")
    raw = path.read_text()
    require(raw.startswith("---\n"), "Expected front matter")
    header, separator, body = raw[4:].partition("\n---\n")
    require(separator, "Unterminated front matter")
    metadata = read_yaml(header)
    title, _, rest = body.strip().partition("\n")
    require(title.startswith("# ") and 2 < len(title.strip()) <= 200 and "|" not in title
            and "<!--" not in title, "Invalid title")
    sections = {}
    chunks = re.split(r"^## (.+)$", rest, flags=re.M)
    require(not chunks[0].strip() or re.fullmatch(r"\[.+\]\(.+\) · \[.+\]\(.+\)", chunks[0].strip()), "Text before first section")
    for section, text in zip(chunks[1::2], chunks[2::2]):
        require(section.strip() == section and section not in sections and text.strip(),
                "Empty or duplicate section")
        sections[section] = text.strip()
    return metadata, title[2:].strip(), sections


def check_meta(meta, known):
    required = {"id", "status", "type", "area", "owner", "github"}
    require(required <= meta.keys() <= required | {"priority", "si"}, "Unexpected card fields")
    require(all(isinstance(v, str) and v.strip() for k, v in meta.items() if k != "github"),
            "Expected nonempty strings")
    require(meta["status"] in STATES and meta["type"] in TYPES, "Unknown state or type")
    require("area:" + meta["area"] in known, "Unknown area")
    if "priority" in meta:
        require("priority:" + meta["priority"] in known, "Invalid priority")
    if "si" in meta:
        require("security:" + meta["si"] in known, "Invalid SI")
    gh = meta["github"]
    require(isinstance(gh, dict) and {"publication", "management"} <= gh.keys()
            <= {"publication", "management", "number", "disclosure"}, "Invalid GitHub fields")
    require(gh["management"] in ("managed", "linked")
            and gh["publication"] in ("auto", "include", "exclude"), "Invalid GitHub policy")
    if "number" in gh or gh["management"] == "linked":
        require(type(gh.get("number")) is int and gh["number"] > 0, "Invalid issue number")
    if "disclosure" in gh:
        require(meta["type"] == "security" and isinstance(gh["disclosure"], str)
                and re.fullmatch(re.escape(BASE) + r"/security/advisories/GHSA-[a-z0-9-]+",
                                 gh["disclosure"]), "Expected a public advisory reference")


def cards(root=ROOT):
    folder = root / "docs/known-issues"
    known = labels(root)
    result = {}
    numbers = set()
    originals = {p.name for p in folder.glob("*.md") if p.name != "README.md"}
    require(originals and originals == {p.name for p in (folder / "ru").glob("*.md")},
            "Missing or unexpected translation")
    for name in sorted(originals):
        key = Path(name).stem
        try:
            meta, title, sections = parse_text(folder / name)
            translation, ru, translated = parse_text(folder / "ru" / name)
            require(ID.fullmatch(key) and key == meta.get("id") and translation == {"id": key}
                    and key.lower() not in result, "Invalid or duplicate stable ID")
            check_meta(meta, known)
            number = meta["github"].get("number")
            if number:
                require(number not in numbers, "Duplicate GitHub number")
                numbers.add(number)
            required = (["Verification evidence"] if meta["status"] in TERMINAL
                        else ["Problem", "Completion criteria"])
            for part in required:
                require(part in sections, f"Missing {part}")
            for part, localized in RUSSIAN.items():
                require((part in sections) == (localized in translated), f"Translation of {part}")
            card = Card(meta, title, sections, ru)
            if card.github["publication"] != "exclude" and card.github["management"] == "managed":
                card.public_text()
            result[key.lower()] = card
        except ValueError as error:
            raise ValueError(f"{name}: {error}") from error
    return list(result.values())


def catalog(records, ru):
    index = 1 if ru else 0
    intro = ("# Известные проблемы и технический долг\n\n[English](../KNOWN-ISSUES.md) · "
             "[Правила реестра](../known-issues/README.md)\n\n"
             "Каталог формируется из карточек. Сроки и результаты относятся к указанным версиям и условиям."
             if ru else "# Known issues and technical debt\n\n[Русская версия](ru/KNOWN-ISSUES.md) · "
             "[Registry rules](known-issues/README.md)\n\n"
             "Generated from issue cards. Dates and results apply only to the stated scope and targets.")
    introduction = "introduction-ru.txt" if ru else "introduction.txt"
    lines = [intro, "", Path(__file__).with_name(introduction).read_text().rstrip(), ""]
    for state, titles in STATES.items():
        if state in ("closed", "deferred"):
            lines += [legacy_anchors(state, ru), ""]
        if state == "closed":
            lines += ['<a id="архив-закрытых-долгов"></a>', ""]
        lines += [f"## {titles[index]} (`{state}`)", "",
                  "| ID | Задача | GitHub |" if ru else "| ID | Issue | GitHub |", "|---|---|---|"]
        for card in records:
            if card.state != state:
                continue
            key = card.key.lower()
            anchors = "".join(f'<a id="{s}"></a>' for s in LINKS.get(key, []) + [key])
            anchors += legacy_anchors(key, ru)
            target = ("../known-issues/ru/" if ru else "known-issues/") + card.key + ".md"
            number = card.github.get("number")
            issue = f"[#{number}](https://github.com/{REPO}/issues/{number})" if number else "—"
            title = card.translation if ru else card.title
            lines.append(f"| {anchors}[{card.key}]({target}) | {title} | {issue} |")
        lines.append("")
    return "\n".join(lines)


def catalogs(root=ROOT, write=False):
    records = cards(root)
    for ru in (False, True):
        path = root / ("docs/ru/KNOWN-ISSUES.md" if ru else "docs/KNOWN-ISSUES.md")
        expected = catalog(records, ru)
        require(not path.is_symlink(), "Invalid catalog path")
        if write:
            path.write_text(expected)
        else:
            require(path.read_bytes() == expected.encode(), f"Stale {path.name}, run make known-issues-generate")
    return records
