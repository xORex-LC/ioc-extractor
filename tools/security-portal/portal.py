"""Build one offline portal from pinned Git snapshots and successful wire v1 exports."""
import argparse
import base64
from datetime import date, datetime, timezone
import hashlib
import html
from html.parser import HTMLParser
import json
import os
from pathlib import Path
import re
import selectors
import signal
import subprocess
import sys
import tempfile
import time

import assurance
import catalog
import wire

HERE = Path(__file__).resolve().parent
PROJECT = HERE.parents[1]
SHA = re.compile(r"[0-9a-f]{40}")
PUBLIC_TOOL = "tools/security-debt/public.py"
QUEUE = "docs/security/verification/remediation-queue.md"
MAX_FILE = 1024 * 1024
MAX_INPUT = 64 * MAX_FILE


def require(condition):
    """Reject the entire result without echoing input or file names."""
    if not condition:
        raise ValueError("Invalid portal input")


def environment():
    """Exclude caller credentials, Git overrides, Python paths and shared caches."""
    return dict(PATH="/usr/bin:/bin", LANG="C.UTF-8", GIT_ALLOW_PROTOCOL="",
                GIT_CONFIG_GLOBAL=os.devnull, GIT_CONFIG_NOSYSTEM="1",
                GIT_NO_LAZY_FETCH="1", GIT_OPTIONAL_LOCKS="0", GIT_TERMINAL_PROMPT="0")


def bounded_output(command, root, env, timeout, limit, data=b""):
    """Read at most limit + 1 bytes. Terminate the owned process group on failure."""
    deadline = time.monotonic() + timeout
    with tempfile.TemporaryFile() as source, selectors.DefaultSelector() as selector:
        source.write(data)
        source.seek(0)
        with subprocess.Popen(command, cwd=root, env=env, stdin=source, start_new_session=True,
                              stdout=subprocess.PIPE, stderr=subprocess.DEVNULL) as child:
            try:
                selector.register(child.stdout, selectors.EVENT_READ)
                output = bytearray()
                while True:
                    remaining = deadline - time.monotonic()
                    if remaining <= 0 or not selector.select(remaining):
                        raise subprocess.TimeoutExpired(command, timeout)
                    chunk = os.read(child.stdout.fileno(), min(65536, limit + 1 - len(output)))
                    if not chunk:
                        break
                    require(len(output) + len(chunk) <= limit)
                    output.extend(chunk)
                code = child.wait(timeout=max(0, deadline - time.monotonic()))
                if code:
                    raise subprocess.CalledProcessError(code, command)
                return bytes(output)
            finally:
                if child.returncode is None:
                    try:
                        os.killpg(child.pid, signal.SIGKILL)
                    except ProcessLookupError:
                        pass
                    child.wait(timeout=5)


def git(root, *args, data=b"", limit=MAX_FILE):
    """Read local Git objects only. Never fetch absent history."""
    return bounded_output(
        ["git", "--no-replace-objects", "--literal-pathspecs", "-c", "core.fsmonitor=false",
         *args], root, environment(), 60, limit, data)


def check_head(root, expected):
    require(SHA.fullmatch(expected))
    require(Path(os.fsdecode(git(root, "rev-parse", "--show-toplevel").rstrip(b"\n"))) == root)
    require(git(root, "rev-parse", "HEAD").decode().strip() == expected)


def snapshot(root, revision, paths):
    """Copy only listed regular UTF-8 blobs into an empty in-memory snapshot."""
    if not paths:
        return {}
    require(SHA.fullmatch(revision))
    for path in paths:
        require(re.fullmatch(r"[\w./-]+", path) and
                not {"", ".", "..", ".git"}.intersection(path.split("/")))
    listing = git(root, "ls-tree", "-rlz", revision, "--", *sorted(paths))
    objects = {}
    total = 0
    for entry in listing.split(b"\0")[:-1]:
        info, name = entry.split(b"\t", 1)
        mode, kind, oid, size = info.split()
        require(mode == b"100644" and kind == b"blob" and 0 < int(size) <= MAX_FILE)
        total += int(size)
        require(total <= MAX_INPUT)
        objects[name.decode()] = (oid, int(size))
    require(objects.keys() == set(paths))
    raw = git(root, "cat-file", "--batch", limit=total + 80 * len(objects),
              data=b"".join(oid + b"\n" for oid, _ in objects.values()))
    docs = {}
    pos = 0
    for name, (oid, size) in objects.items():
        header = oid + b" blob " + str(size).encode() + b"\n"
        require(raw.startswith(header, pos))
        pos += len(header)
        text = raw[pos:pos + size].decode()
        require("\0" not in text and text.strip())
        docs[name] = text
        pos += size
        require(raw[pos:pos + 1] == b"\n")
        pos += 1
    require(pos == len(raw))
    return docs


