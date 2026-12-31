"""Project the public security tables into navigable records.

Only text already selected from the named project revision enters this module.
A relation describes its source: a planned case or review reference never
confirms execution. Unsupported table shapes require an explicit review.
"""

from collections import Counter
import calendar
from datetime import date
import hashlib
import posixpath
import re
import textwrap
from urllib.parse import unquote

import identifiers
import plan_scope
import ratings
import review_notes
import review_sections


SEC = "docs/security/"
DESIGN = SEC + "requirements/"
REVIEWS = SEC + "verification/"
CODING = "docs/conventions/secure-coding-convention.md"
MODULES = "docs/MODULARIZATION.md"
LIBRARIES = "docs/guides/libraries/README.md"
MODEL = SEC + "THREAT-MODEL.md"
THREATS = SEC + "THREAT-REGISTER.md"
RISKS = SEC + "RISK-REGISTER.md"
OBJECTIVES = SEC + "SECURITY-OBJECTIVES.md"
MATRIX = SEC + "TRACEABILITY-MATRIX.md"
INVENTORY = REVIEWS + "baseline-findings.md"
INDEXES = {SEC + name + "README.md" for name in ("", "requirements/", "verification/", "secure-coding/")}
OP = r"SD-[A-Z]+-[0-9]{2}"
CASE = r"[ABC]-[0-9]{2}"
CLAUSE = OP + r"\.[0-9]+"
KEY = r"(?:ASSET|OBJ|THR|RISK)-[A-Z]+-[0-9]{2}(?:/[0-9]{2})*"
ANCHOR = re.compile(r'<a id="([^"]+)"></a>')


def _require(condition, message):
    if not condition:
        raise ValueError(message)


def _table(text, pattern):
    """Select complete rows by their first cell, never across line breaks."""
    for line in text.splitlines():
        if line.startswith("| ") and re.match(pattern, line[2:]):
            _require(line.endswith("|"), "Incomplete table row")
            yield [part.strip() for part in line[1:-1].split("|")]


def _excerpt(text):
    return re.sub(r"\[([^\]\n]+)\]\([^)\n]+\)", r"\1", text).replace("`", "").strip()


def _check_anchor(text, anchor):
    _require(text.count(f'<a id="{anchor}"></a>') == 1, "Missing or ambiguous source anchor")


def _section(text, anchor):
    return review_sections.section(text, anchor)


def _pair(path):
    if path in INDEXES or path == INVENTORY:
        return None
    for base in (SEC, "docs/conventions/", "docs/guides/", "docs/"):
        if path.startswith(base):
            return base + "ru/" + path[len(base):]
    raise ValueError("Invalid catalog path")


def _check_pair(documents, path):
    translated = _pair(path)
    for source, target in ((path, translated), (translated, path)):
        text = documents.get(source, "")
        address = posixpath.relpath(target, posixpath.dirname(source))
        _require(f"]({address})" in text, "Missing language pair or return link")
    if path.startswith((DESIGN, REVIEWS)) or path in (MODEL, THREATS, RISKS, OBJECTIVES, MATRIX):
        _require(set(ANCHOR.findall(documents[path])) == set(ANCHOR.findall(documents[translated])),
                 "Language pair has different section anchors")
    if path in (OBJECTIVES, THREATS, RISKS, MATRIX) or path.startswith(DESIGN):
        pattern = rf"^\| ((?:{CLAUSE}|{CASE}) )" if path.startswith(DESIGN) else KEY
        _require(Counter(re.findall(pattern, documents[path], re.M)) ==
                 Counter(re.findall(pattern, documents[translated], re.M)),
                 "Language pair has different record IDs")
    if path == MATRIX:
        def paths(text):
            return Counter(tuple(cells[:2]) for cells in _table(text, "ASSET-"))
        _require(paths(documents[path]) == paths(documents[translated]), "Different matrix paths")


def _check_sections(documents):
    """Check links inside this snapshot. Cross-project links belong to the Git check."""
    anchors = {}
    for path, text in documents.items():
        ids = ANCHOR.findall(text)
        anchors[path] = set(ids)
        _require(len(ids) == len(anchors[path]), "Duplicate source anchor")
        if title := plan_scope.GUIDE_HEADINGS.get(path):
            review_sections.unanchored(text, title)
            slug = title[3:].lower().replace(" ", "-")
            _require(slug not in anchors[path], "Duplicate recovery guide heading")
            anchors[path].add(slug)
    for path, text in documents.items():
        for dest, fragment in re.findall(r"\]\(([^\s#():]*)#([^()\s]+)\)", text):
            target = posixpath.join(posixpath.dirname(path), unquote(dest)) if dest else path
            target = posixpath.normpath(target)
            if target in anchors:
                _require(unquote(fragment) in anchors[target], "Broken section reference")


class _Graph:
    """Collect canonical IDs before resolving references in either direction."""

    def __init__(self, documents):
        self.documents = documents
        self.nodes = {}
        self.edges = set()
        self.modules = {}

    def add(self, key, kind, title, source, body, status, **fields):
        _require(key not in self.nodes and title and body and status, "Invalid or duplicate catalog ID")
        record = dict(id=key, kind=kind, title=textwrap.shorten(title, width=128, placeholder="…"),
                      source=source, body=body, status=status,
                      links=[], **fields)
        if translation := _pair(source):
            record["translation"] = translation
        if anchor := fields.get("anchor"):
            _check_anchor(self.documents[source], anchor)
            if translation:
                _check_anchor(self.documents[translation], anchor)
        self.nodes[key] = record
        return record

    def link(self, source, relation, target):
        self.edges.add((source, relation, target))

    def resolve(self):
        for source, relation, target in sorted(self.edges):
            _require(source in self.nodes and target in self.nodes and target != source,
                     "Dangling catalog reference")
            self.nodes[source]["links"].append(dict(kind=relation, target=target))
        return list(self.nodes.values())


def _overview(graph):
    pages = {
        SEC + "README.md": "Overview", "docs/ARCHITECTURE.md": "Architecture",
        MODULES: "Modules", LIBRARIES: "Libraries", MODEL: "Threat model",
        THREATS: "Threat register", RISKS: "Risk register", OBJECTIVES: "Objectives",
        SEC + "SECURITY-EXCEPTIONS.md": "Exceptions", MATRIX: "Traceability",
        "docs/conventions/security-engineering-convention.md": "Secure design",
        DESIGN + "README.md": "Requirements", CODING: "Secure coding",
        SEC + "secure-coding/README.md": "Rule cards", SEC + "secure-coding/adoption.md": "Adoption",
        SEC + "secure-coding/guidance/examples.md": "Examples", REVIEWS + "README.md": "Verification",
    }
    for path, name in pages.items():
        key = name.upper().replace(" ", "-")
        text = graph.documents[path]
        graph.add(key, "Overview", name, path, _excerpt(text[:700]), "Reference", area=name)
        if key != "OVERVIEW":
            graph.link("OVERVIEW", "section", key)


