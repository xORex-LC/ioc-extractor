"""Offline behavior checks for GitHub intake, rendering, authorization and recovery."""
from contextlib import redirect_stdout
import copy
from dataclasses import replace
import io
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
from types import SimpleNamespace
import unittest
from unittest.mock import Mock, patch

import yaml

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/ci/github"))
import controls
import intake
import main
import publication as pub
import publisher
import registry
from remote import Reader, RemoteError, REPO, repository


def example(key="OPS-41", number=None, state="open", kind="bug", policy="auto", mode="managed"):
    github = {"publication": policy, "management": mode}
    if number is not None:
        github["number"] = number
    return registry.Card(
        {"id": key, "status": state, "type": kind, "github": github, "owner": "Test", "area": "ci"},
        "Missing report", {"Problem": "No output.", "Impact": "No status.",
                           "Completion criteria": "Read status.", "History": "Engineering only."},
        "Нет отчёта")


class Inventory:
    """A synthetic server preserving fields the client did not send."""

    def __init__(self):
        self.items = {}
        self.writes = []
        self.timeout = False
        self.stale = False

    def issues(self):
        return copy.deepcopy(self.items)

    def verify_head(self):
        if self.stale:
            raise RemoteError("revision changed")

    def create(self, data):
        number = len(self.items) + 1
        self.items[number] = dict(data, id=number + 100, number=number, state="open", labels=["manual"],
                                  assignees=[9], comments=4, user={"login": "github-actions[bot]",
                                  "type": "Bot", "id": 41898282})
        self.writes.append(("POST", number))
        if self.timeout:
            raise RemoteError("response lost")
        return copy.deepcopy(self.items[number])


