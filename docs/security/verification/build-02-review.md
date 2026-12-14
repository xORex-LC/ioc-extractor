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

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL · RISK-BUILD-21**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