def public_sources():
    """Use a reviewed list for design records. The registry owns issue membership."""
    paths = (HERE / "sources.txt").read_text(encoding="utf-8").splitlines()
    require(paths and len(paths) == len(set(paths)))
    for path in paths:
        require(path.startswith("docs/") and path.endswith(".md") and
                not path.startswith(("docs/worknote", "docs/known-issues/")))
    return set(paths)


def export(root, tool, args, *, git_dir=None):
    """Run a trusted local exporter without shell interpolation or inherited tokens."""
    with tempfile.TemporaryDirectory() as work:
        env = dict(environment(), TMPDIR=work, HOME=work)
        if git_dir is not None:
            env.update(GIT_DIR=git_dir, GIT_WORK_TREE=str(root))
        raw = bounded_output([sys.executable, "-B", "-E", "-s", tool, *args],
                             root, env, 120, MAX_INPUT)
        require(raw)
        return raw


def public_snapshot(project):
    """Read public authorities without taking a registry location or owner credentials."""
    check_head(PROJECT, project)
    docs = snapshot(PROJECT, project, public_sources())
    rows = catalog.rows(docs)
    # Execute only committed exporter modules in a fresh directory. Its Git reads
    # are anchored to the same project object store as the document snapshot.
    tools = snapshot(PROJECT, project, {PUBLIC_TOOL, "tools/ci/github/registry.py",
                                        "tools/ci/github/remote.py"})
    git_dir = os.fsdecode(git(PROJECT, "rev-parse", "--absolute-git-dir").rstrip(b"\n"))
    with tempfile.TemporaryDirectory() as work:
        root = Path(work)
        for name, code in tools.items():
            dest = root / name
            dest.parent.mkdir(exist_ok=True, parents=True)
            dest.write_text(code, encoding="utf-8")
        raw = export(root, PUBLIC_TOOL, ["--project", project], git_dir=git_dir)
    issues = wire.rows(raw, "public", project, project, rows)
    paths = {r[k] for r in issues for k in ("source", "translation") if k in r}
    docs.update(snapshot(PROJECT, project, paths - docs.keys()))
    for issue in issues:
        if issue["source"] != QUEUE:
            issue_details(issue, docs, rows)
    catalog.link_findings(docs, issues, rows)
    check_head(PROJECT, project)
    return rows + issues, docs, raw


def issue_sections(text):
    """Match the exporter's level-two headings and preserve Markdown indentation."""
    parts = re.split(r"^## (.+)$", text, flags=re.M)
    sections = {}
    for heading, body in zip(parts[1::2], parts[2::2]):
        require(heading == heading.strip() and heading not in sections)
        sections[heading] = re.sub(r"\A(?:[ \t]*\n)+", "", body).rstrip()
    return sections


# A bare year or a date mentioned later in a paragraph is not a date marker.
DATE_TOKEN = r"(?:[0-9]{8}|[0-9]+[./-][0-9][0-9./-]*)"


def closure_event(history):
    """A date-like opening marker must be the whole history. Prose stays text."""
    if not re.match(rf"`closed`[ \t]+{DATE_TOKEN}[ \t]*$", history, re.M):
        return None
    marker = re.fullmatch(r"`closed` ([0-9]{4}-[0-9]{2}-[0-9]{2})", history)
    require(marker)
    return date.fromisoformat(marker[1]).isoformat()


def closure_date(verification, label, pattern):
    """Read only a leading OPS-10 date heading, excluding code blocks and prose."""
    marker = re.compile(rf"^ {{0,3}}\*\*{re.escape(label)}[ \t]+({DATE_TOKEN})\*\*", re.M)
    first = marker.match(verification)
    if not first:
        return None
    require(not marker.search(verification, first.end()))
    stamp = re.fullmatch(pattern, first[1])
    require(stamp)
    return date(int(stamp["year"]), int(stamp["month"]), int(stamp["day"])).isoformat()


