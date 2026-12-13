"""Pure publication decisions and replay-safe application against a repository port."""
from dataclasses import dataclass
import hashlib
import json
import time

from registry import AUTO, MARKER, REPO, ID, TERMINAL, require
from remote import RemoteError

ACTIONS = {"CREATE", "UPDATE", "CLOSE"}
BOT_ID = 41898282
END = "<!-- /ioc-extractor -->"


def canonical(value):
    return json.dumps(value, ensure_ascii=False, sort_keys=True, indent=2, allow_nan=False) + "\n"


def digest(value):
    return hashlib.sha256(canonical(value).encode()).hexdigest()


@dataclass(frozen=True)
class Decision:
    key: str
    action: str
    reason: str
    number: int | None = None
    proposal: dict | None = None

    def summary(self):
        target = f" #{self.number}" if self.number else ""
        return f"{self.action} {self.key}{target} — {self.reason}"


def version(issue):
    """Fingerprint the entire text, including human additions, without copying it to logs."""
    return digest({k: issue.get(k) for k in ("id", "number", "state", "state_reason", "title", "body")})


def managed_block(key, title, body, state):
    checksum = digest([key, title, body, state])
    return f"{MARKER}{key} {checksum} -->\n{body}\n{END}"


def decide(card, issues):
    key, policy = card.key, card.github
    number = policy.get("number")
    issue = issues.get(number)
    closing = card.state in TERMINAL
    state = "closed" if closing else "open"
    kind = card.meta["type"]

    def result(action, reason, plan=None):
        return Decision(key, action, reason, number, plan)

    if policy["management"] == "linked":
        if not issue or "pull_request" in issue or issue["state"] != state:
            return result("CONFLICT", "Linked issue missing or state differs. Maintainer review only.")
        return result("SKIP", "User report. Read only.")
    if policy["publication"] == "exclude":
        return result("SKIP", "Excluded by card.")
    if kind == "security" and not (policy.get("disclosure") and policy["publication"] == "include"):
        return result("REVIEW", "Separate disclosure decision required.")
    if policy["publication"] == "auto" and kind not in AUTO:
        return result("REVIEW", "Category needs an explicit publication decision.")

    prefix = MARKER + key + " "
    matches = [i for i in issues.values() if prefix in (i.get("body") or "")]
    if len(matches) > 1:
        return result("CONFLICT", "Non-unique marker.")
    if matches and not number:
        number = matches[0]["number"]
        issue = matches[0]
    if number and (not matches or not issue or matches[0]["number"] != number):
        return result("CONFLICT", "Binding or marker missing.")
    if not issue and (closing or card.state == "deferred"):
        return result("SKIP", "No initial publication for deferred or archived work.")

    title, summary = card.public_text()
    block = managed_block(key, title, summary, state)
    action = "CREATE"
    expected = None
    reason = "completed" if card.state == "closed" else "not_planned"
    if issue:
        author = issue.get("user") or {}
        if ("pull_request" in issue or author.get("id") != BOT_ID
                or author.get("login") != "github-actions[bot]" or author.get("type") != "Bot"):
            return result("CONFLICT", "Unverified publisher.")
        body = issue["body"]
        if body.count(MARKER) != 1 or body.count(END) != 1 or not body.startswith(prefix):
            return result("CONFLICT", "Ambiguous managed region.")
        original, _, _ = body.partition(END)
        original += END
        content = original.partition(" -->\n")[2].removesuffix("\n" + END)
        if original != managed_block(key, issue["title"], content, issue["state"]):
            return result("CONFLICT", "Manual edit to managed content or state.")
        if original == block and issue["title"] == title and issue["state"] == state:
            if closing and issue.get("state_reason") != reason:
                return result("CONFLICT", "Closure reason changed.")
            if not policy.get("number"):
                return result("REVIEW", "Record the verified number before future updates.")
            return result("SKIP", "Already applied.")
        if not policy.get("number"):
            return result("CONFLICT", "Confirm the issue number before editing.")
        if issue["state"] != "open":
            return result("CONFLICT", "Reopening or altering closed work requires review.")
        expected = version(issue)
        action = "CLOSE" if closing else "UPDATE"

    desired = {"title": title, "body": block}
    if action == "CLOSE":
        desired.update(state="closed", state_reason=reason)
    plan = {"repository": REPO, "id": key, "action": action, "number": number,
            "expected": expected, "desired": desired, "sha256": digest(desired)}
    return result(action, "Review the proposed operation.", plan)


