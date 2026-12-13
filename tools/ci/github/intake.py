"""Metadata-only intake. No YAML dependency, tracker writes, or issue-supplied paths."""
import argparse
import datetime
import fcntl
import json
import os
from pathlib import Path
import re
import sys
import tempfile
import time

from remote import Reader, REPO, RemoteError

ROOT = Path(__file__).resolve().parents[3]
DAY = 86400


def atomic(path, data):
    with tempfile.NamedTemporaryFile(dir=path.parent, mode="w", delete=False) as out:
        temp = Path(out.name)
        try:
            json.dump(data, out, sort_keys=True, indent=2, allow_nan=False)
            out.write("\n")
            out.flush()
            os.fsync(out.fileno())
            os.replace(temp, path)
        finally:
            temp.unlink(missing_ok=True)


def snapshot(items):
    result = {}
    for number, item in items.items():
        updated = item["updated_at"]
        if (type(number) is not int or number <= 0 or item["state"] not in ("open", "closed")
                or type(item["comments"]) is not int or item["comments"] < 0
                or not re.fullmatch(r"\d{4}-\d\d-\d\dT\d\d:\d\d:\d\dZ", updated)):
            raise ValueError("Invalid metadata")
        result[str(number)] = {field: item[field] for field in ("updated_at", "state", "comments")}
    return result


def update(state, items, now):
    seen = snapshot(items)
    previous = state["seen"]
    state["new"] = sorted(seen.keys() - previous.keys(), key=int)
    state["changed"] = sorted((n for n in seen.keys() & previous.keys()
                               if seen[n] != previous[n]), key=int)
    state["missing"] = sorted((set(state["missing"]) | previous.keys()) - seen.keys(), key=int)
    state.update(seen=seen, checked=now)


def record(state, number, version, decision, root):
    key = str(number)
    current = state["seen"].get(key)
    if not current or current["updated_at"] != version:
        raise ValueError("Unknown or changed issue")
    card = root / "docs/worknote/github/issues" / f"{number}.md"
    if (not card.is_file() or card.resolve() != card.absolute() or card.stat().st_size == 0):
        raise ValueError("Local analysis required")
    if decision is None:
        decision = (state["decisions"][key]["decision"]
                    if state["assessed"].get(key) == current else "pending")
    state["assessed"][key] = current
    state["decisions"][key] = {"version": version, "decision": decision}


def conflicts(seen, root):
    """Use only IDs, numbers and status from the generated index. No issue content."""
    catalog = root / "docs/KNOWN-ISSUES.md"
    if not catalog.is_file() or catalog.is_symlink():
        return []
    expected = None
    result = []
    for line in catalog.read_text().splitlines():
        status = re.fullmatch(r"## .+ \(`([a-z-]+)`\)", line)
        if status:
            expected = "closed" if status[1] in ("closed", "out-of-scope") else "open"
        link = re.search(r"\| \[#([1-9][0-9]*)\]\(", line)
        if expected and link and seen.get(link[1], {}).get("state") != expected:
            result.append(link[1])
    return result


def summary(state, root):
    seen, assessed = state["seen"], state["assessed"]
    pending = [int(n) for n, value in seen.items() if assessed.get(n) != value]
    waiting = [int(n) for n in seen if assessed.get(n) == seen[n]
               and state["decisions"][n]["decision"] == "pending"]
    drift = conflicts(seen, root) if state["checked"] is not None else []
    checked = state["checked"]
    date = datetime.datetime.fromtimestamp(checked, datetime.timezone.utc).isoformat() if checked else "never"
    print(f"checked={date} new={len(state['new'])} changed={len(state['changed'])} "
          f"pending_analysis={len(pending)} pending_owner={len(waiting)} missing={len(state['missing'])} "
          f"conflicts={len(drift)}")
    for label, numbers in (("conflicts", drift), ("new", state["new"]), ("changed", state["changed"]),
                           ("pending", pending), ("awaiting_owner", waiting), ("missing", state["missing"])):
        if numbers:
            print(label, *sorted(map(int, numbers)))
    for n in sorted(pending):
        print(f"#{n} {seen[str(n)]['updated_at']}")


def run(args, root=ROOT, factory=Reader, now=None):
    folder = root / ".dev/github"
    if folder.is_symlink() or folder.parent.is_symlink():
        raise ValueError("Unsafe workspace")
    folder.mkdir(mode=0o700, parents=True, exist_ok=True)
    folder.chmod(0o700)
    path = folder / "state.json"
    with os.fdopen(os.open(folder / "state.lock", os.O_CREAT | os.O_WRONLY | os.O_NOFOLLOW, 0o600), "w") as lock:
        fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        if path.is_symlink():
            raise ValueError("Unsafe state")
        state = json.loads(path.read_text()) if path.exists() else {
            "repository": REPO, "checked": None, "seen": {}, "assessed": {},
            "decisions": {}, "new": [], "changed": [], "missing": []}
        if state["repository"] != REPO:
            raise ValueError("Wrong repository")
        now = time.time() if now is None else now
        if args.action == "session" and state["checked"] is not None and 0 <= now-state["checked"] <= DAY:
            return
        if args.action in ("session", "check"):
            update(state, factory(budget=12 if args.action == "session" else 60).issues(metadata=True), now)
        if args.action == "record":
            record(state, args.number, args.version, args.decision, root)
        if args.action != "status":
            atomic(path, state)
        summary(state, root)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("action", choices=("session", "check", "status", "record"))
    parser.add_argument("--number", type=int)
    parser.add_argument("--version")
    parser.add_argument("--decision", choices=("pending", "accepted", "declined", "duplicate"))
    args = parser.parse_args()
    try:
        run(args)
    except (OSError, RemoteError, ValueError, TypeError, KeyError) as error:
        print(f"Issue metadata unavailable ({type(error).__name__}). Check local state and gh access.",
              file=sys.stderr)
        sys.exit(0 if args.action == "session" else 1)
