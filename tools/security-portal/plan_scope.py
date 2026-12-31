"""Resolve references that supply actual test conditions, in the reviewed plan edition.

Only the primary documents supply the actions. A citation of a prior assessment,
finding or measurement does not incorporate its outcome into a new plan.
"""
from collections import defaultdict
import hashlib
import json
import re

import review_sections


_GUIDE = "docs/guides/daemon-operations.md"
GUIDE_HEADINGS = {
    _GUIDE: "## Backup and recovery",
    "docs/guides/ru/daemon-operations.md": "## Резервное копирование и восстановление"
}

# Keys and targets omit the common SD- prefix. Changes to a reference require
# checking the role of the new target before it can be used in a comparison.
_CALLS = {
    "SMB-01.B-12": "SMB-01.B-09",
    "SMB-01.C-03": "SMB-01.B-08",
    "SMB-01.C-04": "SMB-01.B-10 SMB-01.B-11",
    "SMB-02.B-01": "SMB-03.B-02",
    "SMB-02.B-05": "CSV-04.B-03",
    "SMB-02.C-02": "SMB-02.B-01 SMB-02.B-02 SMB-02.B-03 SMB-02.B-06",
    "SMB-03.B-04": "SMB-02.B-03",
    "SMB-03.C-02": "SMB-03.B-05",
    "STATE-02.C-01": "STATE-02.B-01"
}

# Some B rows end with a separate instruction to operations for C-01. It
# qualifies C, without making the earlier local fixture a deployment test.
_FOLLOW_UP = {"BUILD-02", "DOC-04", "OPS-04", "OPS-06", "OUT-04"}
_QUEUE = "smb-import-queue"
_LINKS = {
    "SMB-02.B-01": ("smb-import-copy#joint",),
    "SMB-02.B-04": (_QUEUE + "#receipt",),
    "SMB-02.B-05": ("SD-CSV-04.md#acceptance",),
    "SMB-02.B-07": tuple(_QUEUE + "#" + section for section in
                          ("first-insert", "supplier-time", "historical-replay", "missing-time", "expired-replay")),
    "SMB-03.B-02": ("smb-import-copy#joint",),
    "SMB-03.B-05": ("smb-pilot#shared", "smb-pilot#g06"),
    "STATE-03.C-01": ("../../guides/daemon-operations.md#backup-and-recovery",),
    "OPS-03.B-03": ("ops-03#g05",),
    "OUT-03.B-03": ("out-03#g05",),
    # These are references to prior observations, not required scenarios.
    "OPS-01.C-01": ("ops-01#g08",),
    "STATE-01.B-01": ("state-01#g07",)
}


def _require(ok):
    if not ok:
        raise ValueError("Missing or unreviewed scenario reference")


def _references(operation, text):
    for owner, case, last in re.findall(r"\b(?:SD-([A-Z]+-\d\d) )?([ABC]-\d\d)(?:–(\d\d))?\b", text):
        start = int(case[-2:])
        end = int(last) if last else start
        _require(start <= end)
        for index in range(start, end + 1):
            yield f"{owner or operation}.{case[:2]}{index:02}"


def check_references(key, text, translated):
    """Match the complete case list and the actual Markdown targets, including in translations."""
    short = key.removeprefix("SD-")
    operation, case = short.split(".")
    calls = _CALLS.get(short, "").split()
    if case == "B-03" and operation in _FOLLOW_UP:
        calls = [operation + ".C-01"]
    links = []
    for address in _LINKS.get(short, ()):
        name, fragment = address.split("#")
        if not name.endswith(".md"):
            name = f"../verification/{name}-review.md"
        links.append(name + "#" + fragment)
    for i, body in enumerate((text, translated)):
        _require(list(_references(operation, body)) == calls)
        expected = [("../" + link if i and link.startswith("../../guides/") else link) for link in links]
        _require(re.findall(r"\]\(([^)]+)\)", body) == expected)


def calls(case, target):
    """Only explicit calls in a validated, bilingual plan can point to another case's experiment."""
    return target.removeprefix("SD-") in _CALLS.get(case.removeprefix("SD-"), "").split()


