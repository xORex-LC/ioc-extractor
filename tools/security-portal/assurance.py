"""Describe the available evidence without interpreting a plan as a completed check."""

from datetime import date
import hashlib
import json
import re

import identifiers


OUTCOMES = frozenset({"PASS", "FAIL", "ERROR", "NOT_RUN", "UNKNOWN"})
OBSERVATIONS = frozenset({"Case review", "Local verification", "Integration verification"})
LEVELS = frozenset({"Low", "Medium", "High", "Critical"})


def _require(valid):
    if not valid:
        raise ValueError("Invalid assurance record")


def _day(value):
    parsed = date.fromisoformat(value)
    _require(parsed.isoformat() == value)
    return parsed


def _exception(row, day):
    """Only an approved, scoped decision can remove a specific gap from the work list."""
    decision = row.get("exception")
    if decision is None:
        return
    _require(decision["gap"] in {"plan", "implementation", "proof", "execution", "treatment"})
    _require(isinstance(decision["approved"], bool) and
             all(isinstance(decision[k], str) and decision[k].strip()
                 for k in ("subject", "basis", "scope")))
    start = _day(decision["start"])
    until = _day(decision["until"]) if "until" in decision else None
    _require(until is None or start <= until)
    decision["active"] = bool(decision["approved"] and row["id"] == decision["subject"]
                              and row.get("scope") == decision["scope"]
                              and start <= day and (until is None or day <= until))


def _integrates(after, before):
    """Only the documented handover of the same passed check breaks a tie."""
    return (after["status"] == "Integration verification" and before["status"] == "Local verification"
            and after.get("checkedCase") and after.get("checkedRequirement") and after.get("source")
            and after["outcome"] == before["outcome"] == "PASS"
            and after.get("evidenceAt") and before.get("baseline") and not before.get("evidenceAt")
            and all(before.get(key) == after.get(key)
                    for key in ("source", "scope", "checkedCase", "checkedRequirement", "checkedRule"))
            and dict(kind="integrates", target=before["id"]) in after["links"])


def _latest(items):
    """Do not resolve undated observations or ties by insertion order."""
    if len(items) <= 1:
        return items
    if not all(item.get("date") for item in items):
        return items
    day = max(_day(item["date"]) for item in items)
    same_day = [item for item in items if _day(item["date"]) == day]
    if len(same_day) == 2:
        first, second = same_day
        if _integrates(first, second):
            return [first]
        if _integrates(second, first):
            return [second]
    return same_day


def _attribute(row, items):
    if not items:
        return
    current = _latest(items)
    row["latest"] = sorted(item["id"] for item in current)
    if len(current) == 1:
        item, = current
        row.update(outcome=item["outcome"], resultDate=item.get("date", ""),
                   resultVersion=item.get("evidenceAt", ""),
                   resultScope=item["scope"], resultConfirmation=item["confirmation"])
    else:
        row["outcome"] = "UNKNOWN"


def _confirmed(row, checks, index, runs, project, day):
    """An explicit complete set of mandatory checks is required for a positive claim."""
    required = row.get("requiredChecks", [])
    _require(isinstance(required, list) and len(required) == len(set(required)) and set(required) <= checks)
    if not (row["applicability"] == "applicable" and row["implementation"] == "implemented"
            and row["status"] in {"Accepted", "Agreed"} and required and row.get("scope")):
        return False
    for key in required:
        if index[key].get("applicability") in {"excluded", "Out of scope"}:
            return False
        latest = _latest(runs.get((key, row["id"]), []))
        if len(latest) != 1:
            return False
        item, = latest
        if not (item["status"] in OBSERVATIONS and item["outcome"] == "PASS" and item["confirmation"] == "current"
                and item.get("evidenceAt") == project and item.get("evidence", "").strip() and item.get("date")
                and _day(item["date"]) <= day
                and item.get("checkedRequirement") == row["id"] and item["scope"] == row["scope"]):
            return False
    return True


