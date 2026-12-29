"""Export public issue cards and the reviewed remediation queue at HEAD."""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/ci/github"))
from registry import ID, cards, require  # noqa: E402

QUEUE = "docs/security/verification/remediation-queue.md"
INVENTORY = "docs/security/verification/baseline-findings.md"
LABELS = ".github/repository-controls/issue-labels.yml"
CARD = re.compile(r"docs/known-issues/(?:ru/)?[A-Za-z0-9-]+\.md")
ENTRY = re.compile(r"\[([^]]+)\]\([^)]+\)")


def git(*args, data=None):
    """Use only the local Git object database, without a remote fallback."""
    return subprocess.run(
        ["git", "--no-replace-objects", "-c", "protocol.allow=never", *args], cwd=ROOT,
        env=dict(os.environ, GIT_ALLOW_PROTOCOL="", GIT_NO_LAZY_FETCH="1"),
        input=data, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL,
        timeout=30, check=True,
    ).stdout


def snapshot(project, root):
    """Materialize only regular blobs from the explicit public source set."""
    require(re.fullmatch("[0-9a-f]{40}", project) and
            git("rev-parse", "HEAD").decode().strip() == project, "Stale revision")
    entries = git("ls-tree", "-r", "-z", "-l", project, "--",
                  QUEUE, INVENTORY, LABELS, "docs/known-issues").split(b"\0")
    selected = []
    for entry in entries[:-1]:
        info, raw = entry.split(b"\t", 1)
        path = raw.decode()
        if path not in (QUEUE, INVENTORY, LABELS) and not CARD.fullmatch(path):
            require(not path.endswith(".md"), "Unexpected card path")
            continue
        mode, kind, oid, size = info.split()
        require(mode == b"100644" and kind == b"blob" and int(size) <= 262144,
                "Invalid public input")
        selected.append((oid, int(size), path))
    require(sum(size for _, size, _ in selected) <= 32 * 1024**2, "Oversized input")
    raw = git("cat-file", "--batch", data=b"".join(oid + b"\n" for oid, _, _ in selected))
    pos = 0
    for oid, size, path in selected:
        header = oid + b" blob " + str(size).encode() + b"\n"
        require(raw.startswith(header, pos), "Missing blob")
        pos += len(header)
        dest = root / path
        dest.parent.mkdir(parents=True, exist_ok=True)
        with dest.open("xb") as stream:
            stream.write(raw[pos:pos + size])
        pos += size
        require(raw[pos:pos + 1] == b"\n", "Truncated blob")
        pos += 1
    require(pos == len(raw), "Unexpected data")


def queue(lines):
    """Read group priorities without confusing related IDs in the narrative."""
    result = {}
    counts = {}
    priority = None
    for line in lines:
        if line.startswith("## "):
            priority = None
            if re.match(r"## P[0-9]", line):
                match = re.fullmatch(r"## (P[0-3]) · .+ · (\d+)", line)
                require(match and match[1] not in counts, "Invalid priority group")
                priority = match[1]
                counts[priority] = int(match[2])
        if priority and line.startswith("| ") and not line.startswith("| Lead |"):
            cells = line.split("|")
            require(len(cells) == 6 and cells[4].strip(), "Invalid queue row")
            for reference in cells[2].strip().split(" · "):
                match = ENTRY.fullmatch(reference)
                require(match and ID.fullmatch(match[1]) and cells[1].strip(), "Invalid queue ID")
                key = match[1]
                require(key not in result, "Duplicate queue ID")
                result[key] = (priority, cells[1].strip(), cells[4].strip())
                counts[priority] -= 1
    require(set(counts) == {"P0", "P1", "P2", "P3"} and not any(counts.values()),
            "Incomplete queue")
    return result


def item(key, status, title, source, condition, owner):
    return dict(id=key, title=title, status=status, aliases=[], modules=[],
                libraries=[], operations=[], profile="See source", triggers=[],
                requirements=[], links=[], source=source, condition=condition, owner=owner)


def records(root):
    """Keep the issue card authoritative for every overlapping public ID."""
    result = {}
    for card in cards(root):
        condition = card.sections.get("Completion criteria") or card.sections["Verification evidence"]
        result[card.key] = item(card.key, card.state, card.title,
                                f"docs/known-issues/{card.key}.md", condition, card.meta["owner"])
    inventory = {}
    for line in (root / INVENTORY).read_text(encoding="utf-8").splitlines():
        if line.startswith("| "):
            cells = line.split("|")
            match = ID.fullmatch(re.sub(r"^\[([^]]+)\]\([^)]*\)$", r"\1", cells[1].strip()))
            if match:
                key = match[0]
                require(key not in inventory, "Duplicate inventory row")
                inventory[key] = (cells[-2].strip(), re.findall(r"\[(SD-[A-Z]+-\d+)\]", cells[3]))
    groups = queue((root / QUEUE).read_text(encoding="utf-8").splitlines())
    for key, (priority, owner, condition) in groups.items():
        title, operations = inventory[key]
        if key not in result:
            require(key.startswith("FIND-"), "Missing issue card")
            result[key] = item(key, "open", title, QUEUE, condition, owner)
        record = result[key]
        require(record["status"] not in ("closed", "out-of-scope"), "Archived issue in active queue")
        record.update(priority=priority, operations=operations, queueCondition=condition)
    require(result and all(row["title"] and row["condition"] and row["owner"]
                           for row in result.values()), "Incomplete public record")
    return list(result.values())


def export(project):
    with tempfile.TemporaryDirectory() as directory:
        root = Path(directory)
        snapshot(project, root)
        rows = records(root)
        require(git("rev-parse", "HEAD").decode().strip() == project, "Changed revision")
    return dict(version=1, audience="public", access="ok", project=project,
                revision=project, records=rows, complete=True, count=len(rows))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--project", required=True, help="Full expected HEAD SHA")
    args = parser.parse_args()
    try:
        print(json.dumps(export(args.project), ensure_ascii=False))
    except (ValueError, TypeError, KeyError, IndexError, OSError, subprocess.SubprocessError):
        sys.exit("Public registry unavailable or inconsistent")
