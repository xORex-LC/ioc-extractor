"""Validate a complete registry export and project its findings into portal rows."""
from datetime import date
import json
import re


_ENVELOPE = {"version", "audience", "access", "project", "revision", "complete", "count", "records"}
_TEXT = {"id", "title", "owner", "status", "source", "condition", "profile"}
_LISTS = {"aliases", "modules", "libraries", "operations", "triggers"}
_REQUIRED = _TEXT | _LISTS | {"links", "requirements"}
_EXTRA = {"priority", "proposedPriority", "publicId", "evidenceAt", "queueCondition"}
_STATUSES = {"open", "qualification", "partial", "deferred", "closed", "out-of-scope"}
_LINKS = {"refines", "partial", "depends", "related", "duplicate"}
_EVENTS = {"import", "observe", "clarify", "proposal", "checked", "transition", "duplicate", "reopen", "prioritize"}
_EVENT_DETAILS = {"to", "evidence", "revision", "remaining", "approval", "returnOn", "target", "priority"}
_QUEUE = "docs/security/verification/remediation-queue.md"
_SHA = re.compile(r"[0-9a-f]{40}")
_PUBLIC_ID = re.compile(r"[A-Z]+(?:-[A-Z]+)*-[A-Z]*[0-9]+[a-z]?")
_NEW_ID = re.compile(r"SE-[0-9]{6}")
_LEGACY_ID = re.compile(rf"(?:{_PUBLIC_ID.pattern}|[ЛЗ]-[0-9]{{3}})")


def _require(ok, message="Invalid registry record"):
    if not ok:
        raise ValueError(message)


def _object(pairs):
    obj = dict(pairs)
    _require(len(obj) == len(pairs), "Duplicate registry field")
    return obj


def _packet(raw, audience, project, revision):
    try:
        packet = json.loads(raw.decode("utf-8"), object_pairs_hook=_object)
    except (ValueError, RecursionError):
        raise ValueError("Malformed registry export") from None
    _require(isinstance(packet, dict) and packet.get("access") == "ok", "Registry unavailable")
    _require(set(packet) == _ENVELOPE and type(packet["version"]) is int and packet["version"] == 1
             and packet["audience"] == audience and audience in ("public", "private"),
             "Unexpected registry contract or audience")
    _require(_SHA.fullmatch(project) and _SHA.fullmatch(revision)
             and (audience != "public" or project == revision)
             and packet["project"] == project and packet["revision"] == revision,
             "Registry revision mismatch")
    records = packet["records"]
    _require(packet["complete"] is True and type(packet["count"]) is int
             and isinstance(records, list) and packet["count"] == len(records),
             "Incomplete registry export")
    return records


def _text(value):
    return (isinstance(value, str) and value.strip()
            and not re.search(r"[\x00-\x08\x0b\x0c\x0e-\x1f\ud800-\udfff]", value))


def _objects(values, fields, optional=frozenset()):
    _require(isinstance(values, list))
    for obj in values:
        _require(isinstance(obj, dict) and fields <= obj.keys() <= fields | optional
                 and all(map(_text, obj.values())))
    return values


