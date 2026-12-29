"""Offline checks for public-only registry export."""
import unittest
from unittest.mock import patch

import public


class ExportTest(unittest.TestCase):
    def test_public_snapshot(self):
        sha = public.git("rev-parse", "HEAD").decode().strip()
        packet = public.export(sha)
        rows = {r["id"]: r for r in packet["records"]}
        self.assertEqual(len(rows), packet["count"])
        self.assertEqual((packet["audience"], packet["complete"]), ("public", True))
        self.assertEqual(rows["OPS-10"]["status"], "closed")
        self.assertNotIn("FIND-CSV-41", rows)
        self.assertEqual(rows["OPS-12"]["source"], "docs/known-issues/OPS-12.md")
        self.assertIn("SD-SMB-01", rows["OPS-12"]["operations"])
        self.assertEqual(packet["project"], sha)

    def test_stale(self):
        with self.assertRaises(ValueError):
            public.export("0" * 40)

    def test_group_integrity(self):
        lines = ["## P0 · Hold · 1", "| Team | [FIND-A-01](a.md) | A | Check FIND-B-02 |",
                 "## P1 · First · 0", "## P2 · Next · 0", "## P3 · Last · 0"]
        self.assertEqual(list(public.queue(lines)), ["FIND-A-01"])
        malformed = [line.replace("(a.md)", "(a.md) · broken") for line in lines]
        for bad in (malformed, lines[1:], lines[:-1], lines[:2] + lines[1:], lines[:1] + lines[2:]):
            with self.assertRaises(ValueError):
                public.queue(bad)

    def test_invalid_blob(self):
        sha = "a" * 40
        entry = b"120000 blob fake 1\tdocs/known-issues/A-1.md\0"
        with patch.object(public, "git", side_effect=[sha.encode(), entry]):
            with self.assertRaises(ValueError):
                public.export(sha)


if __name__ == "__main__":
    unittest.main()