def issue_details(issue, docs, rows):
    """Preserve published history and explicit case references, without inferring a verdict."""
    source = docs[issue["source"]]
    area = re.search(r"^area: ([\w-]+)$", source.split("---", 2)[1], re.M)
    require(area)
    issue["area"] = area[1]
    sections = issue_sections(source)
    translation = issue_sections(docs[issue["translation"]])
    verification = sections.get("Verification evidence", "")
    history = sections.get("History", "")
    event = closure_event(history)
    require(event == closure_event(translation.get("История", "")))
    closed = closure_date(verification, "Closed on", r"(?P<year>[0-9]{4})-(?P<month>[0-9]{2})-(?P<day>[0-9]{2})")
    translated = closure_date(translation.get("Результат и подтверждения", ""), "Закрыто",
                              r"(?P<day>[0-9]{2})\.(?P<month>[0-9]{2})\.(?P<year>[0-9]{4})")
    dates = {day for day in (closed, translated, event) if day}
    if dates:
        require(issue["status"] == "closed" and len(dates) == 1)
    # The English card owns the record. A translation can contradict a date but cannot supply it.
    if closed:
        issue["date"] = closed
    if event:
        issue["eventDate"] = event
    if verification:
        issue["evidence"] = verification
    if history:
        issue["publishedHistory"] = history
    criteria = sections.get("Completion criteria", "")
    # Look up the case in the review's own operation, never globally by e.g. B-03.
    for case, name, anchor in re.findall(
            r"\[([ABC]-\d+)\]\(\.\./security/verification/([\w-]+\.md)#([\w-]+)\)", verification):
        path = "docs/security/verification/" + name
        reviews = [row for row in rows if row["source"] == path and row["id"].startswith("REVIEW-")]
        require(len(reviews) == 1)
        op = reviews[0]["id"].removeprefix("REVIEW-")
        proof, = [r for r in rows if r["source"] == path and r.get("anchor") == anchor and
                  r["kind"] == "Evidence" and r["id"].startswith("RESULT-")]
        target, = [r for r in rows if r["id"] == op + "." + case]
        require(dict(kind="observation", target=proof["id"]) in target["links"])
        if "checkedCase" in proof:
            require(proof["checkedCase"] == target["id"])
        if "checkedRequirement" in proof:
            clause = proof["checkedRequirement"]
            require(re.search(rf"(?<![\w.-]){re.escape(clause)} case {re.escape(case)}\b", criteria))
            issue["links"].append(dict(kind="completion criterion", target=clause))
        issue["links"].append(dict(kind="verification", target=op + "." + case))
        issue["links"].append(dict(kind="verification result", target=proof["id"]))


def check_registry(root, revision):
    """The owner selects a trusted clean checkout, including its exporter code."""
    check_head(root, revision)
    require(not git(root, "status", "--porcelain=v1", "--untracked-files=all"))
    require(git(root, "ls-tree", revision, "--", "tools/debt.py").startswith(
        (b"100644 blob ", b"100755 blob ")))
    require((root / "tools/debt.py").resolve(strict=True) == root / "tools/debt.py")


def add_registry(rows, docs, public, project, registry, revision):
    """Join a verified owner snapshot only in the private invocation."""
    root = registry.resolve(strict=True)
    require(root != PROJECT and not root.is_relative_to(PROJECT) and
            not PROJECT.is_relative_to(root))
    check_registry(root, revision)
    with tempfile.TemporaryDirectory() as work:
        packet = Path(work) / "public.json"
        packet.write_bytes(public)
        raw = export(root, "tools/debt.py", ["export", "--project", project,
                                          "--revision", revision, "--public", str(packet)])
    more = wire.rows(raw, "private", project, revision, rows)
    paths = {r["source"].removeprefix("registry/") for r in more}
    listing = git(root, "ls-tree", "-rz", "--name-only", revision, "--", "records")
    tracked = {name.decode() for name in listing.split(b"\0") if name}
    require(len(paths) == len(more) and paths == tracked)
    private = snapshot(root, revision, paths)
    for row in more:
        raw = private[row["source"].removeprefix("registry/")]
        # Treat the record narrative as text, never as proof of execution.
        row["observation"] = raw[4:].partition("\n---\n")[2].strip() if raw.startswith("---\n") else raw
        require(row["observation"])
    check_registry(root, revision)
    docs.update({"registry/" + key: text for key, text in private.items()})
    merge_findings(rows, more)


