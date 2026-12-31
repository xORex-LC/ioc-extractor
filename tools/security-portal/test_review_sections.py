"""Source-level expectations for operation decisions and case observations."""

import unittest

import catalog
import portal


# Reviewed against the decision sections, independently of register status and
# the remediation queue (which includes both conditional assessments).
DECISIONS = {
    "Design Gate · FAIL": """
        SMB-01 DOC-01 DOC-02 DOC-03 DOC-05 CSV-01 CSV-03 CSV-04 STATE-01 STATE-02 STATE-05
        OUT-03 OUT-04 OPS-01 OPS-02 OPS-03 OPS-04 OPS-05 OPS-06 OPS-07 LIB-04
        BUILD-01 BUILD-02 BUILD-04 BUILD-05""",
    "Design Gate · NOT VERIFIED": """
        DOC-04 CSV-02 STATE-03 STATE-04 STATE-06 OUT-01 OUT-02 LIB-01 LIB-02 LIB-03 BUILD-03""",
    "Conditional design · FAIL": "SMB-02 SMB-03",
}

# Subjects established by the original numbered headings, including the
# scoped C-01 restore. Additional anchored passages are tested separately.
HEADED_SUBJECTS = """
    BUILD-03.1 BUILD-03.2 CSV-04.1 CSV-04.2 CSV-04.3
    LIB-01.1 LIB-01.2 LIB-02.1 LIB-02.2 LIB-03.1 LIB-03.2 OPS-02.1 OPS-02.2
    OPS-04.1 OPS-04.2 OPS-05.1 OPS-05.2 OPS-05.3 OPS-07.1 OPS-07.2
    OUT-01.1 OUT-01.2 OUT-03.1 OUT-03.2 OUT-03.3 STATE-01.1 STATE-01.2
    STATE-03.1 STATE-03.2 STATE-03.3 STATE-05.1 STATE-05.2 STATE-06.1 STATE-06.2
"""


