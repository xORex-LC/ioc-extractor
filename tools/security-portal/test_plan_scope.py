"""Independent mutations of primary plans, their callees and shared instructions."""
import unittest

import assurance
import catalog
import portal


def _card(operation):
    return catalog.DESIGN + "SD-" + operation + ".md"


def _review(name):
    return catalog.REVIEWS + name + "-review.md"


def _project(docs, path, original, changed):
    if docs[path].count(original) != 1:
        raise ValueError(f"Check the scenario fixture in {path} for {original}")
    changed_docs = {**docs, path: docs[path].replace(original, changed)}
    return {r["id"][3:]: r for r in catalog.rows(changed_docs) if r["id"].startswith("SD-")}


def referenced_samples(docs):
    """The quoted action and the identified joint procedure both affect their callers."""
    records = {r["id"][3:]: r for r in catalog.rows(docs) if r["id"].startswith("SD-")}
    for path, phrase, revised, target, sibling in [
            (_card("SMB-01"), "synchronize two publishers", "synchronize three publishers",
             "SMB-01.C-03", "SMB-01.C-04"),
            (_review("smb-import-copy"), "Restart with a partial", "Restart without a partial",
             "SMB-03.B-02", "SMB-03.B-03"),
            (_review("smb-pilot"), "private destination capacity", "protected destination capacity",
             "SMB-02.B-04", "SMB-02.B-03"),
            (_review("smb-import-queue"), "identical attempt counts", "different attempt counts",
             "SMB-02.C-02", "SMB-02.B-07"),
            (_card("SMB-01"), "one quarter of", "one half of", "SMB-03.C-02", "SMB-03.B-03"),
            (_card("SMB-03"), "free headroom H", "free headroom 2H", "SMB-01.B-06", "SMB-01.B-05"),
            (_card("SMB-02"), "one SMB and one local source", "two SMB sources and one local source",
             "SMB-01.B-06", "SMB-01.B-05"),
            (_card("SMB-03"), "Repeat with validated overrides", "Repeat without overrides",
             "SMB-01.B-06", "SMB-01.B-02"),
            (_review("smb-import-copy"), "with a positive control", "without a positive control",
             "SMB-03.C-02", "SMB-03.B-05"),
            (_review("smb-pilot"), "the last capacity needed for head recovery",
             "the last two slots needed for head recovery", "SMB-01.B-06", "SMB-01.B-05"),
            (_card("SMB-01"), "Reconsider when capacity returns", "Wait for a manual reset",
             "SMB-03.B-05", "SMB-03.B-03"),
            (_card("SMB-03"), "Keep failed cleanup charged and visible", "Release failed cleanup",
             "SMB-01.B-06", "SMB-01.A-01"),
            (_card("SMB-02"), "recheck capacity before resuming", "resume without rechecking capacity",
             "SMB-03.B-05", "SMB-01.A-01"),
            (_card("SMB-02"), "Complete only missing steps", "Repeat the entire decision",
             "SMB-02.B-04", "SMB-01.B-06"),
            (_review("smb-pilot"), "child processes and the separate CLI", "the CLI only",
             "SMB-03.C-02", "SMB-03.B-05"),
            (_card("SMB-02"), "Preserve the start across retries and restarts", "Count again at restart",
             "SMB-03.B-02", "SMB-03.B-03"),
            (_card("SMB-02"), "exact cleanup and both audit outcomes", "only the cleanup",
             "SMB-02.B-07", "SMB-02.B-03")]:
        after = _project(docs, path, phrase, revised)
        yield ((records[target], after[target]), (records[sibling], after[sibling]))


