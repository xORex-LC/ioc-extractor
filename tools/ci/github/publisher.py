"""Activation guard for the isolated publisher. No local write command."""
import json
import os
from pathlib import Path
import re
import subprocess

from remote import REPO, Reader, RemoteError
from registry import ROOT, ID, require
from publication import digest, reviewed


def push():
    event = json.loads(Path(os.environ["GITHUB_EVENT_PATH"]).read_text())
    before = event["before"]
    after = event["after"]
    require(os.environ.get("GITHUB_ACTIONS") == "true"
            and os.environ.get("GITHUB_REPOSITORY") == REPO == event["repository"]["full_name"]
            and os.environ.get("GITHUB_EVENT_NAME") == "push"
            and os.environ.get("GITHUB_REF") == event["ref"] == "refs/heads/main"
            and os.environ.get("GITHUB_REF_PROTECTED") == "true"
            and os.environ.get("GITHUB_SHA") == after and not event["forced"]
            and all(re.fullmatch("[a-f0-9]{40}", s) and int(s, 16) for s in (before, after))
            and os.environ.get("ISSUE_SYNC_REPOSITORY") == REPO
            and os.environ.get("GITHUB_RUN_ATTEMPT") == "1", "Unapproved or replayed push")
    return before, after


def changed_plans(before, after):
    paths = subprocess.check_output(
        ["git", "diff", "--no-renames", "--diff-filter=AM", "--name-only", "-z",
         before, after, "--", ".github/issue-plans/"], cwd=ROOT).decode().split("\0")
    plans = reviewed(ROOT)
    return {k: v for k, v in plans.items() if f".github/issue-plans/{k}.json" in paths}


def approval(before, head, plans):
    return "Approve issue plan " + digest([REPO, before, head, plans])


def verify_owner(reader, pr, before, plans):
    """Only the personal repository owner may authorize the exact preview."""
    owner = pr["base"]["repo"]["owner"]
    require(owner["type"] == "User" and type(owner["id"]) is int and owner["id"] > 0,
            "The personal repository owner must be identified")
    reviews = [r for r in reader._pages(f"pulls/{pr['number']}/reviews")
               if (r.get("user") or {}).get("id") == owner["id"] and r.get("submitted_at")]
    require(reviews, "Missing owner review")
    latest = reviews[-1]
    head = pr["head"]["sha"]
    require(latest["state"] in ("APPROVED", "COMMENTED") and latest["commit_id"] == head
            and latest["submitted_at"] <= pr["merged_at"]
            and (latest.get("body") or "").strip() == approval(before, head, plans),
            "Owner review does not authorize this exact issue plan")


def verify_review(reader, before, after, plans):
    """Bind the plan bytes to the exact PR head, base and latest completed preview job."""
    candidates = [p for p in reader._api(f"commits/{after}/pulls")
                  if p["merged_at"] and p["merge_commit_sha"] == after and p["base"]["ref"] == "main"
                  and p["base"]["repo"]["full_name"] == REPO]
    require(len(candidates) == 1, "Expected one merged PR")
    pr = candidates[0]
    head = pr["head"]["sha"]
    require(re.fullmatch("[0-9a-f]{40}", head), "Invalid PR identity")
    runs = reader._api("actions/workflows/contribution-checks.yml/runs?"
                       f"event=pull_request&head_sha={head}&per_page=100")["workflow_runs"]
    # GitHub can remove the run's pull_requests association on merge.
    # Never fall back to an older success if the newest attempt lacks evidence.
    matching = [r for r in runs if r["head_sha"] == head and r["event"] == "pull_request"]
    require(matching, "No preview for merged revision")
    latest = max(matching, key=lambda row: row["id"])
    if latest["pull_requests"]:
        require(any(p["number"] == pr["number"] and p["base"]["sha"] == before
                    and p["head"]["sha"] == head for p in latest["pull_requests"]),
                "Conflicting pull request association")
    jobs = reader._api(f"actions/runs/{latest['id']}/attempts/{latest['run_attempt']}/jobs?per_page=100")["jobs"]
    for name in ("known-issues-validation", "known-issues-preview"):
        selected = [j for j in jobs if j["name"] == name]
        require(len(selected) == 1 and selected[0]["conclusion"] == "success"
                and selected[0]["head_sha"] == head, "Preview missing, stale or unsuccessful")
        if name == "known-issues-preview":
            identity = f"Preview PR {pr['number']} base {before}"
            steps = [step["conclusion"] for step in selected[0]["steps"] if step["name"] == identity]
            require(steps == ["success"], "Missing exact preview step for this PR and base")
    for key in plans:
        require(ID.fullmatch(key), "Invalid ID")
        path = f".github/issue-plans/{key}.json"
        identity = reader._api(f"contents/{path}?ref={head}")["sha"]
        actual = subprocess.check_output(["git", "rev-parse", f"{after}:{path}"], cwd=ROOT, text=True).strip()
        require(identity == actual, "Plan changed after preview")
    verify_owner(reader, pr, before, plans)


class Writer(Reader):
    def __init__(self, expected_head):
        super().__init__(budget=480)
        self.head = expected_head

    def verify_head(self):
        if self._api("git/ref/heads/main")["object"]["sha"] != self.head:
            raise RemoteError("Stale push")

    def create(self, data):
        return self._api("issues", "POST", data)

    def update(self, number, patch):
        require(type(number) is int and number > 0, "Invalid issue ID")
        return self._api(f"issues/{number}", "PATCH", patch)
