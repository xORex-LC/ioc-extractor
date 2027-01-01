"""Prepare one independently approved portal snapshot. Never connect to a remote."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import stat

from portal import MAX_FILE, SHA, deliver, require


def _unique(items):
    fields = dict(items)
    require(len(fields) == len(items))
    return fields


def _packet(page, name):
    header = b'<script type="application/json" id="' + name + b'">'
    require(page.count(header) == 1)
    raw, end, _ = page.partition(header)[2].partition(b"</script>")
    require(end)
    return json.loads(raw.decode("utf-8"), object_pairs_hook=_unique)


def _check_profile(page, audience, project, revision):
    data = _packet(page, b"data")
    comparison = _packet(page, b"comparison")
    require(type(data) is dict and data["audience"] == audience)
    require(data["project"] == project and data["revision"] == revision)
    require(type(data["rows"]) is list and type(data["count"]) is int
            and data["count"] == len(data["rows"]) > 0)
    require(type(comparison) is list and len(comparison) == 9
            and type(comparison[1]) is int and type(comparison[6]) is int
            and comparison[:7] == ["ioc.portal.compare", 4, audience, project,
                                   revision, data["date"], data["count"]]
            and type(comparison[7]) is list and len(comparison[7]) == data["count"])
    docs = data["documents"]
    require(type(docs) is dict and docs)
    restricted = {key for key in docs if key.startswith("registry/")}
    require(audience == "private" or not restricted)
    referenced = set()
    for row in data["rows"]:
        require(type(row) is dict and row["source"] in docs)
        if row["source"].startswith("registry/"):
            referenced.add(row["source"])
        if "dossier" in row or "supplement" in row:
            require(audience == "private" and row["supplement"] in restricted
                    and row["dossier"]["source"] == row["supplement"])
            referenced.add(row["supplement"])
    # A complete, successful registry export can contain zero owner records.
    require(referenced == restricted)


def _read_page(source, size):
    """Use one descriptor for the checks and bytes in a trusted, single-writer workspace."""
    require(source.resolve(strict=True) == source.absolute() and source.name == "index.html")
    require(list(source.parent.iterdir()) == [source])
    require(type(size) is int and 0 < size <= 32 * MAX_FILE)
    with os.fdopen(os.open(source, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK), "rb") as stream:
        info = os.fstat(stream.fileno())
        require(stat.S_ISREG(info.st_mode) and info.st_nlink == 1 and info.st_size == size)
        page = stream.read(size + 1)
        require(len(page) == size)
    return page


def prepare(source, output, audience, project, revision, size, digest):
    """Check the approved bytes before writing. Success requires a matching final directory."""
    require(SHA.fullmatch(project) and audience in ("public", "private"))
    if audience == "public":
        require(revision is None)
        revision = project
    else:
        require(revision and SHA.fullmatch(revision))
    require(output.parent.resolve(strict=True) == output.parent.absolute())
    require(output.name not in ("", ".", ".."))
    page = _read_page(source, size)
    require(re.fullmatch("[0-9a-f]{64}", digest) and hashlib.sha256(page).hexdigest() == digest)
    _check_profile(page, audience, project, revision)
    deliver(output, page)
    expected = {"index.html": page}
    if audience == "public":
        with (output / ".nojekyll").open("xb"):
            pass
        expected[".nojekyll"] = b""
    require({item.name for item in output.iterdir()} == set(expected))
    for name, content in expected.items():
        path = output / name
        require(not path.is_symlink() and path.is_file() and path.read_bytes() == content)


def main():
    parser = argparse.ArgumentParser(description=__doc__, allow_abbrev=False)
    parser.add_argument("audience", choices=["public", "private"])
    parser.add_argument("--source", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--project", required=True)
    parser.add_argument("--revision", help="Required for private deliveries only")
    parser.add_argument("--size", type=int, required=True)
    parser.add_argument("--sha256", required=True)
    args = parser.parse_args()
    os.umask(0o077)
    try:
        prepare(args.source, args.output, args.audience, args.project, args.revision,
                args.size, args.sha256)
    except (OSError, ValueError, TypeError, KeyError, AttributeError, RuntimeError):
        parser.exit(1, "Delivery refused. Check the approval, source, profile and fresh destination.\n")
    print(f"Prepared {args.audience} portal locally. No upload performed.")


if __name__ == "__main__":
    main()
