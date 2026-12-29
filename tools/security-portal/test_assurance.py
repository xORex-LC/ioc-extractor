"""Exercise verdicts, origin, granularity and freshness independently of the UI."""
from copy import deepcopy
from datetime import date
import json
import re
import unittest

import assurance
import catalog
import portal
from test_wire import private, supplement

PROJECT = "1" * 40
DAY = "2026-12-29"


def manual_check():
    """Synthetic, explicit decision, case and evidence for a single scope."""
    return [
        dict(id="REQ-1", kind="Requirement", scope="local", status="Accepted",
             applicability="applicable", implementation="implemented", requiredChecks=["CASE-1"],
             method="manual", links=[dict(kind="planned case", target="CASE-1")]),
        dict(id="CASE-1", kind="Case", status="Planned check", links=[dict(kind="observation", target="EV-1")]),
        dict(id="EV-1", kind="Evidence", status="Case review", outcome="PASS", confirmation="current", date=DAY,
             evidenceAt=PROJECT, scope="local", checkedCase="CASE-1", checkedRequirement="REQ-1",
             evidence="Bounded manual verification", links=[dict(kind="checked clause", target="REQ-1")]),
    ]


def owner_snapshot(with_supplement, evidence="Original evidence", *, proposal=None, project_history=None,
                   record_date=None, **changes):
    """Same public finding before and after the first owner supplement."""
    row = dict(id="DEMO-77", source="docs/known-issues/DEMO-77.md", title="Example",
               status="open", kind="Finding", priority="P2", body="Text", evidence=evidence, links=[],
               operations=[], modules=[], libraries=[], triggers=[], aliases=[])
    if proposal:
        row["proposedPriority"] = proposal
    if project_history:
        row["history"] = project_history
    if record_date:
        row["date"] = record_date
    docs = {row["source"]: "Example"}
    if with_supplement:
        extra, = supplement([private("DEMO-77", publicId="DEMO-77", priority="P2", **changes)], [row])
        extra["observation"] = "Long supplementary narrative"
        docs[extra["source"]] = extra["observation"]
        portal.merge_findings([row], [extra])
    portal.connect([row], docs, PROJECT)
    return dict(rows=[row], project=PROJECT, revision=("3" if with_supplement else "2") * 40,
                count=1, audience="private", date=DAY, documents=docs)


def owner_comparison(*args, **changes):
    return assurance.comparison(owner_snapshot(*args, **changes))