def paired_samples(docs):
    """Check every subject of selected real cases, including paths through their clauses."""
    records = {r["id"][3:]: r for r in catalog.rows(docs) if r["id"].startswith("SD-")}
    shared = "SMB-01.B-06 SMB-03.B-05 SMB-03.C-02"
    scans = "SMB-03.A-01 SMB-03.A-02 SMB-03.B-01"
    joint = "SMB-02.B-01 SMB-03.B-02 SMB-02.C-02"
    alarm = "SMB-02.A-03 SMB-02.C-02"
    conflict = joint + " SMB-02.A-02 SMB-02.B-03 SMB-03.B-04"
    rejection = joint + " SMB-02.A-02 SMB-02.B-04"
    receipt = "SMB-02.B-04 SMB-02.B-08"
    for path, phrase, revised, changed, same in [
            (_review("smb-import-queue"), "incomplete quarantine or reporting", "failed quarantine transfer",
             rejection + " SMB-02.A-03", shared + " " + scans + " SMB-02.B-03 SMB-02.B-08"),
            (_card("SMB-02"), "inability to confirm quarantine", "failure to reserve quarantine space",
             rejection + " SMB-02.A-03", shared + " " + scans + " SMB-02.B-03 SMB-02.B-08"),
            (_card("SMB-02"), "contradictory commit evidence (.5)", "contradictory writer evidence (.5)",
             receipt + " " + alarm, shared + " SMB-02.B-07 SMB-02.B-03 SMB-02.B-01 SMB-03.B-02"),
            (_review("smb-import-queue"), "contradictory commit evidence (.5)", "missing writer evidence (.5)",
             receipt + " " + alarm, shared + " SMB-02.B-07 SMB-02.B-03 SMB-02.B-01 SMB-03.B-02"),
            (_card("SMB-02"), "an ownership conflict (.2)", "an ownership suspicion (.2)",
             conflict + " SMB-02.A-03", shared + " SMB-02.B-08 SMB-02.B-07 SMB-02.B-04"),
            (_review("smb-import-queue"), "ownership conflicts (.2)", "provisional conflicts (.2)",
             conflict + " SMB-02.A-03", shared + " SMB-02.B-08 SMB-02.B-07 SMB-02.B-04"),
            (_card("SMB-02"), "Do not wait for T or the next retry", "Delay the immediate signal",
             rejection + " SMB-02.B-08 SMB-02.B-03 SMB-02.A-03", shared + " SMB-02.B-07"),
            (_review("smb-import-queue"), "Require recorded operator reconciliation before continuing",
             "Allow an automatic restart", receipt, "SMB-02.B-07 " + shared),
            (_card("SMB-02"), "Retry safe work automatically when due", "Wait for authorization to retry",
             joint + " SMB-02.B-02", shared + " " + scans + " SMB-02.B-07"),
            (_card("SMB-02"), "A timeout after a move or write cannot establish",
             "A timeout after a move or write establishes", joint + " " + receipt + " SMB-02.B-02",
             shared + " SMB-02.B-07"),
            (_review("smb-import-queue"), "Retry observation with backoff", "Retry immediately",
             "SMB-02.B-02 SMB-02.C-02", "SMB-02.B-07 " + shared),
            (_review("smb-import-queue"), "Only an operator may confirm ownership",
             "A successful retry confirms ownership", joint + " SMB-02.B-03 SMB-03.B-04", shared),
            (_review("smb-import-queue"), "A restart at or past T", "A restart later than twice T",
             joint + " " + shared + " " + receipt, scans + " SMB-02.B-07"),
            (_review("smb-import-queue"), "Expose safe source and delivery IDs, reason and age",
             "Expose only an alarm identifier", joint + " " + shared + " " + receipt + " SMB-02.A-02 SMB-02.B-03",
             scans + " SMB-02.B-07"),
            (_card("SMB-02"), "operations must receive the alert by T",
             "operations must receive the alert after T", receipt + " " + alarm + " " + shared,
             "SMB-02.B-07 " + scans),
            (_card("SMB-02"), "Preserve ID, sequence and retry deadline", "Preserve only ID and sequence",
             joint + " SMB-02.B-02", scans),
            (_card("SMB-02"), "Preserve the start across retries and restarts", "Count again at restart",
             joint + " " + shared + " " + receipt, scans + " SMB-02.B-07"),
            (_card("SMB-03"), "Only complete verified bytes may reach the queue",
             "Only independently approved bytes may reach the queue", joint + " " + shared, "SMB-01.B-07"),
            (_card("SMB-01"), "The following outcomes assume a writable service ledger",
             "These outcomes assume an unavailable service ledger", shared, joint),
            (_card("SMB-02"), "use the first durable registration time of the original delivery",
             "reject the observation with no fallback", "SMB-02.B-07", "SMB-02.B-05 SMB-02.B-04"),
            (_card("SMB-02"), "refuse replay into canonical storage", "require manual authorization for replay",
             "SMB-02.B-07", "SMB-02.B-05"),
            (_card("SMB-03"), "simultaneous scans", "serial scans", scans, shared + " " + joint),
            (_card("SMB-03"), "waiting for the listing session", "completing the listing",
             scans, shared + " " + joint),
            (_card("SMB-03"), "supported scan and read gaps", "supported directory scan and read gaps",
             scans, shared + " " + joint),
            (_card("SMB-03"), "supported scan and read gaps", "supported scan and network read gaps",
             shared + " SMB-03.A-04", scans),
            (_card("SMB-03"), "Only positive reads reset I", "Any attempt resets I",
             shared + " SMB-03.A-04", scans),
            (_card("SMB-03"), "unwritten reservations", "all reservations", shared, scans),
            (_card("SMB-01"), "applies before filename filters", "applies after filename filters",
             "SMB-01.A-02", shared),
            (_card("SMB-01"), "Preserve the destination and remote source", "Record their locations",
             "SMB-01.B-08 SMB-01.C-03", shared),
            (_card("SMB-01"), "A changed key is a new candidate", "Require operator clearance",
             "SMB-01.A-03 SMB-01.B-01", shared),
            (_card("SMB-01"), "Recover abandoned ownership, then retry", "Reconcile manually",
             shared + " SMB-01.B-04", scans),
            (_review("smb-pilot"), "private destination capacity", "an empty private destination",
             "SMB-02.B-04 SMB-03.B-02", shared + " " + scans),
            (_card("SMB-03"), "has separate prerequisites", "requires a second authorization",
             "SMB-03.B-02", shared + " " + scans),
            (_card("SMB-02"), "Complete only missing steps", "Repeat the entire decision",
             "SMB-02.B-04 SMB-03.B-02", shared + " " + scans + " SMB-02.A-03 SMB-02.B-05 SMB-02.B-07"),
            (_card("SMB-02"), "With a matching receipt finish only pending steps",
             "With a matching receipt repeat all steps", "SMB-02.B-04 SMB-02.B-07 SMB-02.B-08", "SMB-02.A-03 " + shared),
            (_review("smb-import-queue"), "finish pending reporting and disposition",
             "repeat all reporting and disposition", "SMB-02.B-04 SMB-02.B-07 SMB-02.B-08", "SMB-02.A-03 " + shared),
            (_review("smb-import-queue"), "A matching receipt allows recovery even if the stage is gone",
             "A matching receipt requires a complete stage", "SMB-02.B-04 SMB-02.B-07 SMB-02.B-08", shared),
            (_card("SMB-02"), "If the receipt store is unavailable, wait",
             "If the receipt store is unavailable, cancel", "SMB-02.B-04 SMB-02.B-08", "SMB-02.B-07 " + shared),
            (_review("smb-import-queue"), "Repeat the read after recovery", "Resume without a new read",
             "SMB-02.B-04 SMB-02.B-08", "SMB-02.B-07 " + shared),
            (_card("SMB-02"), "recheck capacity before resuming", "require manual authorization to resume",
             shared + " SMB-02.A-03 SMB-03.A-05", scans),
            (_card("SMB-03"), "Keep failed cleanup charged and visible", "Release failed cleanup",
             shared, scans),
            (_card("SMB-03"), "On overflow report the source and retry a complete scan",
             "On overflow require a manual restart", "SMB-03.B-01 SMB-03.A-01", shared),
            (_review("smb-pilot"), "child processes and the separate CLI", "the CLI only",
             "SMB-03.C-02", "SMB-01.B-06 SMB-03.B-05"),
            (_card("SMB-02"), "repeat the eligibility check before admission", "require a new request",
             "SMB-02.B-05 SMB-02.B-07", "SMB-02.B-04 SMB-03.B-05"),
            (_card("SMB-02"), "Check both status consumers", "Only check one status consumer",
             "SMB-02.B-05", "SMB-02.B-07"),
            (_card("SMB-02"), "Keep capacity unavailable past several retry deadlines",
             "Restore capacity before the first retry", "SMB-02.A-03", shared)]:
        after = _project(docs, path, phrase, revised)
        for targets, comparable in ((changed, False), (same, True)):
            for case in targets.split():
                link = dict(kind="planned case", target=records[case]["id"])
                subjects = {key for key, row in records.items() if link in row["links"]}
                if not subjects or subjects != {key for key, row in after.items() if link in row["links"]}:
                    raise ValueError(f"Check the planned pairs for {case}")
                for key in sorted(subjects):
                    yield phrase, (records[key], records[case]), (after[key], after[case]), comparable