def merge_findings(rows, more):
    """Attach the verified supplement once, preserving the public status and address."""
    known = {row["id"]: row for row in rows}
    for item in more:
        owner = known.get(item["id"])
        if owner is None:
            rows.append(item)
            continue
        owner["supplement"] = item["source"]
        owner["dossier"] = {key: item[key] for key in
                            ("source", "profile", "owner", "title", "body", "observation", "evidenceAt",
                             "proposedPriority")
                            if key in item}
        # Preserve wire v1 lookup fields and explicitly identify which source owns them.
        owner["evidenceSource"] = item["source"]
        owner["publicBasis"] = {key: owner[key] for key in
                                ("source", "profile", "date", "eventDate", "evidenceAt", "evidence",
                                 "proposedPriority", "history")
                                if key in owner}
        owner.pop("evidence", None)
        owner["dossier"]["links"] = item["links"]
        owner["publicBasis"]["links"] = owner["links"].copy()
        if item.get("unresolved"):
            owner["dossier"]["unresolved"] = item["unresolved"]
        for field in ("aliases", "operations", "modules", "libraries", "triggers", "links"):
            owner[field].extend(value for value in item[field] if value not in owner[field])
        for field in ("proposedPriority", "history", "evidenceAt"):
            if field in item:
                owner[field] = item[field]
            else:
                owner.pop(field, None)


def confirmation(row, project):
    """Revision alignment never upgrades a design decision or closes a finding."""
    if row.get("kind") in {"Overview", "Module", "Boundary", "Objective", "Asset"}:
        return "reference"
    if "draft" in row["status"].casefold():
        return "draft"
    if row["status"] == "out-of-scope":
        return "not-applicable"
    if "evidenceAt" not in row:
        return "recorded" if row.get("evidence") else "unknown"
    require(SHA.fullmatch(row["evidenceAt"]))
    return "current" if row["evidenceAt"] == project else "stale"


def history_date(record, events):
    """Keep the supplied record date and use the latest ISO event date as a fallback."""
    if events:
        record["eventDate"] = max(record.get("eventDate", ""), max(event["date"] for event in events))
    if record.get("eventDate") and "date" not in record:
        record["date"] = record["eventDate"]
        record["dateFromHistory"] = True


def connect(rows, docs, project):
    """Validate identities, source membership and forward edges before deriving inverses."""
    names = set()
    retired = set()
    index = {}
    for row in rows:
        for field in ("id", "kind", "status", "title", "source", "body"):
            require(isinstance(row[field], str) and row[field].strip())
        for name in [row["id"], *row.get("aliases", [])]:
            require(name and name.isprintable() and not re.search(r"[\s#?%]", name)
                    and name.casefold() not in names)
            names.add(name.casefold())
        for name in row.get("resolvedFindings", []):
            require(name.casefold() not in retired)
            retired.add(name.casefold())
        require(row["source"] in docs)
        if "supplement" in row:
            require(row["supplement"] in docs)
        if "translation" in row:
            require(row["translation"] in docs and row["translation"] != row["source"])
            terms = catalog.translation_terms(row, docs[row["translation"]])
            require(terms.strip())
            row["searchText"] = terms
        if "anchor" in row:
            require(docs[row["source"]].count('id="' + row["anchor"] + '"') == 1)
        if "supplement" in row:
            primary = row["publicBasis"]
            row["confirmation"] = confirmation(dict(primary, status=row["status"]), project)
            row["dossier"]["confirmation"] = confirmation(dict(row["dossier"], status=row["status"]), project)
            history_date(primary, primary.get("history"))
            if "date" in primary:
                row["date"] = primary["date"]
        else:
            row["confirmation"] = confirmation(row, project)
        history_date(row.get("dossier", row), row.get("history"))
        if row["status"] == "out-of-scope":
            row.setdefault("applicability", "Out of scope")
        row["incoming"] = []
        index[row["id"]] = row
    require(not retired.intersection(names))
    for row in rows:
        seen = set()
        for edge in row.get("links", []):
            target, kind = edge["target"], edge["kind"]
            require(target in index and target != row["id"] and kind.strip()
                    and (target, kind) not in seen)
            seen.add((target, kind))
            index[target]["incoming"].append(dict(kind=kind, target=row["id"]))


def payload(project, registry=None, revision=None):
    rows, docs, raw = public_snapshot(project)
    if registry is not None:
        add_registry(rows, docs, raw, project, registry, revision)
    connect(rows, docs, project)
    timestamp = int(git(PROJECT, "show", "-s", "--format=%ct", project).strip())
    day = datetime.fromtimestamp(timestamp, timezone.utc).date().isoformat()
    assurance.annotate(rows, project, day)
    return dict(project=project, date=day,
                audience="private" if registry is not None else "public",
                revision=revision or project, rows=rows, documents=docs, count=len(rows))


