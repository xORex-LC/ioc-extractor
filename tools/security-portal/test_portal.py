"""Offline portal acceptance checks. No access to an owner's registry is needed."""
from collections import Counter
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

import portal
from test_wire import private


def read_page(page):
    match = re.search(rb'<script type="application/json" id="data">(.*?)</script>', page, re.S)
    return json.loads(match[1])


def fixture(root, record, exit_code=0):
    """Build a throwaway, local-only Git fixture with a controlled exporter."""
    root.mkdir(mode=0o700)
    (root / "records").mkdir()
    (root / "tools").mkdir()
    (root / record["source"]).write_text(record["title"], encoding="utf-8")
    (root / "tools/debt.py").write_text("""
import json
from pathlib import Path
import sys

_, command, project_flag, project, revision_flag, revision, public_flag, packet = sys.argv
if (command, project_flag, revision_flag, public_flag) != ("export", "--project", "--revision", "--public"):
    sys.exit(2)
public = json.loads(Path(packet).read_bytes())
if public["audience"] != "public" or public["project"] != project:
    sys.exit(3)
row = json.loads(Path("record.json").read_bytes())
print(json.dumps(dict(records=[row], version=1, complete=True, count=1, access="ok",
                      project=project, revision=revision, audience="private")))
sys.exit(""" + str(exit_code) + ")\n", encoding="utf-8")
    (root / "record.json").write_text(json.dumps(record), encoding="utf-8")
    portal.git(root, "init", "-q")
    portal.git(root, "add", "--", record["source"], "tools/debt.py", "record.json")
    portal.git(root, "-c", "user.name=Portal fixture", "-c", "user.email=fixture@example.invalid",
               "commit", "-qm", "Synthetic input")
    return portal.git(root, "rev-parse", "HEAD").decode().strip()


class PortalTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.sha = portal.git(portal.PROJECT, "rev-parse", "HEAD").decode().strip()

    def setUp(self):
        work = tempfile.TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.root = Path(work.name)

    def invoke(self, output, *owner, success=True):
        mode = "private" if owner else "public"
        process = subprocess.run(
            [sys.executable, "-B", str(portal.HERE / "portal.py"), mode,
             "--project", self.sha, "--output", str(output), *owner],
            cwd=self.root, env=portal.environment(), capture_output=True, timeout=90)
        if success:
            self.assertEqual(process.returncode, 0, process.stderr)
            self.assertEqual(process.stderr, b"")
            self.assertEqual(list(output.iterdir()), [output / "index.html"])
            self.assertEqual(output.stat().st_mode & 0o777, 0o700)
            self.assertEqual((output / "index.html").stat().st_mode & 0o777, 0o600)
        else:
            self.assertNotEqual(process.returncode, 0)
            self.assertNotIn(b"ready", process.stdout)
            self.assertNotIn(os.fsencode(self.root), process.stderr)
            self.assertFalse(output.exists())
        return process.stdout, process.stderr

    def test_isolation_and_repeat(self):
        first = self.root / "one"
        logs = self.invoke(first)
        marker = "HIDDEN-PORTAL-FIXTURE-736"
        record = private(title=marker + "</script><img src=x>", aliases=["Л-012"],
                         status="closed", publicId="OPS-10", evidenceAt="c" * 40)
        owner = self.root / "owner"
        revision = fixture(owner, record)
        restricted = self.root / "restricted"
        args = ("--registry", str(owner), "--revision", revision)
        self.invoke(restricted, *args)
        second = self.root / "two"
        self.assertEqual(logs, self.invoke(second))
        for folder in (first, second):
            for file in folder.rglob("*"):
                self.assertNotIn(marker.encode(), file.read_bytes())
        for stream in logs:
            self.assertNotIn(marker.encode(), stream)
        page = (first / "index.html").read_bytes()
        self.assertEqual(page, (second / "index.html").read_bytes())
        self.assertNotIn(revision.encode(), page)
        self.assertNotIn(os.fsencode(self.root), page)
        public = read_page(page)
        self.assertEqual(public["audience"], "public")
        self.assertFalse(any(path.startswith("registry/") for path in public["documents"]))
        self.assertEqual(public["count"], len(public["rows"]))
        full = (restricted / "index.html").read_bytes()
        self.assertNotIn(b"</script><img", full)
        data = read_page(full)
        self.assertEqual(data["count"], public["count"] + 1)
        self.assertEqual(data["revision"], revision)
        row = data["rows"][-1]
        self.assertEqual((row["confirmation"], row["title"]), ("stale", record["title"]))
        self.assertEqual(data["documents"][row["source"]], record["title"])
        self.assertIn({"kind": "publicId", "target": "OPS-10"}, row["links"])
        public_by_id = {r["id"]: r for r in public["rows"]}
        private_by_id = {r["id"]: r for r in data["rows"]}
        self.assertIn({"kind": "publicId", "target": record["id"]}, private_by_id["OPS-10"]["incoming"])
        self.assertNotIn(record["id"], str(public_by_id["OPS-10"]))
        self.assertIn({"kind": "verification", "target": "SD-CSV-04.B-03"}, public_by_id["OPS-10"]["links"])
        self.assertIn({"kind": "matrix reference", "target": "RISK-SMB-03"},
                      public_by_id["OPS-12"]["links"])
        self.assertNotIn({"kind": "matrix reference", "target": "RISK-OPS-12"},
                         public_by_id["OPS-12"]["links"])
        self.assertIn("Результат и подтверждения", public_by_id["OPS-10"]["searchText"])
        self.assertIn("scheduled head", public_by_id["OPS-10"]["publishedHistory"])
        self.assertNotIn("scheduled head", public_by_id["OPS-10"]["evidence"])
        self.assertEqual(len(public_by_id), public["count"])
        forward = Counter((r["id"], e["kind"], e["target"]) for r in data["rows"] for e in r["links"])
        reverse = Counter((e["target"], e["kind"], r["id"]) for r in data["rows"] for e in r["incoming"])
        self.assertEqual(forward, reverse)

    def test_private_supplement_does_not_duplicate_a_finding(self):
        owner = self.root / "owner"
        event = dict(date="2026-12-25", event="checked", actor="Author", reason="Example")
        record = private("OPS-10", publicId="OPS-10", status="closed", aliases=["OLD-08"],
                         operations=["SD-CSV-04"], modules=["example"], title="Supplement marker",
                         condition="Separate scope", evidenceAt=self.sha, history=[event])
        revision = fixture(owner, record)
        data = portal.payload(self.sha, owner, revision)
        row, = [r for r in data["rows"] if r["id"] == "OPS-10"]
        self.assertIn("OLD-08", row["aliases"])
        self.assertIn("example", row["modules"])
        self.assertNotIn("Supplement marker", row["body"])
        self.assertEqual(row["confirmation"], "recorded")
        self.assertNotIn("evidenceAt", row["publicBasis"])
        self.assertNotIn("Supplement marker", row["publicBasis"]["evidence"])
        self.assertEqual(row["publicBasis"]["date"], "2026-12-20")
        self.assertEqual(row["publicBasis"]["profile"], "See source")
        self.assertEqual(row["publicBasis"]["source"], row["source"])
        self.assertEqual(row["dossier"]["body"], "Separate scope")
        self.assertEqual(row["dossier"]["observation"], "Supplement marker")
        self.assertEqual(row["dossier"]["evidenceAt"], self.sha)
        self.assertEqual(row["dossier"]["confirmation"], "current")
        self.assertEqual(row["dossier"]["date"], event["date"])
        self.assertEqual(row["dossier"]["profile"], "example")
        self.assertEqual(row["dossier"]["source"], row["evidenceSource"])
        self.assertEqual(row["source"], "docs/known-issues/OPS-10.md")
        self.assertEqual(data["documents"][row["supplement"]], "Supplement marker")
        self.assertIn({"kind": "operation", "target": "SD-CSV-04"}, row["links"])
        self.assertNotIn("OPS-10", [edge["target"] for edge in row["links"]])

    def test_index_includes_every_translated_case_and_rule_check(self):
        data = read_page(portal.render(portal.payload(self.sha)))
        docs = data["documents"]
        rows = {r["id"]: r for r in data["rows"] if "translation" in r}
        self.assertTrue(all(r["searchText"].strip() for r in rows.values()))
        expected = {}
        for path, text in docs.items():
            if path.startswith("docs/security/ru/requirements/SD-"):
                op = Path(path).stem
                for line in text.splitlines():
                    if re.match(r"^\| [ABC]-\d\d \|", line):
                        expected[op + "." + line[2:6]] = line
            elif path.startswith("docs/security/ru/secure-coding/rules/"):
                for anchor, section in re.findall(r'<a id="(k\d+-\d+)"></a>(.*?)(?=<a id=|\Z)', text, re.S):
                    criterion, = re.findall(r"^\| C6 .*", section, re.M)
                    expected["CHECK-" + anchor.upper()] = criterion
        self.assertEqual(expected, {k: r["searchText"] for k, r in rows.items() if r["kind"] == "Case"})
        self.assertIn("Заявлено и получено 1023", rows["SD-SMB-01.A-01"]["searchText"])
        self.assertIn("подменить цель", rows["CHECK-K01-1"]["searchText"])
        self.assertIn("Корневой контракт", rows["MODULE-platform-errors"]["searchText"])

    def test_missing_dirty_wrong_version_or_nonzero_never_delivers(self):
        owner = self.root / "owner"
        dest = self.root / "bad"
        args = ("--registry", str(owner), "--revision")
        self.invoke(dest, *args, "b" * 40, success=False)
        revision = fixture(owner, private(), exit_code=5)
        self.invoke(dest, *args, revision, success=False)
        self.invoke(dest, *args, "a" * 40, success=False)
        (owner / "unexpected").write_text("extra")
        with self.assertRaises(ValueError):
            portal.check_registry(owner, revision)

    def test_denied_directory_never_reveals_owner_path(self):
        locked = self.root / "owner"
        locked.mkdir(mode=0o000)
        try:
            _, error = self.invoke(self.root / "bad", "--registry", str(locked / "secret-path"),
                                   "--revision", "b" * 40, success=False)
            self.assertNotIn(b"secret-path", error)
            self.assertNotIn(b"Traceback", error)
            if os.geteuid() != 0:
                self.assertIn(b"unavailable", error)
        finally:
            locked.chmod(0o700)

    def test_bounded_stream_stops_producer_and_can_recover(self):
        def read(program, timeout=5):
            return portal.bounded_output([sys.executable, "-c", program], self.root,
                                         portal.environment(), timeout, 4)

        writer = ("import os, time\n"
                  "with open('pid', 'w') as stream: stream.write(str(os.getpid()))\n"
                  "os.write(1, b'12345')\n"
                  "time.sleep(30)")
        with self.assertRaises(ValueError):
            read(writer)
        with self.assertRaises(ProcessLookupError):
            os.kill(int((self.root / "pid").read_text()), 0)
        with self.assertRaises(subprocess.TimeoutExpired):
            read("import time; time.sleep(30)", timeout=0.25)
        with self.assertRaises(subprocess.CalledProcessError):
            read("print('1'); raise SystemExit(7)")
        self.assertEqual(read("print('1234', end='')"), b"1234")

    def test_documents_from_git_only_and_bad_paths(self):
        owner = self.root / "fixture"
        record = private()
        revision = fixture(owner, record)
        path = record["source"]
        (owner / path).write_text("uncommitted")
        self.assertEqual(portal.snapshot(owner, revision, {path}), {path: record["title"]})
        for invalid in ("records/../elsewhere", "/absolute", "records/missing.md", "records", ":(glob)**"):
            with self.subTest(path=invalid), self.assertRaises(ValueError):
                portal.snapshot(owner, revision, {invalid})

    def test_identity_source_translation_anchor_and_link_integrity(self):
        row = dict(id="ABC-1", kind="Case", status="Draft", title="Example",
                   source="test.md", body="Sample")
        for change in (dict(aliases=["abc-1"]), dict(source="bad"), dict(translation="bad"),
                       dict(anchor="missing"), dict(links=[{"kind": "related", "target": "missing"}])):
            with self.subTest(change=change), self.assertRaises(ValueError):
                portal.connect([row | change], {"test.md": "Test"}, self.sha)
        self.assertEqual(portal.confirmation(row | dict(evidenceAt=self.sha), self.sha), "draft")
        self.assertEqual(portal.confirmation(dict(status="partial", evidenceAt=self.sha), self.sha), "current")
        self.assertEqual(portal.confirmation(dict(status="closed"), self.sha), "unknown")

    def test_source_update_changes_all_views_and_preserves_input_text(self):
        marker = "Смена @@JS@@ </script>"
        for title in ("Old sample", marker):
            record = private(title=title, aliases=["OLD-01"])
            repo = self.root / ("first" if title == marker else "previous")
            revision = fixture(repo, record)
            docs, rows = {}, []
            packet = json.dumps(dict(audience="public", project=self.sha)).encode()
            portal.add_registry(rows, docs, packet, self.sha, repo, revision)
            portal.connect(rows, docs, self.sha)
            rendered = portal.render(dict(rows=rows, documents=docs, count=1))
            self.assertIn(b'id="OLD-01"', rendered)
            parsed = read_page(rendered)
            self.assertEqual(parsed["rows"][0]["title"], title)
            self.assertEqual(parsed["rows"][0]["confirmation"], "unknown")
            self.assertNotIn("evidence", parsed["rows"][0])
            self.assertEqual(parsed["documents"]["registry/" + record["source"]], title)
            if title == marker:
                self.assertNotIn(b"Old sample", rendered)
                self.assertNotIn(marker.encode(), rendered)

    def test_generation_failure_and_existing_output(self):
        dest = self.root / "view"
        with patch.object(portal.os, "fsync", side_effect=OSError), self.assertRaises(OSError):
            portal.deliver(dest, b"unfinished")
        self.assertFalse((dest / "index.html").exists())
        other = self.root / "recovery"
        portal.deliver(other, b"ready")
        with self.assertRaises(FileExistsError):
            portal.deliver(other, b"replacement")
        with self.assertRaises(ValueError):
            portal.deliver(other / "nested", b"mixed")
        self.assertEqual((other / "index.html").read_bytes(), b"ready")

    def test_reject_bad_public_project_without_rendering(self):
        self.sha = "0" * 40
        self.invoke(self.root / "none", success=False)


if __name__ == "__main__":
    unittest.main()