def _modules(graph):
    libraries = {label.strip("`") for label, *_ in _table(graph.documents[LIBRARIES], r"`ioc-")}
    mapped = set()
    for ref, description in _table(graph.documents[MODULES], r"\["):
        match = re.fullmatch(r"\[([\w-]+)\]\(\.\./([\w-]+)/\1/README.md\)( †)?", ref)
        _require(match, "Unknown module reference")
        name, family, published = match.groups()
        path = family + "/" + name
        key = "MODULE-" + name
        graph.modules[path] = key
        item = graph.add(key, "Module", name, MODULES, description, "Module map", modules=[path], area=family)
        graph.link("MODULES", "module", key)
        if published:
            artifact = "ioc-" + name.removeprefix("adapter-")
            _require(artifact in libraries, "Unlisted library")
            item["libraries"] = [artifact]
            mapped.add(artifact)
            graph.link(key, "catalog", "LIBRARIES")
    _require(mapped and mapped == libraries, "Incomplete published module map")


def _registers(graph):
    docs = graph.documents
    for ref, *_ in _table(docs[MODEL], r"\[B\d"):
        match = re.fullmatch(r"\[(B\d+) · (.+)\]\(THREAT-REGISTER\.md#(b\d+)\)", ref)
        _require(match and match[1].lower() == match[3], "Unresolved boundary")
        key, title, anchor = match.groups()
        graph.add(key, "Boundary", title, THREATS, _section(docs[THREATS], anchor),
                  "STRIDE", anchor=anchor, area=key)
        graph.link("THREAT-MODEL", "boundary", key)
    for cells in _table(docs[OBJECTIVES], "ASSET-"):
        asset, goal = re.findall(KEY, " ".join(cells[:2]))
        if "→" in cells[0]:
            title, outcome = cells[1].split(" → ")
            owner = cells[2]
        else:
            title, owner = cells[0].split(" · ")[1].rstrip(")").rsplit(" (", 1)
            outcome = cells[1].split(" · ", 1)[1]
        for key, kind, label in ((asset, "Asset", title), (goal, "Objective", outcome)):
            graph.add(key, kind, label, OBJECTIVES, " · ".join(cells), "Objective",
                      owner=owner, area=asset.split("-")[1])
        graph.link(asset, "objective", goal)
        for boundary in re.findall(r"\bB\d+\b", cells[2]):
            graph.link(asset, "boundary", boundary)
    for cells in _table(docs[THREATS], "(?:THR|OBJ)-"):
        body = " · ".join(cells)
        key, = re.findall(r"THR-[A-Z]+-\d\d", body)
        scenario = cells[2] if len(cells) == 4 else cells[1].split(" · ")[-1]
        category = re.search(r"THR-[A-Z]+-\d\d (?:\(([STRIDE/]+)\)|· ([STRIDE/]+) ·)", body)
        _require(category, "Missing threat category")
        graph.add(key, "Threat", scenario, THREATS, body, "Scenario", area=key.split("-")[1],
                  stride=category[1] or category[2])
    convention = "docs/conventions/security-engineering-convention.md"
    assessments = ratings.assessments(docs[RISKS], docs[_pair(RISKS)],
                                      docs[convention], docs[_pair(convention)])
    for cells in _table(docs[RISKS], "RISK-"):
        key, _, owner = cells[0].partition(" · ")
        estimate = cells[2] if cells[1].startswith("THR-") else cells[1]
        title = estimate if cells[1].startswith("THR-") else estimate + " · " + cells[2]
        item = graph.add(key, "Risk", _excerpt(title), RISKS, " · ".join(cells),
                         "Risk assessment", area=key.split("-")[1], **assessments.pop(key))
        item["treatmentNote"] = _excerpt(" · ".join(cells[3 if cells[1].startswith("THR-") else 2:]))
        if owner:
            item["owner"] = owner
    _require(not assessments, "Missing risk assessment")


def _expand(cell):
    match = re.fullmatch(r"([A-Z]+-[A-Z]+-)(\d\d(?:/\d\d)*)", cell)
    _require(match, "Invalid register reference")
    prefix, first = match.groups()
    return [prefix + value for value in first.split("/")]


def _matrix_rows(text):
    """Expand shorthand only within the design section that defines it."""
    for section in re.split("^## ", text, flags=re.M):
        context = re.search(OP, section)
        _require(context, "Missing design context in matrix")
        for cells in _table(section, "ASSET-"):
            expr = _excerpt(cells[2]).replace(context[0], "").removesuffix(", failure boundary")
            targets = [] if expr in ("Handoff condition", "Deployment condition") else list(
                _clauses(context[0], expr))
            yield cells, targets


