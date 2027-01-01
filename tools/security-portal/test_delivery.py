"""Audience and failure boundaries for the local delivery step."""
import hashlib
import json
import os
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import delivery


PROJECT = "1" * 40
REGISTRY = "2" * 40


def fixture(private=False, **overrides):
    profile, revision = ("private", REGISTRY) if private else ("public", PROJECT)
    source = "registry/records/X.md" if private else "docs/security/README.md"
    data = dict(audience=profile, project=PROJECT, revision=revision, date="2027-01-01",
                rows=[{"source": source}], documents={source: "sample"}, count=1)
    comparison = ["ioc.portal.compare", 4, profile, PROJECT, revision, data["date"], 1, [[]], "15"]
    data.update(overrides)
    return (f'<script type="application/json" id="data">{json.dumps(data)}</script>'
            f'<script type="application/json" id="comparison">{json.dumps(comparison)}</script>').encode()


class DeliveryTest(unittest.TestCase):
    def setUp(self):
        area = tempfile.TemporaryDirectory()
        self.addCleanup(area.cleanup)
        self.root = Path(area.name).resolve()
        self.output = self.root / "ready"
        self.source = self.root / "build" / "index.html"
        self.source.parent.mkdir()
        self.source.write_bytes(fixture())

    def prepare(self, **args):
        data = self.source.read_bytes()
        inputs = dict(source=self.source, output=self.output, audience="public", project=PROJECT,
                      revision=None, size=len(data), digest=hashlib.sha256(data).hexdigest())
        delivery.prepare(**(inputs | args))

    def refuse(self, **args):
        with self.assertRaises((ValueError, OSError)):
            self.prepare(**args)
        self.assertFalse(self.output.exists())

    def test_public_and_private_have_distinct_contents(self):
        self.prepare()
        self.assertEqual({".nojekyll": b"", "index.html": fixture()},
                         {f.name: f.read_bytes() for f in self.output.iterdir()})
        self.assertEqual(0, self.output.stat().st_mode & 0o077)
        self.source.write_bytes(fixture(True))
        self.output = self.root / "other"
        self.prepare(audience="private", revision=REGISTRY)
        self.assertEqual({"index.html": fixture(True)},
                         {f.name: f.read_bytes() for f in self.output.iterdir()})
        self.assertEqual(0, (self.output / "index.html").stat().st_mode & 0o077)

    def test_crossed_profiles_even_with_matching_hash(self):
        self.refuse(audience="private", revision=REGISTRY)
        self.refuse(revision=REGISTRY)
        self.source.write_bytes(fixture(True))
        self.refuse()
        self.refuse(audience="private")
        self.refuse(audience="private", revision=PROJECT)

    def test_complete_zero_record_export_stays_private(self):
        source = "docs/security/README.md"
        self.source.write_bytes(fixture(True, rows=[{"source": source}],
                                        documents={source: "sample"}))
        self.refuse()
        self.prepare(audience="private", revision=REGISTRY)
        self.assertEqual(self.source.read_bytes(), (self.output / "index.html").read_bytes())

    def test_owner_documents_include_exactly_the_referenced_supplements(self):
        source, extra = "docs/security/README.md", "registry/records/X.md"
        docs = {source: "sample", extra: "additional"}
        row = {"source": source}
        self.source.write_bytes(fixture(True, documents=docs, rows=[row]))
        self.refuse(audience="private", revision=REGISTRY)
        row["supplement"] = extra
        row["dossier"] = {"source": source}
        self.source.write_bytes(fixture(True, documents=docs, rows=[row]))
        self.refuse(audience="private", revision=REGISTRY)
        row["dossier"]["source"] = extra
        self.source.write_bytes(fixture(True, documents=docs, rows=[row]))
        self.prepare(audience="private", revision=REGISTRY)

    def test_unapproved_or_inconsistent_page(self):
        self.refuse(project="3" * 40)
        self.refuse(size=len(fixture()) - 1)
        self.refuse(digest="0" * 64)
        for data in (fixture(count=True), fixture(documents={"registry/records/X.md": "x"}),
                     fixture(rows=[{"source": "x", "dossier": {}}]),
                     fixture().replace(b"ioc.portal.compare", b"ioc.portal.example"),
                     fixture().replace(b'"public", "', b'"private", "'),
                     fixture().replace(b'"count": 1', b'"count": 1, "count": 1'),
                     fixture() * 2):
            self.source.write_bytes(data)
            self.refuse()

    def test_only_dedicated_regular_inputs(self):
        alias = self.root / "alias"
        alias.symlink_to(self.source.parent)
        self.refuse(source=alias / "index.html")
        self.refuse(output=alias / "candidate")
        other = self.root / "other"
        other.mkdir()
        (other / "index.html").symlink_to(self.source)
        self.refuse(source=other / "index.html")
        os.link(self.source, self.root / "duplicate")
        self.refuse()

    def test_preserve_other_files_and_previous_output(self):
        self.prepare()
        old = self.output / "index.html"
        before = old.stat()
        with self.assertRaises(FileExistsError):
            self.prepare()
        self.assertEqual(before.st_ino, old.stat().st_ino)
        self.assertEqual(fixture(), old.read_bytes())
        self.output = self.root / "other"
        (self.source.parent / "notes").write_bytes(b"withheld")
        self.refuse()

    def test_partial_write_has_no_success_and_new_target_recovers(self):
        with patch("portal.os.link", side_effect=OSError):
            with self.assertRaises(OSError):
                self.prepare()
        self.assertEqual([], list(self.output.iterdir()))
        self.output = self.root / "recovered"
        self.prepare()
        self.assertEqual(fixture(), (self.output / "index.html").read_bytes())