def trace_samples(docs):
    """Keep the plan fixed while the linked implementation or its assessment changes."""
    records = {r["id"][3:]: r for r in catalog.rows(docs) if r["id"].startswith("SD-")}
    for key, phrase, changed in (
            ("SMB-01.8", "OPS-12 remains open.", "OPS-12 is still open."),
            ("SMB-01.8", "covers distinct names only", "also tests the same name"),
            ("BUILD-04.3", "Local release simulations cannot demonstrate", "Simulations alone do not prove")):
        after = _project(docs, _card(key.split(".")[0]), phrase, changed)
        yield records[key], after[key]


def commentary_samples(docs):
    """An updated assessment is not itself a changed instruction to the test operator."""
    records = {r["id"][3:]: r for r in catalog.rows(docs) if r["id"].startswith("SD-")}
    after = _project(docs, _card("BUILD-05"), "Qualification remains open on propagation delays.",
                     "Qualification is still open on propagation delays.")
    yield records, after, ["BUILD-05.B-01", "BUILD-05.C-01"]
    after = _project(docs, _card("BUILD-05"), "Qualification remains open on propagation delays.",
                     "Qualification is complete for propagation delays.")
    yield records, after, ["BUILD-05.B-01", "BUILD-05.C-01"]
    for operation, phrase, targets in [
            ("SMB-01", "remains provisional", "SMB-01.A-02 SMB-01.B-06 SMB-03.C-02"),
            ("SMB-02", "The clause as a whole remains a draft", "SMB-02.B-02 SMB-02.B-07 SMB-03.A-01")]:
        after = _project(docs, _card(operation), phrase, "The review status was updated")
        yield records, after, targets.split()
    for phrase, target in [
            ("The current global FIFO tests do not qualify this behavior", "SMB-02.B-07"),
            ("The current global queue cannot demonstrate this guarantee",
             "SMB-02.B-02 SMB-02.B-03 SMB-02.B-06 SMB-03.B-04 SMB-02.C-02"),
            ("The current global queue tests provide only partial evidence", "SMB-02.A-02 SMB-02.A-03 SMB-02.B-02"),
            ("Existing tests for source isolation and cleanup order", "SMB-02.B-05"),
            ("The current replay path checks terminal state", "SMB-02.B-07")]:
        after = _project(docs, _review("smb-import-queue"), phrase, "Updated historical assessment")
        yield records, after, target.split()