# A review mixes instructions with earlier results. Start at the named
# instruction and stop *through* the indicated last sentence. A change to
# commentary before or after it must not change a comparable procedure.
# An empty last locator denotes a complete procedure or table.
_SHARED = "SMB-01.B-06 SMB-03.B-05"
_SCHEDULE = "SMB-02.B-02 SMB-02.B-03 SMB-02.B-06"
_REJECTION = "SMB-02.A-02 SMB-02.B-01 SMB-02.B-04"
_PROCEDURES = (
    ("SMB-03.B-02", "smb-import-copy", "joint", "Use A1 claimed", ""),
    ("SMB-03.B-04 SMB-03.C-02", "smb-import-copy", "residual", "Before [B-04 and C-02]", "can close,"),
    ("SMB-03.C-02", "smb-import-copy", "fixture", "Use a dedicated empty target", ""),
    (_SHARED, "smb-pilot", "shared", "1. Use distinct fixtures", ""),
    (_SHARED, "smb-pilot", "g06", "Measure queue wait", "cancellation signal"),
    (_SHARED, "smb-pilot", "g06", "Require shared accounting per volume", "Count surviving partials"),
    ("SMB-03.C-02", "smb-pilot", "g06", "Verify effective settings", "on the target"),
    (_SHARED, "coverage", "g06", "Run S1 B-06 and S3 B-05 together", "Assess current global FIFO"),
    ("SMB-02.B-04 SMB-02.B-08", _QUEUE, "receipt",
     "| Observation | Required response |", "Verify the same invariants"),
    ("SMB-02.A-02 SMB-02.A-03 SMB-02.B-02", _QUEUE, "classification",
     "verify A-02, A-03 and B-02", "Record the classification"),
    (_REJECTION, _QUEUE, "rejection", "For a registered head", "Check one original"),
    ("SMB-02.B-05", _QUEUE, "replay", "Verify both", "in B-05,"),
    ("SMB-02.B-07", _QUEUE, "first-insert", "**B-07", "Test observations on"),
    ("SMB-02.B-07", _QUEUE, "supplier-time", "**B-07", "Verify the same lifecycle"),
    ("SMB-02.B-07", _QUEUE, "historical-replay", "**B-07", "A technical retry of that replay"),
    ("SMB-02.B-07", _QUEUE, "expired-replay", "**B-07", "Keep earlier slices"),
    ("SMB-02.B-07", _QUEUE, "missing-time", "**B-07", "Separately admit a fresh delivery"),
    (_SCHEDULE, _QUEUE, "scheduling", "Under sustained load", "T governs notification"),
    (_SCHEDULE, _QUEUE, "scheduling", "For [B-02, B-03, B-06 and C-02]", "A scheduling attempt"),
    ("SMB-02.A-03 SMB-02.C-02", _QUEUE, "escalation", "For A-03 and C-02", "Check resolution"),
    ("SMB-02.B-05", _QUEUE, "escalation", "B-05 covers status", "with and without"),
    ("OPS-03.B-03 OPS-03.C-01", "ops-03", "g05", "For B-03 and C-01", "Verify role-restricted diagnostics"),
    ("OUT-03.B-03 OUT-03.C-01", "out-03", "g05", "**Proposed B-03 and C-01.", "Test with"),
    ("OPS-07.B-01", "ops-07", "installer-recovery", "For B-01 independently", "Confirm the"),
    ("LIB-01.C-01", "lib-01", "restart", "Use the [P6 ledger", "Qualify the published combination"),
)


def _procedure(documents, name, anchor, start, last):
    text = documents[f"docs/security/verification/{name}-review.md"]
    section = (review_sections.anchored_note(text, anchor) if anchor == "fixture" else
               review_sections.section(text, anchor).split('\n<a id="', 1)[0])
    _require(section.count(start) == 1)
    result = section[section.index(start):]
    if last:
        _require(result.count(last) == 1)
        offset = result.index(last) + len(last)
        end = re.search(r"\.(?=\s|$)", result[offset:])
        _require(end)
        result = result[:offset + end.end()]
    return " ".join(result.split())


def _digest(terms):
    return hashlib.sha256(json.dumps(terms, ensure_ascii=False).encode()).hexdigest()