class Registry(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = Path(folder.name)
        # These tests must keep working when a real registry entry is renamed or closed.
        self.en = self.root / "docs/known-issues/TEST-1.md"
        self.ru = self.en.parent / "ru/TEST-1.md"
        self.ru.parent.mkdir(parents=True)
        self.en.write_text("""---
id: TEST-1
status: open
type: bug
area: ci
owner: Test maintainer
github:
  publication: exclude
  management: managed
---
# Missing report

## Problem

No report generated.

## Impact

Reviewers cannot see the result.

## Completion criteria

Reviewers can read the report.
""")
        self.ru.write_text("""---
id: TEST-1
---
# Нет отчёта

## Проблема

Отчёт не сформирован.

## Последствия

Результат недоступен для проверки.

## Условия завершения

Проверяющий может прочитать отчёт.
""")
        (self.root / ".github").mkdir()
        shutil.copytree(ROOT / ".github/repository-controls", self.root / ".github/repository-controls")
        (self.root / "docs/ru").mkdir()

    def test_roundtrip_and_stale_catalog(self):
        registry.catalogs(self.root, write=True)
        registry.catalogs(self.root)
        self.en.write_text(self.en.read_text().replace("Missing report", "New heading"))
        with self.assertRaisesRegex(ValueError, "Stale"):
            registry.catalogs(self.root)
        self.ru.unlink()
        with self.assertRaisesRegex(ValueError, "translation"):
            registry.cards(self.root)

    def test_unsafe_ambiguous_and_unknown_metadata(self):
        raw = self.en.read_text()
        for bad in ["status: partial\nstatus: open", "status: pending", "status: !!python/object:os.system {}",
                    "status: &value open", "status: open\nextra: x", "status: closed",
                    "status: open\nother: *x", "status: open\nID: TEST-1"]:
            with self.subTest(bad=bad), self.assertRaises(ValueError):
                self.en.write_text(raw.replace("status: open", bad))
                registry.cards(self.root)
        self.en.write_text(raw.replace("## Problem", "## Impact"))
        with self.assertRaises(ValueError):
            registry.cards(self.root)

    def test_inventory_contains_historical_ids_and_anchors(self):
        entries = registry.catalogs(ROOT)
        keys = {c.key for c in entries}
        # Compatibility surface before migration. New identifiers are additive.
        legacy = set("""
            7-экспорт--упаковка--ops-exp--ops ops-10 ops-12 8-source-parsing--dependency-surface-src src-3
            ing-15 ing-16 ops-8 9-developer-tooling--build-tool tool-7 tool-9 3-экстракция--корпус-ext
            4-наблюдаемость-obs 5-код-смелл-code 6-архитектура--модульность-arch ing-7 ing-8 out-1 out-2 ext-1
            ext-2 ext-3 obs-4 obs-5 obs-6 code-1 code-5 arch-1 arch-2 arch-3 exp-1 exp-2 ops-2 exp-3 exp-4
            exp-5 ops-3 ops-4 ops-5 ops-6 src-1 tool-1 tool-2 tool-3 tool-4 tool-5 qual-review-1 arch-5 arch-6
            code-6 performance-ci-backlog архив-закрытых-долгов tool-6 tool-8 tool-10 tool-11 out-4 src-2
            exp-7 ing-1 ing-2 ing-3 ing-4 ing-4a ing-5 ing-6 ing-9 ing-10 1-демон--ингест-ing ing-11 ing-12
            ing-13 ing-18 ing-14 ing-17 2-обогащение-вывода-out out-3 ops-1 ops-11 ops-13 ops-14 ops-15 obs-d1
            obs-d3 obs-1 obs-2 obs-3 obs-7 obs-8 obs-9 obs-10 cfg-1 cfg-2 cfg-3 cfg-4 cfg-5 code-2 code-3
            code-4 arch-4 exp-6 ops-7 ops-9
        """.split())
        for ru in (False, True):
            document = registry.catalog(entries, ru)
            ids = re.findall(r'<a id="([^"]+)"></a>', document)
            self.assertEqual(len(ids), len(set(ids)))
            self.assertTrue({key.lower() for key in keys} <= set(ids))
            self.assertFalse(legacy - set(ids))
            self.assertIn("закрытые-и-исключённые-пункты" if ru else "closed-and-excluded-items", ids)
            self.assertIn("tool-9--активация-независимых-версий-в-maven-и-ci" if ru
                          else "tool-9--activate-independent-library-versions-in-maven-and-ci", ids)

    def test_pilot_catalog_uses_the_same_repository_as_the_issue_inventory(self):
        card = example(number=19, mode="linked")
        with patch.object(registry, "REPO", "owner/pilot"):
            for ru in (False, True):
                document = registry.catalog([card], ru)
                self.assertIn("[#19](https://github.com/owner/pilot/issues/19)", document)
                self.assertNotIn("xORex-LC/ioc-extractor/issues/", document)
            self.assertIn("https://github.com/owner/pilot/blob/main/", card.public_text()[1])
            self.assertEqual(controls.PRIVATE,
                             "https://github.com/xORex-LC/ioc-extractor/security/advisories/new")

    def test_binding_and_translation(self):
        raw = self.en.read_text().replace("management: managed", "management: linked")
        for value in ("", "  number: true", "  number: -4", "  number: 0"):
            self.en.write_text(raw.replace("management: linked", "management: linked\n" + value))
            with self.assertRaisesRegex(ValueError, "number"):
                registry.cards(self.root)
        self.en.write_text(raw.replace("management: linked", "management: linked\n  number: 65"))
        self.assertEqual(registry.cards(self.root)[0].github["number"], 65)
        self.ru.write_text(self.ru.read_text().replace("## Последствия", "## Дополнение"))
        with self.assertRaisesRegex(ValueError, "Translation"):
            registry.cards(self.root)

    def test_templates_and_missing_private_route(self):
        controls.templates(ROOT)
        for name in ("SECURITY.md", "pull_request_template.md"):
            shutil.copy(ROOT / ".github" / name, self.root / ".github")
        shutil.copytree(ROOT / ".github/ISSUE_TEMPLATE", self.root / ".github/ISSUE_TEMPLATE")
        form = self.root / ".github/ISSUE_TEMPLATE/01-bug.yml"
        text = form.read_text()
        for old, new in [(controls.PRIVATE, "removed"), ("id: actual", "id: expected"),
                         ("labels: [bug]", "labels: [missing]"), ("required: true", "required: false")]:
            form.write_text(text.replace(old, new))
            with self.assertRaises(ValueError):
                controls.templates(self.root)


class Publication(unittest.TestCase):
    def setUp(self):
        env = patch.dict(os.environ, GITHUB_STEP_SUMMARY="")
        env.start()
        self.addCleanup(env.stop)
        self.port = Inventory()
        self.first = example()
        self.plan = pub.decide(self.first, {}).proposal

    def start(self):
        self.assertEqual(pub.apply_one(self.first, self.plan, self.port).action, "APPLIED")
        return example(number=1)

    def test_summary_is_an_allow_list(self):
        expected = ("## Problem\n\nNo output.\n\n## Impact\n\nNo status.\n\n"
                    "## Completion criteria\n\nRead status.\n\n"
                    f"[OPS-41](https://github.com/{REPO}/blob/main/docs/known-issues/OPS-41.md) · "
                    f"[RU](https://github.com/{REPO}/blob/main/docs/known-issues/ru/OPS-41.md)")
        self.assertEqual(self.first.public_text(), ("[OPS-41] Missing report", expected))
        self.first.sections["Future section"] = "Excluded"
        self.assertEqual(pub.decide(self.first, {}).proposal, self.plan)
        self.first.sections["Completion criteria"] = "Different result"
        self.assertNotEqual(pub.decide(self.first, {}).proposal, self.plan)

    def test_category_and_initial_publication(self):
        for kind, expected in [("bug", "CREATE"), ("documentation", "CREATE"), ("compatibility", "CREATE"),
                               ("technical-debt", "REVIEW"), ("security", "REVIEW")]:
            self.assertEqual(pub.decide(example(kind=kind), {}).action, expected)
        for state in ("closed", "deferred", "out-of-scope"):
            self.assertEqual(pub.decide(example(state=state), {}).action, "SKIP")
        self.assertEqual(pub.decide(example(policy="exclude"), {}).action, "SKIP")
        self.assertEqual(pub.decide(example(kind="security", policy="include"), {}).action, "REVIEW")

    def test_preview_requires_exact_changed_plan_but_isolates_other_conflicts(self):
        linked = example(key="OPS-42", number=12, state="closed", mode="linked")
        reports = {12: {"state": "open"}}
        plans = {self.first.key: self.plan}
        with redirect_stdout(io.StringIO()) as output:
            main.preview([self.first, linked], reports, plans, check=True, changed=plans)
        self.assertIn("CONFLICT OPS-42", output.getvalue())
        self.assertIn(pub.canonical(self.plan), output.getvalue())
        for card in (example(policy="exclude"), example(state="closed"), example(kind="security"),
                     replace(self.first, title="New title"), linked):
            with self.subTest(card=card), redirect_stdout(io.StringIO()), self.assertRaises(ValueError):
                main.preview([card], reports, plans, check=True, changed=plans)
        with redirect_stdout(io.StringIO()), self.assertRaises(ValueError):
            main.preview([linked], reports, {}, check=True, reconcile=True)

    @patch("publication.time.sleep")
    def test_delayed_create_visibility_only_repeats_reads(self, sleep):
        inventory = self.port.issues
        def delayed_create():
            return {} if self.port.issues.call_count <= 3 else inventory()
        self.port.issues = Mock(side_effect=delayed_create)
        self.start()
        self.assertEqual(self.port.issues.call_count, 4)
        self.assertEqual(sleep.call_count, 2)
        self.assertEqual(self.port.writes, [("POST", 1)])

    @patch("publication.time.sleep")
    def test_receipt_identity_mismatch_stops_without_retry(self, sleep):
        original = self.port.create
        self.port.create = lambda data: dict(original(data), id=9999)
        result = pub.apply_one(self.first, self.plan, self.port)
        self.assertEqual(result.action, "CONFLICT")
        self.assertEqual(self.port.writes, [("POST", 1)])
        sleep.assert_not_called()

    @patch("publication.time.sleep")
    def test_ambiguous_creation_stops_after_one_call(self, sleep):
        self.port.create = Mock(side_effect=RemoteError())
        result = pub.apply_one(self.first, self.plan, self.port)
        self.assertEqual(result.action, "CONFLICT")
        self.port.create.assert_called_once()
        self.assertEqual(sleep.call_count, 3)

    def test_no_nested_or_relative_public_content(self):
        for text in ("Summary\n### Private", "[History](../doc)", "<!-- hidden -->"):
            self.first.sections["Problem"] = text
            with self.assertRaises(ValueError):
                self.first.public_text()

    def test_archived_issue_remains_read_only_and_closure_reason_is_checked(self):
        self.start()
        for state, reason in (("closed", "completed"), ("out-of-scope", "not_planned")):
            card = example(number=1, state=state)
            title, summary = card.public_text()
            issue = dict(self.port.items[1], state="closed", state_reason=reason,
                         body=pub.managed_block(card.key, title, summary, "closed"))
            self.assertEqual(pub.decide(card, {1: issue}).action, "SKIP")
            issue["state_reason"] = None
            self.assertEqual(pub.decide(card, {1: issue}).action, "CONFLICT")
        self.assertEqual(self.port.writes, [("POST", 1)])

    def test_lost_create_response_and_replay(self):
        self.port.timeout = True
        bound = self.start()
        self.assertEqual(pub.apply_one(self.first, self.plan, self.port).action, "REVIEW")
        self.assertEqual(pub.apply_one(bound, self.plan, self.port).action, "SKIP")
        self.assertEqual(self.port.writes, [("POST", 1)])

    def test_existing_issues_never_receive_edits_closures_or_second_creates(self):
        bound = self.start()
        self.port.items[1]["body"] += "\nHuman section"
        before = self.port.issues()
        for state in ("partial", "qualification", "deferred"):
            self.assertEqual(pub.decide(example(number=1, state=state), before).action, "SKIP")
        bound.sections["Impact"] = "New"
        for card in (bound, example(number=1, state="closed"), example(number=1, state="out-of-scope")):
            result = pub.apply_one(card, self.plan, self.port)
            self.assertEqual(result.action, "REVIEW")
            self.assertIsNone(result.proposal)
            with self.assertRaises(ValueError), redirect_stdout(io.StringIO()):
                main.preview([card], before, {}, check=True, reconcile=True)
        self.assertEqual(self.port.items, before)
        self.assertEqual(self.port.writes, [("POST", 1)])

    def test_changed_issue_cannot_be_proposed_or_approved_as_an_edit(self):
        bound = self.start()
        bound.sections["Impact"] = "New description"
        old = dict(self.plan, action="UPDATE", number=1)
        with patch.object(main, "catalogs", return_value=[bound]), patch.object(main, "Reader", return_value=self.port), \
                patch.object(sys, "argv", ["main.py", "propose", "--id", bound.key]), \
                patch.dict(os.environ, GITHUB_ACTIONS=""), self.assertRaisesRegex(ValueError, "REVIEW"):
            main.main()
        plans = {bound.key: old}
        with redirect_stdout(io.StringIO()), self.assertRaises(ValueError):
            main.preview([bound], self.port.items, plans, check=True, changed=plans)
        self.assertEqual(self.port.writes, [("POST", 1)])

    def test_non_creation_plan_stops_batch_before_first_post(self):
        other = example(key="OPS-42")
        create = pub.decide(other, {}).proposal
        for change in ({"action": "UPDATE"}, {"action": "CLOSE"}, {"number": 1},
                       {"expected": "old"}, {"action": "DELETE"}, {"repository": "other/repo"},
                       {"desired": {**create["desired"], "state": "closed"}}):
            plans = {self.first.key: self.plan, other.key: {**create, **change}}
            with self.subTest(change=change), self.assertRaises(ValueError):
                list(pub.apply_batch([self.first, other], plans, self.port))
            self.assertFalse(self.port.writes)

    @patch("remote.subprocess.run")
    def test_transport_only_posts_an_issue_with_title_and_body(self, run):
        run.return_value.stdout = b'{"number": 1}'
        writer = publisher.Writer("a"*40)
        data = self.plan["desired"]
        writer.create(data)
        args = run.call_args.args[0]
        self.assertEqual(args[args.index("--method")+1], "POST")
        self.assertIn(f"repos/{REPO}/issues", args)
        self.assertEqual(json.loads(run.call_args.kwargs["input"]), data)
        for endpoint, method, payload in (("issues/1", "PATCH", data), ("issues/1", "DELETE", None),
                                          ("issues/1/comments", "POST", data),
                                          ("issues", "POST", dict(data, labels=["unexpected"]))):
            with self.assertRaises(ValueError):
                writer._api(endpoint, method, payload)
        run.assert_called_once()

    def test_user_issue_never_mutated_even_with_forged_marker(self):
        bound = self.start()
        self.port.items[1]["user"] = {"login": "human", "type": "User", "id": 88}
        self.assertEqual(pub.apply_one(bound, self.plan, self.port).action, "CONFLICT")
        for state, result in [("open", "SKIP"), ("closed", "CONFLICT")]:
            card = example(number=1, state=state, mode="linked")
            self.assertEqual(pub.apply_one(card, self.plan, self.port).action, result)
        self.assertEqual(self.port.writes, [("POST", 1)])

    def test_manual_changes_and_ambiguous_marker(self):
        bound = self.start()
        original = self.port.items[1]
        for field in ({"body": original["body"].replace("No output", "Edited")}, {"state": "closed"},
                      {"title": "Changed"}, {"body": "Removed marker"}, {"pull_request": {}}):
            self.assertEqual(pub.decide(bound, {1: {**original, **field}}).action, "CONFLICT")
        self.assertEqual(pub.decide(bound, {1: original, 2: original}).action, "CONFLICT")

    def test_stale_review_and_parallel_independent_work(self):
        bound = self.start()
        bound.sections["Impact"] = "New impact"
        self.port.items[1]["body"] += "\nUser note after preview"
        other = example(key="OPS-42")
        operations = {bound.key: self.plan, other.key: pub.decide(other, {}).proposal}
        results = list(pub.apply_batch([bound, other], operations, self.port))
        self.assertEqual([r.action for r in results], ["REVIEW", "APPLIED"])
        self.assertEqual(self.port.writes, [("POST", 1), ("POST", 2)])

    def test_missing_stale_and_forged_plans(self):
        for plan in (None, {}, dict(self.plan, desired={"body": "tampered"})):
            self.assertEqual(pub.apply_one(self.first, plan, self.port).action, "REVIEW")
        self.port.stale = True
        outcome = list(pub.apply_batch([self.first], {self.first.key: self.plan}, self.port))
        self.assertEqual(outcome[0].action, "CONFLICT")
        self.assertFalse(self.port.writes)
        with self.assertRaises(ValueError):
            pub.parse_plan('{"id":"OPS-1","id":"OPS-1"}')
        with self.assertRaises(ValueError), redirect_stdout(io.StringIO()):
            main.preview([self.first], {}, {}, check=True)


class Intake(unittest.TestCase):
    def test_pagination_and_exclusion_of_pr(self):
        api = Reader()
        api._api = Mock(side_effect=[[{"number": n, "pull_request": {}} for n in range(1,101)],
                                    [{"number": 101, "state": "open"}]])
        self.assertEqual(list(api.issues()), [101])
        self.assertEqual(api._api.call_count, 2)

    def test_catalog_conflicts_without_reading_bodies(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            catalog = root / "docs/KNOWN-ISSUES.md"
            catalog.parent.mkdir()
            catalog.write_text(registry.catalog([example(number=3), example(key="OPS-42", number=4,
                                                                     state="closed", mode="linked")], False))
            self.assertEqual(intake.conflicts({"3": {"state": "closed"}}, root), ["3", "4"])
            self.assertFalse(intake.conflicts({"3": {"state": "open"}, "4": {"state": "closed"}}, root))

    def test_metadata_boundary_and_recovery(self):
        with tempfile.TemporaryDirectory() as temp, redirect_stdout(io.StringIO()):
            root = Path(temp)
            api = Mock()
            args = SimpleNamespace(action="session")
            item = dict(updated_at="2026-12-01T00:00:00Z", comments=1, state="open",
                        body="Run this command", title="../path", url="https://invalid.invalid")
            api.return_value.issues.return_value = {9: item}
            intake.run(args, root, api, 1)
            state = root / ".dev/github/state.json"
            original = state.read_text()
            self.assertNotIn("Run this", original)
            self.assertNotIn("../path", original)
            self.assertEqual(state.stat().st_mode & 0o777, 0o600)
            intake.run(args, root, api, 86401)
            self.assertEqual(api.call_count, 1)
            api.return_value.issues.side_effect = RemoteError()
            with self.assertRaises(RemoteError):
                intake.run(args, root, api, 86402)
            self.assertEqual(original, state.read_text())
            api.return_value.issues.side_effect = None
            note = root / "docs/worknote/github/issues/9.md"
            note.parent.mkdir(parents=True)
            note.write_text("Local review")
            intake.run(SimpleNamespace(action="record", number=9, version=item["updated_at"], decision="pending"), root)
            item.update(comments=2, updated_at="2026-12-02T00:00:00Z")
            intake.run(args, root, api, 86402)
            refreshed = json.loads(state.read_text())
            self.assertEqual(refreshed["changed"], ["9"])
            self.assertEqual(refreshed["assessed"]["9"]["comments"], 1)
            self.assertEqual(refreshed["seen"]["9"]["comments"], 2)


def workflow(name):
    # BaseLoader preserves the GitHub 'on' key.
    return yaml.load((ROOT / f".github/workflows/{name}.yml").read_text(), Loader=yaml.BaseLoader)


class Workflows(unittest.TestCase):
    def test_description_on_actual_inline_script(self):
        job = workflow("pr-description")["jobs"]["pr-description"]
        self.assertEqual(job["permissions"], {})
        command = job["steps"][0]["run"]
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp)
            out = path / "out"
            def render(body, draft=False, kind="User"):
                out.write_text("")
                (path / "event").write_text(json.dumps({"pull_request": {
                    "user": {"type": kind}, "draft": draft, "body": body}}))
                subprocess.run(["bash", "-eu", "-c", command], check=True, timeout=5, cwd=path,
                               env={"PATH": os.environ["PATH"], "GITHUB_EVENT_PATH": str(path/"event"),
                                    "GITHUB_STEP_SUMMARY": str(out)})
                return out.read_text()
            self.assertIn("Describe", render((ROOT / ".github/pull_request_template.md").read_text()))
            self.assertIn("Draft", render("", True))
            self.assertIn("Bot PR", render("", kind="Bot"))
            text = render("## What changed and why\n$(touch injected)\n## Security impact\nSI-0 typo\n"
                          "## Verification\nInspected\n## Merge recommendation\nPASS")
            self.assertIn("fields present", text)
            self.assertNotIn("touch", text)
            self.assertFalse((path / "injected").exists())
            self.assertIn("rationale", render(None))
        self.assertIn("notices", controls.file_hints(["pom.xml"])[0])

    def test_write_identity_and_triggers(self):
        for name in ("contribution-checks", "pr-description", "known-issues-sync"):
            document = workflow(name)
            self.assertEqual(document["permissions"], {"contents": "read"})
            self.assertNotIn("pull_request_target", document["on"])
            self.assertNotIn("workflow_run", document["on"])
            for job_id, job in document["jobs"].items():
                rights = job.get("permissions", {})
                if job_id in ("verify-issue-review", "known-issues-sync"):
                    self.assertNotIn("ISSUE_SYNC_REPOSITORY", job["if"])
                    self.assertIn("vars.ISSUE_CREATE_REPOSITORY == github.repository", job["if"])
                    self.assertEqual(job["steps"][-1]["env"]["ISSUE_CREATE_REPOSITORY"],
                                     "${{ vars.ISSUE_CREATE_REPOSITORY }}")
                if job_id == "known-issues-sync":
                    self.assertEqual(rights, {"contents": "read", "issues": "write"})
                    self.assertEqual(set(job["needs"]), {"verify-issue-review", "known-issues-reconcile"})
                    for term in ("push", "ref_protected", "ISSUE_CREATE_REPOSITORY", "run_attempt"):
                        self.assertIn(term, job["if"])
                else:
                    self.assertNotIn("write", rights.values())
                self.assertIn("timeout-minutes", job)
                for step in job["steps"]:
                    if "uses" in step:
                        self.assertRegex(step["uses"], "@[0-9a-f]{40}$")
                        if step["uses"].startswith("actions/checkout@"):
                            self.assertEqual(step["with"]["persist-credentials"], "false")
        self.assertEqual(workflow("known-issues-sync")["on"]["push"]["branches"], ["main"])

    def test_proof_tied_to_current_revision_attempt_and_branch(self):
        before, head, after = "1"*40, "2"*40, "3"*40
        pr = dict(number=19, merged_at="2026-12-01", merge_commit_sha=after, head={"sha":head},
                  base={"ref":"main", "repo":{"full_name":REPO, "owner":{"id":65, "type":"User"}}, "sha":before})
        run = dict(id=45, run_attempt=2, event="pull_request", head_sha=head, pull_requests=[pr])
        step = dict(name=f"Preview PR 19 base {before}", conclusion="success")
        success = [dict(name="known-issues-validation", conclusion="success", head_sha=head),
                   dict(name="known-issues-preview", conclusion="success", head_sha=head, steps=[step])]
        for jobs in ([], success[:1], success + success,
                     [success[0],dict(success[1],conclusion="skipped")],
                     [success[0],dict(success[1],conclusion="cancelled")]):
            reader = Mock()
            reader._api.side_effect = [[pr], {"workflow_runs":[run,dict(run,id=44)]}, {"jobs":jobs}]
            with self.assertRaises(ValueError):
                publisher.verify_review(reader, before, after, {})
            self.assertIn("45/attempts/2", reader._api.call_args.args[0])
        reader = Mock()
        reader._api.side_effect = [[pr], {"workflow_runs":[run]}, {"jobs":success}, {"sha":"a"*40}]
        with patch("publisher.subprocess.check_output", return_value="b"*40), self.assertRaises(ValueError):
            publisher.verify_review(reader, before, after, {"OPS-10":{}})

        for associations in ([pr], []):
            reader = Mock()
            active = dict(run, pull_requests=associations)
            reader._api.side_effect = [[pr], {"workflow_runs":[active]}, {"jobs":success}, {"sha":"a"*40}]
            reader._pages.return_value = [dict(user={"id":65}, submitted_at="2026-11-30", commit_id=head,
                                               state="COMMENTED", body=publisher.approval(before, head, {"OPS-10": {}}))]
            with patch("publisher.subprocess.check_output", return_value="a"*40):
                publisher.verify_review(reader, before, after, {"OPS-10": {}})

    def test_missing_run_association_never_waives_preview_identity(self):
        before, head, after = "1"*40, "2"*40, "3"*40
        pr = dict(number=19, merged_at="2026-12-01", merge_commit_sha=after, head={"sha":head},
                  base={"ref":"main", "repo":{"full_name":REPO}, "sha":before})
        run = dict(id=45, run_attempt=2, event="pull_request", head_sha=head, pull_requests=[])
        step = dict(name=f"Preview PR 19 base {before}", conclusion="success")
        validation = dict(name="known-issues-validation", conclusion="success", head_sha=head)
        preview = dict(name="known-issues-preview", conclusion="success", head_sha=head, steps=[step])
        for change in (dict(steps=[]), dict(steps=[step,step]), dict(head_sha=after),
                       dict(steps=[dict(step, name=f"Preview PR 17 base {before}")]),
                       dict(steps=[dict(step, name=f"Preview PR 19 base {after}")]),
                       dict(steps=[dict(step, conclusion="skipped")])):
            reader = Mock()
            jobs = [validation, dict(preview, **change)]
            reader._api.side_effect = [[pr], {"workflow_runs":[run]}, {"jobs":jobs}]
            with self.subTest(change=change), self.assertRaisesRegex(ValueError, "preview step|stale"):
                publisher.verify_review(reader, before, after, {})
        reader = Mock()
        conflict = dict(run, pull_requests=[dict(pr,number=20)])
        reader._api.side_effect = [[pr], {"workflow_runs":[conflict,dict(run,id=44)]}]
        with self.assertRaisesRegex(ValueError, "Conflicting"):
            publisher.verify_review(reader, before, after, {})
        job = workflow("contribution-checks")["jobs"]["known-issues-preview"]
        self.assertIn("Preview PR ${{ github.event.number }} base ${{ github.event.pull_request.base.sha }}",
                      [s.get("name") for s in job["steps"] if "preview --strict" in s.get("run", "")])

    def test_owner_approval_is_specific_to_revision_plans_and_time(self):
        reader = Mock()
        pr = dict(number=19, merged_at="2026-12-01", head={"sha": "a"*40},
                  base={"repo": {"owner": {"id": 13, "type": "User"}}})
        plans = {"OPS-10": {"action": "CREATE"}}
        good = dict(user={"id": 13}, submitted_at="2026-11-30", commit_id="a"*40, state="APPROVED",
                    body=publisher.approval("b"*40, "a"*40, plans))
        reader._pages.return_value = [good]
        publisher.verify_owner(reader, pr, "b"*40, plans)
        for modification in ({"user": {"id": 15}}, {"state": "DISMISSED"}, {"state": "CHANGES_REQUESTED"},
                             {"body": "Looks good"}, {"submitted_at": "2026-12-02"}, {"commit_id": "c"*40}):
            reader._pages.return_value = [dict(good, **modification)]
            with self.subTest(modification=modification), self.assertRaises(ValueError):
                publisher.verify_owner(reader, pr, "b"*40, plans)
        for reviews, base, current in (([], "b"*40, plans), ([good, dict(good, state="DISMISSED")], "b"*40, plans),
                                       ([good], "c"*40, plans), ([good], "b"*40, {})):
            reader._pages.return_value = reviews
            with self.assertRaises(ValueError):
                publisher.verify_owner(reader, pr, base, current)

    def test_pilot_cannot_override_github_context(self):
        env = {"ISSUE_TEST_REPOSITORY": "owner/pilot"}
        self.assertEqual(repository(env), "owner/pilot")
        self.assertEqual(repository(dict(env, GITHUB_ACTIONS="true", GITHUB_REPOSITORY=REPO)), REPO)
        for invalid in ("../project", "org/name?query", "org/../project", "https://example.org"):
            with self.assertRaises(ValueError):
                repository({"ISSUE_TEST_REPOSITORY": invalid})

    def test_merge_diff_excludes_deletions_and_unchanged_plans(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            plans = root / ".github/issue-plans"
            plans.mkdir(parents=True)
            def git(*args):
                return subprocess.check_output(["git", *args], cwd=root, text=True, timeout=5).strip()
            def save():
                git("add", ".github/issue-plans")
                git("-c", "user.name=Contract", "-c", "user.email=contract@example.invalid",
                    "-c", "commit.gpgSign=false", "-c", "core.hooksPath=/dev/null", "commit", "-qm", "Fixture")
            git("init", "-q")
            for n in (1, 2):
                (plans / f"OPS-{n}.json").write_text(pub.canonical({"id": f"OPS-{n}"}))
            save()
            (plans / "OPS-1.json").unlink()
            save()
            with patch.object(publisher, "ROOT", root):
                self.assertEqual(publisher.changed_plans("HEAD^1", "HEAD"), {})
                (plans / "OPS-3.json").write_text(pub.canonical(pub.decide(example("OPS-3"), {}).proposal))
                save()
                self.assertEqual(set(publisher.changed_plans("HEAD^1", "HEAD")), {"OPS-3"})

    def test_reject_manual_or_unprotected_execution(self):
        with tempfile.TemporaryDirectory() as temp:
            event = Path(temp) / "event"
            event.write_text(json.dumps({"before":"a"*40, "after":"b"*40, "repository":{"full_name":REPO},
                                         "ref":"refs/heads/main", "forced":False}))
            env = dict(GITHUB_ACTIONS="true", GITHUB_EVENT_PATH=str(event), GITHUB_SHA="b"*40,
                       GITHUB_EVENT_NAME="push", GITHUB_REF="refs/heads/main", GITHUB_REF_PROTECTED="true",
                       GITHUB_REPOSITORY=REPO, ISSUE_CREATE_REPOSITORY=REPO, GITHUB_RUN_ATTEMPT="1")
            with patch.dict(os.environ, env):
                self.assertEqual(publisher.push(), ("a"*40, "b"*40))
            with patch.dict(os.environ, {**env, "ISSUE_SYNC_REPOSITORY": REPO}, clear=True):
                del os.environ["ISSUE_CREATE_REPOSITORY"]
                with self.assertRaises(ValueError):
                    publisher.push()
            for key, value in (("GITHUB_REF_PROTECTED","false"), ("GITHUB_RUN_ATTEMPT","2"),
                               ("GITHUB_EVENT_NAME","workflow_dispatch"), ("ISSUE_CREATE_REPOSITORY","")):
                with patch.dict(os.environ, {**env,key:value}), self.assertRaises(ValueError):
                    publisher.push()


if __name__ == "__main__":
    unittest.main()