class PlanScope(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        sha = portal.git(portal.PROJECT, "rev-parse", "HEAD").decode().strip()
        cls.docs = portal.snapshot(portal.PROJECT, sha, portal.public_sources())
        cls.before = {r["id"][3:]: r for r in catalog.rows(cls.docs) if r["id"].startswith("SD-")}

    def definition(self, row):
        entry = dict(row, links=[], confirmation="unknown")
        packet = assurance.comparison(dict(rows=[entry], count=1, audience="public",
                                           project="a" * 40, revision="a" * 40, date="2026-04-04"))
        return packet[7][0][18]

    def test_only_the_calling_plan_inherits_an_action_or_joint_procedure(self):
        for changed, control in referenced_samples(self.docs):
            self.assertEqual(changed[0]["body"], changed[1]["body"])
            self.assertNotEqual(self.definition(changed[0]), self.definition(changed[1]))
            self.assertEqual(self.definition(control[0]), self.definition(control[1]))

    def test_comparability_includes_the_real_subject_and_the_planned_scenario(self):
        for phrase, before, after, comparable in paired_samples(self.docs):
            with self.subTest(condition=phrase, subject=before[0]["id"], case=before[1]["id"]):
                self.assertEqual(comparable, list(map(self.definition, before)) == list(map(self.definition, after)))

    def assert_scope(self, path, phrase, changed, unchanged):
        after = _project(self.docs, path, phrase, phrase + " (changed)")
        for keys, same in [(changed, False), (unchanged, True)]:
            for key in keys.split():
                with self.subTest(condition=phrase, subject=key):
                    self.assertEqual(same, self.definition(self.before[key]) == self.definition(after[key]))

    def test_cross_card_ranges_repeats_and_nested_calls(self):
        for owner, text, changed, same in [
                ("SMB-01", "already consumed or replaced", "SMB-01.B-12", "SMB-01.C-04"),
                ("SMB-01", "A, A, B, A at one path", "SMB-01.C-04", "SMB-01.C-03"),
                ("SMB-01", "Hold D stable", "SMB-01.C-04", "SMB-01.B-10"),
                ("SMB-02", "B1 commits once during the outage", "SMB-02.C-02", "SMB-02.C-01"),
                ("SMB-02", "Also test conflicting private evidence", "SMB-03.B-04 SMB-02.C-02", "SMB-03.B-02"),
                ("SMB-02", "Reverse priorities and repeat", "SMB-02.C-02", "SMB-02.B-03"),
                ("CSV-04", "due or past (0 s)", "SMB-02.B-05", "SMB-02.B-07"),
                ("STATE-02", "Substitute a mismatched plan", "STATE-02.C-01", "STATE-02.B-02")]:
            self.assert_scope(_card(owner), text, changed, same)

    def test_only_normative_spans_of_a_review_enter_the_comparison(self):
        queue = _review("smb-import-queue")
        for source, phrase, changed, control in [
                (_review("smb-import-copy"), "Restart with a partial",
                 "SMB-03.B-02 SMB-02.B-01 SMB-02.C-02", "SMB-02.B-02"),
                (_review("smb-pilot"), "Protect the same free-space margin",
                 "SMB-01.B-06 SMB-03.B-05 SMB-03.C-02", "SMB-03.B-03"),
                (_review("smb-pilot"), "262,144 bytes", "", "SMB-01.B-06 SMB-03.C-02"),
                (queue, "Retry the same delivery only", "SMB-02.B-04 SMB-02.B-08", "SMB-02.B-02"),
                (queue, "nine receipt mismatches", "", "SMB-02.B-04 SMB-02.B-08"),
                (queue, "Both may set", "SMB-02.B-07", "SMB-02.B-05"),
                (queue, "Equivalent offsets yield", "SMB-02.B-07", "SMB-02.B-04"),
                (queue, "at 09:00 was registered", "SMB-02.B-07", "SMB-02.B-03"),
                (queue, "Leave only a detection time", "SMB-02.B-07", "SMB-02.B-03"),
                (queue, "Include a second eligible row", "SMB-02.B-07", "SMB-02.B-03"),
                (queue, "each effect and after the terminal transition", "SMB-02.A-02 SMB-02.B-04", "SMB-02.A-03"),
                (queue, "actual completions and waiting times", "SMB-02.B-06 SMB-02.C-02", "SMB-02.A-03"),
                (queue, "a persistent delay at T", "SMB-02.A-03 SMB-02.C-02", "SMB-02.B-05"),
                (_review("ops-03"), "Keep traffic active through rotation", "OPS-03.B-03 OPS-03.C-01", "OPS-03.B-02"),
                (_review("out-03"), "Test with one artifact lagging", "OUT-03.B-03 OUT-03.C-01", "OUT-03.B-01")]:
            with self.subTest(source=source, phrase=phrase):
                self.assert_scope(source, phrase, changed, control)

    def test_supplementary_instructions_affect_the_named_cases_and_their_callers_only(self):
        queue = _review("smb-import-queue")
        for source, phrase, changed, control in [
                (_review("smb-pilot"), "private destination capacity",
                 "SMB-02.A-02 SMB-02.B-01 SMB-02.B-04 SMB-02.C-02", "SMB-02.B-02 SMB-02.B-03"),
                (queue, "identical attempt counts", "SMB-02.A-02 SMB-02.A-03 SMB-02.B-02 SMB-02.C-02",
                 "SMB-02.B-01 SMB-02.B-04 SMB-02.B-06"),
                (queue, "both orders of replay", "SMB-02.B-05", "SMB-02.B-04 SMB-02.B-07"),
                (queue, "both sides of that boundary", "SMB-02.B-07", "SMB-02.B-02"),
                (queue, "continuously ready source", "SMB-02.B-02 SMB-02.B-03 SMB-02.B-06 SMB-02.C-02",
                 "SMB-02.B-04 SMB-02.B-07"),
                (_review("coverage"), "Record total bytes per volume", "SMB-01.B-06 SMB-03.B-05 SMB-03.C-02",
                 "SMB-01.B-05 SMB-03.B-02"),
                (_review("smb-import-copy"), "check outstanding writers", "SMB-03.B-04 SMB-03.C-02", "SMB-03.B-05"),
                (_review("ops-07"), "independently fail link restoration", "OPS-07.B-01", "OPS-07.C-01"),
                (_review("lib-01"), "consumer's key budget", "LIB-01.C-01", "LIB-01.B-01")]:
            with self.subTest(source=source, phrase=phrase):
                self.assert_scope(source, phrase, changed, control)

    def test_shared_capacity_and_replay_borrow_only_their_own_controls(self):
        for operation, phrase, changed, unaffected in [
                ("SMB-01", "one quarter of", "SMB-03.B-05 SMB-03.C-02", "SMB-03.A-01 SMB-03.B-03"),
                ("SMB-01", "64 MiB free-space headroom", "SMB-03.B-05 SMB-03.C-02", "SMB-03.B-02"),
                ("SMB-01", "shared and separate volumes", "SMB-03.B-05 SMB-03.C-02", "SMB-03.B-03"),
                ("SMB-01", "applies before filename filters", "SMB-01.A-02", "SMB-03.B-05 SMB-03.C-02"),
                ("SMB-03", "K cannot exceed", "SMB-01.B-06", "SMB-01.B-03 SMB-01.B-05"),
                ("SMB-03", "Enforce shared capacity across processes", "SMB-01.B-06", "SMB-01.A-01"),
                ("SMB-03", "Verify both budgets", "SMB-01.B-06", "SMB-01.B-01"),
                ("SMB-03", "maximum-snapshot-bytes", "SMB-01.B-06", "SMB-01.A-01"),
                ("SMB-03", "simultaneous scans", "SMB-03.A-01", "SMB-01.B-06"),
                ("SMB-02", "Check selection and actual disposition", "SMB-02.B-07", "SMB-02.B-01"),
                ("SMB-02", "after its retention period has elapsed", "SMB-02.B-07", "SMB-02.B-02 SMB-03.A-01"),
                ("SMB-02", "Check both status consumers", "SMB-02.B-05", "SMB-02.B-07"),
                ("SMB-02", "A stable confirmed excess goes to quarantine", "SMB-03.B-04", "SMB-01.B-05"),
                ("SMB-02", "Reverse transports and repeat", "SMB-02.B-01", "SMB-03.A-01")]:
            with self.subTest(operation=operation, phrase=phrase):
                self.assert_scope(_card(operation), phrase, changed, unaffected)

    def test_prior_findings_do_not_redefine_new_executions(self):
        for before, after, targets in commentary_samples(self.docs):
            for key in targets:
                with self.subTest(case=key):
                    self.assertEqual(self.definition(before[key]), self.definition(after[key]))

    def test_trace_map_changes_remain_visible_without_redefining_an_obligation(self):
        for before, after in trace_samples(self.docs):
            with self.subTest(clause=before["id"]):
                self.assertEqual(before["body"], after["body"])
                self.assertNotEqual(before["implementationNote"], after["implementationNote"])
                self.assertEqual(self.definition(before), self.definition(after))
        self.assert_scope(_card("SMB-01"), "Never replace an existing entry", "SMB-01.8", "SMB-01.7")

    def test_joint_participants_share_actual_setup_and_notification_deadlines(self):
        quota = "SMB-01.B-06 SMB-03.B-05 SMB-03.C-02"
        joint = "SMB-03.B-02 SMB-02.B-01 SMB-02.C-02"
        for name, phrase, changed, same in [
                (_card("SMB-01"), "a containing test timeout", quota, "SMB-03.B-03"),
                (_card("SMB-03"), "additional SMB source for concurrency", quota, "SMB-01.B-05"),
                (_card("SMB-02"), "one SMB and one local source", quota, "SMB-01.B-05"),
                (_card("SMB-02"), "earliest unresolved failure", joint + " " + quota, "SMB-03.B-03"),
                (_review("smb-import-queue"), "A restart at or past T", joint + " " + quota, "SMB-03.B-03"),
                (_card("SMB-02"), "Reverse transports and repeat", joint, quota),
                (_card("SMB-02"), "Check both status consumers", "SMB-02.B-05", joint + " " + quota)]:
            with self.subTest(source=name, phrase=phrase):
                self.assert_scope(name, phrase, changed, same)

    def test_shared_recovery_is_separate_from_quarantine_and_target_authorization(self):
        quota = "SMB-01.B-06 SMB-03.B-05 SMB-03.C-02"
        for path, phrase, changed, same in [
                (_review("smb-pilot"), "last capacity needed", quota, "SMB-01.B-05"),
                (_review("smb-pilot"), "private destination capacity", "SMB-02.B-04", quota),
                (_review("smb-pilot"), "child processes and the separate CLI", "SMB-03.C-02",
                 "SMB-01.B-06 SMB-03.B-05"),
                (_review("smb-pilot"), "retained files until cleanup", quota, "SMB-03.B-03"),
                (_review("smb-pilot"), "current global FIFO can still hold", "", quota),
                (_card("SMB-02"), "recheck capacity before resuming", quota + " SMB-02.A-03 SMB-03.A-05",
                 "SMB-01.A-01 SMB-03.A-01"),
                (_card("SMB-02"), "Complete only missing steps", "SMB-02.B-04 SMB-03.B-02", quota),
                (_card("SMB-02"), "inability to confirm quarantine", "SMB-03.B-02", quota),
                (_card("SMB-02"), "Require evidence of a stable policy violation", "SMB-02.A-02", quota),
                (_card("SMB-03"), "Preserve an existing claim", quota, "SMB-01.A-02"),
                (_card("SMB-03"), "has separate prerequisites", "SMB-03.B-02", quota),
                (_card("SMB-03"), "Keep failed cleanup charged", quota, "SMB-01.B-05"),
                (_card("SMB-01"), "Defer without a terminal record", quota, "SMB-03.B-01"),
                (_card("SMB-01"), "Cancel and release resources", quota, "SMB-03.C-01"),
                (_review("smb-import-copy"), "specific permission denial", "SMB-03.C-02", "SMB-03.B-05"),
                (_review("smb-import-copy"), "transport failure as inconclusive", "SMB-03.C-02", "SMB-03.B-05"),
                (_review("smb-import-copy"), "The denial checks accept", "", "SMB-03.C-02"),
                (_card("BUILD-05"), "preserve signed bytes", "BUILD-05.B-01", "BUILD-04.B-01"),
                (_card("BUILD-05"), "Staging alone cannot", "BUILD-05.C-01", "BUILD-04.C-01")]:
            with self.subTest(source=path, phrase=phrase):
                self.assert_scope(path, phrase, changed, same)

    def test_condition_for_another_case_is_routed_to_that_case(self):
        for operation, phrase, source in [("OPS-04", "records N and peak use", "B-03"),
                                          ("DOC-04", "compare actual receiver", "B-03"),
                                          ("OUT-04", "verify effective readers", "B-03"),
                                          ("BUILD-02", "confirms effective protections", "B-03"),
                                          ("OPS-06", "compares running images", "B-03"),
                                          ("STATE-06", "Close admission to new work", "B-01")]:
            self.assert_scope(_card(operation), phrase, operation + ".C-01", operation + "." + source)

    def test_explicit_normative_dependencies_and_the_recovery_guide(self):
        for name, phrase, changed, same in [
                (_card("DOC-05"), "A preview must not activate", "DOC-05.2", "DOC-05.1"),
                (_card("STATE-04"), "Expire at deadline equality", "SMB-02.8 CSV-04.2", "SMB-02.7 CSV-04.1"),
                (_card("STATE-01"), "Recover document commits per artifact", "STATE-02.1", "STATE-02.2"),
                ("docs/guides/daemon-operations.md", "owned sources/admissions", "STATE-03.C-01", "STATE-03.B-01")]:
            with self.subTest(source=name):
                self.assert_scope(name, phrase, changed, same)

    def test_missing_or_unreviewed_target_never_silently_supplies_a_definition(self):
        for name, old, new in [
                (_card("SMB-01"), "| Deadline expires |", "| Additional phase | New obligation | Repeat |\n| Deadline expires |"),
                (_card("SMB-02"), "| After rename |", "| Additional phase | New obligation |\n| After rename |"),
                (_card("SMB-02"), "- Count from the earliest", "- New alarm threshold.\n- Count from the earliest"),
                (_card("SMB-02"), "### Recovery by phase", "### Recovery by phase\n\nAnother procedure."),
                (_card("SMB-03"), "- L is at most", "- Another ceiling applies.\n- L is at most"),
                (_review("smb-pilot"), "| Timeout, disconnect", "| Other failure | Hold | Inspect |\n| Timeout, disconnect"),
                (_card("SMB-01"), "Operations repeats B-08", "Operations repeats B-09"),
                (_card("SMB-02"), "Repeat B-01–03", "Repeat B-01–04"),
                (_card("SMB-03"), "smb-import-copy-review.md#joint", "smb-import-copy-review.md#decision"),
                (catalog.SEC + "ru/requirements/SD-SMB-01.md", "B-08 отдельными процессами", "B-09 отдельными процессами"),
                (_review("smb-import-copy"), 'id="joint"', "")]:
            with self.subTest(name=name):
                with self.assertRaisesRegex(ValueError, "scenario|reference|anchor|section|plan"):
                    _project(self.docs, name, old, new)
