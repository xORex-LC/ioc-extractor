"""Contract checks against the allowlisted public Git snapshot."""
import re
import unittest

import catalog
import portal


class CatalogTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        revision = portal.git(portal.PROJECT, "rev-parse", "HEAD").decode().strip()
        cls.docs = portal.snapshot(portal.PROJECT, revision, portal.public_sources())
        cls.records = {row["id"]: row for row in catalog.rows(cls.docs)}

    def assert_link(self, origin, relation, target):
        self.assertIn({"kind": relation, "target": target}, self.records[origin]["links"])

    def test_follow_published_trace_without_asserting_execution(self):
        self.assert_link("ASSET-DOC-43", "matrix", "THR-DOC-43")
        self.assert_link("THR-DOC-43", "matrix", "RISK-DOC-43")
        self.assert_link("RISK-DOC-43", "requirement", "SD-DOC-04.3")
        self.assert_link("К03.1", "basis", "SD-DOC-04.3")
        self.assert_link("К03.1", "check method", "CHECK-K03-1")
        self.assert_link("К03.1", "via SD-DOC-04.3", "SD-DOC-04.B-03")
        self.assert_link("SD-DOC-04.3", "planned case", "SD-DOC-04.B-03")
        self.assert_link("SD-DOC-04.B-03", "review section", "REVIEW-SD-DOC-04")
        self.assert_link("MODULE-ioc-domain", "review reference", "REVIEW-SD-DOC-04")
        self.assertEqual(self.records["SD-DOC-04.3"]["status"], "Draft")
        self.assertEqual(self.records["REVIEW-SD-DOC-04"]["status"], "Design Gate · NOT VERIFIED")
        self.assertNotIn("evidenceAt", self.records["SD-DOC-04.B-03"])
        self.assertNotIn("evidenceAt", self.records["REVIEW-SD-DOC-04"])

    def test_scoped_results_keep_their_own_dates_and_baselines(self):
        key = "RESULT-SD-DOC-04.scope-check"
        self.assert_link("SD-DOC-04.B-03", "observation", key)
        self.assert_link(key, "full review", "REVIEW-SD-DOC-04")
        result = self.records[key]
        review = self.records["REVIEW-SD-DOC-04"]
        self.assertEqual((review["date"], review["baseline"]), ("2026-12-13", "6899d35d"))
        self.assertEqual((result["date"], result["baseline"]), ("2026-12-14", "440b1d51"))
        self.assertNotIn("evidenceAt", result)
        self.assertIn("FIND-DOC-43", result["evidence"])
        self.assertNotIn("FIND-DOC-41", result["evidence"])
        self.assertIn("installation defaults", self.records["SD-SMB-01.1"]["profile"])
        self.assertNotEqual(self.records["REVIEW-SD-SMB-01"]["baseline"],
                            self.records["SD-SMB-01.1"]["baseline"])
        self.assert_link("SD-OPS-07.B-01", "observation", "RESULT-SD-OPS-07.restart")
        self.assert_link("SD-OPS-07.B-01", "observation", "RESULT-SD-OPS-07.installer-recovery")

    def test_distinguish_direct_and_supporting_links(self):
        self.assert_link("ASSET-SMB-04", "matrix", "THR-SMB-03")
        self.assert_link("RISK-SMB-01", "requirement", "SD-SMB-01.3")
        self.assert_link("RISK-SMB-09", "matrix", "SD-SMB-02.3")
        self.assertNotIn({"kind": "requirement", "target": "SD-SMB-02.3"},
                         self.records["RISK-SMB-09"]["links"])
        self.assert_link("К04.2", "basis", "SD-SMB-01.1")
        self.assertIn("k04-2", self.records["К04.2"]["aliases"])
        self.assertEqual(self.records["К04.2"]["applicability"], "General rules")
        self.assertEqual(self.records["К03.2"]["applicability"], "Technology-specific rules")
        self.assertEqual(self.records["SD-SMB-01.1"]["status"], "Accepted")
        self.assertEqual(self.records["SD-SMB-02"]["status"], "Draft")
        for key in [f"SD-SMB-02.{i}" for i in range(1, 8)] + ["SD-CSV-04.3", "SD-OPS-07.2"]:
            self.assertEqual(self.records[key]["status"], "Agreed")
            self.assertEqual(self.records[key]["cardStatus"], "Draft")
        self.assertEqual(self.records["SD-SMB-02.8"]["status"], "Partially agreed")
        self.assertIn("clause as a whole remains a draft", self.records["SD-SMB-02.8"]["body"])
        self.assertEqual(self.records["SD-OPS-07.1"]["status"], "Draft")
        self.assertEqual(self.records["SD-STATE-02.1"]["status"], "G01 agreed")
        self.assertEqual(self.records["SD-STATE-02.2"]["status"], "Draft")
        self.assert_link("SD-STATE-01", "commit boundaries", "G01")
        self.assert_link("SD-STATE-02.1", "limited agreement", "G01")
        self.assert_link("SD-SMB-01.1", "planned case", "SD-SMB-01.A-06")
        self.assert_link("MODULE-ioc-application", "implementation map", "SD-SMB-01.1")
        self.assertIn("ioc-platform-concurrency", self.records["SD-LIB-01.1"]["libraries"])

    def test_case_numbers_are_local_even_when_review_links_elsewhere(self):
        self.assert_link("SD-STATE-01.B-02", "referenced by review", "REVIEW-SD-STATE-02")
        self.assertNotIn({"kind": "referenced by review", "target": "REVIEW-SD-STATE-02"},
                         self.records["SD-STATE-02.B-02"]["links"])

    def test_grouped_observations_and_joint_plans(self):
        for case in ("B-01", "B-03"):
            self.assert_link("SD-CSV-04." + case, "observation", "RESULT-SD-CSV-04.status")
        self.assertNotIn({"kind": "observation", "target": "RESULT-SD-CSV-04.status"},
                         self.records["SD-CSV-04.B-02"]["links"])
        self.assertEqual(self.records["RESULT-SD-CSV-04.status"]["date"], "2026-12-14")
        for case in ("B-01", "B-02", "B-03"):
            self.assert_link("SD-OPS-05." + case, "observation", "RESULT-SD-OPS-05.outputs")
        for case in ("SD-SMB-02.B-01", "SD-SMB-03.B-02"):
            self.assert_link(case, "plan reference", "REVIEW-SD-SMB-03")
        self.assert_link("SD-SMB-03.B-05", "plan reference", "SMB-PILOT-REVIEW")

    def test_clause_and_rule_sets_match_their_sources(self):
        clauses = set()
        for path, text in self.docs.items():
            if path.startswith("docs/security/requirements/SD-"):
                clauses.update(re.findall(r"^\| (SD-[A-Z]+-\d+\.\d+) \|", text, re.M))
        rules = set(re.findall(r'^\| <a .*?></a>\[(К\d+\.\d+)\]', self.docs[catalog.CODING], re.M))
        self.assertEqual(clauses, {k for k, row in self.records.items() if row["kind"] == "Requirement"})
        self.assertEqual(rules, {k for k, row in self.records.items() if row["kind"] == "Rule"})

    def test_incomplete_or_conflicting_sources_fail_closed(self):
        for path, old, new in [
            (catalog.MATRIX, "THR-SMB-03", "THR-SMB-99"),
            (catalog.MATRIX, "SD-SMB-01.md#requirements", "SD-SMB-01.md#missing"),
            (catalog.MATRIX, ".1–.3, .6, .7", ".1–.3, .6, .90"),
            (catalog.DESIGN + "SD-SMB-01.md", "| Design | Accepted", "| Design | Draft"),
            (catalog.DESIGN + "SD-SMB-01.md", "| A-06 | .1, .2", "| A-06 | .1000"),
            (catalog.DESIGN + "README.md", "[.3 agreed](SD-CSV-04.md#history)", ""),
            (catalog.DESIGN + "README.md", "[.3 agreed]", "[.80 agreed]"),
            (catalog.DESIGN + "README.md", "[.3 agreed]", "[.1 agreed]"),
            (catalog.DESIGN + "README.md", "[.1–.7 agreed]", "[.1–.6 agreed]"),
            (catalog.DESIGN + "README.md", "[.8 partially agreed]", "[.7 partially agreed]"),
            (catalog.DESIGN + "README.md", "(SD-STATE-02.md#g01)", "(SD-STATE-02.md#lost)"),
            (catalog.SEC + "ru/requirements/SD-DOC-04.md", "| SD-DOC-04.3 |", "| SD-DOC-04.2 |"),
            (catalog.SEC + "ru/verification/doc-04-review.md", "### B-03 ·", "### B-04 ·"),
            (catalog.SEC + "ru/verification/ops-05-review.md", "### B-01–B-03", "### B-01–B-02"),
            (catalog.REVIEWS + "ops-05-review.md", "### B-01–B-03", "### B-03–B-01"),
            (catalog.SEC + "ru/secure-coding/rules/input.md", 'id="k04-2"', 'id="k04-1"'),
            (catalog.CODING, "rules/input.md#k04-2)", "rules/input.md#broken)"),
            (catalog.THREATS, 'id="b1"', 'id="lost"'),
        ]:
            with self.subTest(path=path, old=old):
                self.assertIn(old, self.docs[path])
                changed = dict(self.docs)
                changed[path] = changed[path].replace(old, new)
                with self.assertRaises(ValueError):
                    catalog.rows(changed)

    def test_two_matching_language_files_cannot_hide_a_duplicate(self):
        changed = dict(self.docs)
        for path in (catalog.DESIGN + "SD-DOC-04.md", catalog.SEC + "ru/requirements/SD-DOC-04.md"):
            changed[path] = changed[path].replace("| B-03 |", "| B-02 |")
        with self.assertRaises(ValueError):
            catalog.rows(changed)

    def test_an_earlier_mention_cannot_replace_a_missing_or_duplicate_row(self):
        row = self.records["SD-SMB-01.A-01"]
        text = self.docs[row["translation"]]
        line, = re.findall(r"^\| A-01 \| .*", text, re.M)
        for change in ("", line + "\n" + line):
            with self.subTest(change=change), self.assertRaises(ValueError):
                catalog.translation_terms(row, text.replace(line, change))

    def test_edit_the_owner_without_touching_a_page(self):
        path = catalog.DESIGN + "SD-SMB-01.md"
        changed = dict(self.docs)
        changed[path] = changed[path].replace("Count actual bytes before each write.", "Fixture wording.")
        row = next(item for item in catalog.rows(changed) if item["id"] == "SD-SMB-01.1")
        self.assertIn("Fixture wording.", row["body"])
        self.assertIn("Fixture wording.", row["title"])
        self.assertNotIn("Fixture wording.", self.records["SD-SMB-01.1"]["body"])
