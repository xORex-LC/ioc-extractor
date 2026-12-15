# Risk register

[Coverage review and changes G01–G09](verification/coverage-review.md) · 2026-12-13 · proposals and verification limits.

[Русская версия](ru/RISK-REGISTER.md)

<a id="smb-fetch"></a>
## SMB document fetch

Provisional estimates from the [review](verification/smb-fetch-review.md) on 2026-12-12.
Apply the [likelihood × impact matrix](../conventions/security-engineering-convention.md#risk).
These risks require mitigation. Measured residual risk is unknown. No project
owner approval or [exception](SECURITY-EXCEPTIONS.md) is recorded here.

| Risk and owner | [Threat](THREAT-REGISTER.md#b2) | Current estimate and reason | Mitigation and projected residual |
|---|---|---|---|
| RISK-SMB-01 · intake | THR-SMB-01 | Medium × High = High on a shared volume. A stall is plausible and competing sources can lose capacity. Transfer limits leave listing and inbox backlog under separate accounting. | Mitigate with admission, shared budgets, cancellation and host quotas. Low × High = Medium only after B-03/06 and C-01/02 support recovery on the target. Revisit volume or client changes. |
| RISK-SMB-02 · intake and storage | THR-SMB-02 | Low × Critical = High under private staging. A rejected transfer would have to become visible and pass admission. A false renewal could keep an IOC in a later list used for automatic blocking. | The owner chose mitigation at publication and admission. [B-01 and B-05](requirements/SD-SMB-01.md#acceptance) remain open. Projected residual High. |
| RISK-SMB-03 · landing | THR-SMB-03 | Low × High = Medium with verified writer coordination. Independent concurrent writers can cause loss of another input, Medium × High = High. | 2026-12-13 · The owner chose [exclusive publication per name](requirements/SD-SMB-01.md#history). Coordinate all writers until [OPS-12](../KNOWN-ISSUES.md#ops-12) closes. Reassess after remediation, B-08, B-09 and C-03. No residual risk acceptance. |
| RISK-SMB-04 · intake | THR-SMB-04 | Low × High = Medium. Interruption must coincide with the move-to-ledger interval and later consumption. A repeat observation can affect freshness. | Reconcile from delivery and commit records. Retain Medium until a restart exercise shows the actual effect on validity. Reopen for ledger or identity changes. |
| RISK-SMB-05 · source owner | THR-SMB-05 | Low × High = Medium assuming restricted producers. A mistaken attribution can affect downstream confidence. Source labels are descriptive. | Check producer grants and closed-file handoff. Retain Medium under these assumptions. Reassess before using provenance for authorization or adding suppliers. |
| RISK-SMB-06 · operations | THR-SMB-06 | Low × High = Medium assuming protected paths and least privilege. Unintended access could expose sensitive inputs or service authority. | Validate service permissions and log access at deployment and after rotation. Medium is conditional on those checks. Unknown grants require reassessment. |
| RISK-SMB-07 · source owner and intake | THR-SMB-07 | Low × High = Medium if names are unique per delivery. Missing a time-sensitive correction can leave multiple consumers with stale data. Reuse with preserved metadata raises the estimate to Medium × High = High. | 2026-12-13 · The owner chose [the latest complete version](verification/smb-fetch-review.md#fixed-name) for updating sources. Retain High for matching metadata until FIND-SMB-11 is addressed and B-10–12 and C-04 pass. Reassess on the target. No risk acceptance. |

The first three estimates cover intake, publication and deployment assumptions.
The remaining entries cover adjacent contracts. Use the supported target's
actual writer set, storage layout and consumers to revisit these estimates.
A missing test affects confidence. Rate likelihood from exposure and prerequisites.

**RISK-SMB-02 · 2026-12-13.** The owner confirmed [enrichment and automatic
blocking](THREAT-MODEL.md#consumer-use) and deferred rule control to a future
service agent. The owner [retained clauses .1–.7](requirements/SD-SMB-01.md#history).
Intake and storage own prevention of false renewal. Reassess after end-to-end
verification in the later SSDLC phase. The planned agent receives no mitigation credit.
Critical remains a conservative impact assumption. At integration design,
reassess scope, duration and reversibility for each target. If evidence shows
serious but bounded and reversible harm, Low × High yields Medium.
No risk acceptance is recorded.

## Earlier assessments

These historical Low/Medium/High ratings retain their original scope.
Reassess assumptions before moving an entry to the new scale. Use the
[control register](../SECURITY-ENGINEERING.md) for current operation.
Release disposition follows the [release policy](../RELEASE-PROCESS.md).

| Original ID | Exposure | STRIDE | Rating | Treatment and limits |
|---|---|---|---|---|
| 1 | Parser resource limits | D | Medium | Historical gap addressed within the [SRC-2](../KNOWN-ISSUES.md#src-2) profile. Reassess other workloads separately. |
| 2 | CSV formulas after marker changes | T/E | Low for defaults | SEC-OUT-1 applies to the shipped profile. Revisit OUT-2 for changed text paths. |
| 3 | Independent Maven artifact verification | T/E | Medium | SEC-SCA-5 planned. Select the mechanism separately. |
| 4 | Incomplete negative and fuzz coverage of parsers, paths and manifests | T/D | Medium | SEC-VER-3 planned. |
| 5 | Scheduled security scan stops silently | D | Low | Candidate scan remains required. Monitoring planned. |
| 6 | Secret scanner pattern limits | I | Medium | SEC-CI-5 covers supported patterns. Maintainer handles alerts and revokes exposed credentials. |
| 7 | Manual remote, configuration and host protections | T/I/E | Low–Medium | Operator evidence, SEC-OPS-3 and deployment guides. |
| 8 | Release signature and provenance | S/T/R | Medium | Trusted release channel and SHA-256. Stronger assurance planned. |

<a id="queue"></a>
## Shared import queue

2026-12-12 · [SD-SMB-02](verification/smb-import-queue-review.md) · [STRIDE](THREAT-REGISTER.md#queue)

Provisional estimates for two enabled sources. Residuals are conditional projections after mitigation. Reassess if the stated condition changes. No acceptance or exception recorded.

| Risk and owner | Likelihood × impact | Treatment and projected residual |
|---|---|---|
| RISK-SMB-08 · import | Medium × High = High. An ordinary producer can exceed the limit. Persistent delay spans all CSV sources. | 2026-12-13 · The owner agreed to [source isolation](verification/smb-import-queue-review.md#scheduling), [failure classification](verification/smb-import-queue-review.md#classification), [early rejection](verification/smb-import-queue-review.md#rejection) and [notifications](verification/smb-import-queue-review.md#escalation). Low × High = Medium is a forecast pending A-02–03, B-01–04, B-06 and C-02 with SD-SMB-03. Check independent progress, recovery and both default and overridden alert deadlines. [Local queue delay confirmed](verification/smb-import-queue-review.md#current-evidence). |
| RISK-SMB-09 · SMB and operations | Low × Critical = High assuming protected roots. Accepting substituted bytes would break source authority. | 2026-12-13 · The owner [agreed to .2](verification/smb-import-queue-review.md#ownership). Hold the affected source until an operator reconciles conflicting evidence. Verify isolation, alert delivery and permissions under B-03 and C-01–02. Residual High is unaccepted. 2026-12-14 · [B-03](verification/smb-import-queue-review.md#finding-13) failed the operator-release condition. Keep High. |
| RISK-SMB-10 · import and storage | Current global order limits overtaking. Proposed parallel sources raise exposure to Medium × High = High where common IOCs receive conflicting authoritative updates. | Before enabling overlap, verify that reversing completion, retrying and restarting preserve the candidate set and winner while an unrelated source stays silent. Project Low × High = Medium only after B-07. Test the fallback for future timestamps and notification of significant anomalies. On replay verify original time, unchanged validity and no delivery of expired observations. Verify normal processing on fresh confirmation. If neither timestamp is reliable, verify refusal without canonical writes and independent progress of other sources. Reassess on merge policy changes. |
| RISK-SMB-11 · storage | Low × Critical = High. A crash must coincide with a durable transition and defeat reconciliation. Reapplication compromises canonical integrity. | 2026-12-13 · The owner [agreed to .5](verification/smb-import-queue-review.md#receipt) and [.4](verification/smb-import-queue-review.md#rejection). Verify quarantine and report recovery before queue release (B-01, B-04). Verify recovery across both stores and independent queues (B-04), replay (B-05) and migration (B-08). Residual High is unaccepted. 2026-12-14 · [Local receipt recovery](verification/smb-import-queue-review.md#residual) supports B-04 in part. Retain High through migration review. |
| RISK-SMB-12 · operations and JDBC | Medium × Medium = Medium. A missing deadline can disrupt diagnosis under OPS-10. Assume restricted readers and independent monitoring. | Low × Medium = Low after status and redaction checks. Reassess if status is the sole alarm. [.6 notifications](verification/smb-import-queue-review.md#escalation) agreed on 2026-12-13. Verify timely receipt even if status fails under C-02. [Both status consumers affected](verification/smb-import-queue-review.md#current-evidence). |
| RISK-SMB-13 · replay and retention | Low × High = Medium for the template. Replay can stall without evidence. Reassess likelihood if a count limit enables early cleanup. | 2026-12-13 · Owner [agreed to .7](verification/smb-import-queue-review.md#replay). Check admission, retention and audit in B-05 and C-01. FIND-SMB-04 and FIND-SMB-12 remain open. No risk accepted. [Replay reservation and count selection checked separately](verification/smb-import-queue-review.md#current-evidence). |
| RISK-SMB-20 · import | Proposed design, Medium × High = High. Event retries are expected. Trusting an event alone could apply another source’s work. | Validate durable binding and reconcile. Project Low × High = Medium after B-06 and B-08. Reassess before any external broker. [.6 notifications](verification/smb-import-queue-review.md#escalation) agreed on 2026-12-13. Check that duplicate events do not reset another source’s timer. [.1 and .6](verification/smb-import-queue-review.md#scheduling) agreed on 2026-12-13. Verify progress under sustained priority contention. |

<a id="copy"></a>
## CSV copy budgets

2026-12-12 · [SD-SMB-03](verification/smb-import-copy-review.md) · [STRIDE](THREAT-REGISTER.md#copy)

Provisional for enabled SMB import. Reassess on changes to the stated conditions. Residuals are projections pending verification and owner decisions.

| Risk and owner | Current exposure | Mitigation and projected residual |
|---|---|---|
| RISK-SMB-14 · detection | Medium × High = High. Routine backlog can affect the shared JVM. | Low × High = Medium after scan bounds and recovery tests on the configured heap. |
| RISK-SMB-15 · SMB | Medium × Medium = Medium. Overlap is plausible with several sources. Assume detection recovers on next scan. | Low × Medium = Low after isolation and concurrent reconciliation tests. Raise impact if failures persist. |
| RISK-SMB-16 · SMB | Low × High = Medium. Private processing limits changes, but excess writes could affect other workloads. | Keep Medium until streaming enforcement and volume isolation are proven. |
| RISK-SMB-17 · transport | Medium × High = High. Network delays are credible and one endpoint may serve several flows. | Low × High = Medium after measured cancellation and independent service recovery. |
| RISK-SMB-18 · storage | Medium × High = High. Normal copies can accumulate behind a held head and affect shared databases. | Low × High = Medium after aggregate admission, quotas and orphan recovery. |
| RISK-SMB-19 · operations and import | Low × Critical = High. Protected roots constrain access. Substitution affecting canonical data breaks source authority. | Enforce ownership and verify adoption. Retain High under this impact pending owner review. 2026-12-14 · [Local reuse](verification/smb-import-copy-review.md#residual) preserved the expected bytes. Verify exclusive ownership through writer exit and restart. |

<a id="doc"></a>
## Document intake · proposed ratings

| Risk and owner | Exposure and impact | Projected residual after [verification](requirements/SD-DOC-01.md#acceptance) |
|---|---|---|
| RISK-DOC-01 · application | Medium × High = High. Routine replacements can alter multiple lists. | Low × High = Medium with verified pins and protected roots. |
| RISK-DOC-02 · runtime | Medium × High = High. A slow input can delay all callers sharing a slot. | Low × High = Medium after recovery under the chosen load. |
| RISK-DOC-03 · operations | Low × High = Medium assuming restricted accounts. Private document disclosure affects the deployment. | Medium conditional on rights and log review. Raise likelihood to Medium if access is shared. |
| RISK-DOC-04 · application and storage | Medium × Critical = Critical (provisional). Accepting an incomplete plan breaks canonical integrity. Completion and artifact checks limit exposure. Medium remains unconfirmed across callers. Check prior commits before starting a new observation after failure. [D1](verification/document-intake-review.md#residual) | Low × Critical = High if verified. The owner agreed to [G01](verification/coverage-review.md#g01). [Reassessment](verification/state-02-review.md#g01) and disposition remain open. |

<!-- service-review -->

For each section below the linked card names the accountable owner and review trigger. The last column is conditional on successful verification. All decisions remain open.

<a id="doc-02"></a>
## [SD-DOC-02](requirements/SD-DOC-02.md) · Inspect and resume document admissions

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-DOC-21 | Medium × High = High | Concurrent maintenance is plausible and loss of durable intent can disrupt ordered intake. Require compare-and-replace and check recovery on both stores to reduce likelihood. [D2](verification/doc-02-review.md#residual) | Low × High = Medium |
| RISK-DOC-22 | Medium × Medium = Medium | Loss of access can hide a hold or disclose a path. Shared identities hinder investigation. Reduction requires explicit failure without internal details, restricted accounts and retained audit. [FIND-DOC-22](verification/doc-02-review.md#access) | Low × Medium = Low |

<a id="doc-03"></a>
## [SD-DOC-03](requirements/SD-DOC-03.md) · Inbox ownership and disposition

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-DOC-31 | Medium × High = High | Normal slow copies may distort several lists. Atomic publication reduces exposure assuming cooperative writers. [D3](verification/doc-03-review.md#residual) | Low × High = Medium |
| RISK-DOC-32 | Low × High = Medium | Private claims constrain access. Incorrect archival can lose a delivery. Retain low likelihood only with protected directories. | Low × High = Medium |
| RISK-DOC-33 | Medium × High = High | JDBC intake is optional. A routine parser decision can stall the entire ordered queue. Align persisted decisions and qualify recovery on both schemas. [FIND-DOC-33](verification/doc-03-review.md#disposition) | Low × High = Medium |

<a id="doc-04"></a>
## [SD-DOC-04](requirements/SD-DOC-04.md) · IOC extraction and attribution

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-DOC-41 | High × Medium = High | Any writer controls headings. Mistakes distort metadata. Explicit consumer separation limits reliance. Residual likelihood concerns reliance, since the supplier still controls the heading. · [D4](verification/doc-04-review.md#local) | Low × Medium = Low |
| RISK-DOC-42 | Medium × High = High | JDK override and large files can coincide and block intake. Retain qualified patterns and budgets. · [D4](verification/doc-04-review.md#local) | Low × High = Medium |
| RISK-DOC-43 | Medium × Medium = Medium | Unfamiliar syntax and differing rules are plausible. Incorrect enrichment is recoverable. Qualify explicit scope before use. For blocking reassess RISK-OUT-41. [Review](verification/doc-04-review.md#scope-check) | Low × Medium = Low |

<a id="doc-05"></a>
## [SD-DOC-05](requirements/SD-DOC-05.md) · Plan execution and write eligibility

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-DOC-51 | Low × High = Medium | Preflight narrows mistakes. Wrong lists harm downstream decisions. Require registry validation after overrides. · [D5](verification/doc-05-review.md#policy) | Low × High = Medium |
| RISK-DOC-52 | Medium × High = High | Recoverable errors are plausible and omissions affect lists. Require visible outcome and precommit checks. · [D5](verification/doc-05-review.md#policy) | Low × High = Medium |
| RISK-DOC-53 | Medium × High = High | A preview may coincide with due work or explicitly authorised activation. All local lists can change. Reduce likelihood only after isolating preview and checking recovery. [FIND-DOC-53](verification/doc-05-review.md#preview) | Low × High = Medium |

<a id="csv-01"></a>
## [SD-CSV-01](requirements/SD-CSV-01.md) · Local CSV ownership and snapshot

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-CSV-11 | Medium × High = High | Filename reuse leaves disputed ownership. The lower estimate requires a durable hold and verified producer isolation. See RISK-SMB-09. · [B-01](verification/csv-01-review.md#local) | Low × High = Medium |
| RISK-CSV-12 | Medium × High = High | A file cap still allows a shared backlog. The lower estimate requires S3 capacity controls and independent progress under S2. See RISK-SMB-08. · [B-02](verification/csv-01-review.md#queue) | Low × High = Medium |

<a id="csv-02"></a>
## [SD-CSV-02](requirements/SD-CSV-02.md) · CSV recognition and preview

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-CSV-21 | Medium × High = High | Schema evolution can overlap and redirect fields across lists. Require exact recognition within allowlists. · [B-01/B-02](verification/csv-02-review.md#local) | Low × High = Medium |
| RISK-CSV-22 | Medium × High = High | Format drift is plausible and affects all later deliveries. Strict bounds reduce ambiguity. S2 owns queue progress. · [CLI effects](verification/csv-02-review.md#preview) | Low × High = Medium |
| RISK-CSV-23 | Medium × High = High | Retained originals and configurable fields reach different readers. Evaluation can alter decisions. Restrict readers and qualify each mapping. [G03](verification/csv-02-review.md#g03) | Low × High = Medium |

<a id="csv-03"></a>
## [SD-CSV-03](requirements/SD-CSV-03.md) · Import authority and canonical commit

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-CSV-31 | Low × Critical = High | Preflight limits exposure. Loss of source authority breaks integrity. Even with verified ceilings retain owner review. Review renewal rights separately. [C3](verification/csv-03-review.md#residual) | Low × Critical = High |
| RISK-CSV-32 | Medium × High = High | Restarts during backlog can affect multiple lists. Receipt reconciliation limits duplicate work. Compare the final report with the receipt. [C3](verification/csv-03-review.md#residual) | Low × High = Medium |

<a id="csv-04"></a>
## [SD-CSV-04](requirements/SD-CSV-04.md) · Import status and operator replay

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-CSV-41 | Medium × High = High | Shared administration is plausible. Unapproved updates affect lists. Verify separation at the host. · [B-01](verification/csv-04-review.md#status) | Low × High = Medium |
| RISK-CSV-42 | Medium × High = High | A stable ID limits duplicate requests. A single authorized replay can still extend validity or [reactivate an expired IOC](verification/csv-04-review.md#expiry). The lower estimate requires S2.7–.8 and receipt checks. · [FIND-CSV-42](verification/csv-04-review.md#replay) | Low × High = Medium |
| RISK-CSV-43 | High × Medium = High | A valid NULL deadline can obscure status. On 2026-12-13 the project owner [agreed to .3](requirements/SD-CSV-04.md#history). Risk remains unaccepted. Low is a forecast conditional on the OPS-10 fix and successful B-03. · [B-03](verification/csv-04-review.md#status) | Low × Medium = Low |

<a id="state-01"></a>
## [SD-STATE-01](requirements/SD-STATE-01.md) · Canonical writes

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-STATE-11 | Low × High = Medium | Checked names limit likelihood. Wrong matches affect all exports. Retain full key checks on every path. · [B-01](verification/state-01-review.md#local) | Low × High = Medium |
| RISK-STATE-12 | Medium × High = High | After capacity returns, a stalled writer delays updates for consumers. The lower estimate requires safe pool recovery and independent commit checks. · [FIND-STATE-12](verification/state-01-review.md#local) | Low × High = Medium |

<a id="state-02"></a>
## [SD-STATE-02](requirements/SD-STATE-02.md) · Recovering durable admissions

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-STATE-21 | Medium × Critical = Critical (provisional) | A second confirmation without a new observation breaks canonical integrity. Transactional proof protects retries. Medium remains unconfirmed for the installed recovery set. The owner agreed to [G01](verification/coverage-review.md#g01). [Reassessment](verification/state-02-review.md#g01) and disposition remain open. Check both registration records. [P2](verification/state-02-review.md#residual) | Low × Critical = High |
| RISK-STATE-22 | Medium × High = High | Normal operator retries can overlap recovery. A stale head can block all imports. Require conditional transitions. Mixed recovery remains unverified. [P2](verification/state-02-review.md#residual) | Low × High = Medium |

<a id="state-03"></a>
## [SD-STATE-03](requirements/SD-STATE-03.md) · Database upgrade and restore

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-STATE-31 | Medium × High = High | Upgrades can fail between files. Both intake paths depend on valid schema. Validate each role independently. · [B-01](verification/state-03-review.md#interruption) | Low × High = Medium |
| RISK-STATE-32 | Medium × High = High | Manual copies cross files and permissions. A stale set can pass integrity checks and lose confirmed work. Verify inventory, access and recovery point. [G04](verification/state-03-review.md#g04) · [B-02](verification/state-03-review.md#restore-set) | Low × High = Medium |
| RISK-STATE-33 | Medium × High = High | Copies can leave the service identity boundary. Disclosure or substitution compromises protected data. Enforce per-location controls and verify origin. · [B-03](verification/state-03-review.md#restore-set) | Low × High = Medium |

<a id="state-04"></a>
## [SD-STATE-04](requirements/SD-STATE-04.md) · Validity and time admission

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-STATE-41 | Medium × High = High | Host adjustments are plausible and affect all readers. Qualify evidence policy and recovery before lowering exposure. Verify both UTC bounds. [P4](verification/state-04-review.md#residual) | Low × High = Medium |
| RISK-STATE-42 | Low × High = Medium | Explicit expire limits exposure. Whole lists are at stake. Keep the one-way gate and P3 backup. | Low × High = Medium |

<a id="state-05"></a>
## [SD-STATE-05](requirements/SD-STATE-05.md) · Evidence retention and cleanup

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-STATE-51 | Medium × High = High | Replay can outlive the parent archive. Coordinate replay and deletion before either claims the archive. Recheck delivery dependencies. [FIND-STATE-52](verification/state-05-review.md#replay) · [B-01](verification/state-05-review.md#slices) | Low × High = Medium |
| RISK-STATE-52 | Medium × High = High | Stable references can prevent cleanup while the shared disk fills. Require bounded progress and measure headroom during recovery. [FIND-STATE-53](verification/state-05-review.md#batches) | Low × High = Medium |

<a id="state-06"></a>
## [SD-STATE-06](requirements/SD-STATE-06.md) · Control events and reconciliation

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-STATE-61 | Medium × High = High | A restart can interrupt delivery and leave stale lists. Reconcile from the catalog and ledger after restart. Check remote confirmation separately. [B-01](verification/state-06-review.md#delivery) | Low × High = Medium |
| RISK-STATE-62 | Medium × High = High | Bursts can delay intake while a slow listing holds a worker. Coalesce per source and qualify late events and worker termination. [B-02](verification/state-06-review.md#shutdown) | Low × High = Medium |

<a id="out-01"></a>
## [SD-OUT-01](requirements/SD-OUT-01.md) · Mutable CSV projection

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-OUT-11 | Medium × High = High | Normal overlapping updates affect whole lists. Verify actual generation before acknowledgment. · [B-01](verification/out-01-review.md#generation) | Low × High = Medium |
| RISK-OUT-12 | Low × High = Medium | SEC-OUT-1 limits default fields. Interpretation outside the profile could alter decisions. Restrict consumer profiles. · [B-02](verification/out-01-review.md#dialect) | Low × High = Medium |

<a id="out-02"></a>
## [SD-OUT-02](requirements/SD-OUT-02.md) · Immutable export and identity

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-OUT-21 | Low × High = Medium | Private staging limits access. A bad slice affects all targets. Require strict verification before publication. Verify visibility on restart. [E2](verification/out-02-review.md#residual) | Low × High = Medium |
| RISK-OUT-22 | Medium × High = High | P4 expiry permits re-entry and stale lists affect every target. Bind slots to profile, artifact and slice. | Low × High = Medium |

<a id="out-03"></a>
## [SD-OUT-03](requirements/SD-OUT-03.md) · SMB publication and receiver trust

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-OUT-31 | Medium × High = High | Separate verification by consumers is uncertain. Incorrect lists affect downstream enforcement. Require receiver qualification. · [B-01](verification/out-03-review.md#receipt) | Low × High = Medium |
| RISK-OUT-32 | Medium × High = High | Reconfiguration can overlap queued work even with dedicated roots. Delivery to an obsolete path and loss of local copies are plausible. Check binding, isolation and ACLs before release. · [FIND-OUT-32](verification/out-03-review.md#binding) | Low × High = Medium |
| RISK-OUT-33 | Medium × High = High | An intact previous generation can remain available. Stale lists misdirect controls. Verify independent origin and durable ordering. · [B-03](verification/out-03-review.md#history-check) | Low × High = Medium |

<a id="out-04"></a>
## [SD-OUT-04](requirements/SD-OUT-04.md) · IOC eligibility by purpose

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-OUT-41 | Medium × Critical = Critical | Conditional on single-source blocking. Ordinary reporting errors are plausible and a critical service could be blocked. Require independent authorization per purpose. Reassess for enrichment alone. | Low × Critical = High |
| RISK-OUT-42 | Medium × High = High | Update delays are plausible and extend incorrect decisions. Bound validity, reconcile revisions and require receiver feedback. | Low × High = Medium |
| RISK-OUT-43 | Low × High = Medium | Restricted content and broader readers must coincide. Loss of private values can be serious. Avoid unapproved distribution. The forecast assumes a separately qualified limited dataset. Reassess unrestricted feeds independently. [Review](verification/out-04-review.md#fields) | Low × Medium = Low |

<a id="ops-01"></a>
## [SD-OPS-01](requirements/SD-OPS-01.md) · Effective configuration

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-OPS-11 | Medium × High = High | Layered edits are routine and losses affect several consumers. Compare effective lists before deployment to reduce omissions. Check import order. [O1](verification/ops-01-review.md#residual) | Low × High = Medium |
| RISK-OPS-12 | Low × Critical = High | Restricted files limit access. Altered startup authority breaks trust even with semantic validation. Retain access controls. Include default locations. [O1](verification/ops-01-review.md#residual) | Low × Critical = High |

<a id="ops-02"></a>
## [SD-OPS-02](requirements/SD-OPS-02.md) · Configuration activation

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-OPS-21 | Medium × High = High | Stable files can select different settings by name. Lock all writers and validate the final source set. · [FIND-OPS-22](verification/ops-02-review.md#profile) | Low × High = Medium |
| RISK-OPS-22 | Medium × High = High | An unhealthy activation can coincide with a restore error. Prepare the replacement before changing the live path. · [FIND-OPS-23](verification/ops-02-review.md#rollback) | Low × High = Medium |

<a id="ops-03"></a>
## [SD-OPS-03](requirements/SD-OPS-03.md) · Shared SMB policy

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-OPS-31 | Medium × High = High | Compatibility overrides and mixed networks can coincide, exposing whole files. Enforce required across routes. Check both session types. [O3](verification/ops-03-review.md#residual) | Low × High = Medium |
| RISK-OPS-32 | Low × Critical = High | Restricted management lowers likelihood. Substitution breaks trust even with encryption. Retain independent ACL checks. Verify denied operations per role. [O3](verification/ops-03-review.md#residual) | Low × Critical = High |
| RISK-OPS-33 | Medium × High = High | Name resolution and pooled connections change independently. A wrong peer exposes files. Verify peer binding and end old access. | Low × High = Medium |

<a id="ops-04"></a>
## [SD-OPS-04](requirements/SD-OPS-04.md) · Operational health signals

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-OPS-41 | Medium × Medium = Medium | Local access is plausible. Operational metadata reveals workload. Restrict observers to reduce exposure. · [Listener](verification/ops-04-review.md#aggregate) | Low × Medium = Low |
| RISK-OPS-42 | Medium × High = High | HTTP-only monitoring is common and can mask failed intake. Require aggregate status. · [B-02 · OPS-10](verification/ops-04-review.md#aggregate) · [Activation](verification/ops-04-review.md#activation) | Low × High = Medium |
| RISK-OPS-43 | Low × Medium = Low | The usual listener is a trusted local service. A wrong or abnormal response can interrupt activation. Bound consumption and verify recovery. [Review](verification/ops-04-review.md#callers) | Low × Low = Low |

<a id="ops-05"></a>
## [SD-OPS-05](requirements/SD-OPS-05.md) · Diagnostic disclosure

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-OPS-51 | Medium × High = High | Routine errors cross several outputs. An exposed credential affects storage. Control each producer before rendering. · [FIND-OPS-54](verification/ops-05-review.md#outputs) | Low × High = Medium |
| RISK-OPS-52 | Medium × Medium = Medium | Temporary overrides can persist. Local rotation limits disruption. Require expiry and capacity checks. · [B-02 · TRACE](verification/ops-05-review.md#outputs) | Low × Medium = Low |
| RISK-OPS-53 | Medium × High = High | Independent CLI and daemon channels can lose context. Untraceable recovery can repeat mutations. Preserve durable correlation and signal loss separately. · [Exception boundaries](verification/ops-05-review.md#outputs) | Low × High = Medium |

<a id="ops-06"></a>
## [SD-OPS-06](requirements/SD-OPS-06.md) · Installed execution boundary

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-OPS-61 | Low × Critical = High | Protected release channels reduce likelihood. Executable substitution breaks trust. Require an independent reference. Recheck runtime origin on reuse. [O6](verification/ops-06-review.md#residual) | Low × Critical = High |
| RISK-OPS-62 | Medium × High = High | Local overrides are plausible. Shared pressure affects multiple jobs. Check effective quotas and ownership. | Low × High = Medium |
| RISK-OPS-63 | Medium × High = High | The default pin persists across installs. An applicable runtime defect could interrupt intake or compromise processing. Check vendor fixes and replace affected images. Reopen on advisory or image change. [Review](verification/ops-06-review.md#advisories) | Low × High = Medium |

<a id="ops-07"></a>
## [SD-OPS-07](requirements/SD-OPS-07.md) · Upgrade, recovery and removal

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-OPS-71 | Medium × High = High | Different rollback paths invite confusion. [Installer recovery](verification/ops-07-review.md#installer-recovery) may attempt restart after restoration errors. Unavailable data stops processing. Rehearse coherent recovery. · [Restart](verification/ops-07-review.md#restart) | Low × High = Medium |
| RISK-OPS-72 | Medium × High = High | A failed stop or deletion of the only backup can cause irreversible loss. On 2026-12-13 the project owner [agreed to .2](requirements/SD-OPS-07.md#history). Risk remains unaccepted. Medium is a forecast conditional on remediation and successful B-02 and C-01. · [Removal](verification/ops-07-review.md#removal) | Low × High = Medium |

<a id="lib-01"></a>
## [SD-LIB-01](requirements/SD-LIB-01.md) · Keyed execution and event callbacks

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-LIB-11 | Medium × High = High | Concurrent sources share capacity and stalled intake affects the service. Explicit rejection reduces contention under a bounded key set. · [B-01](verification/lib-01-review.md#admission) | Low × High = Medium |
| RISK-LIB-12 | Medium × High = High | Asynchronous listeners complicate acknowledgement and loss delays all consumers. Reconciliation limits exposure if maintained by each client. · [B-02](verification/lib-01-review.md#restart) | Low × High = Medium |

<a id="lib-02"></a>
## [SD-LIB-02](requirements/SD-LIB-02.md) · Diagnostic and logging contracts

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-LIB-21 | Medium × High = High | Small budgets are common and incorrect acceptance affects stored rows. Use aggregate policy evidence to reduce likelihood. · [B-01](verification/lib-02-review.md#counts) | Low × High = Medium |
| RISK-LIB-22 | Medium × High = High | Explicit masking depends on producers and leakage can expose credentials. Omission and scoped cleanup reduce risk when all producers participate. · [B-02](verification/lib-02-review.md#context) | Low × High = Medium |

<a id="lib-03"></a>
## [SD-LIB-03](requirements/SD-LIB-03.md) · Configuration inspection API

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-LIB-31 | Medium × High = High | Custom sources are plausible and policy changes affect the service. Separate coverage and binding checks reduce uncertainty. · [Binding](verification/lib-03-review.md#binding) | Low × High = Medium |
| RISK-LIB-32 | Medium × High = High | Routine logging and secret-bearing overlays can compromise accounts. Caller filtering limits disclosure. · [Output](verification/lib-03-review.md#names) | Low × High = Medium |

<a id="lib-04"></a>
## [SD-LIB-04](requirements/SD-LIB-04.md) · Time evidence and recovery API

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-LIB-41 | Low × Critical = High | Protected sources restrict access but false time undermines lifecycle authority. Enforce bounds and retain High for provider trust. Qualify drift and publishing rights. [L4](verification/lib-04-review.md#residual) | Low × Critical = High |
| RISK-LIB-42 | Medium × High = High | Recovery races require overlapping intervention but affect all timed consumers. Proof matching limits stale actions. Bind approval to the current revocation. [L4](verification/lib-04-review.md#residual) | Low × High = Medium |

<a id="build-01"></a>
## [SD-BUILD-01](requirements/SD-BUILD-01.md) · Build inputs and executable dependencies

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-BUILD-11 | Low × Critical = High | Requires supplier or cache control but affects all downstream binaries. Pin and independently verify approved material. Retain High for trust anchors. [BLD1](verification/build-01-review.md#residual) | Low × Critical = High |
| RISK-BUILD-12 | Medium × High = High | Multiple packaging scopes make omission plausible and affect exposed parsing code. Reconcile nested libraries separately per executable. [BLD1](verification/build-01-review.md#residual) | Low × High = Medium |

<a id="build-02"></a>
## [SD-BUILD-02](requirements/SD-BUILD-02.md) · CI authority and report handoff

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-BUILD-21 | Low × Critical = High | Requires misconfiguration but compromises distribution. Separate credentials and verify protected job identity. High remains for administrator control. [BLD2](verification/build-02-review.md#residual) | Low × Critical = High |
| RISK-BUILD-22 | Medium × High = High | Overlapping runs are routine and stale evidence can admit a failed build. Commit and run identity reduce confusion. | Low × High = Medium |
| RISK-BUILD-23 | Low × High = Medium | A policy edit and unwarranted trust in the passing check must coincide. Bad output could reach release review. Require independent comparison and authorization. Recheck on workflow or rule changes. [Review](verification/build-02-review.md#policy-change) | Low × High = Medium |

<a id="build-03"></a>
## [SD-BUILD-03](requirements/SD-BUILD-03.md) · Dependency assessment

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-BUILD-31 | Medium × High = High | Scheduled runs can lag releases. Missed components affect distribution. Verify feed and artifact identity to reduce omissions. · [Reports](verification/build-03-review.md#reports) | Low × High = Medium |
| RISK-BUILD-32 | Low × High = Medium | Environment separation limits exposure. Reuse outside the project can disrupt updates. Verify both log and artifact boundaries. · [Refresh](verification/build-03-review.md#refresh) | Low × High = Medium |

<a id="build-04"></a>
## [SD-BUILD-04](requirements/SD-BUILD-04.md) · Application release identity

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-BUILD-41 | Low × Critical = High | Protected refs restrict changes but a wrong release affects every installer. Bind jobs to a verified tag and retain High for repository authority. [BLD4](verification/build-04-review.md#residual) | Low × Critical = High |
| RISK-BUILD-42 | Medium × High = High | [Partial mutation](verification/build-04-review.md#g09) reproduced locally. An inconsistent set can block installation. Reduction assumes comparison before writing and after retry. | Low × High = Medium |
| RISK-BUILD-43 | Medium × High = High | Cached copies outlive distribution changes. Untrusted software affects installations. Maintain independent evidence and a withdrawal channel. | Low × High = Medium |

<a id="build-05"></a>
## [SD-BUILD-05](requirements/SD-BUILD-05.md) · Library publication and recovery

| Risk | Current | Rationale and treatment | If verified |
| --- | --- | --- | --- |
| RISK-BUILD-51 | Low × Critical = High | Protected publication limits access but signatures propagate trust across clients. Recheck manifests and independent approval. Retain High for signing authority. [BLD5](verification/build-05-review.md#residual) | Low × Critical = High |
| RISK-BUILD-52 | Medium × High = High | Multiple repositories can diverge and version conflicts block upgrades. Compare remote content and independently consume each version. | Low × High = Medium |
