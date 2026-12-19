# Secure coding · Edition 1

[Русская версия](ru/secure-coding-convention.md) · [Adoption record](../security/secure-coding/adoption.md) · [Rule cards](../security/secure-coding/README.md) · [Practical guide](../security/secure-coding/guidance/examples.md#practice)

**Start with one operation or one independently usable API contract in a specific profile.** Identify its owner, the inputs it trusts and the effect it can produce. Select rules from **both** [general](#general) and [technology-specific](#technology) sections. Follow each rule ID to its rationale, counterexample, verification method and owner.

**[All of edition 1 is in force](../security/secure-coding/adoption.md#scope).** The project owner judged these 83 rules sufficient for the current project scope. Each row specifies what the implementation **MUST** do or **MUST NOT** do when its condition holds. All applicable rules in both sections are binding at the same time. Each extension applies in full. The origin codes record history only.

Apply the [security policy](../SECURITY-ENGINEERING.md), accepted [SD clauses](../security/requirements/README.md), contracts and release rules in their own scopes. A general rule cannot relax a stricter one. If obligations appear incompatible, record their exact wording, revisions and scope. Stop the dependent action and return to the affected [design step](security-engineering-convention.md#workflow) with the maintainer and contract owners. Obtain the authorized decision before proceeding.

| Origin | Meaning at selection | Count |
|---|---|---:|
| Д | Existing obligation within its stated scope | 9 |
| Ш | Extension of an existing obligation | 29 |
| П | New obligation proposed during selection and adopted in edition 1 | 45 |

An implementation may use an equivalent mechanism that meets every applicable obligation. A mandatory technology restriction still applies. An example in a card does not mandate that API. Edition 1 contains no new SHOULD or SHOULD NOT statements. For recommendations, a justified departure can still receive PASS if all other criteria hold. It cannot waive a mandatory obligation. MAY denotes an explicit permission.

<a id="application"></a>
## Determine applicability

Start with the required guarantee. Use these questions to trace actual behavior and execution conditions. Compare the facts with the rules in both sections. Files, modules and classes help locate implementations. Split a flow when the authority, conditions or effects differ. A missing safeguard leaves the obligation in place. A C3 example in a card shows one qualifying path. Check other paths too, as in the [readiness example](../security/secure-coding/guidance/examples.md#readiness).

| Question | What to identify |
|---|---|
| 1. Operation | Start, end and observable outcome |
| 2. Data origin | Who sets or changes input, metadata, configuration and persisted values |
| 3. Trust boundaries | Transfers between participants and the assumptions that survive each transfer |
| 4. Authority | Whose rights are used and who selects the action and object |
| 5. Technology and API | Guarantees and limits of each version, mode and port implementation |
| 6. State and ownership | Creation, mutation, retention, release and outstanding references |
| 7. Resources | Unit, interval, shared limits and owner of total consumption |
| 8. External effects | Writes, transfers, publication, deletion and first visibility |
| 9. Lifecycle | Concurrency, retry, cancellation, failure, recovery and termination |
| 10. Execution context | Supported profiles, configurations, platforms, launch modes and external consumers |

Trace every contributing component and name the owner of the end-to-end guarantee. Cover all supported modes and material configuration variants. Assess the entire supported public API of each library from the external consumer's perspective, including overloads without internal callers. Group cases or profiles only with proof of equivalent conditions and behavior for the property under review. Check each independent implementation.

For example, К11.1 applies on every connection under `required`, including reconnects and separate notification sessions. The condition in that rule is absent under `preferred` or `disabled`. Assess other channel obligations separately. К04.12 still applies when the JDK engine is selected.

| State for a rule, operation and profile | Record |
|---|---|
| APPLICABLE | Condition and establishing fact or obligation, owner, responsible components and verification method |
| NOT APPLICABLE | Verifiable absence of the condition, scope of the conclusion and trigger for reconsideration |
| UNDETERMINED | What was examined, missing fact, owner, means of resolution and return date or event |

Keep unexamined cases in the queue. Repeat the selection for newly discovered paths, including those outside the threat model. Once applicability is established, missing evidence leaves a verification gap. Record compliance, evidence sufficiency and any [exception](../security/SECURITY-EXCEPTIONS.md) separately. An exception changes neither applicability nor observed behavior.

<a id="review"></a>
## Record a review

Use one [review record](../security/verification/review-template.md) throughout the [Secure Design workflow](security-engineering-convention.md#workflow). The [impact level](security-engineering-convention.md#impact) sets the minimum. Distinguish the standard edition from the code revision. For the applicable steps cite rule IDs, relevant SD clauses and revisions, profile, owner, observations, limits of the [evidence](security-engineering-convention.md#evidence) and requested action. Check the [effect of existing debt](../security/secure-coding/adoption.md#decisions).

- **Initial assessment.** Reconstruct the operation from input to effect and back through all initiators, failure paths and consumers. Preserve earlier decisions with their scope. Compare existing behavior against the applicable rules and distinguish what was binding when the decision was made.
- **Change.** Begin with the base and proposed revisions, security impact and reason, affected guarantees, regression evidence, gaps and owners. SI-0 covers steps 1 and 7–9. SI-1 adds steps 2 and 4, with 3, 5 and 6 as needed. Reassess impact when the effect changes. SI-2 and SI-3 require all nine steps and coverage review. Record the design decision before production implementation for both, and for SI-1 when step 6 applies. For SI-3 deepen the analysis and seek qualified independent review. Record it or explain its absence and the maintainer’s response under the [existing procedure](security-engineering-convention.md#gates).
- **Reuse.** Cite the prior observation and show that the assumptions, affected code, dependencies, configuration, target and observation point still support this claim. Reopen the first affected step when authority, trust, format, API, recovery, dependencies, platform, mode or measurement changes, an assumption fails, evidence expires, a new path appears or an incident occurs. Include unchanged callers and recipients.
- **Evidence.** Distinguish source inspection from a run. Identify the expected outcome, observed call, substitutions and what failure the check detects. Separate component evidence (A), integrated effects and recovery (B), and a specific target environment (C). A passing component test alone cannot establish the chain or target behavior.

For a full assessment, trace requirements to implementations, inspect real operations back to rules and threats, then search independently from **each** rule to possible applications. Include auxiliary code, automation and paths absent from the model. Reconcile against the Git tree and changes, account for generated and installed artifacts separately, and record omissions with owners and reopening triggers. Count examined operations, implementations and evidence separately from file inventory. Apply the [decision criteria](security-engineering-convention.md#gates) to each requested action.

For changes to a Secure Coding check or its scope, see the [independent review requirement](../security/secure-coding/adoption.md#independent-review). The [reserved ID К14.6](#reserved) does not defer that duty.

<a id="criteria"></a>
## Select and maintain rules

The project owner decides on a rule's exact wording and scope. Require eight supported positive answers for inclusion. No score or strong answer offsets a missing one.

| Criterion | Question |
|---|---|
| C1 · Security impact | Which asset, decision or resource could be harmed, and how? |
| C2 · Basis | What mechanism links the error to the harm? Which obligation, source, prior defect or reasoned scenario supports it? |
| C3 · Applicability | Which supported input, technology or authority provides a concrete path where the condition holds? |
| C4 · Necessity | What guarantee is lost without the obligation? Preserve equivalent methods unless a particular mechanism is itself necessary. |
| C5 · Precision | Under what explicit conditions, at what point and by what observation can two reviewers distinguish a violation? |
| C6 · Verifiability | How can an independent observer reproduce the distinction, including by bounded manual review? |
| C7 · Feasibility | What feasible implementation or contractually permitted safe refusal works on the platform? What belongs to the environment? |
| C8 · Independence and ownership | Who owns the action and what can fail separately while a related rule still holds? |

A missing threat ID, existing defect or high repair cost alone does not disqualify a rule. Retain rare rules that protect distinct, significant properties. Clarify, split, merge, defer or route an unsupported candidate to its actual owner.

For a new class of errors, first check what the existing wording protects. Use reviews and fixes to clarify ambiguous applications in the [guide](../security/secure-coding/guidance/examples.md#practice). Illustrate the trigger, action, observable difference and what to record if facts are missing. Updating an example alone preserves the edition.

For a remaining gap, identify the affected profiles, owner and observable difference. New rules and substantive changes, including changes to a condition or scope, require all of C1–C8 and a separate project owner decision. Preserve editions, IDs and qualification history in Git. Check affected cards and links. Identify decisions that relied on the prior wording and reopen the affected conclusions. Never reassign retired or reserved IDs.

Reassess the set after significant changes to architecture, technology or trust boundaries. Distinguish its adequacy from review coverage and implementation compliance. Track [verification methods and automation maturity](../security/secure-coding/adoption.md#automation) separately.

The criteria have their own revision, currently 1. Keep the date, owner, assessed code revision, original and revised wording, failed criteria and reasons in the selection record. Recheck all eight answers on the final wording, including preservation of earlier obligations if scope narrows. When changing a criterion, record the rationale, decision and affected assessments. Check a new criterion against the entire set and explain which conclusions still hold. A stack upgrade alone does not revise the criteria.

<a id="general"></a>
## I. General rules · 53

### I · К01 · Authority

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k01-1"></a>[К01.1](../security/secure-coding/rules/input.md#k01-1) | Ш | Before acting with elevated privileges, with service privileges or on behalf of another principal, verify that the initiator is authorized for that specific operation on that specific object. |
| <a id="k01-2"></a>[К01.2](../security/secure-coding/rules/input.md#k01-2) | П | When resuming an operation, re-establish that the current authorization covers the original operation and its target. |

### I · К02 · Settings and management interfaces

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k02-1"></a>[К02.1](../security/secure-coding/rules/input.md#k02-1) | Ш | Validate effective settings after all overrides and before the dependent action, including on reload. |
| <a id="k02-2"></a>[К02.2](../security/secure-coding/rules/input.md#k02-2) | П | After conversion to working units, check the value's range before using it as a limit. |
| <a id="k02-3"></a>[К02.3](../security/secure-coding/rules/input.md#k02-3) | П | Before using a source to change protection or startup behavior, verify its authority for that profile. Repeat the check before loading each source it references. |

### I · К03 · Data meaning and structure

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k03-1"></a>[К03.1](../security/secure-coding/rules/input.md#k03-1) | П | When formatting an IOC for a field, preserve meaningful distinctions and the permitted scope of matching. |
| <a id="k03-4"></a>[К03.4](../security/secure-coding/rules/input.md#k03-4) | Ш | When emitting an external value as data, preserve the field's meaning and prevent execution in the recipient's declared mode. Refuse that output if the two conditions cannot be met together. |
| <a id="k03-5"></a>[К03.5](../security/secure-coding/rules/input.md#k03-5) | П | Preserve the intended structure of a query, command or expression at every supported stage of interpretation. Values in data positions MUST NOT be able to change that structure. |
| <a id="k03-6"></a>[К03.6](../security/secure-coding/rules/input.md#k03-6) | П | For input that controls admission, authority or identity, require a complete, unambiguous parse under the declared schema without loss of meaningful data. |

### I · К04 · Limits and time

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k04-1"></a>[К04.1](../security/secure-coding/rules/input.md#k04-1) | Ш | When copying under a limit, count actual bytes and prevent overruns before writing. When the contract requires the entire object, reject the entire chunk that exceeds the remaining allowance. |
| <a id="k04-2"></a>[К04.2](../security/secure-coding/rules/input.md#k04-2) | Ш | For a shared retry budget, carry cumulative consumption across attempts of the same operation. |
| <a id="k04-3"></a>[К04.3](../security/secure-coding/rules/input.md#k04-3) | П | Prevent overflow when computing a size, consumption or boundary before the dependent action. |
| <a id="k04-4"></a>[К04.4](../security/secure-coding/rules/input.md#k04-4) | П | Before allocating an input-sized buffer, check the size against the remaining budget in consistent units. |
| <a id="k04-5"></a>[К04.5](../security/secure-coding/rules/input.md#k04-5) | Ш | When accumulating external data during processing, bound the total held by all concurrent operations sharing the resource. Limit bytes or bound both the count and size of items. |
| <a id="k04-7"></a>[К04.7](../security/secure-coding/rules/input.md#k04-7) | Ш | Measure a bounded operation's duration from the original start with a monotonic clock, including every stage covered by the deadline. When admission depends on time remaining, check after waiting and before the effect. Stop admission on expiry. |
| <a id="k04-8"></a>[К04.8](../security/secure-coding/rules/input.md#k04-8) | Ш | For an absolute deadline, apply the specified time source, time trust condition and equality rule. Preserve the observation's original age. |
| <a id="k04-11"></a>[К04.11](../security/secure-coding/rules/input.md#k04-11) | П | When unpacking external input, bound the actual total expanded size across the operation, including nested content. |

### I · К05 · File operations

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k05-1"></a>[К05.1](../security/secure-coding/rules/state.md#k05-1) | Ш | When modifying or deleting a file, verify authority over the actual object at the time of the action, accounting for links and other writers. |
| <a id="k05-3"></a>[К05.3](../security/secure-coding/rules/state.md#k05-3) | Ш | For exclusive publication, enforce no replacement in the operation that claims the name. |
| <a id="k05-5"></a>[К05.5](../security/secure-coding/rules/state.md#k05-5) | Ш | When resolving an external name, confine access, including reads, to the namespace authorized for the actual recipient. |
| <a id="k05-6"></a>[К05.6](../security/secure-coding/rules/state.md#k05-6) | Ш | Protect private temporary data from unauthorized access from creation until handoff or deletion, including remnants after failure. |

### I · К06 · Execution and parsing

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k06-1"></a>[К06.1](../security/secure-coding/rules/state.md#k06-1) | П | When starting a program, separate the authorized executable from its arguments and prevent data from being interpreted as options, including through indirect argument loading. |
| <a id="k06-2"></a>[К06.2](../security/secure-coding/rules/state.md#k06-2) | Д | Give a child process only the privileges and secrets it needs. |
| <a id="k06-3"></a>[К06.3](../security/secure-coding/rules/state.md#k06-3) | П | For a protocol with mandatory completion, accept a result only after all required integrity and completion confirmations. |
| <a id="k06-5"></a>[К06.5](../security/secure-coding/rules/state.md#k06-5) | П | When constructing objects from an external description, allow only types authorized by the schema, including nested types. |
| <a id="k06-6"></a>[К06.6](../security/secure-coding/rules/state.md#k06-6) | П | Restrict the selection of loaded code, providers and native libraries to trusted components and trusted load locations. |
| <a id="k06-7"></a>[К06.7](../security/secure-coding/rules/state.md#k06-7) | П | When data selects an action or recipient, allow only operations and destinations authorized for that source. |
| <a id="k06-8"></a>[К06.8](../security/secure-coding/rules/state.md#k06-8) | П | From the moment external document detection starts, prevent access to unauthorized external resources, including during nested parsing. |

### I · К07 · Ownership and state

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k07-1"></a>[К07.1](../security/secure-coding/rules/state.md#k07-1) | П | Preserve the validated state through use when external references to mutable elements exist. |
| <a id="k07-2"></a>[К07.2](../security/secure-coding/rules/state.md#k07-2) | П | When choosing a protection mode, distinguish states for which the contract specifies different decisions. Failure to obtain a value MUST NOT be treated as permission to weaken protection. |
| <a id="k07-3"></a>[К07.3](../security/secure-coding/rules/state.md#k07-3) | Ш | On controlled exit, release the owned resource or transfer ownership. If the cleanup outcome is uncertain, preserve the ability to reconcile it. |
| <a id="k07-4"></a>[К07.4](../security/secure-coding/rules/state.md#k07-4) | П | If cleanup also fails, keep the primary outcome distinguishable when it affects subsequent admission or retry. |

### I · К08 · Concurrency

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k08-1"></a>[К08.1](../security/secure-coding/rules/state.md#k08-1) | П | If a check authorizes a shared state change, preserve its condition against all competing participants until the change or recheck atomically with the change. |
| <a id="k08-2"></a>[К08.2](../security/secure-coding/rules/state.md#k08-2) | Ш | Before reassigning a resource, confirm that the previous owner has finished using it or has irrevocably lost access. If the contract requires process termination, wait for confirmation of termination. A cancellation signal alone is insufficient. |
| <a id="k08-3"></a>[К08.3](../security/secure-coding/rules/state.md#k08-3) | П | When handing off required work, identify who owns shutdown and ensure observable failure or recovery on rejection. |
| <a id="k08-5"></a>[К08.5](../security/secure-coding/rules/state.md#k08-5) | П | Prevent circular waits for required work while holding resources, including through callback re-entry. |
| <a id="k08-6"></a>[К08.6](../security/secure-coding/rules/state.md#k08-6) | П | When correctness depends on periodic reconciliation, ensure that it continues after failure or stops observably and blocks dependent admission. |

### I · К09 · Admission and recovery

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k09-1"></a>[К09.1](../security/secure-coding/rules/state.md#k09-1) | Ш | When the outcome is uncertain, reconcile the effect and its ownership against the authoritative evidence source before retrying. |
| <a id="k09-3"></a>[К09.3](../security/secure-coding/rules/state.md#k09-3) | Д | If continuation requires a mandatory check, stop the dependent action if the check fails or confirmation is missing. |
| <a id="k09-5"></a>[К09.5](../security/secure-coding/rules/state.md#k09-5) | Ш | Commit an indivisible change and its confirmation atomically. Only where staged effects are permitted, ensure that each partial stage can be detected and safely completed. Report success only after the entire required plan completes. |
| <a id="k09-6"></a>[К09.6](../security/secure-coding/rules/state.md#k09-6) | Ш | Before removing evidence, confirm that no unfinished operation needs it, including for recovery after restart. |
| <a id="k09-7"></a>[К09.7](../security/secure-coding/rules/state.md#k09-7) | П | When admission depends on external state, verify that the response belongs to the intended target, the exchange succeeded and the final application decision permits the action. |

### I · К10 · Diagnostics

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k10-1"></a>[К10.1](../security/secure-coding/rules/delivery.md#k10-1) | Ш | Keep secrets out of source code, literal arguments and output, including nested programs, causes and suppressed exceptions. |
| <a id="k10-2"></a>[К10.2](../security/secure-coding/rules/delivery.md#k10-2) | П | When sending external text to diagnostics, preserve event boundaries at the declared recipient. |
| <a id="k10-3"></a>[К10.3](../security/secure-coding/rules/delivery.md#k10-3) | Ш | Emit sensitive fields only in the form allowed for the channel and level, including in derived error messages. |

### I · К11 · External trust

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k11-2"></a>[К11.2](../security/secure-coding/rules/delivery.md#k11-2) | П | Before transferring authority, verify the authorized recipient and required channel protection at every hop. |
| <a id="k11-3"></a>[К11.3](../security/secure-coding/rules/delivery.md#k11-3) | Ш | When the contract requires a digital signature to establish authorship, verify the signature over the exact bytes being accepted and check signer authorization against an independent trust basis. |

### I · К12 · Operations

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k12-4"></a>[К12.4](../security/secure-coding/rules/delivery.md#k12-4) | Ш | Before a destructive operation requiring exclusive access, confirm that writers have stopped and prevent writing from resuming until the operation ends. |

### I · К13 · Checks and release

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k13-4"></a>[К13.4](../security/secure-coding/rules/delivery.md#k13-4) | П | Bound the wait for any external command on which admission depends. On timeout, stop admission and account for actual termination under К08.2 before reassigning privileges. |
| <a id="k13-6"></a>[К13.6](../security/secure-coding/rules/delivery.md#k13-6) | П | In every supported execution mode, keep mandatory checks and the actions they depend on outside constructs that can be disabled. |

### I · К14 · Build and CI

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k14-1"></a>[К14.1](../security/secure-coding/rules/delivery.md#k14-1) | Ш | Isolate untrusted execution from publication rights, the authority to attest trusted results and access to privileged credentials. Producing the initial report does not authorize the producer to approve admission on its own. |
| <a id="k14-2"></a>[К14.2](../security/secure-coding/rules/delivery.md#k14-2) | П | For automated admission, bind the result to the expected producer, revision, attempt and verified contents. |
| <a id="k14-7"></a>[К14.7](../security/secure-coding/rules/delivery.md#k14-7) | П | Before executing code restored from a cache, verify its source is authorized and its integrity is established for the job's privileges. If confirmation is missing, refuse to execute those bytes or retrieve a verified copy afresh. |

<a id="technology"></a>
## II. Technology-specific rules · 30

### II · К02 · Settings and management interfaces

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k02-4"></a>[К02.4](../security/secure-coding/rules/input.md#k02-4) | Д | At IOC startup, reject unknown `ioc.*` names on every supported channel, including overridden declarations. Check types and semantics of effective values under К02.1. |
| <a id="k02-5"></a>[К02.5](../security/secure-coding/rules/input.md#k02-5) | Ш | Before accepting management HTTP requests, restrict addresses, ports, available functions and detail to the permitted profile, including on a separate management port. |

### II · К03 · Data meaning and structure

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k03-2"></a>[К03.2](../security/secure-coding/rules/input.md#k03-2) | Ш | In JDBC reads and writes, pass variable values in parameter positions through binding. |
| <a id="k03-3"></a>[К03.3](../security/secure-coding/rules/input.md#k03-3) | Ш | For variable SQL structure, allow only identifiers and fragments validated for that operation and rendered correctly for the dialect. |
| <a id="k03-7"></a>[К03.7](../security/secure-coding/rules/input.md#k03-7) | Д | In managed CSV import, accept exactly one authorized contract by encoding, dialect and header, respecting its structural limits. |
| <a id="k03-8"></a>[К03.8](../security/secure-coding/rules/input.md#k03-8) | Д | In managed import, apply formula policy after transformations and only within the source's authority. Preserve a formula only in `machine-only-preserve` mode with explicit permission for that source. |
| <a id="k03-9"></a>[К03.9](../security/secure-coding/rules/input.md#k03-9) | П | For JSON and YAML controlling admission, authority or identity, reject duplicate significant keys in the same object before the original pairs are lost. Check document completeness under К03.6. |

### II · К04 · Limits and time

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k04-12"></a>[К04.12](../security/secure-coding/rules/input.md#k04-12) | Д | Keep extraction patterns compatible with RE2/J regardless of the selected engine. |
| <a id="k04-13"></a>[К04.13](../security/secure-coding/rules/input.md#k04-13) | П | For searches over external text, bound the work of the entire series for each supported engine. Enforce a demonstrable bound on input, patterns and number of passes or force termination at the specified budget. Never accept an interrupted series as complete. |

### II · К06 · Execution and parsing

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k06-4"></a>[К06.4](../security/secure-coding/rules/state.md#k06-4) | Ш | When launching a JVM for untrusted parsing or in a group with a shared quota, enforce profile limits across the whole group, including child processes, native memory and temporary data. Block dependent processing if a required limit is missing. |
| <a id="k06-9"></a>[К06.9](../security/secure-coding/rules/state.md#k06-9) | П | Before a JNA call, match data sizes, bit widths and layout to the platform ABI. Keep memory alive through the last access and discard invalid results on error. |

### II · К07 · Ownership and state

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k07-6"></a>[К07.6](../security/secure-coding/rules/state.md#k07-6) | П | When reusing a JDBC statement, ensure all parameters match the current execution and prevent pending batch entries from carrying over to another operation. |
| <a id="k07-7"></a>[К07.7](../security/secure-coding/rules/state.md#k07-7) | П | Before returning a connection to the pool, end the transaction and remove operation-owned state. Prevent reuse if the outcome is unknown. |
| <a id="k07-8"></a>[К07.8](../security/secure-coding/rules/state.md#k07-8) | П | On each physical SQLite connection, establish and verify required modes at their effective scope before dependent work. |

### II · К08 · Concurrency

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k08-4"></a>[К08.4](../security/secure-coding/rules/state.md#k08-4) | П | On the execution thread, scope MDC to the task. For nested use, restore the previous permitted values and prevent carryover to the next task. |

### II · К09 · Admission and recovery

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k09-8"></a>[К09.8](../security/secure-coding/rules/state.md#k09-8) | П | Before changing a schema, validate the starting versions and permitted transition. After migrating or restoring related databases, confirm compatibility of the set, final versions and consistency with journals, including the WAL, before application writes. |

### II · К10 · Diagnostics

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k10-4"></a>[К10.4](../security/secure-coding/rules/delivery.md#k10-4) | П | When emitting a structured event, prevent conflicts in protected field names, nested paths and types across MDC, parameters and the formatter. |

### II · К11 · External trust

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k11-1"></a>[К11.1](../security/secure-coding/rules/delivery.md#k11-1) | Д | When SMB encryption is required, restrict dialects to SMB3 and verify authenticated session encryption before share access on every connection. |

### II · К12 · Operations

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k12-1"></a>[К12.1](../security/secure-coding/rules/delivery.md#k12-1) | П | Before launching a privileged script, the caller must restrict the interpreter, programs, sourced files and environment to a trusted set. The script must maintain these restrictions in subsequent calls. |
| <a id="k12-2"></a>[К12.2](../security/secure-coding/rules/delivery.md#k12-2) | П | When expanding data in Bash and sh, preserve argument boundaries, including empty values and filename patterns. |
| <a id="k12-3"></a>[К12.3](../security/secure-coding/rules/delivery.md#k12-3) | П | During installation, replacement and rollback, allow normal and automatic startup only for a verified, consistent set of components and profile. If either changes before startup, repeat verification. Assess readiness after startup under К09.7. |
| <a id="k12-5"></a>[К12.5](../security/secure-coding/rules/delivery.md#k12-5) | П | In shell scripts, account for completion and meaningful status of every participant in an admission decision, including pipelines, functions and process substitutions. |

### II · К13 · Checks and release

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k13-1"></a>[К13.1](../security/secure-coding/rules/delivery.md#k13-1) | Ш | Before signing, bind the component, version, source revision and contents to an independently authorized release input. |
| <a id="k13-2"></a>[К13.2](../security/secure-coding/rules/delivery.md#k13-2) | Д | When recovering library publication, compare the complete contents and bytes of the original signed bundle with the independently authorized original before retransmission. |
| <a id="k13-3"></a>[К13.3](../security/secure-coding/rules/delivery.md#k13-3) | Ш | For each publication target, distinguish confirmed absence, match, conflict and uncertainty. Allow a new transfer only under that target's contract. |
| <a id="k13-5"></a>[К13.5](../security/secure-coding/rules/delivery.md#k13-5) | П | Before writing each archive member, validate the final path, type, link target and collisions against package policy, accounting for objects already created. Maintain these restrictions during writes and withhold unverified bundles from the recipient. |
| <a id="k13-7"></a>[К13.7](../security/secure-coding/rules/delivery.md#k13-7) | П | Across application release jobs, preserve the identity of the authorized tag object, commit, version, notes and distributed archive. |

### II · К14 · Build and CI

| Rule | Origin | Scope and obligation |
|---|---|---|
| <a id="k14-5"></a>[К14.5](../security/secure-coding/rules/delivery.md#k14-5) | Ш | During publication recovery, an external operation ID MUST NOT be recorded or used as confirmed until its association with the authorized bundle has been verified. |
| <a id="k14-8"></a>[К14.8](../security/secure-coding/rules/delivery.md#k14-8) | Д | Pin external Actions to full commit SHAs with version comments and restrict the executing job's permissions to those needed. |
| <a id="k14-9"></a>[К14.9](../security/secure-coding/rules/delivery.md#k14-9) | П | When passing data to GitHub command files, preserve the permitted set of records, value boundaries and intended use of each field. |

<a id="reserved"></a>
## Reserved IDs outside edition 1

- **К11.4** was deferred under C3. Reconsider if a path generates a value whose unpredictability protects access.
- **К14.6** belongs to the owner of independent approval for changes to required checks under C8. See [SD-BUILD-02.3](../security/requirements/SD-BUILD-02.md#requirements). Code that verifies evidence remains in К14.2.
