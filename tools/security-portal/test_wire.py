"""Registry consumer tests with synthetic data only."""
import json
import unittest

import wire


PROJECT = "a" * 40
REGISTRY = "b" * 40


def finding(key="DEMO-77", **changes):
    row = {
        "id": key, "title": "Synthetic read", "owner": "Example", "status": "open",
        "source": f"docs/known-issues/{key}.md", "profile": "example", "condition": "Repeat read",
        "aliases": [], "operations": ["DEMO-OP"], "modules": ["sample/core"], "libraries": [],
        "triggers": ["module"], "requirements": [], "links": [],
    }
    return row | changes


def private(key="SE-000042", **changes):
    return finding(key, source=f"records/{key}.md") | changes


def encode(records, audience="public", **changes):
    value = {
        "version": 1, "audience": audience, "access": "ok", "complete": True, "count": len(records),
        "project": PROJECT, "revision": PROJECT if audience == "public" else REGISTRY, "records": records,
    }
    return json.dumps(value | changes, ensure_ascii=False).encode()


def read(raw, catalog=None):
    return wire.rows(raw, "public", PROJECT, PROJECT, catalog or [])


def supplement(records, public):
    return wire.rows(encode(records, "private"), "private", PROJECT, REGISTRY, public)


class WireTest(unittest.TestCase):
    def test_owner_unicode_alias(self):
        record = private(aliases=["ÉTAPE"])
        row, = supplement([record], [])
        self.assertEqual(row["aliases"], ["ÉTAPE"])

    def test_exact_operation_and_clause_links_keep_decision_separate(self):
        catalog = [{"id": "DEMO-OP", "kind": "Operation"},
                   {"id": "DEMO-OP.1", "kind": "Requirement"}]
        data = finding(priority="P2", proposedPriority="P1", queueCondition="Hold writes",
                       requirements=[{"id": "DEMO-OP.1", "state": "draft"},
                                     {"id": "MISSING.1", "state": "draft"}])
        row, = read(encode([data]), catalog)
        self.assertEqual(row["translation"], "docs/known-issues/ru/DEMO-77.md")
        self.assertEqual((row["status"], row["priority"], row["proposedPriority"]), ("open", "P2", "P1"))
        self.assertEqual(row["links"], [{"kind": "operation", "target": "DEMO-OP"},
                                        {"kind": "requirement", "target": "DEMO-OP.1"}])
        self.assertEqual(row["unresolved"], ["MISSING.1"])
        for value in ("Repeat read", "Hold writes", "DEMO-OP.1 (draft)", "MISSING.1 (draft)"):
            self.assertIn(value, row["body"])
        self.assertNotIn("evidenceAt", row)

    def test_queue_source_and_pair(self):
        queue = "docs/security/verification/remediation-queue.md"
        row, = read(encode([finding("FIND-DEMO-77", source=queue)]))
        self.assertEqual(row["source"], queue)
        self.assertEqual(row["translation"], "docs/security/ru/verification/remediation-queue.md")

    def test_historical_evidence_and_untrusted_text_survive_the_projection(self):
        public = read(encode([finding()]))
        event = {"date": "2026-02-28", "event": "checked", "actor": "Example", "reason": "Limit",
                 "revision": "c" * 40, "evidence": "Sample", "remaining": "Repeat", "returnOn": "Change"}
        first = private("Л-004", publicId="DEMO-77", history=[event], evidenceAt="c" * 40,
                        title="</script> & пример", aliases=["OLD-4"])
        second = private(links=[{"kind": "depends", "target": "Л-004"}], status="partial")
        a, b = supplement([first, second], public)
        self.assertEqual(a["source"], "registry/records/Л-004.md")
        self.assertEqual(a["evidenceAt"], "c" * 40)
        self.assertEqual(a["title"], first["title"])
        self.assertEqual(a["history"], [event])
        self.assertEqual(a["aliases"], ["OLD-4"])
        self.assertEqual(a["links"], [{"kind": "publicId", "target": "DEMO-77"}])
        self.assertEqual(b["status"], "partial")
        self.assertEqual(b["links"], second["links"])
        self.assertNotIn("translation", a)

    def test_denial_or_incomplete_export_is_not_an_empty_success(self):
        self.assertEqual(supplement([], []), [])
        for state in ("denied", "missing", "unknown", "invalid", "stale"):
            with self.subTest(state=state), self.assertRaisesRegex(ValueError, "unavailable"):
                packet = {"version": 1, "audience": "private", "access": state, "project": PROJECT}
                wire.rows(json.dumps(packet).encode(), "private", PROJECT, REGISTRY, [])
        for change in ({"count": 0}, {"count": True}, {"count": 1.0}, {"complete": 1},
                       {"complete": False}, {"version": 2}, {"version": True}, {"extra": "text"},
                       {"project": "c" * 40}, {"revision": "b" * 40}, {"access": "denied"}):
            with self.subTest(change=change), self.assertRaises(ValueError):
                read(encode([finding()], **change))
        with self.assertRaises(ValueError):
            read(encode([], "private", revision=PROJECT))
        with self.assertRaises(ValueError):
            wire.rows(encode([], "private"), "private", PROJECT, "d" * 40, [])

    def test_malformed_or_ambiguous_transport_fails_without_echoing_data(self):
        good = encode([finding()])
        for raw in (b"\xff", good[:-1], good + good, good + b"hidden-412",
                    good.replace(b'"owner":', b'"owner":"hidden-412","owner":'),
                    good.replace(b'"version":', b'"version":1,"version":'),
                    good.replace(b'"Example"', b'"\\udfff"')):
            with self.subTest(length=len(raw)), self.assertRaises(ValueError) as caught:
                read(raw)
            self.assertNotIn("hidden-412", str(caught.exception))

    def test_record_shape_and_paths(self):
        for change in ({"owner": None}, {"condition": " "}, {"source": "docs/known-issues/OTHER-1.md"},
                       {"source": "../DEMO-77.md"}, {"source": "file:///DEMO-77.md"}, {"status": "done"},
                       {"source": "docs/security/verification/remediation-queue.md"},
                       {"aliases": ["A", "A"]}, {"modules": [True]}, {"id": "DEMO-77/.."},
                       {"triggers": {}}, {"links": None}, {"priority": "top"}, {"evidenceAt": "short"},
                       {"operations": [None]}, {"requirements": [{"id": "X"}]}, {"extra": []},
                       {"publicId": "DEMO-77"}, {"history": "bad"}):
            with self.subTest(change=change), self.assertRaises(ValueError):
                read(encode([finding(**change)]))
        for item in (private("Т-004"), private("SE-000000"), private("SE-001"), private("Л-004/../A"),
                     private(source="records/Л-004.md"), private(source="records/%2e%2e/A.md")):
            with self.subTest(source=item["source"]), self.assertRaises(ValueError):
                supplement([item], [])

    def test_history_schema(self):
        event = {"date": "2026-02-28", "event": "proposal", "actor": "Example", "reason": "Change"}
        for change in ({"date": "2026-02-29"}, {"date": "20260228"}, {"event": "publish"},
                       {"reason": ""}, {"evidence": 1}, {"unknown": "text"}):
            with self.subTest(change=change), self.assertRaises(ValueError):
                supplement([private(history=[event | change])], [])

    def test_names_must_be_unambiguous_across_the_visible_audience(self):
        owner = finding(aliases=["OLD-4"])
        other = finding("DEMO-78")
        for records in ([owner, owner], [owner, other | {"aliases": ["old-4"]}],
                        [owner | {"aliases": ["DEMO-78"]}, other]):
            with self.subTest(records=records), self.assertRaises(ValueError):
                read(encode(records))
        with self.assertRaises(ValueError):
            supplement([private(aliases=["OLD-4"])], read(encode([owner])))

    def test_only_exact_public_finding_can_own_status(self):
        item = private(publicId="DEMO-77")
        catalog = [{"id": "DEMO-77", "source": "docs/example.md", "kind": "Requirement", "status": "open"}]
        for owner in ([], catalog, read(encode([finding(status="closed")])),
                      read(encode([finding("DEMO-78", aliases=["DEMO-77"])]))):
            with self.subTest(owner=owner), self.assertRaises(ValueError):
                supplement([item], owner)

    def test_exact_overlap_requires_same_owner_status_priority_and_unique_names(self):
        owner = read(encode([finding(priority="P1", aliases=["OLD-4"])]))
        item = private("DEMO-77", publicId="DEMO-77", priority="P1")
        addition, = supplement([item], owner)
        self.assertEqual(addition["links"], [])
        self.assertEqual(addition["source"], "registry/records/DEMO-77.md")
        for invalid in ([item, item], [private("DEMO-77", priority="P1")],
                        [item, private(publicId="DEMO-77", priority="P1")],
                        [item | {"priority": "P0"}], [item | {"status": "closed"}],
                        [item | {"aliases": ["OLD-4"]}], [item | {"aliases": ["DEMO-77"]}]):
            with self.subTest(invalid=invalid), self.assertRaises(ValueError):
                supplement(invalid, owner)

    def test_priority_event_requires_approval(self):
        event = {"event": "prioritize", "date": "2026-01-02", "actor": "Owner",
                 "reason": "Recheck", "priority": "P0"}
        with self.assertRaises(ValueError):
            supplement([private(history=[event])], [])
        entry, = supplement([private(history=[event | {"approval": "Decision"}])], [])
        self.assertEqual(entry["history"][0]["priority"], "P0")

    def test_links_need_distinct_local_canonical_targets(self):
        owner = private("Л-004", aliases=["OLD-4"])
        link = {"kind": "related", "target": "Л-004"}
        for links in ([link, link], [link | {"kind": "invalid"}], [link | {"target": "OLD-4"}],
                      [link | {"target": "SE-000042"}], [link | {"target": "UNKNOWN"}],
                      [link | {"target": "DEMO-77"}]):
            with self.subTest(links=links), self.assertRaises(ValueError):
                supplement([owner, private(links=links)], read(encode([finding()])))


if __name__ == "__main__":
    unittest.main()
