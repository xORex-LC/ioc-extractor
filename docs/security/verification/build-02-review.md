# SD-BUILD-02 · CI authority and report handoff

[Русская версия](../ru/verification/build-02-review.md) · [SD-BUILD-02](../requirements/SD-BUILD-02.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#build-02)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Repository and CI owners

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#build-02) · [THREAT-REGISTER](../THREAT-REGISTER.md#build-02) · [RISK-REGISTER](../RISK-REGISTER.md#build-02)

4–6 · [Design options](../requirements/SD-BUILD-02.md#owners) · [Recovery](../requirements/SD-BUILD-02.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

ci.yml defaults to contents read. Separate coverage-reporting has id-token write for Codecov. Local verification and combined library consumer checks supply distinct evidence. Repository files describe intended rules only.

[ci.yml](../../../.github/workflows/ci.yml), [test-pilots.yml](../../../.github/workflows/test-pilots.yml), [codecov.sh](../../../tools/ci/codecov.sh), [branch-ruleset.json](../../../.github/repository-controls/branch-ruleset.json), [tag-ruleset.json](../../../.github/repository-controls/tag-ruleset.json)

Shell fixtures check coverage commands and informational settings. CI owner must compare actual PR permissions, repository rules and run identities.

[tools-contract-test.sh](../../../tools/tests/tools-contract-test.sh)

**FIND-BUILD-21** · Medium · Repository and CI owners · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#build-02) · [Return criteria](../requirements/SD-BUILD-02.md#acceptance)

<a id="g09"></a>
### G09 · Which checks are required?

2026-12-14 · `440b1d51` · SI-2 · In ci.yml the reporting job alone requests OIDC write access. The other jobs declare read-only contents access. In 16 local combinations of success, failure, cancellation and skip, the actual consumer gate command passed only two successes together. It consumes the two results from that run. It does not select a commit or verify report origin.

Read-only GitHub inspection found strict checks from GitHub Actions for `build`, `packaging-contracts` and `doc-links` on main and the release branch. Classic protection on `release-0.3.0` also required `pmd-source-policy` and `library-consumer`. Do not extrapolate these two checks to every protected branch. The tag ruleset covered application and seven library patterns and had a bypass entry.

Push and pull request queries returned no runs for this SHA. Repository owners must verify effective job credentials, bypass authority, the exact workflow and commit, and missing or stale results on a protected change. Review [release authority](build-04-review.md#g09) separately.

<a id="residual"></a>
### BLD2 · Which revision did the checks cover?

2026-12-14 · `440b1d51` · SI-2 · B-01, B-02 and C-01, partial. GitHub returned no run for this HEAD. A read-only check confirmed the [G09](#g09) branch differences. The default token is read-only and the repository requires action SHA pins. All 56 direct action references in CI, test pilots, release and library publication used full commit IDs. Pinning does not review action behavior.

In [PR run 49087880313](https://github.com/xORex-LC/ioc-extractor/actions/runs/49087880313) the five check names sampled across the two branch policies had successful results from app 15368 for head `bf6ba5e3`. The documentation and Codecov jobs checked out `1aa6b73c`, a merge of `b98072e2` and that head. Record both identities. The sampled token summaries for documentation, consumer aggregation and Codecov showed read access to contents and metadata. OIDC is a separate [reporting permission](../../../.github/workflows/ci.yml#L87). These summaries do not establish token issuance or audience.

A local comparator rejected stale, absent, duplicate, foreign and unsuccessful check records and added write permissions on test jobs. The actual [consumer command](../../../.github/workflows/ci.yml#L256) passed only two successes together in 25 combinations including empty values. The comparator is outside CI. [GitHub branch checks](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-protected-branches/about-protected-branches) can accept skipped or neutral results.

**RISK-BUILD-21 stays High.** CI owners should verify the intended workflow, application, event, attempt, checked-out revision and mandatory job conclusions together. Separate advisory telemetry from required evidence. FIND-BUILD-21 remains open for effective authority and negative enforcement on protected changes. Repeat after policy, trigger or credential changes.

<a id="policy-change"></a>
### B-03 · Authority to change checks

2026-12-14 · `440b1d51` · **FIND-BUILD-23 · Medium · Confirmed** provider
configuration gap. [Build jobs](../../../.github/workflows/ci.yml#L20)
execute checkout logic. GitHub API read-back of ruleset 27737840 and main
protection found strict GitHub Actions contexts and zero required approving
reviews. Neither required code-owner nor last-push approval. This leaves
independent policy review to governance. No improper merge observed.
C-01 and real enforcement of the proposed delta review remain unverified.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · RISK-BUILD-21**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
