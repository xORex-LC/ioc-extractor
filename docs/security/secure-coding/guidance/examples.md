# Applying Secure Coding to a feature or change

<a id="checking-retry-budgets-and-jdbc-binding"></a>

[Русская версия](../../ru/secure-coding/guidance/examples.md) · [Edition 1](../../../conventions/secure-coding-convention.md) · [Current obligations](../adoption.md#scope) · [Review record](../../verification/review-template.md)

[Start a review](#practice) · [Choose rules](#selection) · [Revisit a change](#reuse) · [Library API](#library-api) · [CI/CD](#ci-cd) · [Readiness](#readiness) · [SMB retries](#k04-2) · [JDBC](#k03-2)

<a id="practice"></a>
## From the task to a recommendation

**What can someone do with this result?** Start with one
operation or independently usable API and its observable effect. Developers
and AI agents follow the same [Secure Design steps](../../../conventions/security-engineering-convention.md#workflow).
Use the matching sections of **one** [review record](../../verification/review-template.md)
in the proposal or PR. Extend it as evidence arrives. Link prior decisions
with their dates and limits. Keep sensitive findings [private](../../../../.github/SECURITY.md).

- **New feature.** Describe the intended behavior, including what the recipient must never see after refusal.
- **Existing implementation.** Pin the revision, environment and effective profile. Reconstruct the entire operation, including who can initiate it, who acts on its result and what survives a failure. Preserve gaps in earlier approvals.
- **Change.** Compare the base and proposed revisions. Trace the difference through [affected dependencies](#reuse). If the original guarantee is missing, reconstruct it for that scope first. Record before and after separately.

Choose [impact](../../../conventions/security-engineering-convention.md#impact) before work.
Use the highest plausible SI while material uncertainty remains and reconsider it
if scope grows. Apply all [current obligations](../adoption.md#scope) whose
conditions hold, at every SI.

| Depth | Steps to record |
|---|---|
| SI-0 · No effect on guarantees, checks or operator actions | [Short form](../../verification/review-template.md#short), steps 1 and 7–9 |
| SI-1 · Local change with trust, assumptions and controls intact | Short form plus 2 and 4. Add 3, 5 and 6 as needed |
| SI-2 · Affected threat, requirement or control | All nine steps and coverage of affected flows |
| SI-3 · Changed trust, critical boundary or fundamental guarantee | All nine in depth, including consumers, recovery and qualified independent review |

### What to put in the record

| Step | Work and evidence to retain | When a question remains |
|---|---|---|
| 1. Impact | Identify the owner, revisions, actors, profiles, rights, purpose and effects. Justify SI, exclusions and assumptions. | Ask the operation owner about other callers and uses before narrowing scope. |
| 2. Objectives | Identify the asset, its owner, whose interests are at stake and the recipient. Pair a permitted effect with a forbidden outcome and its impact. | Ask the asset owner what would count as harm. |
| 3. Threats and risk | Trace input → transformations → authority → decision → durable or external effect, then back to all initiators and consumers. Check overrides, alternate routes, concurrency, retries, cancellation, failure, restart and recovery. | With the reviewer, record changes to the [threat model](../../THREAT-MODEL.md), risk, treatment and owner for each gap. |
| 4. Requirements | Check [SD clauses](../../requirements/README.md), revisions and approvals, including individual decisions in drafts. Add applicable contracts, policies and [both rule groups](#selection) independently. | Take conflicts to the maintainer and requirement owners. Pause the dependent action until resolved. |
| 5. Design | Compare options. Locate each control relative to the effect. Identify the last point for safe refusal. Assign the overall guarantee and the parts owned by application, port, adapter, library and operations. Specify recovery, compatibility, residual risk and independent expected observations. | Rework the design with those owners if a material path lacks protection or a feasible check. |
| 6. Design review | Ask the reviewer to challenge steps 1–5. When step 6 applies, obtain the maintainer’s recorded [design decision](../../../conventions/security-engineering-convention.md#gates) before production implementation. | Resolve blockers first. For SI-3 seek a qualified independent specialist. If unavailable, record why and how the maintainer addressed the limitation. |
| 7. Implementation | Change code, tests, contracts, settings, documentation and operator instructions together. For existing behavior link actual control points. | Explain deviations to the reviewer and reopen the first step affected by a changed assumption. |
| 8. Verification | Compare expectation with observation at the recipient. Test success, equality at the limit, refusal without the forbidden effect, retry and recovery. | The reviewer identifies missing proof, who can supply it and what depends on it. |
| 9. Acceptance | Recommend a result for each requested action, revision, profile, target and date. List required and available evidence, blockers, owner and return condition. | Record the authorized person’s decision separately once received. An agent can only recommend. |

For step 8, identify the tested code or artifact, profile, data, method, actual
observation point, substitutions, report, skips, cleanup and validity limits.
Separate inspection from execution. Match the [evidence](../../../conventions/security-engineering-convention.md#evidence)
to the claim. A checks a component, B traces real integrated effects through
recovery and C qualifies a particular installation. A plan can support design
review. Only observations support a claim about actual behavior.

For steps 6 and 9 apply the [decision criteria](../../../conventions/security-engineering-convention.md#gates)
to **that action**. A confirmed blocker, including unapproved High or Critical
residual risk, gives **FAIL** even if other evidence is missing. With no
known blocker, missing required evidence gives **NOT VERIFIED**.
Both stop the dependent action. **PASS** requires all applicable criteria.
Use **PASS WITH EXCEPTIONS** only if the sole deviations are expressly permitted
and covered by valid [approvals](../../SECURITY-EXCEPTIONS.md) in this exact scope
and all other criteria are met.
The project owner decides on exceptions and residual risk separately.
The maintainer decides on merge. The release owner reassesses the exact
candidate and targets. Keep target qualification distinct.

<a id="selection"></a>
## Step 4 · Match a fact to a rule

Use the [ten questions](../../../conventions/secure-coding-convention.md#application)
to find material facts. Record only what informs the decision. Here is how
to apply the questions to a [readiness signal](#readiness).

| Look at | Questions for this operation |
|---|---|
| 1. Operation · 2. Data origin | Where does the check end and delivery begin? Who supplies the reply and who selects its address? |
| 3. Trust boundaries · 4. Authority | What establishes the responder’s identity across the connection? Whose rights allow the consumer to send data, and to whom? |
| 5. Technology and API · 6. State and ownership | Can this parser version detect duplicate keys before losing them? Who holds the result, changes it or discards it? |
| 7. Resources · 8. External effects | Who bounds total response bytes across concurrent reads? When does the receiver first see the delivery? |
| 9. Lifecycle · 10. Execution context | What survives interruption or a restart? Which launch modes, overrides and external consumers change that answer? |

Split operations and supported profiles, including optional ones, where the
conditions or guarantees differ. Group them only with evidence of equivalent
behavior for this property. For each profile match the facts to the precise
conditions in [general](../../../conventions/secure-coding-convention.md#general)
and [technology-specific](../../../conventions/secure-coding-convention.md#technology)
rules. Check each independent implementation. Revisit the selection as you
trace the actual path. A missing safeguard, threat entry, scanner warning
or internal caller cannot establish absence of the condition.

Record edition, rule, operation, profile and the basis for one of these
conclusions. Consider [К09.7](../../../conventions/secure-coding-convention.md#k09-7).

| Applicability | Example entry for a particular use |
|---|---|
| NOT APPLICABLE | Traced the display to an operator who only observes it. No admission decision depends on this view. Reopen if a person or program starts relying on it to proceed. |
| UNDETERMINED | Traced the report to an external client. Its decision logic is unavailable. The integration owner will inspect the client contract and call path when supplied, before relying on the result. |
| APPLICABLE | Delivery requires a successful readiness check. The consumer owner must demonstrate refusal for another instance’s reply and observe the delivery boundary. Execution evidence is still missing. |

Keep unexamined paths in the queue. Once the condition is known, retain
APPLICABLE even if proof is missing or an exception exists. For a full
[review](../../../conventions/secure-coding-convention.md#review), follow requirements
to implementations, effects back to rules and threats, then search independently
from each rule for missed operations. Reconcile with Git, auxiliary tools and
generated or installed artifacts, including paths outside the model.

If reviewers disagree, retain the facts and the smallest example that separates
their interpretations. Clarify the example after review or a fix. Changing the
obligation requires [C1–C8](../../../conventions/secure-coding-convention.md#criteria)
and a separate owner decision.

For example, consider a validated buffer shared through an external
reference under [К07.1](../rules/state.md#k07-1). Change the original after
handoff, including while its recipient reads it. Check that the recipient
continues to use the validated value until the operation finishes.

<a id="reuse"></a>
## What to check again

Link the old observation and show why its assumptions and measurement still
hold. Reopen the earliest affected step and follow the changed property through
shared mechanisms, unchanged callers, recipients, failure and recovery.
Keep unrelated conclusions within their original limits.

| Trigger | Where to look next |
|---|---|
| Code, dependency, JVM or platform | Compare the actual packaged versions, call sites and observation points. Check the runtime on the host separately. Repeat boundary and failure cases. |
| Effective settings, role, privileges or trust boundary | Check winning overrides, delegated rights, revocation and pending work on restart. Revisit the risk before relying on an old control. |
| Consumer, purpose or set of operations | Trace new decisions back to producers. Recheck previous exclusions and every independent reader of a changed format. |
| CI or requirement revision | Compare authority, scope, effective date, versions and actual execution. Preserve earlier decisions. |
| Stale evidence or incident | Withdraw reliance on the affected result. Recover primary evidence or repeat the observation. Preserve incident details privately and check analogous paths. |

**Editorial change with [existing debt](../adoption.md#decisions).** Compare
the rendered instructions, commands, defaults and checks. If only spelling
changed and the affected operation and its dependencies remain untouched,
explain that independence in the SI-0 note. The edit can proceed while
the debt stays open. If the
operator now starts a service after recovery, trace the restored set, rights
and startup checks. Reassess SI, including SI-3 for a change to the fundamental
startup guarantee. Check [P0 holds](../../verification/remediation-queue.md#p0).
Distinguish old, new and worsened violations. A partial fix leaving a mandatory
violation without a valid permitted exception still gives FAIL for that operation.

<a id="library-api"></a>

**Library API.** Suppose [ioc-config-spring-boot](../../../guides/libraries/config-spring-boot.md)
changes how it reports incomplete inspection. Check the full supported API,
including overloads unused by IOC. Compare exact coordinates, revisions and
digests with the published baseline, including RCs. Use the dated
[component record](../../../../.github/release-notes/ioc-config-spring-boot-0.3.0-rc.1.md)
for historical results. If a guide differs, verify the recorded run and its
scope before reusing the result. Check source compatibility
by recompiling an external client against the candidate, binary compatibility
by running the earlier binary against it, and behavior by comparing reports
for the same source with incomplete coverage. Then check IOC separately.
The library reports how completely it inspected property names.
The service validates effective values under [К02.1](../../../conventions/secure-coding-convention.md#k02-1).
If rollback depends on that decision, observe whether a failed mandatory
check prevents restart under [К12.3](../../../conventions/secure-coding-convention.md#k12-3).
An internal test cannot qualify the published JAR or a restored installation.
Follow [library release rules](../../../RELEASE-PROCESS.md#reusable-library-versions)
for a new version, isolated consumer and subsequent service integration.

<a id="ci-cd"></a>

**CI/CD only.** When moving a publication check, determine whether this
changes a Secure Coding check or its scope. If so, obtain an
[independent review](../adoption.md#independent-review), even for an existing check.
The project has one maintainer and requires no second merge approval.
For example, ask a qualified reviewer who did not implement the change to
compare the proposed revision with the previously trusted policy. Record
who checked which revisions, how they established independence and what they found.
If independence is unclear, record the gap and ask the project owner to
clarify the arrangement before relying on the changed check.

Compare who authorizes the input, which job and children obtain rights and
when signing or transfer can first occur. For an application release, follow [tag, commit, version, notes
and archive](../../../conventions/secure-coding-convention.md#k13-7) across jobs.
For a library, trace the authorized inputs to [signing](../../../conventions/secure-coding-convention.md#k13-1).
Where a result controls [automated admission](../../../conventions/secure-coding-convention.md#k14-2),
verify what the consumer actually accepts. Check the maintainer’s separate
publication authorization under the [project policy, §9 in Russian](../../../SECURITY-ENGINEERING.md#9-secrets-и-github-actions).
An application draft requires manual promotion. A library uses the protected
`LIBRARY PUBLISHING` environment.
Use synthetic inputs and a test double at the signer or transfer boundary.
Verify that an authorized case reaches it and a refused case never does.
Check retries, cancellation and partial execution. Match producer, event, run,
attempt and actual file identities. Equal counts or a prior successful attempt
cannot fill a gap. Assess execution, coverage and findings separately.
Check the recorded [automation stage and blocking authority](../adoption.md#automation).
An Advisory signal prompts investigation. A confirmed mandatory violation
counts at any stage. Qualified alone grants no blocking authority. Check
the separate policy decision and actual enforcement before relying on a block.

<a id="readiness"></a>
## When a readiness signal starts a delivery

The following examples use synthetic inputs and proposed observations.
They report no product test or deployment results.

**Steps 1–3.** An operator reads a JSON reply for diagnosis. Now suppose an
automated consumer would use that same command and format to authorize sending
the next batch to an approved recipient. Trust in the responder now controls
delivery. Use **SI-3** and the full record. Trace the configured address →
service instance → reader → consumer with send authority → receiver. Work
back from receipt through retry and restart to every initiator. With operations
and the consumer owner, assess unintended disclosure, premature delivery and
loss of availability against the [health signal model](../../THREAT-MODEL.md#ops-04).

**Steps 4–6.** Check [SD-OPS-04](../../requirements/SD-OPS-04.md) as a draft
and verify any separate clause decisions. The following edition 1 rules
apply independently to this use. The [C3 examples](../rules/input.md#k03-9)
include plans, settings and manifests. The condition also covers this reply
because JSON controls admission.

| Rule and owner | Expected distinction |
|---|---|
| [К03.6](../../../conventions/secure-coding-convention.md#k03-6) · protocol owner | Require one complete reply under the declared schema. Reject truncation, missing required status or a second root object even after a valid prefix. |
| [К03.9](../../../conventions/secure-coding-convention.md#k03-9) · reader owner | Reject two `status` keys in the same object before losing the original pairs, even for equal values. A map retaining only the last value is too late. |
| [К09.7](../../../conventions/secure-coding-convention.md#k09-7) · consumer owner | Verify the intended instance, successful exchange and final application decision. In this example the contract requires top-level `UP`. HTTP 200 with overall `DOWN` and nested `UP`, or another instance’s `UP`, must leave delivery blocked. |

Compare keeping the display diagnostic with adding a separate admission
decision. For automation, define the trusted target, authorized consumer,
recipient and failure behavior before the first send. Under [К09.3](../../../conventions/secure-coding-convention.md#k09-3)
failed or missing confirmation blocks the action. Follow step 6 for independent
review and the maintainer’s decision before production implementation.

**Steps 7–8.** If approved, update the reader, consumer, configuration, contract,
tests and operator instructions together. Observe three different boundaries.

- **A · Reader.** Supply raw replies including `{"status":"DOWN","status":"UP"}` and the reverse order. Compare with a single valid status. Observe rejection before conversion loses the pairs. Identify any substitute server.
- **B · Integrated operation.** Follow the service through the real consumer. Observe a permitted send at the receiver. On each refusal or lost connection during the check, verify both absence of a send call and absence of delivery. Repeat after restart with a fresh check. Reader output alone leaves this question open.
- **C · Installation.** With operations, verify host, responding instance, exact artifact digest, effective profile, route, rights and actual recipient on the intended target. Observe delivery, refusal, recovery and cleanup there.

**Step 9.** For release with automatic delivery, if only A is available and no
blocker is known, recommend **NOT VERIFIED**. If the consumer demonstrably
sends on an ambiguous reply without a permitted exception, recommend **FAIL**.
Keep delivery blocked. Before the release owner reconsiders the candidate,
verify any fix, obtain B from the consumer owner and C from operations.
Retain the diagnostic review within its original scope.

<a id="k04-2"></a>
## К04.2 · What survives a retry?

[Rule](../../../conventions/secure-coding-convention.md#k04-2) · [Card](../rules/input.md#k04-2) · [SD-SMB-01.1, revision 3](../../requirements/SD-SMB-01.md#requirements)

Suppose an SMB document fetch allows 8 bytes per attempt and 8 across all
attempts together. The connection breaks after 5 bytes have been consumed.
Start each trial from that same point with a fresh destination for the retry.
Observe bytes passed to the writer before cleanup.

| Next chunk | Counter reset on each attempt | Consumption carried forward |
|---|---|---|
| 3 bytes | Writes 3 | Writes 3. Total consumption reaches 8 |
| 4 bytes | Writes 4. Total consumption reaches 9 | Rejects the entire chunk. Writes 0 on this retry |

Both chunks fit the per-attempt limit. Only the second trial distinguishes
the shared budget. **К04.2** applies wherever attempts of one operation share
a budget. The retry coordinator can pass the same budget object or maintain
the count separately. [К04.1](../../../conventions/secure-coding-convention.md#k04-1)
requires checking actual bytes before writing and, for this whole-object
contract, refusing the entire oversized chunk.

Calling a counter twice checks A. For B follow the coordinator through the
transport to the actual writer, cleanup and subsequent work. Check final
length against the listing, content integrity, publication authority, deadlines
and cleanup failures separately. For C verify the actual SMB and filesystem
behavior on the target. The illustrative byte counts establish none of those results.

<a id="k03-2"></a>
## К03.2 · Which part of a JDBC statement can vary?

[Rule](../../../conventions/secure-coding-convention.md#k03-2) · [Card](../rules/input.md#k03-2) · [SEC-INP-3](../../../SECURITY-ENGINEERING.md) · [JDBC parameters](https://docs.oracle.com/en/java/javase/21/docs/api/java.sql/java/sql/PreparedStatement.html)

Use a synthetic table with two rows. Keep the text of `SELECT label FROM sample WHERE source_id = ? AND item_id = ?` fixed. Bind `O'Brien` and `west` as separate values. Give the second row the reversed pair and a different label.

- Check the statement and parameter values at the driver boundary. The first row alone should match. Reversing the parameters now changes the observable result. A successful lookup alone cannot show whether the values were bound or inserted into SQL text.
- For a write, bind the new label and the two identifiers as data. Read both rows back independently. Verify that only the intended label changed. A named parameter adapter and a positional prepared statement can both implement binding.
- A variable table name changes SQL structure. Under [К03.3](../../../conventions/secure-coding-convention.md#k03-3) check authorized identifiers and fragments for this operation and render them for the dialect. Try a syntactically valid but unauthorized table. No statement targeting it should be prepared.

**К03.2** applies to parameter positions on both reads and writes. SEC-INP-3
covers durable writes within its own scope. Check overall query structure
under [К03.5](../../../conventions/secure-coding-convention.md#k03-5).
Binding alone cannot establish identifier authorization or atomicity.
