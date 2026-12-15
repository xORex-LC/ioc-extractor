# Consolidated security findings and remediation

[Assessment](security-baseline-assessment-report.md) · [Coverage](baseline-coverage.md) · [Traceability](../TRACEABILITY-MATRIX.md)

2026-12-14 · `440b1d51` · Read each row with its linked review for location, evidence and prerequisites, its card for owner, controls and cases, and the [matrix](../TRACEABILITY-MATRIX.md) for asset, objective, threat and risk. The [risk register](../RISK-REGISTER.md) separates current exposure from conditional forecasts. These are planning assessments. They grant no approval.

## Open findings

Each product FIND ID appears once in the category tables. The numbered ID in a finding does not necessarily match the related risk number. Follow the links in the matrix. OPS-12 has a separate row because it blocks accepted .8. OPS-10 is represented by FIND-CSV-41 for the defect and FIND-SMB-05 for the separate alert evidence gap. Multiple checks can depend on one repair. Counts describe records, not independent vulnerabilities. The seven additions are FIND-DOC-43, FIND-OUT-43, FIND-OPS-42, FIND-OPS-43, FIND-OPS-63, FIND-OPS-72 and FIND-BUILD-23.

**Status and confidence.** All rows below remain open. Use the explicit confidence in the linked review first. Otherwise confidence is Confirmed for missing evidence or a directly inspected mechanism, High Confidence for a local outcome reported by the cited earlier review. Generalization to another target has Insufficient Evidence. Consequences requiring a particular consumer, input or concurrent failure are Hypothetical until observed. For FIND-SMB-01/02 the Medium assessment rates the evidence gap only. FIND-SMB-10 uses the recorded High potential impact to prioritize the qualification gap. Severity does not replace the risk matrix or a case result.

**Blocking scope.** Yes for a claim that depends on the missing evidence, contradicted guarantee or unaccepted High or Critical exposure. No automatic project-wide release veto follows from a draft, an advisory check or an unrelated disabled profile. Each linked decision governs its own action. Hold automatic blocking, uncontrolled purge and shared-target ACL testing under the conditions below. No row constitutes a confirmed exploit.

### Implementation changes