def common_condition(operation, anchor, paragraph):
    """Keep obligations apart from editorial notes on agreement, priority and draft status."""
    if operation == "SD-BUILD-05" and anchor == "failure":
        # A report about prior qualification sits between two instructions.
        # Keep new requirements in either sentence or in a changed policy.
        return " ".join(line for line in re.split(r"(?<=\.)\s+", paragraph)
                        if not re.fullmatch(r"Qualification (?:remains|is(?: still)?) "
                                            r"(?:open|pending|closed|complete) (?:on|for) [^.]+\.", line))
    if anchor == "requirements":
        for owner, start, end in (
                ("SD-SMB-01", "All nine clauses ", "\nThe grouping "),
                ("SD-SMB-02", "Every registered delivery ", " The owner agreed to .1"),
                ("SD-SMB-03", "Bound discovery and materialization ", " All clauses are ")):
            if operation == owner and paragraph.startswith(start):
                _require(paragraph.count(end) == 1)
                return paragraph.partition(end)[0]
    return paragraph


def _size_conditions(nodes, terms, select):
    """Split the listing, transfer and shared storage parts of the two sizing policies."""
    fetch, _ = _SHARED.split()
    budget = select(1, "requirements", (
        review_sections.Span("B is the lesser", stop="The 4,096-entry listing limit"),
        review_sections.Span("Workspace accounting", start="Workspace accounting")))
    listing = select(1, "requirements", review_sections.Span(
        "The 4,096-entry listing limit", start="The 4,096-entry listing limit", stop="Workspace accounting"))
    for key, node in nodes.items():
        if key.startswith("SMB-01."):
            terms[key].append(budget)
            if node["kind"] == "Case" and key != fetch:
                terms[key].append(listing)

    # The proposal puts the listing deadline S between the clock definition
    # and the copy timers E and I. The final sizing and approval text is shared.
    clock = select(3, "requirements", "- Proposed S, E and I")
    shared, listing_time, copy_time, timing = re.split(
        r"(?<=\. )(?=S starts |E and I start |Size S and I )", clock)
    # The margin and unit are common. The maximum gap for listing
    # determines S, the maximum gap for reading determines I.
    limits = re.fullmatch(r"(Size S and I from .*?supported) (.+?) and (.+?) (gaps .+)", timing)
    _require(limits)
    units, scan_gap, read_gap, margin = limits.groups()
    scan = (select(3, "requirements", "- L is at most"), shared, listing_time, units, scan_gap, margin)
    transfer = (select(3, "requirements", ("- M is the validated", "- For each volume let C")),
                shared, copy_time, units, read_gap, margin)
    for key in nodes:
        if not key.startswith("SMB-03."):
            continue
        scan_only = key in {"SMB-03.1", "SMB-03.2", "SMB-03.A-01", "SMB-03.A-02", "SMB-03.B-01"}
        if scan_only or key == "SMB-03.C-01":
            terms[key].extend(scan)
        if not scan_only:
            terms[key].extend(transfer)


def _fetch_recovery(terms, select):
    """Keep distinct publication, changing content and transfer failures separate."""
    for selector, cases in (
            ("| Parser unavailable or no reservation available", "A-09 B-03 B-06 B-07"),
            ("| Reservation I/O failure before admission", "A-09 B-03 B-07"),
            ("| Declared or actual single-attempt size", "A-01 A-02 A-03 A-04 B-01 B-05 B-07 B-12"),
            ("| Cumulative retry bytes", "A-06 B-02 B-07 B-12"),
            ("| Deadline expires", "A-07 A-08 B-02 B-06 B-07 B-12 C-01 C-02"),
            ("| Final size differs", "A-05 B-02 B-07 B-12 C-02"),
            ("| Name occupied", "B-08 B-09 B-10 B-11 B-12"),
            ("| Inconsistent or interrupted version", "B-10 B-11 B-12"),
            ("| Crash before move", "A-10 B-04 B-06 B-09 B-12"),
            ("| Move completed before FETCHED", "B-09 B-12")):
        response = select(1, "failure", selector)
        for case in cases.split():
            terms["SMB-01." + case].append(response)


def _joint_exercise(nodes, terms, cases, obligations):
    """Unify the setup and duties of both participants before resolving repeat calls.

    An instruction from either participant changes the exercise for both.
    No outcome, implementation note or evaluation of a past run flows here.
    """
    keys = cases.split()
    common = []
    for key in keys:
        case = nodes[key]
        common.extend((case["operationScope"], case.get("profileSource", case.get("profile")),
                       case["body"], *terms[key]))
    common.extend(nodes[key]["conditionText"] for key in obligations.split())
    for key in keys:
        terms[key] = list(dict.fromkeys(common))