def _validate(record, audience):
    _require(isinstance(record, dict) and _REQUIRED <= record.keys() <= _REQUIRED | _EXTRA | {"history"})
    _require(all(_text(record[key]) for key in _TEXT | (_EXTRA & record.keys())))
    _require(record["status"] in _STATUSES)
    for field in _LISTS:
        values = record[field]
        _require(isinstance(values, list) and all(map(_text, values)) and len(set(values)) == len(values))
    for field in ("priority", "proposedPriority"):
        if field in record:
            _require(re.fullmatch(r"P[0-3]", record[field]))
    if "evidenceAt" in record:
        _require(_SHA.fullmatch(record["evidenceAt"]))
    events = _objects(record.get("history", []), {"date", "event", "actor", "reason"}, _EVENT_DETAILS)
    for event in events:
        _require(event["event"] in _EVENTS)
        if "revision" in event:
            _require(_SHA.fullmatch(event["revision"]))
        if event["event"] == "prioritize":
            _require("approval" in event and re.fullmatch(r"P[0-3]", event.get("priority", "")))
        try:
            _require(date.fromisoformat(event["date"]).isoformat() == event["date"])
        except ValueError:
            raise ValueError("Invalid history date") from None
    clauses = _objects(record["requirements"], {"id", "state"})
    _require(len({obj["id"] for obj in clauses}) == len(clauses))
    _objects(record["links"], {"kind", "target"})
    key = record["id"]
    if audience == "public":
        _require(_PUBLIC_ID.fullmatch(key) and not _NEW_ID.fullmatch(key) and "publicId" not in record)
        _require(record["source"] == f"docs/known-issues/{key}.md"
                 or (key.startswith("FIND-") and record["source"] == _QUEUE))
    else:
        pattern = _NEW_ID if key.startswith("SE-") else _LEGACY_ID
        _require(pattern.fullmatch(key) and key != "SE-000000" and record["source"] == f"records/{key}.md")


def _project(record, audience, known, local):
    item = record.copy()
    item["kind"] = "Finding"
    if audience == "private":
        item["source"] = "registry/" + item["source"]
    elif item["source"] == _QUEUE:
        item["translation"] = "docs/security/ru/verification/remediation-queue.md"
    else:
        item["translation"] = f"docs/known-issues/ru/{item['id']}.md"

    links = item["links"]
    for link in links:
        _require(link["kind"] in _LINKS and link["target"] in local and link["target"] != item["id"],
                 "Invalid registry link")
    _require(len({(link["kind"], link["target"]) for link in links}) == len(links))
    if "publicId" in item:
        target = item.pop("publicId")
        owner = known.get(target)
        _require(owner and owner["kind"] == "Finding" and owner["source"].startswith("docs/")
                 and owner["status"] == item["status"]
                 and owner.get("priority") == item.get("priority"), "Inconsistent public finding")
        if target != item["id"]:
            links.append({"kind": "publicId", "target": target})
    for operation in item["operations"]:
        if operation in known and known[operation]["kind"] in {"Operation", "Requirement"}:
            links.append({"kind": "operation", "target": operation})

    body = [item.pop("condition")]
    queue = item.pop("queueCondition", None)
    if queue and queue != body[0]:
        body.append(queue)
    for clause in item.pop("requirements"):
        key = clause["id"]
        body.append(f"{key} ({clause['state']})")
        if key in known and known[key]["kind"] == "Requirement":
            links.append({"kind": "requirement", "target": key})
        else:
            # A wire reference outside this edition remains a diagnostic. It
            # must not turn into a live edge or disappear inside prose.
            item.setdefault("unresolved", []).append(key)
    item["body"] = "\n\n".join(body)
    return item


def rows(raw: bytes, audience: str, project: str, revision: str, public: list[dict]) -> list[dict]:
    """Read wire v1 after a successful exporter exit, or raise without echoing input.

    The caller pins both Git revisions, verifies the source blobs and supplies the
    public catalog, including already validated public findings for a private run.
    Local links require canonical IDs. A clause without a catalog node keeps its
    original text and decision. Historical evidence retains its original SHA.
    """
    records = _packet(raw, audience, project, revision)
    known = {item["id"]: item for item in public}
    names = {name.casefold() for item in public for name in (item["id"], *item.get("aliases", []))}
    local = set()
    owners = set()
    for record in records:
        _validate(record, audience)
        key = record["id"]
        if "publicId" in record:
            _require(record["publicId"] not in owners, "Duplicate public owner")
            owners.add(record["publicId"])
        _require(key not in local)
        local.add(key)
        if key != record.get("publicId"):
            _require(key.casefold() not in names, "Ambiguous primary ID")
            names.add(key.casefold())
        else:
            _require(key in known, "Missing public owner")
        for name in record["aliases"]:
            _require(re.fullmatch(r"\w[\w.-]*", name) and name.casefold() not in names,
                     "Invalid or ambiguous registry name")
            names.add(name.casefold())
    return [_project(item, audience, known, local) for item in records]