| Finding and evidence | Severity | Requirement | Exposure or next check |
|---|---|---|---|
| [FIND-SMB-07](smb-import-copy-review.md) | Medium | [SD-SMB-03](../requirements/SD-SMB-03.md#acceptance) | Source locks leave shared sample state unprotected. Isolate state and qualify concurrent listing. |
| [FIND-SMB-11](smb-fetch-review.md) | High | [SD-SMB-01](../requirements/SD-SMB-01.md#acceptance) | A settled metadata key can hide changed content. Compare stable versions across restart. |
| [FIND-SMB-13](smb-import-queue-review.md) | High | [SD-SMB-02](../requirements/SD-SMB-02.md#acceptance) | A vanished conflict can allow automatic recovery. Persist the hold until authoritative resolution. |
| [FIND-DOC-22](doc-02-review.md) | Medium | [SD-DOC-02](../requirements/SD-DOC-02.md#acceptance) | Unavailable file status can look empty and errors expose paths. Separate read failure and sanitize CLI errors. |
| [FIND-DOC-33](doc-03-review.md) | High | [SD-DOC-03](../requirements/SD-DOC-03.md#acceptance) | JDBC can strand rejected work. Represent every supported terminal outcome and prove queue progress. |
| [FIND-DOC-53](doc-05-review.md) | High | [SD-DOC-05](../requirements/SD-DOC-05.md#acceptance) | Preview can change lifecycle state and projections. Refuse preview before any required transition. |
| [FIND-CSV-41](csv-04-review.md) | High | [SD-CSV-04](../requirements/SD-CSV-04.md#acceptance) | SQL NULL can break status and health. Preserve absent scheduling and distinguish failed reads. |
| [FIND-CSV-42](csv-04-review.md) | High | [SD-CSV-04](../requirements/SD-CSV-04.md#acceptance) | Historical replay can renew or reactivate an IOC. Keep supplier eligibility independent of replay time. |
| [FIND-STATE-12](state-01-review.md) | High | [SD-STATE-01](../requirements/SD-STATE-01.md#acceptance) | A failed write can leave the pool unable to recover. Retire uncertain connections and verify in-process retry. |
| [FIND-STATE-52](state-05-review.md) | High | [SD-STATE-05](../requirements/SD-STATE-05.md#acceptance) | Cleanup can remove a registered replay's input. Protect dependencies until pin or terminal disposition. |
| [FIND-STATE-53](state-05-review.md) | Medium | [SD-STATE-05](../requirements/SD-STATE-05.md#acceptance) | A protected prefix can starve later cleanup. Demonstrate bounded forward progress. |
| [FIND-OUT-32](out-03-review.md) | High | [SD-OUT-03](../requirements/SD-OUT-03.md#acceptance) | Retry can target an old directory and release local evidence. Compare full destination before counting, sending and cleanup. |
| [FIND-OPS-22](ops-02-review.md) | High | [SD-OPS-02](../requirements/SD-OPS-02.md#acceptance) | Different logical filenames select different profile inputs. Check the exact activation set. |
| [FIND-OPS-23](ops-02-review.md) | Medium | [SD-OPS-02](../requirements/SD-OPS-02.md#acceptance) | Failed rollback preparation can leave no live file. Prepare restoration before moving the candidate. |
| [FIND-OPS-42](ops-04-review.md) | High | [SD-OPS-04](../requirements/SD-OPS-04.md#acceptance) | Component success or body alone can qualify activation. Require HTTP and aggregate readiness on all paths. |
| [FIND-OPS-54](ops-05-review.md) | Medium | [SD-OPS-05](../requirements/SD-OPS-05.md#acceptance) | The health CLI prints the supplied URL. Exclude sensitive components on success and failure. |
| [FIND-OPS-71](ops-07-review.md) | High | [SD-OPS-07](../requirements/SD-OPS-07.md#acceptance) | Purge can proceed after a failed stop and remove backups. Require shutdown and independent recovery proof. |
| [FIND-BUILD-41](build-04-review.md) | Medium | [SD-BUILD-04](../requirements/SD-BUILD-04.md#acceptance) | Draft repair can write before a later conflict. Preflight every identity and asset before mutation. |
| [OPS-12](smb-fetch-review.md) | High | [SD-SMB-01](../requirements/SD-SMB-01.md#acceptance) | A competing writer can lose an input. Require exclusive atomic publication or refusal. |
| [FIND-OPS-72](ops-07-review.md#installer-recovery) | High | [SD-OPS-07](../requirements/SD-OPS-07.md#acceptance) | Installer recovery can restart an uncertain set. Require confirmed restoration before starting. |

### Architecture decisions

| Finding and evidence | Severity | Requirement | Exposure or next check |
|---|---|---|---|
| [FIND-SMB-03](smb-import-queue-review.md) | High | [SD-SMB-02](../requirements/SD-SMB-02.md#acceptance) | A permanent refusal before pinning can delay the global head. Classify failure and resolve ownership before releasing later work. |
| [FIND-SMB-04](smb-import-queue-review.md) | High | [SD-SMB-02](../requirements/SD-SMB-02.md#acceptance) | Terminal reports depend on a snapshot that early refusal lacks. Require an owned rejection record and quarantine evidence. |
| [FIND-SMB-12](smb-import-queue-review.md) | High | [SD-SMB-02](../requirements/SD-SMB-02.md#acceptance) | Count-based cleanup can select unexpired evidence. Define and enforce retention precedence before replay. |
| [FIND-OUT-41](out-04-review.md) | Medium | [SD-OUT-04](../requirements/SD-OUT-04.md#acceptance) | Establish grants per source, purpose and recipient before automatic action. |
| [FIND-OUT-42](out-04-review.md) | Medium | [SD-OUT-04](../requirements/SD-OUT-04.md#acceptance) | Obtain correction and withdrawal evidence independently of delivery. |
| [FIND-OPS-53](ops-05-review.md) | Medium | [SD-OPS-05](../requirements/SD-OPS-05.md#acceptance) | A retained event need not prove authorization. Preserve actor and intent independently. |

### Security control improvements

| Finding and evidence | Severity | Requirement | Exposure or next check |
|---|---|---|---|
| [FIND-SMB-06](smb-import-copy-review.md) | High | [SD-SMB-03](../requirements/SD-SMB-03.md#acceptance) | Full enumeration precedes selection. Bound retained names and entries and reject incomplete scans. |
| [FIND-SMB-08](smb-import-copy-review.md) | High | [SD-SMB-03](../requirements/SD-SMB-03.md#acceptance) | Metadata checks leave stream growth and cancellation open. Enforce cumulative byte and time limits before publication. |
| [FIND-SMB-09](smb-import-copy-review.md) | High | [SD-SMB-03](../requirements/SD-SMB-03.md#acceptance) | Copies compete without aggregate reservation. Account for replay and abandoned bytes across JVMs. |
| [FIND-DOC-43](doc-04-review.md) | Medium | [SD-DOC-04](../requirements/SD-DOC-04.md#acceptance) | Unknown scope may receive broad codes. Qualify actionable classifications independently. |
| [FIND-OPS-43](ops-04-review.md) | Low | [SD-OPS-04](../requirements/SD-OPS-04.md#acceptance) | Large replies can consume probe resources. Bound response bodies and verify recovery. |
| [FIND-BUILD-11](build-01-review.md) | Medium | [SD-BUILD-01](../requirements/SD-BUILD-01.md#acceptance) | Verify wrapper, plugins, cached tools and both packaged classpaths against trusted inputs. |

### Verification and testing

| Finding and evidence | Severity | Requirement | Exposure or next check |
|---|---|---|---|
| [FIND-SMB-01](smb-fetch-review.md) | Medium | [SD-SMB-01](../requirements/SD-SMB-01.md#acceptance) | Verify actual cancellation, resource release and later service on the target. |
| [FIND-SMB-02](smb-fetch-review.md) | Medium | [SD-SMB-01](../requirements/SD-SMB-01.md#acceptance) | Observe rejection through the admission journal and SQLite, then prove later progress. |
| [FIND-SMB-05](smb-import-queue-review.md) | Medium | [SD-SMB-02](../requirements/SD-SMB-02.md#acceptance) | A missing deadline can break backlog visibility. Cross-check C4 status and an independent alert. |
| [FIND-SMB-10](smb-import-copy-review.md) | High | [SD-SMB-03](../requirements/SD-SMB-03.md#acceptance) | Adoption, producer denial and exact cleanup remain unproved. Correct fixture ownership and verify the actual ACL result. |
| [FIND-DOC-01](document-intake-review.md) | Medium | [SD-DOC-01](../requirements/SD-DOC-01.md#acceptance) | Verify parsing limits and cleanup on the installed corpus and filesystem. |
| [FIND-DOC-02](document-intake-review.md) | High | [SD-DOC-01](../requirements/SD-DOC-01.md#acceptance) | Reconcile interrupted preparation and promotion through each artifact and receipt. |
| [FIND-DOC-21](doc-02-review.md) | Medium | [SD-DOC-02](../requirements/SD-DOC-02.md#acceptance) | Verify competing releases and durable admission identity under both journal profiles. |
| [FIND-DOC-31](doc-03-review.md) | Medium | [SD-DOC-03](../requirements/SD-DOC-03.md#acceptance) | Check stable handoff and recovery when the producer changes the path. |
| [FIND-DOC-41](doc-04-review.md) | Medium | [SD-DOC-04](../requirements/SD-DOC-04.md#acceptance) | Repeat boundary and attribution comparisons with installed rules and resource limits. |
| [FIND-DOC-51](doc-05-review.md) | Medium | [SD-DOC-05](../requirements/SD-DOC-05.md#acceptance) | Confirm policy stops, concurrent plans and shutdown effects across routes. |
| [FIND-CSV-11](csv-01-review.md) | Medium | [SD-CSV-01](../requirements/SD-CSV-01.md#acceptance) | Verify source identity and local ownership through interrupted claim and copy. |
| [FIND-CSV-21](csv-02-review.md) | Medium | [SD-CSV-02](../requirements/SD-CSV-02.md#acceptance) | Check dialect ambiguity, field limits and preview against the installed catalog. |
| [FIND-CSV-31](csv-03-review.md) | Medium | [SD-CSV-03](../requirements/SD-CSV-03.md#acceptance) | Check authorized fill, replacement, renewal and atomic fan-out against independent expected rows. |
| [FIND-STATE-11](state-01-review.md) | Medium | [SD-STATE-01](../requirements/SD-STATE-01.md#acceptance) | Cover remaining SQL families, identifiers and unrelated-record preservation. |
| [FIND-STATE-21](state-02-review.md) | Medium | [SD-STATE-02](../requirements/SD-STATE-02.md#acceptance) | Compare durable identity, receipts and effects across both stores and all restart boundaries. |
| [FIND-STATE-31](state-03-review.md) | Medium | [SD-STATE-03](../requirements/SD-STATE-03.md#acceptance) | Rehearse interrupted migration and reject inconsistent restore pairs. |
| [FIND-STATE-51](state-05-review.md) | Medium | [SD-STATE-05](../requirements/SD-STATE-05.md#acceptance) | Check all live references and cleanup bounds under competing maintenance. |
| [FIND-STATE-61](state-06-review.md) | Medium | [SD-STATE-06](../requirements/SD-STATE-06.md#acceptance) | Check cancelled callbacks, lost events and reconciliation under shutdown and restart. |
| [FIND-OUT-11](out-01-review.md) | Medium | [SD-OUT-01](../requirements/SD-OUT-01.md#acceptance) | Verify projection generations and CSV fidelity under concurrent update and reader failure. |
| [FIND-OUT-21](out-02-review.md) | Medium | [SD-OUT-02](../requirements/SD-OUT-02.md#acceptance) | Compare slice membership, slots and covered revisions across interrupted exports. |
| [FIND-OUT-31](out-03-review.md) | Medium | [SD-OUT-03](../requirements/SD-OUT-03.md#acceptance) | Check actual payload after acknowledgement loss before relying on marker recovery. |
| [FIND-OPS-21](ops-02-review.md) | Medium | [SD-OPS-02](../requirements/SD-OPS-02.md#acceptance) | Verify effective inputs and rollback on the deployed profile. |
| [FIND-OPS-31](ops-03-review.md) | Medium | [SD-OPS-03](../requirements/SD-OPS-03.md#acceptance) | Confirm effective encryption, share roles and credential rotation on target. |
| [FIND-OPS-41](ops-04-review.md) | Medium | [SD-OPS-04](../requirements/SD-OPS-04.md#acceptance) | Check actual observers and intended service ownership including local users. |
| [FIND-OPS-51](ops-05-review.md) | Medium | [SD-OPS-05](../requirements/SD-OPS-05.md#acceptance) | Check disclosure across producers, channels, archives and failures. |
| [FIND-LIB-11](lib-01-review.md) | Medium | [SD-LIB-01](../requirements/SD-LIB-01.md#acceptance) | Qualify caller executors, callback rejection and cancellation under saturation. |
| [FIND-LIB-21](lib-02-review.md) | Medium | [SD-LIB-02](../requirements/SD-LIB-02.md#acceptance) | Verify provider errors, context restoration and redaction in independent consumers. |
| [FIND-LIB-31](lib-03-review.md) | Medium | [SD-LIB-03](../requirements/SD-LIB-03.md#acceptance) | Confirm incomplete property inspection cannot authorize an unknown source. |
| [FIND-LIB-41](lib-04-review.md) | Medium | [SD-LIB-04](../requirements/SD-LIB-04.md#acceptance) | Verify recovery proof, boot scope and stale revocation rejection at the consumer. |
| [FIND-BUILD-21](build-02-review.md) | Medium | [SD-BUILD-02](../requirements/SD-BUILD-02.md#acceptance) | Prove credential isolation and exact job results with protected negative runs. |
| [FIND-BUILD-51](build-05-review.md) | Medium | [SD-BUILD-05](../requirements/SD-BUILD-05.md#acceptance) | Bind signing approval to the exact bundle and prove clean consumption on each destination. |

### Operations

| Finding and evidence | Severity | Requirement | Exposure or next check |
|---|---|---|---|
| [FIND-CSV-23](csv-02-review.md) | Medium | [SD-CSV-02](../requirements/SD-CSV-02.md#acceptance) | Document intake and managed routes can differ. Restrict readers and qualify raw copies and spreadsheet handling. |
| [FIND-STATE-33](state-03-review.md) | Medium | [SD-STATE-03](../requirements/SD-STATE-03.md#acceptance) | Verify independent freshness, access, retention and integrity of stored copies. |
| [FIND-STATE-41](state-04-review.md) | Medium | [SD-STATE-04](../requirements/SD-STATE-04.md#acceptance) | Confirm uncertainty, admission and checkpoint recovery with the actual time source. |
| [FIND-OUT-33](out-03-review.md) | Medium | [SD-OUT-03](../requirements/SD-OUT-03.md#acceptance) | Authenticate the reference independently and check receiver history after restart. |
| [FIND-OUT-43](out-04-review.md) | Medium | [SD-OUT-04](../requirements/SD-OUT-04.md#acceptance) | Restrict full URL copies to approved recipients and verify field-level distribution. |
| [FIND-OPS-11](ops-01-review.md) | Medium | [SD-OPS-01](../requirements/SD-OPS-01.md#acceptance) | Reconcile all loaded configuration sources, overrides and their write authority. |
| [FIND-OPS-33](ops-03-review.md) | Medium | [SD-OPS-03](../requirements/SD-OPS-03.md#acceptance) | Qualify peer binding and revocation for open data and notification sessions. |
| [FIND-OPS-61](ops-06-review.md) | Medium | [SD-OPS-06](../requirements/SD-OPS-06.md#acceptance) | Confirm archive, JVM and effective unit authority for each installation mode. |
| [FIND-OPS-63](ops-06-review.md) | High | [SD-OPS-06](../requirements/SD-OPS-06.md#acceptance) | Default JVM falls within advisory ranges. Obtain build-specific dispositions and qualify patched images. |
| [FIND-BUILD-43](build-04-review.md) | Medium | [SD-BUILD-04](../requirements/SD-BUILD-04.md#acceptance) | Rehearse disputed release withdrawal with independent consumer confirmation. |

### Security process

| Finding and evidence | Severity | Requirement | Exposure or next check |
|---|---|---|---|
| [FIND-BUILD-23](build-02-review.md) | Medium | [SD-BUILD-02](../requirements/SD-BUILD-02.md#acceptance) | Require independent approval for changes to mandatory criteria and baselines. |
| [FIND-BUILD-31](build-03-review.md) | Medium | [SD-BUILD-03](../requirements/SD-BUILD-03.md#acceptance) | Define feed age, inventory and incomplete report rejection before release. |

## Documentation and process discrepancies

| ID | Severity and status | Basis, exposure and disposition |
|---|---|---|
| FIND-BASE-01 | Medium · Corrected in English | The [model](../THREAT-MODEL.md) collapsed runtime principals and channels and blurred target behavior with implementation. [Architecture inspection](baseline-coverage.md#component-and-domain-coverage) and S2, C4, O4 and O7 show why operators could assume unavailable protection. Recheck on boundary changes. |
| FIND-BASE-02 | Low · Corrected in English | The scenario summary omitted documented STRIDE classes. The [issue review](github-issues-review.md) understated the inherent rating. The [requirements index](../requirements/README.md) had older draft dates. Compare matrix arithmetic, inventory and anchors before publication. |
| FIND-BASE-03 | Low · Open | The [tools overview](../../../tools/README.md) understates the standalone inventory. A reviewer following it could miss a consumer. Build owners should reconcile it to the fixture registry and ten actual resolutions. Outside security documentation. Translation maintainers also need the English changes before bilingual publication. |

These three records rate documentation effects. They are outside the product trace denominator. All have Confirmed confidence. The corrected descriptions do not close any implementation gap. The open documentation item affects publication accuracy and does not change application behavior.

## Prioritized remediation roadmap

This is a proposal for the owners named on the cards. P0 means hold the stated action pending resolution. P1 covers high-priority improvements, P2 planned changes and P3 maintenance. Severity measures the individual finding. Priority also reflects enabled paths, dependencies and pending decisions. The table abbreviates FIND identifiers by group. OPS-12 refers to the known issue. The table covers the open categories above. Reopen a decision when the affected code, caller, provider, policy, environment or evidence changes.

| Priority and work | Related findings | Dependency, action and expected benefit | Required proof | Complexity |
|---|---|---|---|---|
| P0 · Intake and storage | OPS-12, SMB-01/02/11 | Agree producer and filesystem assumptions. Enforce exclusive handoff and stable content identity to avoid replacement and missed corrections. | S1 B-05, B-08–12, C-01–04 including competing writers and restart | High |
| P0 · Operations | FIND-OPS-71/72, STATE-31/33 | Hold unsafe purge and disputed restart. Establish verified stop, independent backup and bounded restore before destructive maintenance. | O7 B-01/02 and C-01, proposed joint O4/O7 exercise, P3 mismatched pairs, sidecars and failed stop | Medium |
| P0 · Managed import | SMB-03/04/12/13, CSV-41/42, STATE-52 | Hold unsafe recovery and historical replay. Resolve ownership, protect the parent, preserve eligibility and restore reliable status before releasing held work. | S2 and C4 through commit, interruption, expiry and competing cleanup. Observe both databases and CLI/Actuator. | High |
| P0 · Runtime and release | OPS-61/63, BUILD-31 | Hold default runtime clearance. Identify running JVMs, obtain vendor dispositions, qualify replacements and repeat fresh candidate SCA. | O6 B-03/C-01, BLD3 reports with approved freshness and applicability | Medium |
| P0 · Delivery and use | OUT-32/41/42 | Hold destination changes with outstanding work and automatic use without authority. Bind retries and retention to the destination. Define receiver grants, correction and expiry. | E3 B-02, E4 B-01/02 and receiver C-01 with restart and changed target | High |
| P1 · Input and resource owners | SMB-05–10, CSV-11/21/31, DOC-01/02/21/31/33 | Establish isolated test ownership before target work. Bound listing, shared allocations and cancellation. Separate permanent refusal from delay and prove later progress. | G01/G06, both journals, source pressure, denial-specific controls, no unrelated cleanup | High |
| P1 · Application and JDBC | DOC-51/53, STATE-11/12/21/51/53/61 | Separate preview admission from mutation. Fence uncertain pool state and ensure cleanup progresses without losing evidence. | D5, P1/P2/P5/P6 under capacity return, cancellation, protected prefixes and restart | High |
| P1 · Bootstrap and packaging | OPS-11/21–23/41/42 | Bind validation to the installed effective set. Prepare rollback first. Require aggregate status on every activation route. | O1/O2/O4 with changed profiles, conflicting status and failed restoration | Medium |
| P1 · Operations and transport | DOC-22, OPS-31/33/51/53/54 | Qualify peer revocation, redact CLI failures and protect audit evidence. Avoid inferring success from a lost signal. | G05/G08, denied reads, session rotation, redaction and output loss | Medium |
| P1 · Release engineering | BUILD-11/21/23/41/43/51 | Protect independent gate and input authority. Compare all assets before repair. Bind signatures to the reviewed bundle and rehearse withdrawal. | BLD1–5 on protected refs with stale, missing, mixed and re-edited cases plus clean consumers | High |
| P2 · Data and time owners | DOC-41/43, CSV-23, OUT-11/21/31/33/43, STATE-41 | Qualify match semantics, content grants, projection and receiver history. Require trusted time evidence where selected. Withhold unapproved feeds meanwhile. | D4, E1–4, P4 with restricted fields, clock uncertainty, changed revisions and observed reader state | High |
| P2 · Library owners | LIB-11/21/31/41 | Qualify callbacks, sinks, incomplete inspection and trust recovery under independent callers. Review compatibility before any public API change. | L1–4 consumer tests, rejection, restart and provider failure | Medium |
| P3 · Probe and documentation owners | OPS-43, BASE-03 | Agree response limits, verify bounded handling and reconcile inventory and translations. | O4 B-03, bilingual checks and fixture inventory | Low |

Keep controls with the present owners. Scheduling policy and durable authority belong to the application, transfer and SQL behavior to adapters, and process limits to packaging. Reusable concurrency, logging, events, configuration and time APIs cannot enforce application-level ownership or recipient policy. No dependency, library API or version change has been approved.