def _check_routes(section, handoff, selected):
    """Review new phases and parameters before omitting them from a definition."""
    for index in (1, 2, 3):
        for block in section(index, "failure").split("\n\n"):
            if block.startswith("|"):
                for line in block.splitlines()[2:]:
                    _require(" ".join(line.split()) in selected)
    recovery = section(2, "failure").split("### Recovery by phase", 1)[1].split('<a id="replay">', 1)[0]
    for block in recovery.strip().split("\n\n"):
        if block.startswith("- "):
            for entry in re.split(r"\n(?=- )", block):
                _require(" ".join(entry.split()) in selected)
        else:
            _require(block.startswith(("| Phase |", "[Agreed notification rule for .6]")))
    for entry in section(3, "requirements").splitlines():
        if entry.startswith("- "):
            _require(" ".join(entry.split()) in selected)
    for line in handoff.splitlines():
        if line.startswith("| ") and not line.startswith("| Evidence |"):
            _require(line.startswith(("| Valid candidate,", "| Confirmed permanent excess",
                                      "| Different length,", "| Timeout, disconnect")))


def _queue_recovery(documents, terms, select):
    """Attach the failure class, phase and notification rules before composing joint tests."""
    for cases, selectors in (
            ("B-02 B-03 C-01", ("| Before rename |", "| After rename |")),
            ("A-02 B-01 B-02 B-03 C-01", ("| Ownership conflict at claim",)),
            ("B-01 B-02 B-03 B-04 B-05 B-08", ("| Disconnect or unavailable storage |",)),
            ("A-03 B-01 B-02 B-03", ("| Temporary |",)),
            ("A-02 B-01 B-02 B-03 B-04 B-08", ("| Uncertain |", "A timeout after a move or write"))):
        response = select(2, "failure", selectors)
        for case in cases.split():
            terms["SMB-02." + case].append(response)

    queue = documents["docs/security/verification/smb-import-queue-review.md"]
    ownership = review_sections.section(queue, "ownership")
    for cases, selectors in (
            ("B-02 C-01", ("| Only the original candidate",)),
            ("B-01 B-02 B-03 B-04 C-01", ("| Only the expected private object",)),
            ("B-01 B-02", ("| The server is unavailable or the rename result is unknown",)),
            ("A-02 B-01 B-03 C-01", ("| Both objects exist", "Once a conflict is recorded"))):
        response = review_sections.excerpt(ownership, selectors, "claim recovery")
        for case in cases.split():
            terms["SMB-02." + case].append(" ".join(response.split()))

    # B-04 and its migration equivalent exercise the complete receipt matrix.
    # B-07 recovers an already committed operation only. Its replay must
    # check identity and finish outstanding effects exactly once.
    commit = select(2, "failure", "| [Commit recovery (.5)]")
    for case in ("B-04", "B-08"):
        terms["SMB-02." + case].append(commit)
    matching, rest = re.split(r"(?<=\.)\s+", commit.split("|")[2].strip(), maxsplit=1)
    _require(matching.startswith("With a matching receipt ") and rest.startswith("If the receipt store "))
    identity = review_sections.excerpt(review_sections.section(queue, "receipt"), (
        "| PROMOTING, matching receipt |", review_sections.Span(
            "Check the delivery ID", stop="Only an explicitly authorized replay")), "matching receipt")
    terms["SMB-02.B-07"].extend((matching, " ".join(identity.split())))