def link_findings(documents, findings, records):
    """Attach explicit matrix mentions only. An issue may concern several distinct risks."""
    index = {row["id"]: row for row in findings}
    for cells, _ in _matrix_rows(documents[MATRIX]):
        references = re.findall(r"(?<![\w-])([A-Z]+(?:-[A-Z]+)*-[0-9]+)(?![\w-])",
                                _excerpt(" ".join(cells[3:])))
        for key in sorted(index.keys() & set(references)):
            for target in cells[1].split(" → "):
                edge = dict(kind="matrix reference", target=target)
                if edge not in index[key]["links"]:
                    index[key]["links"].append(edge)
    # Keep historical severity separate from the queue's current priority and status.
    reviews = {r["source"]: r for r in records if r["kind"] == "Evidence" and not r["id"].startswith("RESULT-")}
    inventory = documents[INVENTORY]
    stamp = re.search(r"^(\d{4}-\d\d-\d\d) · `([a-f\d]{8,40})`",
                      inventory, re.M)
    _require(stamp, "Missing assessment date")
    date_fields = dict(inventory=INVENTORY, assessmentDate=date.fromisoformat(stamp[1]).isoformat(),
                       assessmentBaseline=stamp[2])
    seen = set()
    for ref, severity, _, _ in _table(inventory, r"\["):
        match = re.fullmatch(r"\[([\w-]+)\]\(([\w-]+-review\.md)(?:#([\w-]+))?\)", ref)
        _require(match and match[1] not in seen and severity in {"Critical", "High", "Medium", "Low"},
                 "Invalid finding assessment")
        key, name, anchor = match.groups()
        seen.add(key)
        target = reviews[REVIEWS + name]
        if anchor:
            _check_anchor(documents[target["source"]], anchor)
        if key in index:
            index[key].update(severity=severity, **date_fields)
            index[key]["links"].append(dict(kind="assessment", target=target["id"]))
    for key, assessment, _ in _table(inventory, r"FIND-BASE-"):
        severity, state = assessment.split(" · ", 1)
        _require(key not in seen and severity in {"Critical", "High", "Medium", "Low"},
                 "Invalid documentation assessment")
        seen.add(key)
        if key in index:
            _require(state == "Open", "Documentation assessment conflicts with queue")
            index[key].update(severity=severity, **date_fields)
    queue = documents[REVIEWS + "remediation-queue.md"]
    for issue, name, anchor, retired in re.findall(
            r"\[([\w-]+)\]\(([\w-]+-review\.md)#([\w-]+)\) resolved one \w+ P[0-3] finding, (FIND-[\w-]+)\.",
            queue):
        proof, = [r for r in records if r["source"] == REVIEWS + name and r.get("anchor") == anchor]
        _require(retired in seen and retired not in index and issue in index and index[issue]["status"] == "closed"
                 and retired + " is closed for " in proof["body"] and
                 dict(kind="verification result", target=proof["id"]) in index[issue]["links"],
                 "Inconsistent closure reference")
        # A related repair is not a rename or a second canonical record.
        index[issue].setdefault("resolvedFindings", []).append(retired)
    names = {name.casefold(): key for key, finding in index.items()
             for name in (key, *finding.get("aliases", []), *finding.get("resolvedFindings", []))}
    # Only the scoped paragraph can attest to the mention. A review of the
    # same operation is insufficient to associate every case with a finding.
    for row in records:
        if row["kind"] == "Evidence" and row["id"].startswith("RESULT-"):
            paired = translation_terms(row, documents[row["translation"]])
            mentions = identifiers.references("\n".join((row["title"], row["body"], paired)), names)
            if verdict := row.get("verdictText"):
                verdict["findingReferences"] = sorted(identifiers.references(
                    verdict["en"] + "\n" + verdict["ru"], names))
            observations = {}
            for note in row.get("caseNotes", {}).values():
                # The excerpt may reference a specific finding via the label,
                # the card's Markdown destination or a historical identifier.
                terms = [row["title"], note["en"], note["ru"], note.get("assessmentEn", ""),
                         note.get("assessmentRu", "")]
                references = identifiers.references("\n".join(terms), names)
                if references:
                    note["findingReferences"] = sorted(references)
                    mentions.update(references)
                for key in note.get("deviations", ()):
                    _require(key in index, "Unknown observed finding")
                    clauses = [note["deviationClause"]] if "deviationClause" in note else note["clauses"]
                    observations.setdefault(key, set()).update(clauses)
            for subject in review_sections.findings(row["body"]):
                if subject.key in index:
                    observations.setdefault(subject.key, set()).add(subject.clause)
            for key, clauses in sorted(observations.items()):
                for clause in sorted(clauses):
                    edge = dict(kind="review clause", target=clause)
                    if edge not in index[key]["links"]:
                        index[key]["links"].append(edge)
                index[key]["links"].append(dict(kind="review observation", target=row["id"]))
            for key in sorted(mentions):
                if not any(edge["target"] == row["id"] for edge in index[key]["links"]):
                    row["links"].append(dict(kind="mentions", target=key))


def _matrix(graph):
    used = set()
    for cells, targets in _matrix_rows(graph.documents[MATRIX]):
        assets, objectives = cells[0].split(" → ")
        threat, risk = cells[1].split(" → ")
        _require(graph.nodes.get(threat, {}).get("kind") == "Threat" and
                 graph.nodes.get(risk, {}).get("kind") == "Risk", "Invalid matrix subjects")
        # A threat may contribute to several risks, with different sets of
        # affected assets. Retain the row boundary to avoid a Cartesian product.
        paths = graph.nodes[threat].setdefault("riskAssets", {})
        members = _expand(assets)
        _require(risk not in paths and len(members) == len(set(members)), "Duplicate matrix row or asset")
        paths[risk] = sorted(members)
        used.update((threat, risk))
        for asset, goal in zip(members, _expand(objectives), strict=True):
            _require((asset, "objective", goal) in graph.edges, "Conflicting objective")
            graph.link(asset, "matrix", threat)
            graph.link(goal, "matrix", threat)
            used.update((asset, goal))
        graph.link(threat, "matrix", risk)
        for clause in targets:
            if (risk, "requirement", clause) not in graph.edges:
                graph.link(risk, "matrix", clause)
    expected = {key for key in graph.nodes if re.fullmatch(KEY, key)}
    _require(used and used == expected, "Incomplete traceability matrix")


def _clauses(operation, expression):
    """Expand only the card grammar .1, .2–.4 and reject unknown separators."""
    for term in expression.split(", "):
        match = re.fullmatch(r"\.([1-9]\d?)(?:–\.([1-9]\d?))?", term)
        _require(match, "Unknown clause notation")
        first, last = int(match[1]), int(match[2] or match[1])
        _require(first <= last, "Invalid clause range")
        yield from (f"{operation}.{n}" for n in range(first, last + 1))


def _risks(field):
    """Resolve the short numeric risk column in the two SMB import cards."""
    if field.startswith("RISK-"):
        for ref in field.split(", "):
            yield from _expand(ref)
        return
    for term in field.split(", "):
        match = re.fullmatch(r"([0-9]{2})(?:–([0-9]{2}))?", term)
        _require(match, "Unknown SMB risk notation")
        first, last = int(match[1]), int(match[2] or match[1])
        _require(first <= last, "Invalid risk range")
        yield from (f"RISK-SMB-{n:02}" for n in range(first, last + 1))


def _module_links(graph, record, text, relation):
    """Module links mean direct source references, never inferred compliance."""
    modules = sorted(path for path in graph.modules if f"](../../../{path}/" in text)
    record["modules"] = modules
    record["libraries"] = sorted(lib for path in modules
                                 for lib in graph.nodes[graph.modules[path]].get("libraries", []))
    for path in modules:
        graph.link(graph.modules[path], relation, record["id"])