def annotate(rows, project, day):
    """Add read-only projections after the primary graph has been checked.

    The current register lacks a blanket applicability decision, a declaration
    of completion and a list of mandatory runs. Missing fields remain unknown.
    """
    day = _day(day)
    index = {row["id"]: row for row in rows}
    by_subject = {}
    runs = {}
    for row in rows:
        _exception(row, day)
        if "expires" in row:
            if _day(row["expires"]) < day:
                row["confirmation"] = "expired"
        for key in ("rating", "projection", "severity"):
            _require(key not in row or row[key] in LEVELS)
        if row["kind"] == "Requirement":
            _require(row.setdefault("applicability", "unknown") in {"unknown", "applicable", "excluded"})
            _require(row.setdefault("implementation", "unknown") in {"unknown", "implemented", "partial", "missing"})
        subjects = {"checkedCase", "checkedRequirement", "checkedRule"}.intersection(row)
        if "outcome" not in row:
            _require(not subjects)
            continue
        _require(row["kind"] == "Evidence" and row["status"] in OBSERVATIONS and subjects)
        _require(row["outcome"] in OUTCOMES and row["scope"].strip())
        if row.get("date"):
            _day(row["date"])
        for field, kind, relation in (("checkedCase", "Case", "observation"),
                                      ("checkedRequirement", "Requirement", "checked clause"),
                                      ("checkedRule", "Rule", "rule result")):
            if field in row:
                subject = index[row[field]]
                _require(subject["kind"] == kind)
                if kind == "Case":
                    _require(subject["status"] == "Planned check")
                    _require(not subject.get("scope") or subject["scope"] == row["scope"])
                origin, target = (subject, row) if kind == "Case" else (row, subject)
                _require({"kind": relation, "target": target["id"]} in origin["links"])
                by_subject.setdefault(subject["id"], []).append(row)
        if "checkedCase" in row and "checkedRequirement" in row:
            clause = index[row["checkedRequirement"]]
            _require({"kind": "planned case", "target": row["checkedCase"]} in clause["links"])
            runs.setdefault((row["checkedCase"], clause["id"]), []).append(row)
    for key, items in by_subject.items():
        _attribute(index[key], items)
    for row in rows:
        if row["kind"] == "Requirement":
            checks = {edge["target"] for edge in row["links"] if edge["kind"] == "planned case"}
            _require(all(index[key]["kind"] == "Case" and index[key]["status"] == "Planned check"
                         for key in checks))
            row["confirmed"] = _confirmed(row, checks, index, runs, project, day)


def source_label(row, edge):
    if "dossier" not in row:
        return "registry" if row["source"].startswith("registry/") else "project"
    owners = [label for label, basis in (("project", "publicBasis"), ("registry", "dossier"))
              if edge in row[basis]["links"]]
    _require(owners)
    return "+".join(owners)


def _fingerprint(row):
    """Compare meaning and scope independently of the snapshot's build revision."""
    definition = [row.get("conditionText", row.get("body"))]
    definition.extend(row.get(k) for k in ("profile", "profileSource", "operationScope", "scope", "method"))
    definition.extend(sorted(row.get(k, [])) for k in ("operations", "modules", "libraries"))
    if "caseNotes" in row:
        definition.append(sorted((key, sorted(note.items())) for key, note in row["caseNotes"].items()))
    if "ratingContext" in row:
        definition.append([row["anchor"], row["ratingContext"]])
    if "riskAssets" in row:
        definition.append(sorted(row["riskAssets"].items()))
    if "dossier" in row:
        definition.append([row["dossier"].get(k) for k in ("title", "profile", "body", "observation")])
    elif "observation" in row:
        definition.append(row["observation"])
    return hashlib.sha256(json.dumps(definition, ensure_ascii=False).encode()).hexdigest()


def _implementation_map(row):
    """Track changes to supporting information without making it part of the test conditions."""
    if "implementationNote" not in row:
        return ""
    _require(row["kind"] == "Requirement")
    text = json.dumps([row["body"], row["implementationNote"]], ensure_ascii=False)
    return hashlib.sha256(text.encode()).hexdigest()


def _bounded_text(value, units):
    """Match stringField in compare.js, including JavaScript's UTF-16 length."""
    _require(isinstance(value, str) and len(value) <= units
             and not re.search(r"[\x00-\x1f\x7f\u202a-\u202e\u2066-\u2069\ud800-\udfff]", value)
             and len(value.encode("utf-16-le")) <= 2 * units)


def _comparison_limits(entries):
    """Do not deliver a snapshot larger than its own comparison reader accepts."""
    _require(0 < len(entries) <= 8000)
    edges = 0
    tokens = 9 + len(entries)  # safePacket counts opening brackets and commas.
    for fields in entries:
        aliases, links, required, latest = fields[2], fields[16], fields[24], fields[31]
        _require(len(aliases) <= 48 and len(links) <= 1024 and len(required) <= 512 and len(latest) <= 1024)
        for value in fields:
            if isinstance(value, str):
                _bounded_text(value, 768)
        for kind, _, _ in links:
            _bounded_text(kind, 128)
        pairs = fields[48]
        _require(len(pairs) <= 1024)
        edges += len(links) + len(pairs)
        tokens += len(fields) + sum(max(1, len(items)) for items in (aliases, links, required, latest, fields[40], pairs))
        tokens += 3 * len(links) + 2 * len(pairs)
    _require(edges <= 45000 and tokens <= 350000)