def _notifications(documents, terms, select):
    """Match each alarm to the failure that the scenario actually injects."""
    delivery = select(2, "failure", ("- For temporary SMB", "- Count from the earliest", "- Expiry of T"))
    guidance = _procedure(documents, _QUEUE, "escalation", "Track the oldest unresolved failure",
                          "Operations independently monitors")
    delayed, signal, tail = guidance.partition("Signal ")
    immediate, follow, monitoring = tail.partition("Other eligible sources")
    _require(delayed and signal and follow and monitoring)
    # Receipt recovery covers an unavailable store in B-04 and at cutover
    # in B-08. Both need the continuing outage timer, independently of the
    # immediate alarm for a contradictory receipt in the same experiment.
    timed = {*_SHARED.split(), "SMB-02.6", "SMB-02.A-03", "SMB-02.B-01", "SMB-02.B-02",
             "SMB-02.B-03", "SMB-02.B-04", "SMB-02.B-05", "SMB-02.B-06", "SMB-02.B-08", "SMB-02.C-02"}
    for key in timed:
        terms[key].extend((delivery, delayed.strip()))
    reporting = timed.copy()

    # The card and review each put all three triggers in one sentence.
    # B-08 exercises conflicting receipts. B-04 additionally covers rejection.
    # A-03 and C-02 explicitly exercise the complete set of exceptions.
    for sentence in (select(2, "failure", "- Notify operations immediately"), signal + immediate.strip()):
        _require(re.findall(r"\(\.(\d+)\)", sentence) == ["2", "4", "5"])
        parts = re.fullmatch(r"(- Notify operations immediately on |Signal )(.+? \(\.2\)), "
                             r"(.+? \(\.4\))(?:, or | and )(.+? \(\.5\))(.+)", sentence)
        _require(parts)
        start, ownership, rejection, receipt, end = parts.groups()
        for cases, triggers in (
                ("A-03 C-02", (ownership, rejection, receipt)),
                ("A-02 B-01", (ownership, rejection)),
                ("B-03", (ownership,)),
                ("B-04", (rejection, receipt)),
                ("B-08", (receipt,))):
            for case in cases.split():
                key = "SMB-02." + case
                reporting.add(key)
                terms[key].extend((start, *triggers, end))

    # Both kinds of alert carry safe identifiers, a reason and the age.
    for key in reporting:
        terms[key].append(follow + monitoring)


def _shared_controls(nodes, documents, terms):
    """Resolve the other participant's part of a joint exercise without importing its whole plan."""
    def section(index, anchor):
        return review_sections.section(documents[f"docs/security/requirements/SD-SMB-0{index}.md"], anchor)

    selected = set()

    def select(index, anchor, selectors):
        text = review_sections.excerpt(section(index, anchor), selectors, f"SD-SMB-0{index}")
        selected.update(" ".join(line.split()) for line in text.splitlines())
        return " ".join(text.split())

    _size_conditions(nodes, terms, select)
    _fetch_recovery(terms, select)
    # A queue profile does not make an exercise with two valid copies a
    # rejection test. Keep permanent excess separate from transient shortage.
    queue = nodes["SMB-02"]
    queue_profile = (" ".join(queue["body"].partition("\n")[2].split()),
                     queue.get("profileSource", queue.get("profile")))
    shortage = select(2, "failure", ("| Resource shortage |",))
    disposition = select(2, "failure", (
        "| Permanent |", "| Before rename |", "| After rename |", "| [Early rejection on local or SMB input"))
    terms["SMB-02.A-03"].append(shortage)
    fetch, copy = _SHARED.split()
    # Admission and recovery share a row with scanning and the quarantine
    # exception. Keep both sides of that exception for ordinary copies.
    admission = select(3, "failure", ("| Scan or admission |",))
    clauses = re.split(r"(?<=\.)\s+", admission.split("|")[2].strip())
    _require(len(clauses) == 4 and clauses[2].startswith("A [quarantine-only"))
    recovery = select(3, "failure", (review_sections.Span("Disconnect, timeout", start="Disconnect, timeout"),
                                     "| Restart |"))
    handoff = review_sections.section(documents["docs/security/verification/smb-pilot-review.md"], "handoff")
    capacity = review_sections.excerpt(handoff, (
        "A delivery ID and sequence survive", "| Valid candidate, insufficient copy capacity",
        "| Timeout, disconnect or failed cleanup"), "shared capacity")
    for key in (fetch, "SMB-03.A-05", "SMB-03.B-03", copy):
        terms[key].extend((shortage, clauses[1], clauses[3], recovery, " ".join(capacity.split())))
    for key in ("SMB-03.A-01", "SMB-03.A-02", "SMB-03.B-01", "SMB-03.C-01"):
        terms[key].append(clauses[0])
    timeout = review_sections.excerpt(handoff, "| Timeout, disconnect or failed cleanup", "copy timeout")
    for key in ("SMB-03.A-04", "SMB-03.C-01"):
        terms[key].extend((recovery, timeout))
    transfer = select(3, "failure", ("| Copy |", "| Restart |"))
    for key in ("SMB-03.A-03", "SMB-03.B-02", "SMB-03.B-04"):
        terms[key].extend((*clauses[1:], transfer, handoff, disposition))
    for key in _REJECTION.split():
        terms[key].extend((handoff, disposition))
    for key, node in nodes.items():
        if key.startswith("SMB-03.") and node["kind"] == "Case":
            terms[key].extend(queue_profile)
    _queue_recovery(documents, terms, select)
    _notifications(documents, terms, select)
    terms["SMB-02.B-01"].append(shortage)

    # Missing-time replay calls the cleanup part of B-05. Its CLI behaviour
    # and the CSV status exercise are separate from retaining forensic input.
    replay = nodes["SMB-02.B-05"]["body"]
    _require(replay.count("Race cleanup ") == 1)
    terms["SMB-02.B-07"].append(replay[replay.index("Race cleanup "):])
    _check_routes(section, handoff, selected)
    _joint_exercise(nodes, terms, _SHARED,
                    "SMB-01.1 SMB-01.2 SMB-01.3 SMB-01.6 SMB-01.7 SMB-03.3 SMB-03.4 SMB-03.5 SMB-03.7")
    _joint_exercise(nodes, terms, "SMB-02.B-01 SMB-03.B-02",
                    "SMB-02.1 SMB-02.2 SMB-02.3 SMB-02.4 SMB-02.5 SMB-02.6 SMB-03.3 SMB-03.5 SMB-03.6 SMB-03.7")