def digest(text):
    return base64.b64encode(hashlib.sha256(text.encode()).digest()).decode()


class Anchors(HTMLParser):
    """Validate the final static anchor set, including reserved interface names."""

    def __init__(self):
        super().__init__()
        self.ids = set()

    def handle_starttag(self, tag, attrs):
        for key, value in attrs:
            if key == "id":
                require(value and value not in self.ids)
                self.ids.add(value)


def render(data):
    """Build one self-contained page with hash-pinned code and inert source text."""
    template, css = [(HERE / name).read_text(encoding="utf-8") for name in ("page.html", "portal.css")]
    js = "\n".join((HERE / name).read_text(encoding="utf-8")
                   for name in ("model.js", "views.js", "analytics.js", "compare.js", "portal.js"))
    require(data["count"] == len(data["rows"]) and css.strip() and js.strip())
    ids = [name for row in data["rows"] for name in [row["id"], *row.get("aliases", [])]]
    # Bind positional URLs to this exact ordered set without writing registry
    # identifiers or its revision into browser history.
    address_scope = ["portal-1", data.get("audience"), data.get("project"), data.get("revision"),
                     [row["id"] for row in data["rows"]]]
    edition = hashlib.sha256(json.dumps(address_scope).encode()).hexdigest()
    content = json.dumps(dict(data, edition=edition), ensure_ascii=False, sort_keys=True,
                         separators=(",", ":"), allow_nan=False).replace("<", r"\u003c")
    comparison = json.dumps(assurance.comparison(data), ensure_ascii=False,
                            separators=(",", ":"), allow_nan=False).replace("<", r"\u003c")
    require(len(comparison.encode()) <= 8 * MAX_FILE)
    parts = dict(CSS=css, JS=js, DATA=content, COMPARISON=comparison,
                 CSP=f"default-src 'none'; base-uri 'none'; form-action 'none'; "
                     f"script-src 'sha256-{digest(js)}'; style-src 'sha256-{digest(css)}'",
                 ANCHORS="".join(f'<span id="{html.escape(name)}"></span>' for name in ids))
    for key in parts:
        require(template.count(f"@@{key}@@") == 1)
    page = re.sub(r"@@([A-Z]+)@@", lambda m: parts[m[1]], template)
    anchors = Anchors()
    anchors.feed(page)
    anchors.close()
    require(set(ids) <= anchors.ids)
    result = page.encode()
    require(len(result) <= 32 * MAX_FILE)
    return result


def deliver(destination, page):
    """Expose index.html only after a complete durable write to a new directory."""
    require(not any((folder / "index.html").exists() for folder in destination.resolve().parents))
    destination.mkdir(mode=0o700)
    with tempfile.NamedTemporaryFile(dir=destination) as stream:
        stream.write(page)
        stream.flush()
        os.fsync(stream.fileno())
        # No replacement, including when another writer has claimed the name.
        os.link(stream.name, destination / "index.html")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    modes = parser.add_subparsers(dest="audience", required=True)
    for name in ("public", "private"):
        mode = modes.add_parser(name)
        mode.add_argument("--project", required=True)
        mode.add_argument("--output", type=Path, required=True)
        if name == "private":
            mode.add_argument("--registry", type=Path, required=True)
            mode.add_argument("--revision", required=True)
    args = parser.parse_args()
    os.umask(0o077)
    try:
        if args.audience == "private" and not (args.registry / "tools/debt.py").is_file():
            parser.exit(1, "Owner registry or exporter missing. No private page built.\n")
        page = render(payload(args.project, getattr(args, "registry", None),
                              getattr(args, "revision", None)))
        check_head(PROJECT, args.project)
        if args.audience == "private":
            check_registry(args.registry.resolve(strict=True), args.revision)
        deliver(args.output, page)
    except FileExistsError:
        parser.exit(1, "Output exists. Choose a new directory.\n")
    except (OSError, ValueError, KeyError, TypeError, IndexError, RuntimeError, subprocess.SubprocessError):
        parser.exit(1, f"{args.audience} portal unavailable. Check access, revisions, inputs and output.\n")
    print(f"{args.audience} portal ready at project {args.project}")


if __name__ == "__main__":
    main()