def _requirements(graph, operation, path, context):
    card = graph.documents[path]
    trace = {}
    for expression, *cells in _table(_section(card, "trace"), r"\.\d"):
        for clause in _clauses(operation, expression):
            # A clause can have multiple controls in the source map.
            trace[clause] = trace.get(clause, "") + "\n" + " · ".join(cells)

    requirements = _section(card, "requirements")
    # The first fetch contract keeps priority and rationale in a separate table.
    grouped = {}
    for expr, _, priority, rationale in _table(requirements, r"\.\d"):
        for clause in _clauses(operation, expr):
            _require(clause not in grouped, "Conflicting priority")
            grouped[clause] = (priority, rationale.partition(" · ")[0])

    for key, *cells in _table(requirements, "SD-"):
        _require(re.fullmatch(CLAUSE, key) and key.startswith(operation + ".") and key in trace,
                 "Missing implementation map entry")
        if operation == "SD-SMB-01":
            obligation, owner = cells
            priority, risks = grouped.pop(key)
        else:
            classification, risks, obligation, *owners = cells
            priority = classification.split(" · ")[-1]
            owner = owners[0] if owners else context["owner"]
            _require(risks.startswith("RISK-") or operation in ("SD-SMB-02", "SD-SMB-03"),
                     "Missing risk prefix")
        _require(priority in ("Critical", "High", "Medium", "Low"), "Unknown requirement priority")
        item = graph.add(key, "Requirement", _excerpt(obligation), path, " · ".join(cells),
                         anchor="requirements", priority=priority, owner=owner,
                         conditionText=obligation, implementationNote=_excerpt(trace[key]),
                         cardStatus=context["meta"]["status"], decision=context["decision"],
                         **context["meta"])
        graph.link(operation, "clause", key)
        for risk in _risks(risks):
            graph.link(risk, "requirement", key)
        _module_links(graph, item, trace[key], "implementation map")
    _require(trace and not grouped and trace.keys() <= graph.nodes.keys(), "Unmatched clause mapping")

    covered = set()
    translated = _section(graph.documents[_pair(path)], "acceptance")
    translated_plan = {name: ("All" if expr == "Все" else expr, " · ".join(parts))
                       for name, expr, *parts in _table(translated, r"[ABC]-")}
    for name, expr, *cells in _table(_section(card, "acceptance"), r"[ABC]-"):
        other, translated_action = translated_plan.pop(name, (None, None))
        _require(other == expr, "Different translated case plan")
        _require(re.fullmatch(CASE, name) and cells, "Invalid case ID")
        case = f"{operation}.{name}"
        plan_scope.check_references(case, " · ".join(cells), translated_action)
        graph.add(case, "Case", _excerpt(cells[0]), path, " · ".join(cells), "Planned check",
                  anchor="acceptance", operations=[operation], area=context["meta"]["area"],
                  **{k: context["meta"][k] for k in ("profile", "profileSource") if k in context["meta"]})
        for clause in trace if expr == "All" else _clauses(operation, expr):
            graph.link(clause, "planned case", case)
            covered.add(clause)
    _require(not translated_plan and covered == trace.keys(), "Missing or unknown case clause")


def _decisions(graph, operation, path, decision):
    """Apply the register's explicit clause decisions without approving the whole card."""
    refs = re.findall(r"\[([^\]]+ agreed)\]\(([^)#]+)#([\w-]+)\)", decision)
    _require(len(refs) == decision.count(" agreed"), "Unrecognized partial decision")
    card = graph.documents[path]
    if re.search(r"owner agreed|under G01", card, re.I):
        _require(refs, "Missing agreement in the requirements index")
    # These are the explicit whole-clause and partial agreements in this edition.
    # Reject index edits that point to an existing but different draft clause.
    recorded = {}
    for expr in re.findall(r"owner agreed to (\.\d+(?:–\.\d+)?) (?:only|as MUST)", card, re.I):
        for key in _clauses(operation, expr):
            recorded[key] = "agreed"
    for expr in re.findall(r"For (\.\d+) the owner agreed to ", card):
        for key in _clauses(operation, expr):
            recorded[key] = "partially agreed"
    resolved = {}
    for label, file, anchor in refs:
        _require(file == operation + ".md", "Decision belongs to another operation")
        details = _section(card, anchor)
        if label == "G01 agreed":
            _require("G01" in details, "Missing recovery agreement")
            if anchor == "g01":
                clause = re.search(CLAUSE, details.splitlines()[0])
                _require(clause and clause[0].startswith(operation + "."), "Unscoped G01")
                _require("agreed to [G01](#g01) under ." + clause[0].split(".")[1] + " " in card,
                         "Recovery decision and clause disagree")
                graph.add("G01", "Decision", "Recovery contract", path, details,
                          "Agreed", anchor=anchor, operations=[operation], area="STATE")
                graph.link(clause[0], "limited agreement", "G01")
                graph.nodes[clause[0]]["status"] = "G01 agreed"
            else:
                _require("SD-STATE-02.md#g01" in details, "Unknown recovery scope")
            graph.link(operation, "commit boundaries", "G01")
            continue
        expression, status = label.split(" ", 1)
        _require(status in {"agreed", "partially agreed"}, "Unknown clause decision")
        for key in _clauses(operation, expression):
            _require(key in graph.nodes and key not in resolved, "Unknown or conflicting decision")
            resolved[key] = status
            item = graph.nodes[key]
            item["status"] = status.capitalize()
            item["decisionAnchor"] = anchor
            if status == "partially agreed":
                item["body"] += "\n\n" + details.split("\n|", 1)[0].strip()
    _require(resolved == recorded, "Index conflicts with recorded clause decisions")


def _design_basis(card, design, translated=False):
    """Remove only the revision slot in the two documented Basis forms.

    Keep Markdown targets as part of the conditions, even when their labels
    are identical. A hash in a policy, URL or other prose is not a baseline.
    """
    sha = r"(?:[a-f0-9]{40}|[a-f0-9]{8})"
    tail = re.search(rf" · (`?)({sha})\1$", design)
    rows = list(_table(card, r"(?:Основа|Основание) \|" if translated else r"Basis \|"))
    slots = re.findall(rf" · `?{sha}`?(?= · |$)", design)
    _require(len(slots) == int(bool(tail)), "Ambiguous design revision")
    if not rows:
        _require(tail, "Missing design revision")
        return {"baseline": tail[2]}
    _require(len(rows) == 1 and len(rows[0]) == 2 and not tail, "Ambiguous design revision")
    value = rows[0][1]
    leading = re.fullmatch(rf"`({sha})` · (.+)", value)
    if leading:
        version, profile = leading.groups()
        _require(not re.match(rf"`{sha}` · ", profile), "Repeated design revision")
    else:
        prefix, link = ("Действующая", "на") if translated else ("Existing", "at")
        inline = re.fullmatch(rf"({prefix} \[[^\]]+\]\([^)]+\)) {link} `({sha})`, (.+)", value)
        _require(inline, "Unknown Basis form")
        version, profile = inline[2], inline[1] + ", " + inline[3]
        _require(not re.search(rf"(?: at | на )`{sha}`, ", inline[3]), "Repeated design revision")
    _require(_excerpt(profile), "Missing conditions in Basis")
    return dict(baseline=version, profile=_excerpt(profile), profileSource=profile)


def _profile_targets(path, profile):
    """Compare links in the two layouts independently of their visible labels."""
    for target in re.findall(r"\]\(([^)]+)\)", profile):
        name = posixpath.normpath(posixpath.join(posixpath.dirname(path), target))
        if name.startswith("docs/dev/ru/"):
            name = "docs/dev/" + name.removeprefix("docs/dev/ru/")
        yield name


def check_design_translations(documents, rows):
    """Check editorial agreement before delivery, separately from projecting the primary source."""
    for item in rows:
        if item["kind"] != "Operation":
            continue
        path = item["translation"]
        translated = documents[path]
        design, = _table(translated, r"Проект \|")
        other = _design_basis(translated, design[1], translated=True)
        _require(item["baseline"] == other["baseline"], "Conflicting design revisions")
        expected = list(_profile_targets(item["source"], item.get("profileSource", "")))
        actual = list(_profile_targets(path, other.get("profileSource", "")))
        _require(expected == actual, "Conflicting profile links")


