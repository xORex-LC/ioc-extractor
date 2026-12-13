"""Command line facade shared by the developer targets and GitHub workflows."""
import argparse
from html import escape
import os
import subprocess
import sys

from controls import file_hints, templates
from publication import ACTIONS, apply_batch, canonical, compare, decide, reviewed
from registry import ROOT, catalogs, cards, labels, require
from remote import Reader, RemoteError


def report(lines):
    # Escape dynamic text in job summaries and never emit remote text as workflow commands.
    if os.getenv("GITHUB_STEP_SUMMARY"):
        rendered = "<pre>" + escape("\n".join(lines)) + "</pre>\n"
        require(len(rendered.encode()) < 950000, "Split oversized preview into smaller PRs")
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a") as out:
            out.write(rendered)
    else:
        print("\n".join(lines))


def preview(records, issues, plans, check=False, reconcile=False, changed=None):
    lines, problems = [], []
    for card in records:
        raw = decide(card, issues)
        decision = compare(raw, plans.get(card.key))
        if raw.proposal:
            lines.extend([raw.summary(), canonical(raw.proposal)])
        if decision != raw or not raw.proposal:
            lines.append(decision.summary())
        if changed is not None:
            # Only a new or modified plan may authorize a write on this push.
            if card.key in changed and (not raw.proposal or raw.proposal != changed[card.key]):
                lines.append(f"CONFLICT {card.key} — changed plan does not match preview")
                problems.append(card.key)
        elif (decision.action == "CONFLICT" or (raw.proposal and (reconcile or not decision.proposal))
              or (reconcile and decision.action == "REVIEW" and decision.number)):
            problems.append(card.key)
    for missing in plans.keys() - {c.key for c in records}:
        lines.append(f"CONFLICT {missing} — plan has no card")
        problems.append(missing)
    report(lines)
    if check and problems:
        raise ValueError("Unresolved operations. Inspect the preview.")


def changed_files():
    files = subprocess.check_output(["git", "diff", "--name-only", "-z", "HEAD^1", "HEAD"],
                                    cwd=ROOT).decode().split("\0")
    report(file_hints(files) or ["No extra change hints."])


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("command", choices=["validate", "generate", "check", "templates", "labels",
                                            "preview", "propose", "reconcile",
                                            "hints", "authorize", "sync"])
    parser.add_argument("--id")
    parser.add_argument("--strict", action="store_true")
    args = parser.parse_args()
    action = args.command
    if action == "hints":
        return changed_files()
    if action == "templates":
        templates(ROOT)
        return print("4 forms, chooser and PR template validated")
    if action == "labels":
        current = Reader().labels()
        desired = labels()
        for name, spec in desired.items():
            if current.get(name) != spec:
                print("CHANGE" if name in current else "ADD", name)
        return print("Unmanaged labels preserved. No writes.")
    records = cards() if action == "validate" else catalogs(write=action == "generate")
    if action in ("validate", "generate", "check"):
        return print(f"{action}: {len(records)} bilingual records")
    if action in ("authorize", "sync"):
        from publisher import Writer, changed_plans, push, verify_review
        before, after = push()
        plans = changed_plans(before, after)
        if not plans:
            return report(["No added or modified plans. No writes."])
        if action == "authorize":
            verify_review(Reader(), before, after, plans)
            return
        batch = list(apply_batch(records, plans, Writer(after)))
        report([d.summary() for d in batch])
        require(all(d.action in ("SKIP", "APPLIED") for d in batch), "Unresolved publication")
        return
    issues = Reader().issues()
    if action == "propose":
        require(not os.getenv("GITHUB_ACTIONS"), "Proposal is local only")
        selected = next((c for c in records if c.key == args.id), None)
        require(selected, "Select a valid card ID")
        decision = decide(selected, issues)
        require(decision.action in ACTIONS, decision.summary())
        folder = ROOT / ".github/issue-plans"
        require(not folder.is_symlink(), "Invalid plan path")
        folder.mkdir(exist_ok=True)
        path = folder / f"{selected.key}.json"
        require(not path.is_symlink(), "Invalid plan file")
        path.write_text(canonical(decision.proposal))
        return print(decision.summary(), path.relative_to(ROOT))
    scheduled = action == "reconcile" and os.getenv("GITHUB_EVENT_NAME") != "push"
    changed = None
    if args.strict and os.getenv("GITHUB_EVENT_NAME") == "pull_request":
        from publisher import changed_plans
        changed = changed_plans("HEAD^1", "HEAD")
    preview(records, issues, reviewed(ROOT), args.strict or scheduled, action == "reconcile", changed)
    if changed:
        from publisher import approval
        base, head = subprocess.check_output(["git", "rev-parse", "HEAD^1", "HEAD^2"],
                                             cwd=ROOT, text=True).splitlines()
        report(["After checking the entire plan, the repository owner can submit this PR review:",
                approval(base, head, changed)])


if __name__ == "__main__":
    try:
        main()
    except (OSError, RemoteError, ValueError, KeyError, TypeError, subprocess.SubprocessError) as error:
        print("Check failed:", error if isinstance(error, (ValueError, RemoteError)) else type(error).__name__,
              file=sys.stderr)
        sys.exit(1)