def _extra_terms(nodes, documents):
    terms = defaultdict(list)
    for targets, name, anchor, start, last in _PROCEDURES:
        condition = _procedure(documents, name, anchor, start, last)
        for key in targets.split():
            terms[key].append(condition)
    for operation in sorted(_FOLLOW_UP):
        row = nodes[operation + ".B-03"]
        parts = re.split(r"(?<=\. )(?=(?:In )?C-01 )", row["body"])
        _require(len(parts) == 2)
        row["conditionText"] = parts[0].strip()
        terms[operation + ".C-01"].append(parts[1])
    terms["STATE-03.C-01"].append(review_sections.unanchored(documents[_GUIDE], GUIDE_HEADINGS[_GUIDE]))
    terms["STATE-02.1"].append(review_sections.section(
        documents["docs/security/requirements/SD-STATE-01.md"], "owners"))
    terms["STATE-01.2"].append(review_sections.section(
        documents["docs/security/requirements/SD-STATE-02.md"], "g01"))
    return terms


# Explicit governing clauses, independent of status, source SHA and results.
_GOVERNING = {
    "CSV-04.2": "SMB-02.7 SMB-02.8",
    "DOC-05.2": "DOC-05.3",
    "SMB-02.B-05": "SMB-02.7",
    "SMB-02.B-07": "SMB-02.7 SMB-02.8",
    "SMB-02.8": "STATE-04.1 OUT-04.1 SMB-02.7 SMB-02.5",
    "STATE-01.2": "SMB-02.5 CSV-03.2",
    "STATE-02.1": "SMB-02.5 CSV-03.2"
}


def include_scenarios(graph):
    """Resolve the acyclic procedure calls after all operations have been read.

    A shared case compares the common scenario and its *checked* subject
    separately. Calling another scenario does not inherit evidence from it.
    """
    nodes = {key[3:]: row for key, row in graph.nodes.items() if key.startswith("SD-")}
    extra = _extra_terms(nodes, graph.documents)
    _shared_controls(nodes, graph.documents, extra)
    # A procedure can both invoke a case and be constrained by another
    # clause. Keep those conditions together whichever is added last.
    dependencies = defaultdict(list)
    for mapping in (_CALLS, _GOVERNING):
        for key, targets in mapping.items():
            dependencies[key].extend(targets.split())
    for key in nodes:
        if key.startswith("CSV-01."):
            dependencies[key].extend(f"SMB-02.{i}" for i in range(1, 7))

    pending, done = set(), set()

    def include(key):
        if key in done:
            return
        _require(key in nodes and key not in pending)
        pending.add(key)
        row = nodes[key]
        terms = [row["operationScope"], *extra.get(key, ())]
        for target in dependencies.get(key, ()):
            include(target)
            ref = nodes[target]
            terms.append([target, ref["operationScope"], ref.get("conditionText", ref["body"]),
                          ref.get("profileSource", ref.get("profile"))])
        if len(terms) > 1:
            row["operationScope"] = _digest(terms)
        pending.remove(key)
        done.add(key)

    for key in sorted(extra.keys() | dependencies.keys()):
        include(key)