def _plan_conditions(graph, operation, card, boundary):
    """Include shared instructions without coupling unrelated table rows.

    The operation sets the common profile. Numbered subsections narrow the
    subject, and a setup specific to one case family does not affect the rest.
    """
    clauses = {to for origin, kind, to in graph.edges if origin == operation and kind == "clause"}
    plans = {}
    for key, kind, target in graph.edges:
        if kind == "planned case" and key in clauses:
            plans.setdefault(target, set()).add(key)
    common = [boundary, _section(card, "scope")]
    mixed = []
    specific = {key: [] for key in clauses | plans.keys()}
    for anchor in ("requirements", "acceptance", "failure"):
        text = _section(card, anchor)
        main, *sections = re.split(r"(?m)(?=^### )", text)
        for paragraph in main.partition("\n")[2].strip().split("\n\n"):
            if paragraph.startswith("|") and anchor != "failure":
                # Individual obligation and case rows have their own definitions.
                continue
            if (operation in {"SD-SMB-01", "SD-SMB-03"} and anchor == "failure" and paragraph.startswith("|") or
                    operation == "SD-SMB-01" and anchor == "requirements" and paragraph.startswith("B is the lesser")):
                mixed.append(paragraph)
                continue
            if family := re.match(r"For ([ABC]) ", paragraph):
                targets = [case for case in plans if case.startswith(operation + "." + family[1] + "-")]
                _require(targets, "Unknown acceptance case family")
                for case in targets:
                    specific[case].append(paragraph)
            elif action := re.match(r"Proposed shutdown policy for ([ABC]-\d\d)\.", paragraph):
                case = operation + "." + action[1]
                _require(case in plans, "Unknown shutdown scenario")
                specific[case].append(paragraph)
            elif not ANCHOR.fullmatch(paragraph):
                common.append(plan_scope.common_condition(operation, anchor, paragraph))
        for block in sections:
            title, _, body = block.partition("\n")
            if (operation, anchor, title) in {
                    ("SD-SMB-02", "failure", "### Recovery by phase"),
                    ("SD-SMB-03", "requirements", "### Sizing proposal")}:
                mixed.append(block)
                continue
            subject = re.search(r"(?: under | for " + re.escape(operation) + r")(\.\d+)$", title)
            if not subject:
                common.append(block)
                continue
            key = operation + subject[1]
            _require(key in clauses, "Unknown subject of a shared condition")
            specific[key].append(body)
            for case, targets in plans.items():
                if targets == {key}:
                    specific[case].append(body)

    def digest(parts):
        return hashlib.sha256("\n".join(" ".join(part.split()) for part in parts if part.strip()).encode()).hexdigest()

    # A comparison checks both the case and its subject. Including a mixed
    # procedure in either definition would reintroduce unrelated branches.
    # Keep it on the operation. plan_scope assigns the individual conditions.
    expected = {"SD-SMB-01": 2, "SD-SMB-02": 1, "SD-SMB-03": 2}
    _require(len(mixed) == expected.get(operation, 0), "Unexpected shared procedure")
    graph.nodes[operation]["operationScope"] = digest(common + mixed)
    for key, terms in specific.items():
        graph.nodes[key]["operationScope"] = digest(common + terms)


def _operations(graph):
    index = graph.documents[DESIGN + "README.md"]
    paths = set()
    for label, translated, owner, decision, boundary in _table(index, r"\[SD-"):
        match = re.fullmatch(rf"\[({OP}) · (.+)\]\(\1\.md\)", label)
        _require(match, "Invalid design address")
        op, title = match.groups()
        path = DESIGN + op + ".md"
        _require(path in graph.documents and translated == f"[RU](../ru/requirements/{op}.md)",
                 "Missing operation or paired address")
        paths.add(path)
        card = graph.documents[path]
        design, = _table(card, r"Design \|")
        ru_design, = _table(graph.documents[_pair(path)], r"Проект \|")
        state = design[1].split()[0]
        _require(state == decision.split()[0] and
                 (state, ru_design[1].split()[0]) in {("Draft", "Черновик"), ("Accepted", "Accepted")},
                 "Conflicting design states")
        dated, = re.findall(r"\d{4}-\d{2}-\d{2}", design[1])
        _require(dated in decision and re.findall(r"\d{4}-\d\d-\d\d|\d\d\.\d\d\.\d{4}", ru_design[1])
                 in ([dated], [".".join(reversed(dated.split("-")))]), "Conflicting design dates")
        meta = dict(date=date.fromisoformat(dated).isoformat(), status=state,
                    operations=[op], area=op.split("-")[1])
        meta.update(_design_basis(card, design[1]))
        scope = _section(card, "scope")
        body = decision + "\n" + boundary + "\n\n" + scope
        record = graph.add(op, "Operation", title, path, body, anchor="scope", owner=owner, **meta)
        _module_links(graph, record, _section(card, "trace"), "implementation map")
        for trust in re.findall(r"\bB\d+\b", boundary):
            graph.link(trust, "scope", op)
        _requirements(graph, op, path, dict(meta=meta, owner=owner, decision=decision))
        _plan_conditions(graph, op, card, boundary)
        _decisions(graph, op, path, decision)
    _require(paths and paths == {p for p in graph.documents if p.startswith(DESIGN + "SD-")},
             "Incomplete design index")


def _review_context(text):
    """Keep the original review baseline separate from later, scoped observations."""
    header = re.search(r"^1 · (?:Retrospective review of existing controls · )?SI-\d · "
                       r"(\d{4}-\d{2}-\d{2}) · `?([0-9a-f]{8,40})`? · (.+)$", text, re.M)
    if header:
        return dict(date=date.fromisoformat(header[1]).isoformat(), baseline=header[2], owner=header[3])
    start = "\n".join(text.splitlines()[:11])
    header = re.search(r"^(?:Retrospective on )?(\d{4}-\d{2}-\d{2})\b.{0,300}?`([0-9a-f]{8,40})`",
                       start, re.M | re.S)
    if header:
        return dict(date=date.fromisoformat(header[1]).isoformat(), baseline=header[2])
    header = re.search(r"^(\d{1,2} [A-Z][a-z]+ \d{4}), baseline ([0-9a-f]{8,40})\.", start, re.M)
    if header:
        day, month, year = header[1].split()
        return dict(date=date(int(year), list(calendar.month_name).index(month), int(day)).isoformat(),
                    baseline=header[2])
    return {}


def _case_group(expression):
    """Resolve grouped IDs in the operation's namespace, including inclusive ranges."""
    cases = []
    for term in re.split(r", | and | и ", expression):
        first, _, last = term.partition("–")
        _require(re.fullmatch(CASE, first), "Unknown case reference")
        if last:
            _require(re.fullmatch(CASE, last) and first[0] == last[0] and first < last,
                     "Invalid case range")
            cases.extend(f"{first[0]}-{i:02}" for i in range(int(first[2:]), int(last[2:]) + 1))
        else:
            _require(term == first, "Incomplete case range")
            cases.append(first)
    _require(len(cases) == len(set(cases)), "Repeated case reference")
    return cases


