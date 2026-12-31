"""Exposure, scenario and forecast have different subjects in the primary register."""

from collections import Counter
import unittest

import assurance
import catalog
import portal


class RiskRegister(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        sha = portal.git(portal.PROJECT, "rev-parse", "HEAD").decode().strip()
        cls.docs = portal.snapshot(portal.PROJECT, sha, portal.public_sources())
        cls.risks = {r["id"]: r for r in catalog.rows(cls.docs) if r["kind"] == "Risk"}

    def subset(self, field, value=None):
        return {key.removeprefix("RISK-") for key, row in self.risks.items()
                if (row.get(field) == value if value else row.get(field))}

    def test_one_first_estimate_per_current_risk_and_two_future_scenarios(self):
        self.assertEqual(106, len(self.risks))
        self.assertEqual(Counter(Critical=3, High=77, Medium=23, Low=1),
                         Counter(r["rating"] for r in self.risks.values() if "rating" in r))
        self.assertEqual({"SMB-10", "SMB-20"}, self.subset("scenario", "High"))
        self.assertEqual({"SMB-03", "SMB-07"}, self.subset("alternative", "High"))
        self.assertFalse(self.subset("scenario") & self.subset("rating"))
        for key in ("SMB-03", "SMB-07"):
            self.assertEqual("Medium", self.risks["RISK-" + key]["rating"])

    def test_preliminary_scope_ends_at_the_next_section_and_never_approves_treatment(self):
        proposed = {"DOC-01", "DOC-02", "DOC-03", "DOC-04"}
        smb = {f"SMB-{i:02}" for i in range(1, 20) if i != 10}
        self.assertEqual(proposed, self.subset("ratingBasis", "proposed-rating"))
        self.assertEqual(smb | proposed | {"STATE-21"}, self.subset("provisional"))
        self.assertEqual({"DOC-04", "OUT-41", "STATE-21"}, self.subset("rating", "Critical"))
        self.assertFalse(self.subset("accepted"))
        self.assertIn("Conditional on single-source blocking", self.risks["RISK-OUT-41"]["body"])

    def test_conditional_and_retained_levels_are_independent(self):
        self.assertEqual({"SMB-09", "SMB-11"}, self.subset("projectionBasis", "unaccepted"))
        self.assertEqual({"SMB-07", "SMB-09", "SMB-11", "SMB-19", "LIB-41", "BUILD-11",
                          "BUILD-21", "BUILD-41", "BUILD-51"}, self.subset("retained", "High"))
        for key in ("LIB-41", "BUILD-11", "BUILD-21", "BUILD-41", "BUILD-51"):
            risk = self.risks["RISK-" + key]
            self.assertEqual(("High", "forecast", "High"), (risk["projection"], risk["projectionBasis"],
                                                             risk["retained"]))
        for key in ("STATE-21", "OPS-72", "CSV-43", "DOC-03"):
            self.assertNotIn("retained", self.risks["RISK-" + key])
        self.assertEqual({"SMB-04", "SMB-05", "SMB-16"}, self.subset("retained", "Medium"))
        for key in ("SMB-02", "SMB-09", "SMB-11"):
            self.assertIn(key, self.subset("projection", "High"))
        for key in ("DOC-03", "SMB-06"):
            self.assertIn(key, self.subset("projection", "Medium"))
        self.assertEqual({"SMB-03", "SMB-04", "SMB-05", "SMB-07", "SMB-13", "SMB-16", "SMB-19"},
                         {key.removeprefix("RISK-") for key in self.risks} - self.subset("projection"))

    def test_ambiguous_axes_section_scope_or_forecast_stop_the_build(self):
        for ru, old, new in [
                (False, "Low × High = Medium only after", "Low × High = High only after"),
                (True, "Medium × High = High на общем томе", "Low × High = Medium на общем томе"),
                (True, "Предварительные оценки для двух", "Утверждённые оценки для двух"),
                (False, "Document intake · proposed ratings", "Document intake · ratings"),
                (False, "Residual High is unaccepted.", "Residual High is accepted."),
                (True, "Сохранить High.", "Сохранить Medium."),
                (False, "retain High for provider trust", "retain Medium for provider trust"),
                (False, "High remains for administrator", "Low remains for administrator"),
                (True, "High сохраняется для полномочия", "High изменён для полномочия"),
                (True, "Для корней доверия остаётся High", "Для корней доверия остаётся Medium"),
                (False, "Retain High for signing authority", "Keep Medium. Retain High for signing authority"),
                (False, "Medium conditional on rights", "Projected residual High. Medium conditional on rights")]:
            path = catalog.SEC + ("ru/" if ru else "") + "RISK-REGISTER.md"
            with self.subTest(change=new):
                self.assertIn(old, self.docs[path])
                changed = self.docs[path].replace(old, new, 1)
                with self.assertRaises(ValueError):
                    catalog.rows({**self.docs, path: changed})

    def test_context_change_alone_is_visible_in_comparison(self):
        path = catalog.RISKS
        old = "two enabled sources"
        self.assertIn(old, self.docs[path])
        revised = catalog.rows({**self.docs, path: self.docs[path].replace(old, "three enabled sources", 1)})
        for key, same in [("RISK-SMB-09", False), ("RISK-SMB-19", True)]:
            row = self.risks[key]
            other = next(r for r in revised if r["id"] == key)
            self.assertEqual(row["body"], other["body"])
            data = dict(count=1, audience="public", date="2026-03-01", project="1" * 40, revision="1" * 40)

            def definition(item):
                return assurance.comparison(dict(data, rows=[{**item, "links": [], "confirmation": "unknown"}]))[7][0][18]

            self.assertEqual(same, definition(row) == definition(other))
