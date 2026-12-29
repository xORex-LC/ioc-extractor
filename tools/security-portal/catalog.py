"""Project the public security tables into navigable records.

Only text already selected from the named project revision enters this module.
A relation describes its source: a planned case or review reference never
confirms execution. Unsupported table shapes require an explicit review.
"""

from collections import Counter
import calendar
from datetime import date
import posixpath
import re
import textwrap
from urllib.parse import unquote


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


def _section(text, anchor):
    mark = f'<a id="{anchor}"></a>'
    _require(text.count(mark) == 1, "Missing or ambiguous source anchor")
    return text.split(mark)[1].split('<a id="')[0].strip()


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
            _section(self.documents[source], anchor)
            if translation:
                _section(self.documents[translation], anchor)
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
    for cells in _table(docs[RISKS], "RISK-"):
        key, _, owner = cells[0].partition(" · ")
        estimate = cells[2] if cells[1].startswith("THR-") else cells[1]
        title = estimate if cells[1].startswith("THR-") else estimate + " · " + cells[2]
        item = graph.add(key, "Risk", _excerpt(title), RISKS, " · ".join(cells),
                         "Risk assessment", area=key.split("-")[1])
        # A proposed design is a scenario. Its rating is not the current exposure.
        level = r"(?:Low|Medium|High|Critical)"
        scale = rf"{level} × {level} = ({level})\b"
        current = re.match(scale, estimate)
        if current:
            item["rating"] = current[1]
            item["provisional"] = estimate[current.end():].startswith(" (provisional)")
        else:
            _require("Proposed" in estimate, "Unrecognized risk assessment")
        projection = re.search(rf"(?:{scale}|Projected residual ({level})\b)", cells[-1])
        if projection:
            item["projection"] = projection[1] or projection[2]
        item["treatmentNote"] = _excerpt(" · ".join(cells[3 if cells[1].startswith("THR-") else 2:]))
        if owner:
            item["owner"] = owner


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
    reviews = {r["source"]: r for r in records if r["kind"] == "Evidence" and
               r["status"] not in ("Case review", "Integration verification")}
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
            _section(documents[target["source"]], anchor)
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
    # Only the scoped paragraph can attest to the mention. A review of the
    # same operation is insufficient to associate every case with a finding.
    for row in records:
        if row["status"] in ("Case review", "Integration verification"):
            scoped = re.findall(rf"^\*\*(FIND-[A-Z]+-\d+) · \w+ · RISK-[A-Z]+-\d+ · ({CLAUSE})"
                                r"(?: · (?:FAIL|PASS))?\*\*", row["body"], re.M)
            for key, clause in scoped:
                if key in index:
                    index[key]["links"].append(dict(kind="review clause", target=clause))
                    index[key]["links"].append(dict(kind="review observation", target=row["id"]))
            mentions = re.findall(r"(?<![\w-])[A-Z]+(?:-[A-Z]+)*-\d+(?![\w-])", row["body"])
            for key in sorted(index.keys() & set(mentions)):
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
                         implementationNote=_excerpt(trace[key]),
                         cardStatus=context["meta"]["status"], decision=context["decision"],
                         **context["meta"])
        graph.link(operation, "clause", key)
        for risk in _risks(risks):
            graph.link(risk, "requirement", key)
        _module_links(graph, item, trace[key], "implementation map")
    _require(trace and not grouped and trace.keys() <= graph.nodes.keys(), "Unmatched clause mapping")

    covered = set()
    for name, expr, *cells in _table(_section(card, "acceptance"), r"[ABC]-"):
        _require(re.fullmatch(CASE, name) and cells, "Invalid case ID")
        case = f"{operation}.{name}"
        graph.add(case, "Case", _excerpt(cells[0]), path, " · ".join(cells), "Planned check",
                  anchor="acceptance", operations=[operation], area=context["meta"]["area"])
        for clause in trace if expr == "All" else _clauses(operation, expr):
            graph.link(clause, "planned case", case)
            covered.add(clause)
    _require(covered == trace.keys(), "Missing or unknown case clause")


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
        dated = re.search(r"\d{4}-\d{2}-\d{2}", design[1])
        _require(dated and dated[0] in decision, "Conflicting design dates")
        meta = dict(date=date.fromisoformat(dated[0]).isoformat(), status=state,
                    operations=[op], area=op.split("-")[1])
        basis = list(_table(card, r"Basis \|"))
        if basis:
            meta["profile"] = _excerpt(basis[0][1])
        revision = re.search(r"\b([0-9a-f]{40}|[0-9a-f]{8})\b", meta.get("profile", design[1]))
        if revision:
            meta["baseline"] = revision[1]
        body = decision + "\n" + boundary + "\n\n" + _section(card, "scope")
        record = graph.add(op, "Operation", title, path, body, anchor="scope", owner=owner, **meta)
        _module_links(graph, record, _section(card, "trace"), "implementation map")
        for trust in re.findall(r"\bB\d+\b", boundary):
            graph.link(trust, "scope", op)
        _requirements(graph, op, path, dict(meta=meta, owner=owner, decision=decision))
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