def _validate_revisions(row, basis, index):
    """Only the evidence for the unique latest observation supplies a result revision."""
    if "decisionDate" in row or "decisionBaseline" in row:
        _require(row["kind"] == "Evidence" and row["status"].startswith(("Design Gate · ", "Joint design · "))
                 and row.get("decisionDate") and _day(row["decisionDate"]))
        _require("decisionBaseline" not in row or re.fullmatch(r"[a-f0-9]{8,40}", row["decisionBaseline"]))
    if "baseline" in row:
        _require(row["kind"] in {"Requirement", "Operation", "Evidence"} and
                 isinstance(row["baseline"], str) and re.fullmatch(r"[a-f0-9]{8,40}", row["baseline"]))
    if "evidenceAt" in basis:
        _require(row["kind"] in {"Evidence", "Finding"} and
                 isinstance(basis["evidenceAt"], str) and re.fullmatch(r"[a-f0-9]{40}", basis["evidenceAt"]))
    subjects = {"Case": "checkedCase", "Requirement": "checkedRequirement", "Rule": "checkedRule"}
    latest = row.get("latest", [])
    version = ""
    if latest:
        _require(row["kind"] in subjects)
        for key in latest:
            proof = index.get(key)
            _require(proof and proof["kind"] == "Evidence" and
                     proof.get(subjects[row["kind"]]) == row["id"])
        if len(latest) == 1:
            version = index[latest[0]].get("evidenceAt", "")
    _require(row.get("resultVersion", "") == version)


def _observed_pairs(row, checks, plans):
    """Keep the original pairing when several cases exercise overlapping clauses."""
    notes = row.get("caseNotes", {})
    subjects = {edge["target"] for edge in row["links"] if edge["kind"] == "observed clause"}
    if not (checks or subjects or notes):
        return []
    _require(row["kind"] == "Evidence" and row["status"] in OBSERVATIONS and notes.keys() <= checks)
    pairs = []
    for check in sorted(checks):
        if check == row.get("checkedCase"):
            _require(check not in notes)
            targets = [row["checkedRequirement"]] if row.get("checkedRequirement") else []
        elif check in notes:
            targets = notes[check]["clauses"]
        else:
            _require(len(checks) == len(subjects) == 1)
            targets = list(subjects)
        _require(len(targets) == len(set(targets)))
        for clause in sorted(targets) or [""]:
            _require(not clause or (clause, check) in plans)
            pairs.append([check, clause])
    direct = {row["checkedRequirement"]} if row.get("checkedCase") and row.get("checkedRequirement") else set()
    _require({key for _, key in pairs if key} == subjects | direct)
    return pairs


def comparison(data):
    """Versioned, object-free transport. No markup, raw reports or source documents."""
    if "project" not in data:  # Standalone render fixtures have no comparable revision.
        return []
    identifiers.collect(data["rows"])
    entries = []
    index = {row["id"]: row for row in data["rows"]}
    observations, plans = {}, set()
    for row in data["rows"]:
        for edge in row["links"]:
            if edge["kind"] == "observation":
                _require(row["kind"] == "Case" and row["status"] == "Planned check")
                observations.setdefault(edge["target"], set()).add(row["id"])
            elif edge["kind"] == "planned case":
                plans.add((row["id"], edge["target"]))
    for row in data["rows"]:
        dossier = row.get("dossier", {})
        basis = row.get("publicBasis", row)
        _validate_revisions(row, basis, index)
        # A history fallback is useful for browsing but supplies no explicit record date.
        recorded = "" if basis.get("dateFromHistory") else basis.get("date", "")
        for value in (recorded, row.get("resultDate"), basis.get("eventDate"), dossier.get("eventDate")):
            if value:
                _day(value)
        edges = [[edge["kind"], edge["target"], source_label(row, edge)] for edge in row["links"]]
        entries.append([
            row["id"], row["kind"], row.get("aliases", []), row["title"], row["status"],
            row.get("priority", ""), row.get("severity", ""), row.get("rating", ""),
            row.get("projection", ""), row.get("applicability", ""), row.get("implementation", ""),
            row.get("outcome", "UNKNOWN"), row["confirmation"], basis.get("evidenceAt", ""),
            row.get("scope", ""), row["source"], edges,
            row.get("confirmed", False), _fingerprint(row), row.get("resultVersion", ""),
            recorded, dossier.get("confirmation", ""),
            dossier.get("evidenceAt", ""), basis.get("proposedPriority", ""),
            row.get("requiredChecks", []), row.get("checkedCase", ""), row.get("checkedRequirement", ""),
            row.get("expires", ""), bool(basis.get("evidence", "").strip()),
            row.get("resultConfirmation", ""), row.get("provisional", False),
            row.get("latest", []), row.get("resultScope", ""), row.get("checkedRule", ""),
            dossier.get("proposedPriority", ""), basis.get("eventDate", ""), dossier.get("eventDate", ""),
            row.get("resultDate", ""), row.get("baseline", ""),
            row.get("profileSource", row.get("profile", "")) if row["kind"] in {"Operation", "Requirement", "Case"} else "",
            row.get("resolvedFindings", []),
            row.get("ratingBasis", ""), row.get("scenario", ""), row.get("alternative", ""),
            row.get("projectionBasis", ""), row.get("retained", ""),
            row.get("decisionDate", ""), row.get("decisionBaseline", ""),
            _observed_pairs(row, observations.get(row["id"], set()), plans),
            _implementation_map(row),
        ])
    _comparison_limits(entries)
    family = "ioc.portal.example" if data.get("example") else "ioc.portal.compare"
    return [family, 4, data["audience"], data["project"], data["revision"],
            data["date"], data["count"], entries, identifiers.VERSION]