def _link_observation(graph, review, item, case):
    """Match the specific excerpt to the plan, never the entire plan to the excerpt."""
    planned = {source for source, kind, target in graph.edges if kind == "planned case" and target == case}
    note = item.get("caseNotes", {}).get(case)
    if note and "clauses" in note:
        clauses = note["clauses"]
    elif item.get("checkedCase") == case:
        clauses = [item["checkedRequirement"]]
    else:
        _require(len(planned) == 1, "Review the subjects of the shared case")
        clauses = list(planned)
        if note:
            note["clauses"] = clauses
    _require(planned and len(clauses) == len(set(clauses)) and set(clauses) <= planned,
             "Observation outside the acceptance plan")
    for clause in clauses:
        graph.link(item["id"], "observed clause", clause)
    graph.link(case, "review section", review)
    graph.link(case, "observation", item["id"])


def _context(graph, case, context):
    planned = {source for source, kind, target in graph.edges if kind == "planned case" and target == case}
    if "clauses" not in context:
        _require(len(planned) == 1, "Review the subjects of the shared analysis")
        context["clauses"] = list(planned)
    _require(planned and set(context["clauses"]) <= planned, "Reading material outside the case plan")
    graph.nodes[case].setdefault("caseMaterial", []).append(context)
    graph.link(case, "review context", context["review"])


def _other_observations(graph, path, review, text, translation):
    for case, context in review_notes.materials(review, text, translation):
        _context(graph, case, context)
    for anchor, passage, notes, fields in review_notes.episodes(review, text, translation):
        key = review.removeprefix("REVIEW-")
        operations = sorted({case.split(".")[0] for case in notes})
        areas = {op.split("-")[1] for op in operations}
        subject = key if key.startswith("SD-") else " · ".join(operations)
        title = subject + " · " + _excerpt(passage.splitlines()[0].lstrip("# "))
        item = graph.add(f"RESULT-{key}.{anchor}", "Evidence", title, path, passage, "Case review",
                         caseNotes=notes, operations=operations,
                         area=areas.pop() if len(areas) == 1 else "", evidence=passage, **fields)
        for case in notes:
            _link_observation(graph, review, item, case)
        graph.link(item["id"], "full review", review)


def _case_results(graph, path, op, review, text, translation):
    """Match actual observations to the acceptance plan, separately from verdicts."""
    pattern = rf'^<a id="([\w-]+)"></a>\n### ({CASE}[^·\n]*) · (.+)$'
    headings = re.findall(pattern, text, re.M)
    for version in (text, translation):
        _require(len(headings) == len(re.findall(rf"^### {CASE}", version, re.M)), "Unpaired case review")
    for anchor, expression, title in headings:
        passage = review_sections.section(text, anchor, 3)
        translated = review_sections.section(translation, anchor, 3)
        cases = _case_group(expression)
        other = translated.splitlines()[0].partition(" · ")[0].removeprefix("### ")
        _require(cases == _case_group(other), "Translated case mismatch")
        fields, subjects = review_sections.case_fields(passage, translated)
        for subject in subjects:
            _require(subject.clause.startswith(op + ".") and
                     (subject.risk, "requirement", subject.clause) in graph.edges and
                     any((subject.clause, "planned case", f"{op}.{case}") in graph.edges for case in cases),
                     "Finding outside the reviewed risk or plan")
        materials = review_sections.analysis(op, anchor, cases, passage, translated)
        _require(not (materials and fields.get("outcome")), "Reassess the analysed case before adding a verdict")
        notes = {} if materials else review_sections.grouped_notes(op, anchor, cases, passage, translated)
        additional = review_notes.shared(op, anchor, passage, translated)
        review_notes.recovery_assessment(op, anchor, additional, text, translation)
        _require(not (additional and materials) and not notes.keys() & additional.keys(),
                 "Conflicting observation subjects")
        notes.update(additional)
        clause = fields.get("checkedRequirement")
        if clause and len(cases) == 1:
            fields["checkedCase"] = f"{op}.{cases[0]}"
        if notes:
            _require(all(f"{op}.{case}" in notes or f"{op}.{case}" == fields.get("checkedCase") for case in cases),
                     "Shared observation lacks its original case")
            fields["caseNotes"] = notes
            if clause:
                fields["verdictText"] = review_notes.verdict_text(op, anchor, clause, passage, translated)
        result = f"RESULT-{op}.{anchor}"
        status = "Case analysis" if materials else "Case review"
        subjects = {f"{op}.{case}" for case in cases} | notes.keys()
        operations = sorted({case.split(".")[0] for case in subjects})
        item = graph.add(result, "Evidence", f"{op} {expression} · {title}", path, passage, status,
                         evidence=passage, anchor=anchor, operations=operations, area=op.split("-")[1], **fields)
        for key in sorted(subjects):
            if materials:
                _context(graph, key, dict(materials[key], review=result, anchor=anchor))
                graph.link(key, "review section", review)
            else:
                _link_observation(graph, review, item, key)
        graph.link(result, "full review", review)
        if clause:
            graph.link(result, "checked clause", clause)


def _local_result(graph, path, op, review, source, translation, clause, case, integration_day):
    """A working tree has a base revision, not an attested result revision."""
    anchor = "ops-10-verification"
    text = review_sections.section(source, anchor, 2)
    translated = review_sections.section(translation, anchor, 2)
    heading = re.fullmatch(r"## 7–9 · OPS-10 · (\d{4}-\d{2}-\d{2}) · Local verification", text.splitlines()[0])
    _require(heading, "Missing local verification date")
    day = date.fromisoformat(heading[1])
    bases = re.findall(r"In the working tree based on `([a-f0-9]{8,40})`", text)
    subject = f"**8 · {clause}, {case.split('.')[-1]} · "
    _require(day <= integration_day and translated.splitlines()[0] ==
             "## 7–9 · OPS-10 · " + day.strftime("%d.%m.%Y") + " · Локальная проверка"
             and len(bases) == 1 and bases == re.findall(r"В рабочем дереве на `([a-f0-9]{8,40})`", translated)
             and all(part.count("**8 · ") == 1 and subject + result in part
                     for part, result in ((text, "PASS within the tested scope.**"),
                                          (translated, "PASS в проверенной области.**")))
             and "temporary SQLite files" in text and "временные файлы SQLite" in translated,
             "Inconsistent local verification")
    key = f"RESULT-{op}.{anchor}"
    additional = review_notes.shared(op, anchor, text, translated)
    _require(case not in additional, "A partial observation cannot replace the verified subject")
    operations = sorted({op, *(s.split(".")[0] for s in additional)})
    item = graph.add(key, "Evidence", f"{op} {case.split('.')[-1]} · SQLite · CLI and Actuator", path,
                     text, "Local verification", anchor=anchor, operations=operations, area="CSV",
                     date=day.isoformat(), baseline=bases[0], outcome="PASS", checkedCase=case,
                     checkedRequirement=clause, scope="SQLite · CLI and Actuator", evidence=text,
                     caseNotes=additional, verdictText=review_notes.verdict_text(op, anchor, clause, text, translated))
    for check in additional:
        _link_observation(graph, review, item, check)
    graph.link(case, "observation", key)
    graph.link(key, "checked clause", clause)
    graph.link(key, "full review", review)
    return key