class AssuranceTests(unittest.TestCase):
    def test_owner_page_enforces_the_reader_limits_in_utf16_units(self):
        def build(**changes):
            rows = supplement([private(**changes)], [])
            docs = {rows[0]["source"]: "Example"}
            portal.connect(rows, docs, PROJECT)
            return portal.render(dict(project=PROJECT, revision="2" * 40, audience="private",
                                      date=DAY, rows=rows, documents=docs, count=1))

        for title in ("x" * 768, "\U0001f7e2" * 384):
            with self.subTest(length=len(title)):
                self.assertIn(title.encode(), build(title=title, aliases=["a" * 120]))
                with self.assertRaises(ValueError):
                    build(title=title + "x")
        for fields in [dict(title="Name\u202e"), dict(title="Name\nText"),
                       dict(aliases=["a" * 121]), dict(aliases=[f"A{i}" for i in range(49)])]:
            with self.subTest(fields=fields), self.assertRaises(ValueError):
                build(**fields)

    def test_merged_supplement_changes_definition_without_copying_narrative(self):
        original = owner_comparison(True)[7][0]
        for field in ("condition", "profile", "title"):
            with self.subTest(field=field):
                updated = owner_comparison(True, **{field: "Supplement only"})[7][0]
                self.assertEqual([i for i, pair in enumerate(zip(original, updated))
                                  if pair[0] != pair[1]], [18])
                self.assertNotIn("Supplement only", json.dumps(updated))
                self.assertNotIn("Long supplementary narrative", json.dumps(updated))

    def test_supplement_neither_supplies_nor_hides_public_evidence(self):
        for evidence in ("", "Original evidence"):
            for added in (False, True):
                with self.subTest(evidence=evidence, added=added):
                    entry, = owner_comparison(added, evidence)[7]
                    self.assertEqual(entry[12], "recorded" if evidence else "unknown")
                    self.assertEqual(entry[28], bool(evidence))

    def test_priority_proposals_retain_both_origins_and_do_not_change_priority(self):
        for project, owner in (("P1", "P0"), ("P1", "P1"), ("P1", None), (None, "P3"), (None, None)):
            with self.subTest(project=project, owner=owner):
                extra = {"proposedPriority": owner} if owner else {}
                sample = owner_snapshot(True, proposal=project, **extra)
                item, = sample["rows"]
                self.assertEqual(item["publicBasis"].get("proposedPriority"), project)
                self.assertEqual(item["dossier"].get("proposedPriority"), owner)
                self.assertEqual(item.get("proposedPriority"), owner)
                entry, = assurance.comparison(sample)[7]
                self.assertEqual((entry[5], entry[23], entry[34]), ("P2", project or "", owner or ""))

    def test_supplement_keeps_history_and_dates_under_their_respective_sources(self):
        project = [dict(date="2026-12-19", event="observe", actor="Author", reason="Review"),
                   dict(date="2026-12-10", event="observe", actor="Author", reason="Earlier")]
        for owner in ([], [dict(date=DAY, event="observe", actor="Owner", reason="Scope"),
                           dict(date="2026-12-15", event="observe", actor="Owner", reason="Earlier")]):
            with self.subTest(owner=owner):
                row, = owner_snapshot(True, project_history=project, history=owner)["rows"]
                self.assertEqual(row["publicBasis"]["history"], project)
                self.assertEqual(row["history"], owner)
                self.assertEqual(row["date"], project[0]["date"])
                self.assertEqual(row["publicBasis"]["date"], row["date"])
                self.assertEqual(row["dossier"].get("date"), DAY if owner else None)

    def test_explicit_record_date_survives_later_history_and_comparison(self):
        project = [dict(date="2026-12-19", event="observe", actor="Author", reason="Follow-up")]
        owner = [dict(date=DAY, event="observe", actor="Owner", reason="Scope")]
        sample = owner_snapshot(True, project_history=project, history=owner, record_date="2026-12-14")
        row, = sample["rows"]
        self.assertEqual((row["date"], row["publicBasis"]["date"]), ("2026-12-14", "2026-12-14"))
        projected, = assurance.comparison(sample)[7]
        self.assertEqual((projected[20], projected[35], projected[36]), ("2026-12-14", "2026-12-19", DAY))

    def test_scoped_success_requires_each_of_the_independent_conditions(self):
        for change, expected in [
            ({}, True), ({"applicability": "unknown"}, False), ({"applicability": "excluded"}, False),
            ({"implementation": "partial"}, False), ({"status": "Draft"}, False),
            ({"status": "Partially agreed"}, False), ({"scope": "elsewhere"}, False),
            ({"requiredChecks": []}, False)
        ]:
            with self.subTest(change=change):
                rows = manual_check()
                rows[0].update(change)
                assurance.annotate(rows, PROJECT, DAY)
                self.assertEqual(rows[0]["confirmed"], expected)
                self.assertEqual(rows[1]["outcome"], "PASS")

    def test_negative_outcomes_have_independent_current_evidence(self):
        for outcome in ("FAIL", "ERROR", "NOT_RUN", "UNKNOWN"):
            rows = manual_check()
            rows[2]["outcome"] = outcome
            assurance.annotate(rows, PROJECT, DAY)
            self.assertFalse(rows[0]["confirmed"])
            self.assertEqual(rows[0]["outcome"], outcome)
            self.assertEqual(rows[0]["resultConfirmation"], "current")

    def test_out_of_scope_case_cannot_substantiate_coverage(self):
        rows = manual_check()
        rows[1]["applicability"] = "excluded"
        assurance.annotate(rows, PROJECT, DAY)
        self.assertFalse(rows[0]["confirmed"])

    def test_explicit_plan_scope_must_match_the_observation(self):
        rows = manual_check()
        rows[1]["scope"] = "remote"
        with self.assertRaises(ValueError):
            assurance.annotate(rows, PROJECT, DAY)

    def test_shared_case_uses_the_most_recent_run_of_each_subject(self):
        for other_result in ("PASS", "FAIL"):
            first, check, proof = manual_check()
            second = first | dict(id="REQ-2")
            other = proof | dict(id="EV-2", date="2026-12-28", outcome=other_result,
                                 checkedRequirement="REQ-2", links=[dict(kind="checked clause", target="REQ-2")])
            check["links"].append(dict(kind="observation", target="EV-2"))
            assurance.annotate([first, second, check, proof, other], PROJECT, DAY)
            self.assertTrue(first["confirmed"])
            self.assertEqual(second["confirmed"], other_result == "PASS")
            self.assertEqual(second["latest"], ["EV-2"])
            self.assertEqual(check["latest"], ["EV-1"])

    def test_expiry_baseline_and_absence(self):
        for change, expected in [({"expires": DAY}, True), ({"expires": "2026-12-28"}, False),
                                 ({"evidenceAt": "2" * 40}, False), ({"evidence": ""}, False),
                                 ({"date": ""}, False), ({"date": "2026-12-30"}, False),
                                 ({"confirmation": "stale"}, False)]:
            with self.subTest(change=change):
                rows = manual_check()
                rows[2].update(change)
                assurance.annotate(rows, PROJECT, DAY)
                self.assertEqual(rows[0]["confirmed"], expected)

    def test_one_missing_mandatory_result_and_tied_last_results(self):
        rows = manual_check()
        rows[0]["requiredChecks"].append("CASE-2")
        rows[0]["links"].append(dict(kind="planned case", target="CASE-2"))
        rows.append(dict(id="CASE-2", kind="Case", status="Planned check", links=[]))
        assurance.annotate(rows, PROJECT, DAY)
        self.assertFalse(rows[0]["confirmed"])
        for stamp, expected in [(DAY, "UNKNOWN"), (None, "UNKNOWN"), ("2026-12-28", "PASS")]:
            rows = manual_check()
            rows[1]["links"].append(dict(kind="observation", target="EV-2"))
            rows.append(rows[2] | dict(id="EV-2", date=stamp, outcome="FAIL"))
            assurance.annotate(rows, PROJECT, DAY)
            self.assertEqual(rows[1]["outcome"], expected)
            self.assertEqual(rows[0]["confirmed"], expected == "PASS")

    def test_an_exception_is_scoped_dated_and_never_credits_a_missing_run(self):
        approval = dict(subject="REQ-1", approved=True, scope="local", start="2026-12-28",
                        basis="Recorded owner decision", until=DAY, gap="proof")
        for change, expected in [({}, True), ({"approved": False}, False), ({"scope": "unknown"}, False),
                                 ({"until": "2026-12-28"}, False), ({"subject": "REQ-2"}, False)]:
            rows = manual_check()
            rows[0]["exception"] = approval | change
            rows[2]["outcome"] = "NOT_RUN"
            assurance.annotate(rows, PROJECT, DAY)
            self.assertIs(rows[0]["exception"]["active"], expected)
            self.assertFalse(rows[0]["confirmed"])
        for change in ({"basis": ""}, {"approved": "yes"}, {"until": "2026-12-01"}, {"gap": "all"}):
            with self.assertRaises(ValueError):
                rows = manual_check()
                rows[0]["exception"] = approval | change
                assurance.annotate(rows, PROJECT, DAY)

    def test_wrong_clause_unrelated_case_and_unknown_result_fail_closed(self):
        for change in ({"outcome": "CLOSED"}, {"links": []}, {"scope": ""}, {"checkedCase": "REQ-1"}):
            rows = manual_check()
            rows[2].update(change)
            with self.assertRaises(ValueError):
                assurance.annotate(rows, PROJECT, DAY)

    def test_a_design_decision_or_a_method_description_cannot_claim_a_run(self):
        for index, status in ((2, "Design Gate · FAIL"), (2, "Design Gate · NOT VERIFIED"),
                              (2, "Review"), (1, "Check method")):
            with self.subTest(status=status), self.assertRaises(ValueError):
                rows = manual_check()
                rows[index]["status"] = status
                assurance.annotate(rows, PROJECT, DAY)


class ProjectionTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        project = portal.git(portal.PROJECT, "rev-parse", "HEAD").decode().strip()
        cls.data = portal.payload(project)
        cls.by_id = {row["id"]: row for row in cls.data["rows"]}

    def test_scoped_finding_integration_and_review_keep_distinct_verdicts(self):
        observation = self.by_id["RESULT-SD-DOC-04.scope-check"]
        self.assertIn({"kind": "mentions", "target": "FIND-DOC-43"}, observation["links"])
        self.assertNotIn("outcome", observation)
        self.assertNotIn("outcome", self.by_id["SD-DOC-04.B-03"])
        self.assertNotIn("outcome", self.by_id["SD-OPS-05.B-01"])
        self.assertEqual(self.by_id["RESULT-SD-OPS-05.outputs"]["outcome"], "FAIL")
        case = self.by_id["SD-CSV-04.B-03"]
        self.assertEqual(case["outcome"], "PASS")
        self.assertEqual(case["resultDate"], "2026-12-20")
        self.assertEqual(case["resultVersion"], "f26846ffd3fac116cf7891510f154365dd2c7188")
        self.assertEqual(case["resultConfirmation"], "stale")
        self.assertEqual(self.by_id["REVIEW-SD-CSV-04"]["status"], "Design Gate · FAIL")
        self.assertIn({"kind": "completion criterion", "target": "SD-CSV-04.3"}, self.by_id["OPS-10"]["links"])
        self.assertIn({"kind": "review clause", "target": "SD-OPS-02.1"}, self.by_id["FIND-OPS-22"]["links"])
        self.assertIn({"kind": "mentions", "target": "FIND-CSV-42"},
                      self.by_id["RESULT-SD-CSV-04.ops-10-integration"]["links"])
        self.assertFalse(self.by_id["SD-CSV-04.3"]["confirmed"])
        self.assertNotIn("outcome", self.by_id["К03.1"])

    def test_risk_scale_threat_and_severity_follow_their_sources(self):
        self.assertEqual(self.by_id["THR-SMB-01"]["stride"], "D")
        self.assertEqual(self.by_id["THR-DOC-22"]["stride"], "I/R")
        self.assertEqual(self.by_id["RISK-DOC-04"]["rating"], "Critical")
        self.assertTrue(self.by_id["RISK-DOC-04"]["provisional"])
        self.assertEqual(self.by_id["RISK-DOC-04"]["projection"], "High")
        self.assertNotIn("rating", self.by_id["RISK-SMB-10"])
        self.assertNotIn("rating", self.by_id["RISK-SMB-20"])
        self.assertNotIn("projection", self.by_id["RISK-SMB-03"])
        for key, row in self.by_id.items():
            if "severity" in row:
                text = self.data["documents"][row["inventory"]]
                self.assertRegex(text, rf"\| (?:\[{re.escape(key)}\]\([^)]+\)|{re.escape(key)}) \| {row['severity']}[ |]")
        self.assertEqual(self.by_id["FIND-BASE-03"]["severity"], "Low")
        self.assertEqual(self.by_id["OPS-10"]["resolvedFindings"], ["FIND-CSV-41"])
        self.assertNotIn("FIND-CSV-41", self.by_id["OPS-10"]["aliases"])
        self.assertNotIn("FIND-CSV-41", self.by_id)

    def test_matrix_preserves_the_asset_scope_of_each_threat_and_risk_pair(self):
        docs = {key: self.data["documents"][key] for key in portal.public_sources()}
        for path in (catalog.MATRIX, catalog.SEC + "ru/TRACEABILITY-MATRIX.md"):
            original, = re.findall(r"^\| ASSET-SMB-02 → OBJ-SMB-02 \| THR-SMB-02 → RISK-SMB-02 \| .*",
                                   docs[path], re.M)
            extra = original.replace("THR-SMB-02", "THR-SMB-01")
            docs[path] = docs[path].replace(original, original + "\n" + extra)
        rows = {item["id"]: item for item in catalog.rows(docs)}
        self.assertEqual(rows["THR-SMB-01"]["riskAssets"], {
            "RISK-SMB-01": ["ASSET-SMB-01"], "RISK-SMB-02": ["ASSET-SMB-02"]})
        self.assertEqual(rows["THR-SMB-02"]["riskAssets"], {"RISK-SMB-02": ["ASSET-SMB-02"]})
        for path in (catalog.MATRIX, catalog.SEC + "ru/TRACEABILITY-MATRIX.md"):
            line, = re.findall(r"^\| ASSET-SMB-02 → OBJ-SMB-02 \| THR-SMB-01 → RISK-SMB-02 \| .*",
                               docs[path], re.M)
            docs[path] = docs[path].replace(line, line + "\n" + line)
        with self.assertRaisesRegex(ValueError, "Duplicate matrix row"):
            catalog.rows(docs)

    def test_same_translated_id_counts_do_not_allow_different_matrix_paths(self):
        docs = {key: self.data["documents"][key] for key in portal.public_sources()}
        path = catalog.SEC + "ru/TRACEABILITY-MATRIX.md"
        docs[path] = re.sub("RISK-SMB-0[12] ", lambda m: "RISK-SMB-0" + str(3 - int(m[0][-2])) + " ", docs[path])
        with self.assertRaisesRegex(ValueError, "Different matrix paths"):
            catalog.rows(docs)

    def test_wrong_case_at_a_valid_anchor_is_rejected(self):
        issue = deepcopy(self.by_id["OPS-10"])
        docs = dict(self.data["documents"])
        path = issue["source"]
        docs[path] = docs[path].replace("passed [B-03]", "passed [C-01]")
        with self.assertRaises(ValueError):
            portal.issue_details(issue, docs, self.data["rows"])

    def test_corrupted_integration_scope_or_source_is_rejected(self):
        for path, old, new in [
            ("docs/security/verification/csv-04-review.md", "SQLite checks passed", "SQLite checks failed"),
            ("docs/security/ru/verification/csv-04-review.md", "f26846ffd3fac1", "f26846ffd3ffff"),
            ("docs/security/THREAT-REGISTER.md", "THR-SMB-01 (D)", "THR-SMB-01 (?)"),
        ]:
            docs = {key: self.data["documents"][key] for key in portal.public_sources()}
            self.assertIn(old, docs[path])
            docs[path] = docs[path].replace(old, new)
            with self.assertRaises(ValueError):
                catalog.rows(docs)

    def test_comparison_has_one_bounded_inert_projection_and_only_resolved_edges(self):
        page = portal.render(self.data)
        projection, = re.findall(rb'<script type="application/json" id="comparison">(.*?)</script>', page, re.S)
        self.assertNotIn(b"<", projection)
        family, version, audience, project, revision, day, count, entries = json.loads(
            projection, object_pairs_hook=lambda _: self.fail("Objects in the comparison packet"))
        self.assertEqual((family, version, audience), ("ioc.portal.compare", 1, "public"))
        self.assertEqual(project, revision)
        self.assertEqual(date.fromisoformat(day).isoformat(), self.data["date"])
        self.assertEqual(count, len(entries))
        self.assertEqual({row[0] for row in entries}, self.by_id.keys())
        for fields in entries:
            item = self.by_id[fields[0]]
            self.assertEqual(fields[1:5], [item["kind"], item.get("aliases", []), item["title"], item["status"]])
            self.assertEqual(fields[16], [[link["kind"], link["target"], "project"] for link in item["links"]])

    def test_overlap_preserves_both_origins(self):
        row = dict(id="F", links=[dict(kind="operation", target="A")], source="docs/example",
                   aliases=[], operations=[], modules=[], libraries=[], triggers=[])
        other = deepcopy(row)
        other.update(source="registry/f", links=other["links"] + [dict(kind="operation", target="B")])
        portal.merge_findings([row], [other])
        self.assertEqual([assurance.source_label(row, edge) for edge in row["links"]],
                         ["project+registry", "registry"])
