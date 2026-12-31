"""Contract checks against the allowlisted public Git snapshot."""
import re
import unittest
from unittest.mock import patch

import assurance
import catalog
import portal


def basis_samples(documents):
    """Edit only the primary Markdown and project the same clause each time."""
    def from_text(op, path, text):
        rows = catalog.rows({**documents, path: text})
        return next(row for row in rows if row["id"] == op + ".1")

    for op in ("SD-SMB-01", "SD-SMB-02", "SD-SMB-03", "SD-DOC-01"):
        path = catalog.DESIGN + op + ".md"
        text = documents[path]
        basis, = [line for line in text.splitlines() if line.startswith("| Basis | ")]
        old, = re.findall(r"`([a-f0-9]{8,40})`", basis)
        revised = basis.replace(old, "a" * (40 if len(old) == 8 else 8))
        profile = revised.replace("application.yml", "other.yml")
        policies = [revised.removesuffix(" |") + f", policy `{value}` |"
                    for value in ("b" * 40, "c" * 40)]
        yield op, [from_text(op, path, text.replace(basis, value)) for value in (basis, revised, profile, *policies)]


def scope_samples(documents):
    """Keep the plan, clause, metadata and evidence identical except for the access boundary."""
    path = catalog.DESIGN + "SD-CSV-04.md"
    text = documents[path]
    changed = text.replace("host-controlled CLI access", "shared CLI access")
    if changed == text:
        raise ValueError("Review the scope fixture")
    for raw in (text, changed):
        rows = catalog.rows({**documents, path: raw})
        yield {r["id"]: r for r in rows if r["id"] in {"SD-CSV-04.1", "SD-CSV-04.B-01"}}


def plan_samples(documents):
    """Change real test conditions without changing a single table row."""
    for op, clause, case, en, ru in (
            ("SD-SMB-01", ".1", "A-02", ("one quarter of `workspace-bytes`", "one half of `workspace-bytes`"),
             ("четверти `workspace-bytes`", "половине `workspace-bytes`")),
            ("SD-SMB-02", ".2", "B-02", ("Reverse transports and repeat", "Repeat without reversing transports"),
             ("Поменять транспорты местами и повторить", "Не менять транспорты и повторить")),
            ("SD-STATE-02", ".1", "B-01", ("Never reapply a confirmed business change", "Recheck the applied change"),
             ("исключить повторное применение подтверждённого бизнес-изменения", "проверить применённое изменение"))):
        edited = documents.copy()
        for folder, (old, new) in ((catalog.DESIGN, en), (catalog.SEC + "ru/requirements/", ru)):
            path = folder + op + ".md"
            if edited[path].count(old) != 1:
                raise ValueError(f"Review the shared condition fixture in {op}")
            edited[path] = edited[path].replace(old, new)
        keys = (op + clause, op + "." + case)
        yield tuple(tuple(next(r for r in rows if r["id"] == key) for key in keys)
                    for rows in (catalog.rows(documents), catalog.rows(edited)))


class CatalogTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        revision = portal.git(portal.PROJECT, "rev-parse", "HEAD").decode().strip()
        cls.docs = portal.snapshot(portal.PROJECT, revision, portal.public_sources())
        cls.records = {row["id"]: row for row in catalog.rows(cls.docs)}

    def assert_link(self, origin, relation, target):
        self.assertIn({"kind": relation, "target": target}, self.records[origin]["links"])

    def test_design_revision_is_not_a_condition_of_the_check(self):
        def definition(item):
            sample = dict(project="1" * 40, revision="1" * 40, audience="public", date="2026-04-02",
                          count=1, rows=[{**item, "links": [], "confirmation": "unknown"}])
            return assurance.comparison(sample)[7][0][18]

        for op, (original, revised, moved, first, second) in basis_samples(self.docs):
            with self.subTest(op=op):
                self.assertNotEqual(original["baseline"], revised["baseline"])
                self.assertEqual(original["profile"], revised["profile"])
                self.assertNotIn(original["baseline"], original["profile"])
                self.assertEqual(original["profile"], moved["profile"])
                self.assertIn("b" * 40, first["profile"])
                self.assertEqual(first["baseline"], revised["baseline"])
                self.assertEqual(definition(original), definition(revised))
                self.assertNotEqual(definition(original), definition(moved))
                self.assertNotEqual(definition(first), definition(second))
        for row in self.records.values():
            if row["kind"] in {"Requirement", "Operation"}:
                self.assertNotIn(row["baseline"], row.get("profile", ""))

    def test_missing_or_ambiguous_basis_is_not_recovered_from_other_text(self):
        path = catalog.DESIGN + "SD-DOC-01.md"
        text = self.docs[path]
        basis, = [line for line in text.splitlines() if line.startswith("| Basis | ")]
        for value in ("", basis + "\n" + basis, basis.replace("6899d35d", "unknown"),
                      basis.replace("6899d35d", "a" * 41), basis.replace("` · ", "` · `efab3467` · ")):
            with self.subTest(value=value), self.assertRaises(ValueError):
                catalog.rows({**self.docs, path: text.replace(basis, value)})

    def test_revision_slots_preserve_all_plan_and_clause_definitions(self):
        docs = self.docs.copy()
        operations = {key: item for key, item in self.records.items() if item["kind"] == "Operation"}
        for item in operations.values():
            path = item["source"]
            lines = docs[path].splitlines(keepends=True)
            version, = [line for line in lines if line.startswith(("| Design |", "| Basis |"))
                        and item["baseline"] in line]
            docs[path] = docs[path].replace(version, version.replace(item["baseline"], "a" * 40))
        revised = {row["id"]: row for row in catalog.rows(docs)}
        for row in operations.values():
            self.assertEqual("a" * 40, revised[row["id"]]["baseline"])

        def compare(records):
            selection = [dict(row, confirmation="unknown") for row in records.values()
                         if row["kind"] in {"Operation", "Requirement"} or row["status"] == "Planned check"]
            packet = assurance.comparison(dict(rows=selection, count=len(selection), date="2026-04-02",
                                               project="1" * 40, revision="1" * 40, audience="public"))
            return {entry[0]: (entry[18], entry[39]) for entry in packet[7]}

        self.assertEqual(compare(self.records), compare(revised))

    def test_change_in_operation_scope_reaches_clause_and_case(self):
        before, after = scope_samples(self.docs)
        self.assertEqual(set(before), {"SD-CSV-04.1", "SD-CSV-04.B-01"})
        for key in before:
            self.assertNotEqual(before[key], after[key])
            self.assertEqual(before[key]["body"], after[key]["body"])
            self.assertEqual(before[key].get("baseline"), after[key].get("baseline"))

    def test_limit_formula_and_shared_plan_matter_without_a_table_edit(self):
        for original, changed in plan_samples(self.docs):
            for first, last in zip(original, changed, strict=True):
                with self.subTest(subject=first["id"]):
                    for field in ("body", "baseline", "profileSource"):
                        self.assertEqual(first.get(field), last.get(field))
                    self.assertNotEqual(first["operationScope"], last["operationScope"])

    def test_qualifying_a_different_case_family_or_clause_does_not_change_this_case(self):
        for op, old, updated, changed, same in (
                ("SD-SMB-01", "For C record archive digest", "For C record two archive digests", ".C-02", ".A-02"),
                ("SD-STATE-02", "Never reapply a confirmed business change", "Recheck the applied change", ".1", ".2")):
            path = catalog.DESIGN + op + ".md"
            docs = {**self.docs, path: self.docs[path].replace(old, updated)}
            projected = {row["id"]: row for row in catalog.rows(docs)}
            self.assertNotEqual(self.records[op + changed]["operationScope"], projected[op + changed]["operationScope"])
            self.assertEqual(self.records[op + same]["operationScope"], projected[op + same]["operationScope"])

    def test_delivery_checks_revision_date_and_profile_targets_in_both_languages(self):
        project = portal.git(portal.PROJECT, "rev-parse", "HEAD").decode().strip()
        for name, old, new in (("SMB-02", "12.12.2026", "13.12.2026"),
                               ("SMB-01", "b98072e2", "deadbeef"),
                               ("SMB-03", "application.yml", "other.yml"),
                               ("CSV-04", "440b1d51", "badcab00"),
                               ("CSV-04", "440b1d51", "440b1d51 · 440b1d51")):
            path = catalog.SEC + "ru/requirements/SD-" + name + ".md"
            self.assertIn(old, self.docs[path])
            modified = {**self.docs, path: self.docs[path].replace(old, new, 1)}
            original = portal.snapshot

            def at_revision(root, revision, paths):
                if paths == portal.public_sources():
                    return modified
                return original(root, revision, paths)

            with self.subTest(name=name, old=old), patch.object(portal, "snapshot", at_revision):
                with self.assertRaisesRegex(ValueError, "design|revision|profile"):
                    portal.public_snapshot(project)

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
        self.assert_link("SD-DOC-04.B-03", "review context", key)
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
        self.assert_link("SD-OPS-07.B-01", "review context", "RESULT-SD-OPS-07.installer-recovery")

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