def _case_results(graph, path, op, review):
    """A single case can have multiple dated paragraphs with different scopes."""
    text = graph.documents[path]
    headings = re.findall(rf'^<a id="([\w-]+)"></a>\n### ({CASE}[^·\n]*) · (.+)$', text, re.M)
    _require(len(headings) == len(re.findall(rf"^### {CASE}", text, re.M)), "Unanchored case review")
    for anchor, expression, title in headings:
        passage = _section(text, anchor)
        translated = _section(graph.documents[_pair(path)], anchor)
        cases = _case_group(expression)
        other = translated.splitlines()[0].partition(" · ")[0].removeprefix("### ")
        _require(cases == _case_group(other), "Translated case mismatch")
        fields = {}
        dated = re.search(r" · (\d{4}-\d{2}-\d{2})$", title)
        if dated:
            fields["date"] = date.fromisoformat(dated[1]).isoformat()
        entry = re.match(r"(\d{4}-\d{2}-\d{2}) · (?:`([0-9a-f]{8,40})` · )?",
                         passage.partition("\n")[2].strip())
        if entry:
            fields["date"] = date.fromisoformat(entry[1]).isoformat()
            if entry[2]:
                fields["baseline"] = entry[2]
        verdict = re.search(rf"^\*\*(FIND-[A-Z]+-\d+) · \w+ · RISK-[A-Z]+-\d+ · "
                            rf"({CLAUSE}) · (FAIL|PASS)\*\*", passage, re.M)
        if verdict:
            _require(verdict[2].startswith(op + "."), "Unrelated verification clause")
            fields.update(outcome=verdict[3], checkedRequirement=verdict[2], scope=verdict[1])
            # A verdict about one finding in a grouped paragraph is not a
            # verdict about each named case.
            if len(cases) == 1:
                fields["checkedCase"] = f"{op}.{cases[0]}"
            observed = re.search(r"^(\d{4}-\d\d-\d\d) · `([a-f\d]{8,40})`",
                                 passage, re.M)
            if observed:
                fields.update(date=date.fromisoformat(observed[1]).isoformat(), baseline=observed[2])
        result = f"RESULT-{op}.{anchor}"
        graph.add(result, "Evidence", f"{op} {expression} · {title}", path, passage, "Case review",
                  evidence=passage, anchor=anchor, operations=[op], area=op.split("-")[1], **fields)
        for case in cases:
            graph.link(f"{op}.{case}", "review section", review)
            graph.link(f"{op}.{case}", "observation", result)
        graph.link(result, "full review", review)
        if verdict:
            graph.link(result, "checked clause", verdict[2])


def _integration_result(graph, path, op, review):
    """Keep the later, explicitly attested SQLite run separate from the design gate."""
    anchor = "ops-10-integration"
    text = _section(graph.documents[path], anchor).split("\n## Original assessment", 1)[0].strip()
    translated = _section(graph.documents[_pair(path)], anchor)
    stamp = re.fullmatch(r"## OPS-10 · Integration verification · (\d{4}-\d{2}-\d{2})", text.splitlines()[0])
    commit = re.search(r"/commit/([0-9a-f]{40})\)", text)
    closed = re.search(r"\*\*FIND-CSV-41 is closed for (SD-CSV-04\.3) case (B-03)\.\*\*", text)
    _require(stamp and commit and closed and "SQLite checks passed" in text and
             commit[1] in translated and closed[1] in translated and closed[2] in translated and
             "passed the B-03 integration regression on SQLite" in graph.documents[DESIGN + op + ".md"],
             "Inconsistent integration result")
    key = f"RESULT-{op}.{anchor}"
    case = op + "." + closed[2]
    _require((closed[1], "planned case", case) in graph.edges, "Missing verification plan")
    graph.add(key, "Evidence", f"{op} {closed[2]} · SQLite · CLI and Actuator", path,
              text, "Integration verification", anchor=anchor, operations=[op], area="CSV",
              date=date.fromisoformat(stamp[1]).isoformat(), evidenceAt=commit[1],
              outcome="PASS", checkedCase=case, checkedRequirement=closed[1],
              scope="SQLite · CLI and Actuator", evidence=text)
    graph.link(case, "observation", key)
    graph.link(key, "checked clause", closed[1])
    graph.link(key, "full review", review)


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
        if specific and op.startswith("SD-SMB-"):
            key = "REVIEW-" + op
        indexed[path] = key
        fields = _review_context(text)
        status = "Review"
        if specific:
            reviewed.add(op)
            graph.link(op, "review", key)
            fields.update(area=op.split("-")[1], operations=[op], anchor="decision")
            decision = _section(text, "decision")
            # Report only an explicit design recommendation in its own scope.
            gate = re.search(r"^Design Gate · \*\*(FAIL|NOT VERIFIED)\b", decision, re.M)
            if gate:
                status = "Design Gate · " + gate[1]
            basis += "\n\n" + decision
            # Only a heading scoped by the review title identifies a local case.
            if text.startswith(f"# {op} · "):
                _case_results(graph, path, op, key)
                if op == "SD-CSV-04":
                    _integration_result(graph, path, op, key)
        else:
            graph.link("VERIFICATION", "review", key)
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
    # Some shared plans explicitly link a joint review across several operations.
    for row in graph.nodes.values():
        if row["status"] == "Planned check":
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
    if kind in {"Boundary", "Decision"} or row["status"] in ("Case review", "Integration verification"):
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
    _matrix(graph)
    _reviews(graph)
    _rules(graph)
    return graph.resolve()
