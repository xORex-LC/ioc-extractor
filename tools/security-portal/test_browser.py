"""Two deliberately small teaching snapshots for offline browser acceptance.

The examples have no external dependencies and are never included in a real
build. Their identifiers, revisions, text and outcomes are synthetic.
"""

from copy import deepcopy
import json
from pathlib import Path
import re
import unittest

import assurance
import portal


def example(target, *, first_observation=True, shared_failure=False):
    project = ("2" if target else "1") * 40
    date = "2026-04-02" if target else "2026-04-01"
    source = "docs/example.md"
    rows = []
    docs = {source: "# Учебный пример. Все значения вымышлены.\n"}

    def add(key, kind, title, status, **fields):
        record = dict(id=key, kind=kind, source=source, status=status, title=title, body=title,
                      links=[], **fields)
        rows.append(record)
        docs[source] += "\n" + key + " · " + title + "\n"
        return record

    def link(row, relation, dest):
        row["links"].append(dict(kind=relation, target=dest["id"]))

    def requirement(key, label, implementation="implemented", **fields):
        return add(key, "Requirement", label, "Accepted", applicability="applicable",
                   implementation=implementation, scope="Учебный профиль", method="manual", **fields)

    def verify(clause, key, outcome, **fields):
        check = add("CASE-" + key, "Case", "Ручная проверка · " + key, "Planned check", method="manual")
        clause["requiredChecks"] = [check["id"]]
        link(clause, "planned case", check)
        if key == "READ" and not first_observation:
            return
        result = add("RESULT-" + key, "Evidence", "Протокол · " + key, "Case review",
                     outcome=outcome, scope=clause["scope"], checkedCase=check["id"],
                     checkedRequirement=clause["id"], date=date, evidenceAt=project,
                     evidence="Пример зафиксированного итога · " + outcome, **fields)
        link(check, "observation", result)
        link(result, "checked clause", clause)

    old, new = "REQ-OLD", "REQ-NEW"
    change = requirement(new if target else old, "Ручная проверка получения файла",
                         aliases=[old] if target else [])
    verify(change, "READ", "FAIL" if target else "PASS")
    idle = requirement("REQ-IDLE", "Ручная проверка ожидает запуска")
    verify(idle, "IDLE", "NOT_RUN")
    expired = requirement("REQ-OLD-PROOF", "Проверка с истёкшим сроком")
    verify(expired, "EXPIRY", "PASS", expires="2026-03-31")
    exception = requirement("REQ-EX", "Утверждённое исключение", "missing")
    exception["exception"] = dict(approved=True, subject=exception["id"], scope=exception["scope"],
                                  basis="Решение владельца для учебного профиля", gap="implementation",
                                  start="2026-04-01", until="2026-04-02")
    add("REQ-NA", "Requirement", "Проверка не применяется", "Accepted", applicability="excluded", aliases=["Е-42"])
    add("REQ-MISSING", "Requirement", "Способ проверки не выбран", "Draft")
    finding = add("FIND-DEMO", "Finding", "Демонстрационная находка", "closed" if target else "open",
                  priority="P2", unresolved=["REQ-GONE"], aliases=["Straße", "Σ", "ÉTAPE", "Ё-42", "Л-004"])
    if not target:
        finding["proposedPriority"] = "P1"
    add("RISK-ACCEPTED", "Risk", "Принятый риск", "Risk assessment", accepted=True, treatmentRequired=True)
    add("RISK-MISSING", "Risk", "Нужны меры", "Risk assessment", treatmentRequired=True)
    add("ASSET-EMPTY", "Asset", "Актив без связей", "Objective")
    first = add("ASSET-A", "Asset", "Первый актив", "Objective")
    second = add("ASSET-B", "Asset", "Второй актив", "Objective")
    one = add("THR-A", "Threat", "Общая угроза", "Scenario",
              riskAssets={"RISK-ACCEPTED": [first["id"]], "RISK-MISSING": [second["id"]]})
    two = add("THR-B", "Threat", "Дополнительная угроза", "Scenario",
              riskAssets={"RISK-ACCEPTED": [first["id"]]})
    for threat in (one, two):
        for risk, assets in threat["riskAssets"].items():
            link(threat, "matrix", next(row for row in rows if row["id"] == risk))
            for key in assets:
                link(first if first["id"] == key else second, "matrix", threat)
    if target:
        add("THR-NEW", "Threat", "Новая угроза", "Scenario")
        added = requirement("REQ-EXTRA", "Новая применимость")
        verify(added, "NEW", "ERROR")
    shared = add("CASE-SHARED", "Case", "Общая ручная проверка", "Planned check",
                 method="manual", scope="Учебный профиль")
    for label, stamp in (("A", "2026-03-30"), ("B", "2026-03-31")):
        clause = requirement("REQ-SHARED-" + label, "Пункт общей проверки · " + label,
                             requiredChecks=[shared["id"]])
        passed = not (shared_failure and label == "A")
        proof = add("RESULT-SHARED-" + label, "Evidence", "Протокол · " + label, "Case review",
                    outcome="PASS" if passed else "FAIL", scope=shared["scope"], checkedCase=shared["id"],
                    checkedRequirement=clause["id"], date=stamp, evidenceAt=project,
                    evidence="Пройдено" if passed else "Отказ")
        link(clause, "planned case", shared)
        link(shared, "observation", proof)
        link(proof, "checked clause", clause)
    portal.connect(rows, docs, project)
    assurance.annotate(rows, project, date)
    return dict(project=project, revision=project, audience="public", date=date, example=True,
                documents=docs, rows=rows, count=len(rows))


def examples(folder: Path):
    """Write two separate test pages only when explicitly requested."""
    folder.mkdir(mode=0o700)
    for name in ("base", "target"):
        portal.deliver(folder / name, portal.render(example(name == "target")))


class BrowserFixtures(unittest.TestCase):
    def test_examples_are_distinct_and_machine_readable(self):
        for target in (False, True):
            sample = example(target)
            page = portal.render(sample)
            metadata, = re.findall(rb'<script type="application/json" id="data">(.*?)</script>', page, re.S)
            payload = json.loads(metadata)
            self.assertTrue(payload["example"])
            self.assertEqual(payload["rows"], sample["rows"])
            self.assertEqual({r["id"] for r in payload["rows"] if r.get("confirmed")},
                             {"REQ-SHARED-A", "REQ-SHARED-B"} | (set() if target else {"REQ-OLD"}))

    def test_first_execution_does_not_change_the_definition_of_a_plan(self):
        complete = example(False)
        plan = example(False, first_observation=False)
        before, after = [assurance.comparison(data)[7] for data in (plan, complete)]
        self.assertFalse(before[0][17])
        self.assertTrue(after[0][17])
        for i in (0, 1):
            self.assertEqual((before[i][14], before[i][18]), (after[i][14], after[i][18]))
            self.assertNotEqual(before[i][32], after[i][32])

    def test_local_addresses_depend_on_membership_order_and_both_revisions(self):
        sample = example(True)

        def edition(data):
            body, = re.findall(rb'<script type="application/json" id="data">(.*?)</script>', portal.render(data), re.S)
            return json.loads(body)["edition"]

        reordered = deepcopy(sample)
        reordered["rows"].reverse()
        self.assertNotEqual(edition(sample), edition(reordered))
        self.assertNotEqual(edition(sample), edition(sample | dict(revision="3" * 40)))
        self.assertNotEqual(edition(sample), edition(sample | dict(project="4" * 40)))
        self.assertNotEqual(edition(sample), edition(sample | dict(audience="private")))
        self.assertEqual(edition(sample), edition(deepcopy(sample)))