def parse_plan(raw):
    def unique(pairs):
        data = dict(pairs)
        require(len(data) == len(pairs), "Duplicate plan field")
        return data
    data = json.loads(raw, object_pairs_hook=unique)
    require(isinstance(data, dict) and raw == canonical(data), "Non-canonical issue plan")
    return data


def reviewed(root):
    folder = root / ".github/issue-plans"
    require(not folder.is_symlink(), "Invalid plan directory")
    result = {}
    for path in folder.glob("*.json"):
        require(not path.is_symlink() and path.stat().st_size <= 300000, "Invalid plan file")
        data = parse_plan(path.read_text())
        require(ID.fullmatch(path.stem) and data.get("id") == path.stem, "Plan ID mismatch")
        result[path.stem] = data
    return result


def compare(decision, plan):
    if decision.action in ACTIONS and plan != decision.proposal:
        return Decision(decision.key, "REVIEW", "Plan absent or stale.", decision.number)
    return decision


def apply_one(card, plan, remote):
    """Re-read before each change. Never execute a payload supplied by a PR."""
    issues = remote.issues()
    decision = compare(decide(card, issues), plan)
    if decision.action not in ACTIONS:
        return decision
    patch = dict(decision.proposal["desired"])
    number = decision.number
    if number:
        # Keep everything after the owned region. Never send labels, comments or assignees.
        patch["body"] += issues[number]["body"].partition(END)[2]
    remote.verify_head()
    try:
        receipt = remote.update(number, patch) if number else remote.create(patch)
    except RemoteError:
        # A lost response does not imply failure. Reconcile by reading only.
        receipt = None
    return confirm_write(card, remote, issues, decision, receipt)


def confirm_write(card, remote, previous, decision, receipt):
    """Allow a lagging list response, never another mutation. Stop on contradictory evidence."""
    bound = decision.number
    target = bound
    if receipt is not None:
        target = receipt.get("number") if isinstance(receipt, dict) else None
        if (type(target) is not int or target < 1 or (bound and target != bound)
                or (not bound and target in previous) or type(receipt.get("id")) is not int):
            return Decision(card.key, "CONFLICT", "Unexpected write identity.", bound)
    for delay in (0, 1, 3, 6):
        if delay:
            time.sleep(delay)
        fresh = remote.issues()
        result = decide(card, fresh)
        if result.action == "CONFLICT":
            return result
        if result.proposal == decision.proposal:
            # The inventory still shows the exact pre-write version or lacks the new issue.
            continue
        if (result.action == "SKIP" or (result.action == "REVIEW" and not bound and result.number)):
            observed = fresh[result.number]
            if ((target and result.number != target) or (not bound and result.number in previous)
                    or (bound and observed["id"] != previous[bound]["id"])
                    or (receipt is not None and observed["id"] != receipt["id"])):
                return Decision(card.key, "CONFLICT", "Unexpected observed identity.", target)
            return Decision(card.key, "APPLIED", result.reason, result.number)
        break
    return Decision(card.key, "CONFLICT", "Unknown write outcome. Reconcile manually.", target)


def apply_batch(records, plans, remote):
    """A malformed global input fails before entry. Isolate individual remote conflicts."""
    by_key = {card.key: card for card in records}
    for key, plan in sorted(plans.items()):
        if key not in by_key:
            yield Decision(key, "CONFLICT", "Missing card.")
            continue
        try:
            yield apply_one(by_key[key], plan, remote)
        except RemoteError:
            yield Decision(key, "CONFLICT", "Cannot establish current state. Reconcile before retry.")