def _integration_result(graph, path, op, review, source, translation):
    """Keep both SQLite runs separate from each other and the design gate."""
    anchor = "ops-10-integration"
    text = review_sections.section(source, anchor, 2)
    translated = review_sections.section(translation, anchor, 2)
    stamp = re.fullmatch(r"## OPS-10 · Integration verification · (\d{4}-\d{2}-\d{2})", text.splitlines()[0])
    _require(stamp, "Missing integration date")
    day = date.fromisoformat(stamp[1])
    commits = r"/commit/([0-9a-f]{40})\)"
    versions = re.findall(commits, text)
    closed = re.search(r"\*\*FIND-CSV-41 is closed for (SD-CSV-04\.3) case (B-03)\.\*\*", text)
    requirement = DESIGN + op + ".md"
    _require(translated.splitlines()[0] == "## OPS-10 · Проверка после слияния · " + day.strftime("%d.%m.%Y")
             and len(versions) == 1 and versions == re.findall(commits, translated)
             and closed and "SQLite checks passed" in text and "На SQLite прошли" in translated
             and "The merged tree matches the tree that passed [local verification](#ops-10-verification)"
             in " ".join(text.split())
             and "Состав файлов совпал с тем, который прошёл [локальную проверку](#ops-10-verification)"
             in " ".join(translated.split())
             and f"**Замечание FIND-CSV-41 закрыто для {closed[1]} в объёме {closed[2]}.**" in translated
             and "passed the B-03 integration regression on SQLite" in graph.documents[requirement]
             and "Для OPS-10 проверка B-03 на SQLite пройдена." in graph.documents[_pair(requirement)],
             "Inconsistent integration result")
    key = f"RESULT-{op}.{anchor}"
    case = op + "." + closed[2]
    _require((closed[1], "planned case", case) in graph.edges, "Missing verification plan")
    local = _local_result(graph, path, op, review, source, translation, closed[1], case, day)
    graph.add(key, "Evidence", f"{op} {closed[2]} · SQLite · CLI and Actuator", path,
              text, "Integration verification", anchor=anchor, operations=[op], area="CSV",
              date=day.isoformat(), evidenceAt=versions[0],
              outcome="PASS", checkedCase=case, checkedRequirement=closed[1],
              scope="SQLite · CLI and Actuator", evidence=text)
    graph.link(case, "observation", key)
    graph.link(key, "checked clause", closed[1])
    graph.link(key, "integrates", local)
    graph.link(key, "full review", review)


def _resolve_context(graph, case, material):
    """Resolve the quoted section separately from the review and the experiment it cites."""
    review = graph.nodes[material["review"]]
    anchor = material["anchor"]
    if review.get("anchor") != anchor:
        key = "RESULT-" + review["id"].removeprefix("REVIEW-") + "." + anchor
        section = graph.nodes.get(key, {})
        _require(section.get("anchor") == anchor and section.get("source") == review["source"]
                 and section.get("translation") == review["translation"], "Missing cited review section")
        material["sourceRecord"] = key
    origin = material.get("referenceCase", case)
    if origin != case:
        _require(material.get("reference") and plan_scope.calls(case, origin)
                 and material["mode"] == "dependency", "Unknown reference to another case")
    if target := material.get("reference"):
        first = graph.nodes.get(target, {}).get("caseNotes", {}).get(origin)
        _require(first and "reference" not in first and (origin, "observation", target) in graph.edges
                 and (origin != case or first["clauses"] == material["clauses"]),
                 "Missing primary observation for a summary")


def _reviews(graph):
    reviewed = set()
    indexed = {}
    for label, translated, basis, _ in _table(graph.documents[REVIEWS + "README.md"], r"\["):
        match = re.fullmatch(r"\[([^]]+)\]\(([\w-]+-review.md)\)", label)
        _require(match, "Invalid verification index entry")
        title, name = match.groups()
        path = REVIEWS + name
        _require(translated == f"[RU](../ru/verification/{name})", "Unpaired review address")
        _require(path in graph.documents and path not in indexed, "Missing or duplicate review")
        text = graph.documents[path]
        op = basis.split()[0]
        specific = re.fullmatch(OP, op)
        key = "REVIEW-" + op if specific and text.startswith(f"# {op} · ") else name[:-3].upper()
        if name in {"smb-fetch-review.md", "smb-import-queue-review.md", "smb-import-copy-review.md"}:
            _require(specific and op.startswith("SD-SMB-"), "Missing SMB operation")
            key = "REVIEW-" + op
        indexed[path] = key
        fields = _review_context(text)
        status = "Review"
        source = review_sections.prose(text)
        translation = review_sections.prose(graph.documents[_pair(path)])
        if specific or name == "smb-pilot-review.md":
            decision = review_sections.section(source, "decision", 2)
            other = review_sections.section(translation, "decision", 2)
            fields["anchor"] = "decision"
            if specific:
                primary = key == "REVIEW-" + op
                if primary:
                    _require(op not in reviewed, "Duplicate operation review")
                    reviewed.add(op)
                graph.link(op, "review", key)
                fields.update(area=op.split("-")[1], operations=[op])
                scope = "operation" if primary else "activation"
            else:
                _require(basis == "SD-SMB-01–03", "Unexpected joint review scope")
                scope = "joint"
                fields.update(area="SMB", operations=["SD-SMB-01", "SD-SMB-02", "SD-SMB-03"])
                for subject in fields["operations"]:
                    graph.link(subject, "review", key)
                graph.link("VERIFICATION", "review", key)
            status, decision_fields = review_sections.decision(decision, other, scope)
            fields.update(decision_fields)
            basis += "\n\n" + decision
            if specific and text.startswith(f"# {op} · "):
                _case_results(graph, path, op, key, source, translation)
                if op == "SD-CSV-04":
                    _integration_result(graph, path, op, key, source, translation)
        else:
            graph.link("VERIFICATION", "review", key)
        _other_observations(graph, path, key, source, translation)
        for label, design in re.findall(
                rf"\[([^\]\n]+)\]\(\.\./requirements/({OP})\.md#acceptance\)", text):
            for case in re.findall(rf"\b{CASE}\b", label):
                graph.link(f"{design}.{case}", "referenced by review", key)
        item = graph.add(key, "Evidence", title, path, basis, status, evidence=text, **fields)
        _module_links(graph, item, text, "review reference")
    _require(reviewed == {k for k, item in graph.nodes.items() if item["kind"] == "Operation"},
             "Missing operation review")
    _require(indexed.keys() == {p for p in graph.documents if p.startswith(REVIEWS) and p.endswith("-review.md")},
             "Missing review index entry")
    review_notes.check_index(graph.nodes)
    # Some shared plans explicitly link a joint review across several operations.
    for row in graph.nodes.values():
        for case, note in row.get("caseNotes", {}).items():
            if target := note.get("reference"):
                original = graph.nodes[target]
                fragment = original.get("caseNotes", {}).get(case)
                _require(fragment and "reference" not in fragment and fragment["clauses"] == note["clauses"] and
                         all(row.get(field) in (None, original.get(field)) for field in ("date", "baseline")),
                         "Inconsistent summary of another observation")
                graph.link(row["id"], "summary of", target)
        if row["status"] == "Planned check":
            for material in row.get("caseMaterial", []):
                _resolve_context(graph, row["id"], material)
            for name in re.findall(r"\(\.\./verification/([\w-]+-review\.md)#[\w-]+\)", row["body"]):
                graph.link(row["id"], "plan reference", indexed[REVIEWS + name])


