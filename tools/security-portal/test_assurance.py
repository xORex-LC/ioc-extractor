"""Exercise verdicts, origin, granularity and freshness independently of the UI."""
from copy import deepcopy
from datetime import date
import json
import re
import unittest

import assurance
import catalog
import identifiers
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

    def test_comparison_does_not_invent_a_record_date_from_project_or_owner_history(self):
        project = [dict(date="2026-12-19", event="observe", actor="Author", reason="Follow-up")]
        owner = [dict(date=DAY, event="observe", actor="Owner", reason="Scope")]
        for added in (True, False):
            with self.subTest(added=added):
                projected, = owner_comparison(added, project_history=project, history=owner)[7]
                self.assertEqual((projected[20], projected[35], projected[36]),
                                 ("", "2026-12-19", DAY if added else ""))
                explicit, = owner_comparison(added, project_history=project, history=owner, record_date="2026-12-19")[7]
                self.assertEqual([i for i, pair in enumerate(zip(projected, explicit)) if pair[0] != pair[1]], [20])

    def test_comparison_rejects_an_invalid_explicit_date_even_with_valid_history(self):
        project = [dict(date=DAY, event="observe", actor="Author", reason="Follow-up")]
        for value in ("2026-02-29", "0000-02-01", "20261229"):
            with self.subTest(value=value), self.assertRaises(ValueError):
                owner_comparison(True, project_history=project, record_date=value)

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

    def test_implementation_notes_are_reported_separately_from_test_conditions(self):
        packet = {entry[0]: entry for entry in assurance.comparison(self.data)[7]}
        for key, row in self.by_id.items():
            if row["kind"] == "Requirement":
                self.assertRegex(packet[key][49], r"^[a-f0-9]{64}$")
                self.assertIn(row["conditionText"], row["body"])
            else:
                self.assertEqual("", packet[key][49])
        item = self.by_id["SD-SMB-01.8"]
        edited = dict(item, implementationNote="Same interface, newer test report")
        rows = [edited if row is item else row for row in self.data["rows"]]
        changed = next(e for e in assurance.comparison({**self.data, "rows": rows})[7] if e[0] == item["id"])
        self.assertEqual([49], [p for p, pair in enumerate(zip(packet[item["id"]], changed, strict=True))
                                if pair[0] != pair[1]])

    def test_partial_pairs_survive_overlapping_case_plans(self):
        key = "RESULT-SD-SMB-02.residual"
        packet = {entry[0]: entry for entry in assurance.comparison(self.data)[7]}
        # Ownership, order and receipt recovery concern different pairs.
        # The retelling of the replay experiment points to the C4 original.
        expected = [["SD-CSV-01.B-01", "SD-CSV-01.1"], ["SD-CSV-03.B-02", "SD-CSV-03.2"],
                    ["SD-SMB-02.B-03", "SD-SMB-02.1"], ["SD-SMB-02.B-03", "SD-SMB-02.2"],
                    ["SD-SMB-02.B-04", "SD-SMB-02.5"], ["SD-STATE-01.B-02", "SD-STATE-01.2"],
                    ["SD-STATE-02.B-01", "SD-STATE-02.1"]]
        self.assertEqual(expected, packet[key][48])
        self.assertIn(["SD-SMB-02.B-07", "SD-SMB-02.8"], packet["RESULT-SD-CSV-04.replay"][48])
        self.assertEqual([["SD-CSV-04.B-01", "SD-CSV-04.1"], ["SD-CSV-04.B-03", "SD-CSV-04.3"],
                          ["SD-OPS-04.B-02", "SD-OPS-04.2"]],
                         packet["RESULT-SD-CSV-04.ops-10-verification"][48])
        self.assertEqual([["SD-CSV-04.B-03", "SD-CSV-04.3"]],
                         packet["RESULT-SD-CSV-04.ops-10-integration"][48])
        self.assertIn(["SD-CSV-02.C-01", ""], packet["RESULT-SD-CSV-02.g03"][48])
        for invalid in (["SD-SMB-02.8"], ["SD-SMB-02.5", "SD-SMB-02.5"], ["SD-SMB-02.1"]):
            bad = deepcopy(self.by_id[key])
            bad["caseNotes"]["SD-SMB-02.B-04"]["clauses"] = invalid
            with self.subTest(invalid=invalid), self.assertRaises(ValueError):
                assurance.comparison({**self.data, "rows": [bad if r["id"] == key else r for r in self.data["rows"]]})

    def test_one_replay_has_two_deviations_but_no_case_verdict(self):
        replay = self.by_id["RESULT-SD-CSV-04.replay"]
        subjects = {"FIND-SMB-04": "SD-SMB-02.7", "FIND-CSV-42": "SD-SMB-02.8"}
        self.assertEqual(list(subjects), replay["caseNotes"]["SD-CSV-04.B-02"]["deviations"])
        for finding, subject in subjects.items():
            links = self.by_id[finding]["links"]
            self.assertIn({"kind": "review observation", "target": replay["id"]}, links)
            self.assertEqual({"SD-CSV-04.2", subject},
                             {edge["target"] for edge in links if edge["kind"] == "review clause"})
        for item in (replay, self.by_id["SD-CSV-04.B-02"], self.by_id["SD-CSV-04.2"]):
            self.assertNotIn("outcome", item)
        # A summary used in an adjacent plan must not inherit the original finding.
        self.assertNotIn({"kind": "review clause", "target": "SD-DOC-01.4"},
                         self.by_id["FIND-DOC-53"]["links"])

    def test_scoped_finding_integration_and_review_keep_distinct_verdicts(self):
        observation = self.by_id["RESULT-SD-DOC-04.scope-check"]
        self.assertEqual(observation["status"], "Case analysis")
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

    def test_two_same_day_results_require_documented_order(self):
        local = self.by_id["RESULT-SD-CSV-04.ops-10-verification"]
        after = self.by_id["RESULT-SD-CSV-04.ops-10-integration"]
        observed = self.by_id["SD-CSV-04.B-03"]
        self.assertEqual([after["id"]], observed["latest"])
        for edit in ({}, {"unlinked": True}, {"scope": "different"}, {"evidenceAt": ""}, {"outcome": "FAIL"}):
            for reverse in (True, False):
                req, check, proof = manual_check()
                proof.update(source="docs/run.md")
                before = dict(deepcopy(proof), id="EV-0", status="Local verification", confirmation="recorded",
                              baseline="12345678")
                before.pop("evidenceAt")
                proof.update(status="Integration verification")
                if "unlinked" not in edit:
                    proof.update(edit)
                    proof["links"].append(dict(kind="integrates", target="EV-0"))
                check["links"].append(dict(kind="observation", target="EV-0"))
                rows = [req, check, *([before, proof] if reverse else [proof, before])]
                assurance.annotate(rows, PROJECT, DAY)
                self.assertEqual(["EV-0", "EV-1"] if edit else ["EV-1"], check["latest"])
                self.assertEqual(not edit, req["confirmed"])
        self.assertNotIn("evidenceAt", local)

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

    def test_published_closure_marker_contributes_an_event_but_not_a_verification_date(self):
        card = self.by_id["TOOL-8"]
        event = "2026-12-02"
        self.assertEqual((card["status"], card.get("eventDate"), card.get("dateFromHistory")),
                         ("closed", event, True))
        self.assertNotIn("resultDate", card)
        self.assertNotIn("evidenceAt", card)
        self.assertNotIn("eventDate", self.by_id["OPS-10"])
        projected = next(item for item in assurance.comparison(self.data)[7] if item[0] == card["id"])
        self.assertEqual((projected[20], projected[35], projected[36], projected[37]), ("", event, "", ""))

    def closure_card(self, left, right, status="closed", header="", translated=""):
        card = self.by_id["TOOL-8"]
        item = {key: card[key] for key in ("id", "source", "translation")}
        item["status"] = status
        docs = {item["source"]: "---\narea: tools\n---\n## Verification evidence\n" + header +
                "\n## History\n" + left,
                item["translation"]: "# Перевод\n## Результат и подтверждения\n" + translated +
                "\n## История\n" + right}
        portal.issue_details(item, docs, [])
        return item

    def test_history_marker_requires_agreement_and_a_valid_calendar_date(self):
        read = self.closure_card
        marker = "`closed` 2026-12-02"

        for other in ("", "Unstructured text", "`closed` 2026-12-03", marker + "\n" + marker):
            for left, right in ((marker, other), (other, marker)):
                with self.subTest(left=left, right=right), self.assertRaises(ValueError):
                    read(left, right)
        for invalid in ("`closed` 2026-02-29", "`closed` 20261202", "`closed` 02.12.2026", marker + "\n" + marker):
            with self.subTest(invalid=invalid), self.assertRaises(ValueError):
                read(invalid, invalid)
        with self.assertRaises(ValueError):
            read(marker, marker, "open")
        with self.assertRaises(ValueError):
            read(marker, marker, header="**Closed on 2026-12-03**")
        free = "Some text mentions " + marker
        self.assertNotIn("eventDate", read(free, free))
        self.assertNotIn("eventDate", read("`closed` for 0.3.0", "`closed` для 0.3.0"))
        self.assertNotIn("eventDate", read("`closed` 2026 release", "`closed` 2026 года"))
        self.assertNotIn("eventDate", read(marker + " after review", marker + " после проверки"))
        self.assertEqual(read(marker, marker, header="**Closed on 2026-12-02**")["date"], "2026-12-02")

    def test_explicit_closure_dates_in_both_languages_must_agree_with_history(self):
        marker = "`closed` 2026-12-02"
        en = "**Closed on 2026-12-02**"
        ru = "**Закрыто 02.12.2026**"
        other = "**Закрыто 03.12.2026**"
        for header, translated in (("", ru), (en, ru), (en, ""), ("", "")):
            card = self.closure_card(marker, marker, header=header, translated=translated)
            self.assertEqual(card["eventDate"], "2026-12-02")
            self.assertEqual(card.get("date"), "2026-12-02" if header else None)
        translated_only = self.closure_card("Notes", "Записи", translated=ru)
        self.assertNotIn("date", translated_only)
        self.assertNotIn("eventDate", translated_only)
        for header, translated in (
                ("", other), (en, other), (en, "**Закрыто 29.02.2026**"), (en, "**Закрыто 20261202**"),
                (en, ru + "\n" + other), (en + "\n" + en, ru), (en, ru + "\n  " + ru),
                (en + "\n## Verification evidence\n" + en, ru),
                (en, ru + "\n## Результат и подтверждения\n" + ru)):
            with self.subTest(header=header, translated=translated), self.assertRaises(ValueError):
                self.closure_card(marker, marker, header=header, translated=translated)
        with self.assertRaises(ValueError):
            self.closure_card("Notes", "Записи", header=en, translated=other)

    def test_examples_and_prose_do_not_supply_closure_dates(self):
        day = "2026-12-02"
        marker = "`closed` " + day
        en = "**Closed on " + day + "**"
        ru = "**Закрыто 02.12.2026**"
        for example in ("~~~markdown\n{}\n~~~", "```\n{}\n```", "    {}", "> {}", "Text\n\n{}"):
            with self.subTest(example=example):
                note = example.format(marker)
                row = self.closure_card(note, note, header=example.format(en), translated=example.format(ru))
                self.assertNotIn("date", row)
                self.assertNotIn("eventDate", row)
                self.assertIn(marker, row["publishedHistory"])
        year = self.closure_card("Notes", "Записи", header="**Closed on 2026**", translated="**Закрыто 2026**")
        self.assertNotIn("date", year)
        self.assertNotIn("eventDate", year)

    def test_repeated_headers_with_padding_are_rejected_in_either_language(self):
        marker = "`closed` 2026-12-02"
        for en, ru in (("Header\n## Verification evidence \nText", "Записи"),
                       ("Header", "Записи\n## Результат и подтверждения \nТекст")):
            with self.subTest(header=en, translation=ru), self.assertRaises(ValueError):
                self.closure_card(marker, marker, header=en, translated=ru)

    def test_owner_history_preserves_the_published_closure_event_separately(self):
        source = self.by_id["TOOL-8"]
        row = {k: deepcopy(source[k]) for k in ("id", "kind", "status", "source", "translation", "title", "body",
                                               "operations", "modules", "libraries", "triggers", "aliases", "links")}
        docs = dict(self.data["documents"])
        portal.issue_details(row, docs, [])
        extra, = supplement([private("TOOL-8", publicId="TOOL-8", status="closed", history=[
            dict(date=DAY, event="checked", actor="Owner", reason="New scope")])], [row])
        docs[extra["source"]] = "Owner"
        portal.merge_findings([row], [extra])
        portal.connect([row], docs, PROJECT)
        self.assertEqual(row["publicBasis"]["eventDate"], "2026-12-02")
        self.assertEqual(row["dossier"]["eventDate"], DAY)
        projected, = assurance.comparison(dict(rows=[row], count=1, audience="private", date=DAY,
                                                project=PROJECT, revision="a" * 40))[7]
        self.assertEqual((projected[20], projected[35], projected[36]), ("", "2026-12-02", DAY))

    def test_document_baseline_never_becomes_a_subject_result_revision(self):
        entries = {item[0]: item for item in assurance.comparison(self.data)[7]}
        draft = entries["SD-SMB-01.1"]
        self.assertEqual(draft[19], "")
        self.assertEqual(draft[38], self.by_id[draft[0]]["baseline"])
        checked = entries["SD-CSV-04.3"]
        self.assertEqual(checked[38], "440b1d51")
        self.assertEqual(checked[19], entries["RESULT-SD-CSV-04.ops-10-integration"][13])
        self.assertEqual(entries["SD-OUT-03.2"][19], "")
        self.assertEqual(entries["RESULT-SD-OUT-03.binding"][38], "440b1d51")
        for identifier, change in (
                ("SD-SMB-01.1", {"resultVersion": PROJECT}), ("SD-SMB-01.1", {"baseline": "xyz"}),
                ("SD-CSV-04.3", {"resultVersion": "440b1d51"}), ("SD-CSV-04.3", {"resultVersion": PROJECT}),
                ("SD-CSV-04.3", {"evidenceAt": PROJECT}), ("SD-CSV-04.B-03", {"baseline": PROJECT}),
                ("RESULT-SD-CSV-04.ops-10-integration", {"resultVersion": PROJECT})):
            with self.subTest(identifier=identifier, change=change), self.assertRaises(ValueError):
                changed = deepcopy(self.data)
                next(row for row in changed["rows"] if row["id"] == identifier).update(change)
                assurance.comparison(changed)

    def test_comparison_preserves_clause_date_and_separate_dated_or_undated_result(self):
        entries = {item[0]: item for item in assurance.comparison(self.data)[7]}
        for key, observed in (("SD-CSV-04.3", "2026-12-20"), ("SD-STATE-05.1", "")):
            with self.subTest(key=key):
                self.assertEqual(entries[key][20], "2026-12-14")
                self.assertEqual(entries[key][37], observed)
                self.assertEqual(entries[entries[key][31][0]][20], observed)
        changed = deepcopy(self.data)
        clause = next(row for row in changed["rows"] if row["id"] == "SD-CSV-04.3")
        clause["date"] = "2026-12-15"
        revised = next(item for item in assurance.comparison(changed)[7] if item[0] == clause["id"])
        self.assertEqual([i for i, pair in enumerate(zip(entries[clause["id"]], revised)) if pair[0] != pair[1]], [20])

    def test_comparison_has_one_bounded_inert_projection_and_only_resolved_edges(self):
        page = portal.render(self.data)
        projection, = re.findall(rb'<script type="application/json" id="comparison">(.*?)</script>', page, re.S)
        self.assertNotIn(b"<", projection)
        family, version, audience, project, revision, day, count, entries, alphabet = json.loads(
            projection, object_pairs_hook=lambda _: self.fail("Objects in the comparison packet"))
        self.assertEqual((family, version, audience), ("ioc.portal.compare", 4, "public"))
        self.assertEqual(alphabet, identifiers.VERSION)
        self.assertEqual(project, revision)
        self.assertEqual(date.fromisoformat(day).isoformat(), self.data["date"])
        self.assertEqual(count, len(entries))
        self.assertEqual({row[0] for row in entries}, self.by_id.keys())
        for fields in entries:
            item = self.by_id[fields[0]]
            self.assertEqual(fields[1:5], [item["kind"], item.get("aliases", []), item["title"], item["status"]])
            self.assertEqual(fields[16], [[link["kind"], link["target"], "project"] for link in item["links"]])
            self.assertEqual(fields[37], item.get("resultDate", ""))
            self.assertEqual(fields[38], item.get("baseline", ""))
            self.assertEqual(fields[19], item.get("resultVersion", ""))
            if fields[19]:
                self.assertEqual(len(item["latest"]), 1)
                self.assertEqual(fields[19], self.by_id[item["latest"][0]]["evidenceAt"])
            self.assertEqual(fields[20], "" if item.get("dateFromHistory") else item.get("date", ""))

    def test_overlap_preserves_both_origins(self):
        row = dict(id="F", links=[dict(kind="operation", target="A")], source="docs/example",
                   aliases=[], operations=[], modules=[], libraries=[], triggers=[])
        other = deepcopy(row)
        other.update(source="registry/f", links=other["links"] + [dict(kind="operation", target="B")])
        portal.merge_findings([row], [other])
        self.assertEqual([assurance.source_label(row, edge) for edge in row["links"]],
                         ["project+registry", "registry"])
