# GitHub issue intake and publication review

[Русская версия](../ru/verification/github-issues-review.md) · [Procedure](../../conventions/github-contribution-convention.md) · [Security policy](../../SECURITY-ENGINEERING.md)

## 1. Impact

13 December 2026, baseline b98072e2. Repository and CI owners. Templates are SI-1.
Reading public metadata and generating catalogs are SI-2. Publishing changes
to a public repository adds write authority and crosses a trust boundary, SI-3.
Scope includes forks, local agents, the default branch, retries and recovery.
No change to the application, release permissions or operator host.

## 2–3. Assets, threats and coverage

Preserve the confidentiality of undisclosed findings, integrity of user reports
and availability of the engineering history. Review the CI boundary in both directions.
Untrusted issues and PRs reach local data and read-only previews. Only the
protected main workflow can reach the publisher, using reviewed repository
code and fresh issue state. Review all callers again when changing credentials,
workflow triggers, dependencies, the label catalog or the source of the plan.

| Scenario | Current estimate and reason | Proposed treatment and remaining uncertainty |
|---|---|---|
| Instructions or a malicious link in issue text | High × High = High. Anyone can submit instructions, and execution could expose a workstation. | Read fixed metadata fields. No external commands from text. Human-requested review only. Inspect local agent handling independently. |
| PR code uses write authority | Low × Critical = High. A privileged workflow change could compromise the project. | Separate read and write jobs. Restrict activation, event, repository and revision. Administrators and approved main code remain trusted. |
| Stale approval or overwritten user work | Medium × High = High. Concurrent edits can invalidate an otherwise valid decision. | Check plans against current state, preserve human text, serialize writes. The API read and update are separate operations. Verify the last-writer race on a disposable target before activation. |
| Duplicate after a lost response | Medium × Medium = Medium. Retries can repeat public notifications. | No blind retries. Inspect identity and resulting state. Stop on uncertainty. |
| Undisclosed finding copied to public Git | Medium × High = High. A single commit is enough for disclosure. | Triage privately before committing. Exclusion from sync does not protect a tracked file. |

## 4–6. Design and review criteria

Check job permissions and the freshness of the evidence.
Use the following proposed acceptance criteria for this change.

| Case | Expected observation |
|---|---|
| A-01 | Reject duplicate keys, aliases, unknown fields, missing translations and unproved closure. Only selected sections enter the English summary. |
| A-02 | The metadata reader excludes PRs and retains previous complete state on failure. No issue body, token, command or attachment is persisted. |
| B-01 | The local and CI plans match. A changed target, missing approval, forged marker, linked issue or stale revision produces no write. Independent records still run. |
| B-02 | Replaying an applied operation preserves discussions, assignment and labels. Ambiguous creation stops for reconciliation. |
| C-01 | Inspect effective permissions and run identity on a separate authorized repository. Exercise create, edit, close, conflict, retry and disabling writes. Verify user issues are unchanged. |

Read-only reporting remains useful without the publisher. A single bidirectional
bot would give user input a route to tracked policy. Keep intake local and
choose a one-way publisher with a reviewed plan. Preserve ordinary build gates.

## 7–8. Verification and limits

On 13 December 2026 the main branch allowed a merge without an approving
review. The publisher separately checks a submitted PR review from the personal
repository owner against the repository, base, head and all changed plans.
[Review procedure](../../../tools/ci/github/README.md#preparing-a-plan).
The local contracts and an isolated CLI simulation covered A-01, A-02, B-01
and B-02 with synthetic operations.

On 13 December 2026, part of C-01 ran against synthetic records in
`xORex-LC/ioc-extractor-ci-pilot` (ID 1494741130, final revision b2d5f28f).
PR 1 exercised read-only checks. Run 49081211523 for PR 3 stopped before
writing when the run lost its PR association. PR 4 recorded the PR number and
base revision in the preview step. After PR 5 the bot created issue 6, but
initial verification could not confirm the result. A separate read found one
copy. PR 7 added identity checks and bounded follow-up reads.

With owner reviews in place, run 49082628469 for PR 8 updated issue 6,
preserved the manual suffix and label and created issue 9. Run 49083128797
for PR 10 closed both. Linked issue 2 remained open and unchanged. Replaying
the PR 5 run with writes disabled skipped publication. Read-only run
49083221438 reported the conflict on issue 2. The write variable was removed.

Overlapping writes from two merges, a human edit between read and update,
interruption during a write and a lost server response remain unverified on
GitHub. A simultaneous edit can still be lost. Inspect issue history after
an interruption. Recheck permissions and workflow code at the target revision.

<a id="decision"></a>
## 9. Decision

Production activation **NOT VERIFIED**. Independent SI-3 review, the remaining
C-01 scenarios and the owner decision are pending.
This review covers only issue automation. No exception,
risk acceptance, merge or release authorization is implied.