def _standard(text):
    """Keep condition groups separate from actual operation-level applicability."""
    for section in re.split("^## ", text, flags=re.M):
        rows = list(_table(section, '<a id="k'))
        if rows:
            scope = re.match(r"I{1,2}\. (.+) · (\d+)\n", section)
            _require(scope and len(rows) == int(scope[2]), "Rule section count mismatch")
            for ref, _, obligation in rows:
                yield scope[1], ref, obligation


def _rules(graph):
    docs = graph.documents
    adoption = docs[SEC + "secure-coding/adoption.md"]
    accepted = re.search(r"All (\d+) rules of edition (\d+) took effect .*? on (\d{4}-\d{2}-\d{2})", adoption)
    _require(accepted, "Review the current rule adoption scope")
    rules = set()
    plans = {}
    for clause, relation, case in graph.edges:
        if relation == "planned case":
            plans.setdefault(clause, set()).add(case)
    for scope, ref, obligation in _standard(docs[CODING]):
        match = re.fullmatch(
            r'<a id="(k\d+-\d+)"></a>\[(К\d+\.\d+)\]\(\.\./security/secure-coding/rules/(\w+\.md)#\1\)', ref)
        _require(match, "Unknown rule reference")
        anchor, key, file = match.groups()
        _require(key == "К" + anchor[1:].replace("-", "."), "Rule anchor mismatch")
        rules.add(anchor)
        path = SEC + "secure-coding/rules/" + file
        _require(path in docs, "Missing rule card")
        card = _section(docs[path], anchor)
        ru_card = _section(docs[_pair(path)], anchor)
        _require(f"[{key}]" in card and f"[{key}]" in ru_card and
                 ref.replace("../security/", "../../security/ru/") in docs[_pair(CODING)],
                 "Inconsistent translated rule")
        criteria = list(_table(card, r"C\d"))
        for version in (criteria, _table(ru_card, r"C\d")):
            _require([x[0].split()[0] for x in version] == [f"C{i}" for i in range(1, 9)],
                     "Incomplete rule criteria")
        title = card.splitlines()[0].split(" · ", 1)[1]
        body = obligation + "\n\n" + " · ".join(criteria[2])
        item = graph.add(key, "Rule", title, CODING, body, f"Edition {accepted[2]} · in force",
                         anchor=anchor, aliases=[anchor, "K" + key[1:]], date=accepted[3], area=key.split(".")[0],
                         owner=criteria[7][1], applicability=scope)
        check = "CHECK-" + anchor.upper()
        graph.add(check, "Case", title, path, criteria[5][1], "Check method",
                  anchor=anchor, area=item["area"])
        graph.link(key, "check method", check)
        for label, op in re.findall(
                rf"\[([^\]]+)\]\(\.\./\.\./requirements/({OP})\.md(?:#[\w-]+)?\)", criteria[1][1]):
            clauses = re.findall(CLAUSE, label)
            _require(all(c.startswith(op + ".") for c in clauses), "Inconsistent rule basis")
            for target in clauses or [op]:
                graph.link(key, "basis", target)
                for case in plans.get(target, ()):
                    graph.link(key, "via " + target, case)
    _require(len(rules) == int(accepted[1]), "Incomplete rule register")


def translation_terms(row, text):
    """Select the paired passage by identity, not the first mention of a case or ID."""
    kind, key = row["kind"], row["id"]
    if kind == "Overview":
        return _excerpt(text[:700])
    if kind == "Operation":
        return text.splitlines()[0] + "\n" + _section(text, row["anchor"])
    if row["status"] in {"Case review", "Case analysis"}:
        if "translationHeading" in row:
            return review_sections.unanchored(review_sections.prose(text), row["translationHeading"])
        return review_notes.fragment(review_sections.prose(text), row["anchor"])
    if kind in {"Boundary", "Decision"} or row["status"] in {"Local verification", "Integration verification"}:
        return _section(text, row["anchor"])
    if kind == "Evidence" or row["source"].startswith("docs/known-issues/"):
        return text

    lines = text.splitlines()
    if kind in {"Requirement", "Case"}:
        lines = _section(text, row["anchor"]).splitlines()
        if kind == "Case" and row["status"] == "Check method":
            prefix = "| C6 "
        else:
            local = key.split(".")[-1] if kind == "Case" else key
            prefix = "| " + local + " |"
        matches = [line for line in lines if line.startswith(prefix)]
    elif kind == "Rule":
        prefix = f'| <a id="{row["anchor"]}"></a>[{key}]'
        matches = [line for line in lines if line.startswith(prefix)]
    elif kind == "Module":
        prefix = "| [" + key.removeprefix("MODULE-") + "]("
        matches = [line for line in lines if line.startswith(prefix)]
    elif kind == "Finding":
        matches = [line for line in lines if line.startswith("| ") and f"[{key}](" in line]
    else:
        pattern = re.compile(r"(?<![\w.-])" + re.escape(key) + r"(?![\w.-])")
        matches = [line for line in lines if line.startswith("| ") and pattern.search(line)]
    _require(len(matches) == 1, "Missing or ambiguous translated record")
    return matches[0]


def rows(documents: dict[str, str]) -> list[dict]:
    """Build linked public records, rejecting incomplete pairs and unresolved IDs.

    The caller owns Git and allowlist validation. This projection reads no files
    and makes no decision about the applicability or freshness of evidence.
    """
    graph = _Graph(documents)
    _check_sections(documents)
    for path in sorted(documents):
        if "/ru/" not in path and _pair(path):
            _check_pair(documents, path)
    _overview(graph)
    _modules(graph)
    _registers(graph)
    _operations(graph)
    plan_scope.include_scenarios(graph)
    _matrix(graph)
    _reviews(graph)
    _rules(graph)
    return graph.resolve()