class ReviewSections(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        sha = portal.git(portal.PROJECT, "rev-parse", "HEAD").decode().strip()
        cls.docs = portal.snapshot(portal.PROJECT, sha, portal.public_sources())
        cls.records = {row["id"]: row for row in catalog.rows(cls.docs)}

    def modified(self, file, before, after, *, ru=False):
        path = catalog.SEC + ("ru/" if ru else "") + "verification/" + file + "-review.md"
        self.assertIn(before, self.docs[path])
        return {**self.docs, path: self.docs[path].replace(before, after, 1)}

    def test_an_explicit_gate_basis_does_not_replace_the_report_basis(self):
        review = self.records["REVIEW-SD-OPS-04"]
        self.assertEqual("398bdba1", review["baseline"])
        self.assertEqual("440b1d51", review["decisionBaseline"])
        self.assertEqual("2026-12-14", review["decisionDate"])
        self.assertEqual("2026-12-13", self.records["REVIEW-SD-DOC-01"]["decisionDate"])
        with self.assertRaises(ValueError):
            catalog.rows(self.modified("ops-04", "440b1d51 от 14.12.2026", "398bdba1 от 14.12.2026", ru=True))
        with self.assertRaises(ValueError):
            catalog.rows(self.modified("ops-04", "440b1d51 on 2026-12-14", "440b1d51 on 2026-12-13"))

    def test_primary_decisions_are_unique_and_independent_of_acceptance(self):
        for status, codes in DECISIONS.items():
            expected = {"REVIEW-SD-" + code for code in codes.split()}
            self.assertEqual(expected, {k for k, r in self.records.items() if r["status"] == status})
            for key in expected:
                item = self.records[key]
                self.assertEqual([key.removeprefix("REVIEW-")], item["operations"])
                self.assertEqual("decision", item["anchor"])
                self.assertNotIn("outcome", item)
        self.assertEqual("Accepted", self.records["SD-SMB-01"]["status"])
        self.assertEqual("Draft", self.records["SD-DOC-01"]["status"])
        self.assertEqual("Joint design · FAIL", self.records["SMB-PILOT-REVIEW"]["status"])
        self.assertEqual("Activation · NOT VERIFIED", self.records["GITHUB-ISSUES-REVIEW"]["status"])

    def test_no_decision_from_findings_examples_or_adjacent_sections(self):
        gate = "**Design Gate · FAIL.**"
        for replacement in ["**FIND-SMB-01 · FAIL**", "### Child\n\n`Design Gate · FAIL`",
                            "## Other\n\n" + gate, "<!--\n" + gate + "\n-->",
                            "~~~\n" + gate + "\n~~~", gate + "\n\nDesign Gate · **NOT VERIFIED**",
                            gate + "\n\n" + gate, "Design Gate · **PASS**"]:
            with self.subTest(replacement=replacement), self.assertRaises(ValueError):
                catalog.rows(self.modified("smb-fetch", gate, replacement))

    def test_nested_and_dated_gate_with_emphasis_and_non_decisions(self):
        old = "Design Gate for adopting the draft on 2026-12-13 · **FAIL**"
        new = ("### Context\n\n> Design Gate · PASS\n\n```text\nDesign Gate · PASS\n```\n\n"
               "<!-- Design Gate · NOT VERIFIED -->\n\n**Design Gate** for adopting the draft "
               "on 2026-12-13 · **FAIL**")
        docs = self.modified("document-intake", old, new)
        found = next(row for row in catalog.rows(docs) if row["id"] == "REVIEW-SD-DOC-01")
        self.assertEqual("Design Gate · FAIL", found["status"])
        for wrong in ("NOT VERIFIED", "PASS", "FAILURE"):
            with self.subTest(wrong=wrong), self.assertRaises(ValueError):
                catalog.rows(self.modified("document-intake", old, old.replace("FAIL", wrong)))

    def test_conflicting_decision_indentation_and_true_section_boundary(self):
        gate = "**Design Gate · FAIL.**"
        for ru in (False, True):
            for suffix in ("\n\n  Design Gate · **PASS**", " Design Gate · PASS.", "\n   Design Gate · FAIL"):
                with self.subTest(ru=ru, suffix=suffix), self.assertRaises(ValueError):
                    catalog.rows(self.modified("smb-fetch", gate, gate + suffix, ru=ru))
            for prefix in ("  ## Next\n\n", "   > ", "\t"):
                with self.subTest(ru=ru, prefix=prefix), self.assertRaises(ValueError):
                    catalog.rows(self.modified("smb-fetch", gate, prefix + gate, ru=ru))
        docs = self.modified("smb-fetch", gate, "  " + gate + "\n   ## Next\nDesign Gate · PASS.")
        results = {r["id"]: r for r in catalog.rows(docs)}
        self.assertEqual("Design Gate · FAIL", results["REVIEW-SD-SMB-01"]["status"])

    def test_design_gate_with_exceptions_never_becomes_an_unconditional_pass(self):
        gate = "**Design Gate · FAIL.**"
        result = "Design Gate · **PASS WITH EXCEPTIONS**."
        docs = self.modified("smb-fetch", gate, result)
        path = catalog.SEC + "ru/verification/smb-fetch-review.md"
        for other in ("PASS", "PASS WITH WAIVERS", "PASS WITH EXCEPTIONS ONLY"):
            variants = {**docs, path: docs[path].replace(gate, result.replace("PASS WITH EXCEPTIONS", other))}
            with self.subTest(other=other), self.assertRaises(ValueError):
                catalog.rows(variants)
        docs[path] = docs[path].replace(gate, result)
        explicit = next(row for row in catalog.rows(docs) if row["id"] == "REVIEW-SD-SMB-01")
        self.assertEqual("Design Gate · PASS WITH EXCEPTIONS", explicit["status"])
        self.assertNotIn("outcome", explicit)

    def test_numbered_review_of_a_gap_or_configuration_is_not_a_case_run(self):
        examples = {"DOC-04.scope-check": ("03",), "OUT-04.fields": ("03",),
                    "OPS-04.callers": ("02", "03"), "OPS-07.installer-recovery": ("01",),
                    "BUILD-02.policy-change": ("03",), "OPS-06.advisories": ("03",)}
        for key, cases in examples.items():
            op = "SD-" + key.split(".")[0]
            record = self.records["RESULT-SD-" + key]
            self.assertEqual("Case analysis", record["status"])
            self.assertNotIn("outcome", record)
            self.assertNotIn("observed clause", {e["kind"] for e in record["links"]})
            for value in cases:
                case = self.records[op + ".B-" + value]
                self.assertIn({"kind": "review context", "target": record["id"]}, case["links"])
                self.assertNotIn({"kind": "observation", "target": record["id"]}, case["links"])
                self.assertIn(record["id"], {m["review"] for m in case["caseMaterial"]})

    def test_group_passages_have_separate_planned_subjects_and_no_borrowed_outcome(self):
        grouped = {
            "CSV-04.status": ("01", "03"), "OPS-02.rollback": ("01", "02"),
            "OPS-04.aggregate": ("01", "02"),
            "OPS-05.outputs": ("01", "02", "03"), "STATE-01.local": ("01", "02"),
            "STATE-03.restore-set": ("02", "03"),
        }
        self.assertEqual({"SD-" + c for c in HEADED_SUBJECTS.split()}, {
            link["target"] for item in self.records.values()
            if item["kind"] == "Evidence" and item["body"].startswith(("### B-", "### C-"))
            for link in item["links"] if link["kind"] == "observed clause"
            and item["id"].startswith("RESULT-" + link["target"].split(".")[0] + ".")})
        for name, numbers in grouped.items():
            op = "SD-" + name.split(".")[0]
            key = "RESULT-SD-" + name
            result = self.records[key]
            self.assertNotIn("checkedCase", result)
            expected = {op + ".B-" + n for n in numbers}
            if name == "OPS-04.aggregate":
                expected.update(["SD-OPS-02.B-02", "SD-CSV-04.B-03"])
            if name == "STATE-01.local":
                expected.update(["SD-DOC-01.B-03", "SD-CSV-03.B-02"])
            self.assertEqual(expected, set(result["caseNotes"]))
            for case, note in result["caseNotes"].items():
                self.assertIn({"kind": "observation", "target": key}, self.records[case]["links"])
                for lang, source in (("en", result["body"]), ("ru", self.docs[result["translation"]])):
                    for fragment in note[lang].split("\n[…]\n"):
                        self.assertTrue(fragment)
                        self.assertIn(fragment, source)
        outputs = self.records["RESULT-SD-OPS-05.outputs"]
        self.assertEqual(("FAIL", "SD-OPS-05.1", "FIND-OPS-54"),
                         (outputs["outcome"], outputs["checkedRequirement"], outputs["scope"]))
        self.assertIn("TRACE", outputs["caseNotes"]["SD-OPS-05.B-02"]["ru"])
        self.assertIn("Restoring defaults", outputs["caseNotes"]["SD-OPS-05.B-02"]["en"])
        self.assertIn("CR/LF", outputs["caseNotes"]["SD-OPS-05.B-03"]["ru"])

    def test_grouped_observations_keep_the_controls_failure_and_recovery(self):
        for key, case, terms, absent in [
                ("OPS-02.rollback", "02", ("UP on poll 40", "no live YAML", "FIND-OPS-23"), ()),
                ("OPS-04.aggregate", "02", ("Both 500", "Ping remained 200", "successful child", "503"), ()),
                ("OPS-05.outputs", "01", ("printed the marker", "AUTH_FAILED", "CONFIG.YAML_INVALID"),
                 ("CR/LF", "TRACE")),
                ("CSV-04.status", "03", ("Terminal only", "HTTP 500", "Both terminal after restart"), ()),
                ("STATE-01.local", "02", ("STAGING", "ALREADY_COMMITTED", "FIND-STATE-12"), ()),
                ("STATE-03.restore-set", "02", ("next JVM sent", "without WAL", "Missing held slice",
                                               "Changed destination", "does not run at daemon startup"), ()),
                ("STATE-03.restore-set", "03", ("Changed CSV of equal length", "quick_check"), ())]:
            with self.subTest(key=key):
                evidence = self.records["RESULT-SD-" + key]
                note = evidence["caseNotes"]["SD-" + key.split(".")[0] + ".B-" + case]
                for term in terms:
                    self.assertIn(term, note["en"])
                for term in absent:
                    self.assertNotIn(term, note["en"])
        state = self.records["RESULT-SD-STATE-01.local"]["caseNotes"]
        self.assertNotIn("deviations", state["SD-STATE-01.B-01"])
        self.assertEqual(["FIND-STATE-12"], state["SD-STATE-01.B-02"]["deviations"])

    def test_verdict_must_match_risk_plan_and_one_observation_date(self):
        for old, new in [
            ("SD-OPS-05.1 · FAIL", "SD-OPS-05.2 · FAIL"),
            ("RISK-OPS-51 · SD-OPS-05.1 · FAIL", "RISK-OPS-52 · SD-OPS-05.1 · FAIL"),
            ("SD-OPS-05.1 · FAIL", "SD-OPS-05.1 · FAILURE"),
            ("**FIND-OPS-54 ·", "2026-12-15 · `abc12345` · Other context\n\n**FIND-OPS-54 ·"),
        ]:
            docs = self.docs.copy()
            for folder in ("", "ru/"):
                path = catalog.SEC + folder + "verification/ops-05-review.md"
                self.assertIn(old, docs[path])
                docs[path] = docs[path].replace(old, new)
            with self.subTest(new=new), self.assertRaises(ValueError):
                catalog.rows(docs)
        with self.assertRaises(ValueError):
            catalog.rows(self.modified("ops-05", "14.12.2026 · `440b1d51` · Только",
                                       "15.12.2026 · `440b1d51` · Только", ru=True))

    def test_integration_must_agree_in_both_languages_within_its_own_section(self):
        for old, new, ru in [
            ("20.12.2026", "21.12.2026", True),
            ("На SQLite прошли", "На SQLite не прошли", True),
            ("закрыто для SD-CSV-04.3", "закрыто для SD-CSV-04.1", True),
            ("SQLite checks passed", "\n\n## History\n\nSQLite checks passed", False),
            ("SQLite checks passed", "<!-- SQLite checks passed -->", False),
            ("SQLite checks passed", "A different [commit](/commit/" + "a" * 40 + "). SQLite checks passed", False),
        ]:
            with self.subTest(old=old, new=new), self.assertRaises(ValueError):
                catalog.rows(self.modified("csv-04", old, new, ru=ru))
        result = self.records["RESULT-SD-CSV-04.ops-10-integration"]
        self.assertNotIn("## Original assessment", result["body"])
        self.assertNotIn("## Исходная оценка", catalog.translation_terms(result, self.docs[result["translation"]]))

    def test_pre_integration_evidence_is_scoped_and_preserves_a_working_tree_baseline(self):
        trial = self.records["RESULT-SD-CSV-04.ops-10-verification"]
        integrated = self.records["RESULT-SD-CSV-04.ops-10-integration"]
        self.assertIn("218 observations", trial["body"])
        self.assertIn("14 failures", trial["body"])
        self.assertEqual("d8f5b29e", trial["baseline"])
        self.assertNotIn("evidenceAt", trial)
        self.assertEqual("PASS", trial["outcome"])
        self.assertEqual("SD-CSV-04.3", trial["checkedRequirement"])
        self.assertEqual("SD-CSV-04.B-03", trial["checkedCase"])
        self.assertEqual(trial["date"], integrated["date"])
        self.assertIn(dict(kind="integrates", target=trial["id"]), integrated["links"])
        for old, new, ru in [
                ("PASS within the tested scope", "FAIL within the tested scope", False),
                ("PASS в проверенной области", "PASS с исключениями", True),
                ("В рабочем дереве на `d8f5b29e`", "В рабочем дереве на `00000000`", True),
                ("#ops-10-verification)", "#ops-10-design)", False)]:
            with self.subTest(old=old), self.assertRaises(ValueError):
                catalog.rows(self.modified("csv-04", old, new, ru=ru))

    def test_a_case_number_without_execution_cannot_count_as_an_observation(self):
        for file, text, ru in [
                ("state-06", "With two workers", False),
                ("state-03", "18, столбцы попыток", True),
                ("lib-01", "Held A, admitted", False),
                ("out-01", "Новая JVM до сверки", True)]:
            with self.subTest(case=file), self.assertRaises(ValueError):
                catalog.rows(self.modified(file, text, "TODO", ru=ru))

    def test_group_heading_alone_cannot_substitute_for_observation_or_scope(self):
        verdict = "**FIND-OPS-54 · Medium · RISK-OPS-51 · SD-OPS-05.1 · FAIL**"
        for old, new, ru in [
            ("Only enabled + TRACE", "Not assessed", False),
            ("CR/LF produced", "Unverified", False),
            ("CR/LF дали", "Нет данных", True),
            (verdict, verdict + "\n\n" + verdict, False),
            (verdict, verdict.replace(".1 ·", ".2 ·"), True),
            (verdict, verdict.replace("FAIL", "PASS"), False),
        ]:
            with self.subTest(old=old, new=new), self.assertRaises(ValueError):
                catalog.rows(self.modified("ops-05", old, new, ru=ru))
        docs = self.docs.copy()
        for folder in ("", "ru/"):
            path = catalog.SEC + folder + "verification/ops-02-review.md"
            docs[path] = docs[path].replace("SD-OPS-02.1 · FAIL", "SD-OPS-02.2 · FAIL")
        with self.assertRaises(ValueError):
            catalog.rows(docs)
