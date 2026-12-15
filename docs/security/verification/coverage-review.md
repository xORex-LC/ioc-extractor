# Coverage review · Secure Design and Threat Modeling

[Русская версия](../ru/verification/coverage-review.md) · [Procedure](../../conventions/security-engineering-convention.md#coverage) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md)

2026-12-13 · `6899d35d` · [Original review](service-review.md) and local design records. The review follows the installation template and explicitly enabled paths through the caller, storage, restart and consumer. Each route below links to its acceptance plan. The card owner collects evidence. The project owner decides on risks.

**Decision pending.** Start with G01–G04 before endorsing the model. Resolve G05–G09 before qualifying each affected profile. Recheck existing assumptions for every changed caller, trust boundary, storage path, recipient or release channel. The 37 original paths now have a cross-cutting companion E4. Its SI-3 review, all additions and proposed limits remain open.

The additions inherit SI-2 for existing controls. Apply SI-3 to E4 and any change that introduces a new trust authority, including independent signing, audit admission or a new release trust root. Reassess the proposed scores against the actual profile. For each new risk the projected drop to Low likelihood assumes both B and C succeed and ownership is maintained. Missing proof leaves the current exposure open.

<a id="baseline"></a>
## Baseline before this revision

Across 13 classes and eight groups, P means a plan existed (40), H partial coverage (60), M a missing decision (2), and — inapplicable (2). These are judgments of design coverage. No cell certifies a control. Libraries and builds do not decide whether an IOC is true. Revisit both exclusions if they start making content decisions.

[S · SMB, D · documents, C · managed CSV, P · state, E · output, O · operations, L · libraries, BLD · build](service-review.md)

| Class | S | D | C | P | E | O | L | BLD |
|---|---|---|---|---|---|---|---|---|
| Identity and origin | H | H | H | H | H | H | H | P |
| Authority | P | H | P | H | P | H | H | P |
| Object substitution | P | P | P | H | P | P | H | P |
| Interpretation | H | H | H | H | H | H | H | H |
| IOC accuracy | H | M | M | H | H | H | — | — |
| Data loss | P | P | P | H | P | P | H | H |
| Disclosure | H | P | H | H | H | P | P | P |
| Resource limits | P | P | P | H | H | H | H | H |
| Operation integrity | P | P | P | P | P | H | H | P |
| Replay and order | P | P | P | P | H | H | P | P |
| Isolation | H | H | H | H | H | P | H | H |
| Audit and alerts | P | H | H | H | H | H | H | H |
| Recovery | P | P | P | H | H | H | H | H |

<a id="g01"></a>
## G01 · Commit boundaries

[D1](../requirements/SD-DOC-01.md#acceptance) · [P1](../requirements/SD-STATE-01.md#acceptance) · [P2](../requirements/SD-STATE-02.md#acceptance) · [C3](../requirements/SD-CSV-03.md#acceptance)

Corrected RISK-DOC-04 and RISK-STATE-21 using the unchanged axes. Medium × Critical gives Critical. Low × Critical remains a High forecast. Both FAIL decisions stand. Intake and storage must verify both axes for the target profile. Compare D1 B-03 and P1 B-02 surviving document artifacts with atomic C3 B-02 import and P2 B-01/C-01 receipt recovery. Require one logical effect after restart, with matching lineage, deadlines and revisions.

2026-12-13 · The project owner agreed to the [recovery contract](../requirements/SD-STATE-02.md#g01) and [current atomic units](../requirements/SD-STATE-01.md#owners). This decision covers the design only. Reassess the likelihood of harmful recovery separately from the likelihood of interruption. No residual risk was accepted.

2026-12-13 · [G01 recovery review](state-02-review.md#g01) on `440b1d51` found no repeat effect in the local comparisons. The installation template uses file journals alongside the two databases. The evidence supports revisiting both likelihoods but does not establish Medium across profiles or qualify a reduction to Low. Independent review, remaining B/C cases and owner decisions are open.

<a id="g02"></a>
## G02 · Purpose and accuracy

[S1](../requirements/SD-SMB-01.md#acceptance) · [D4](../requirements/SD-DOC-04.md#acceptance) · [D5](../requirements/SD-DOC-05.md#acceptance) · [C3](../requirements/SD-CSV-03.md#acceptance) · [P4](../requirements/SD-STATE-04.md#acceptance) · [E2](../requirements/SD-OUT-02.md#acceptance) · [E3](../requirements/SD-OUT-03.md#acceptance) · [E4](../requirements/SD-OUT-04.md#acceptance)

The two missing decisions now have a proposal in [E4](out-04-review.md). Trace correct, false and corrected indicators from an authorized writer through a partial processing result, merged fields and expiry. Show what the receiver actually used. Do not infer agent enforcement from publication. RISK-OUT-41 is conditional on automatic use.

<a id="g03"></a>
## G03 · CSV routes and readers

[D3](../requirements/SD-DOC-03.md#acceptance) · [D1](../requirements/SD-DOC-01.md#acceptance) · [C1](../requirements/SD-CSV-01.md#acceptance) · [C2](../requirements/SD-CSV-02.md#acceptance) · [C3](../requirements/SD-CSV-03.md#acceptance) · [E1](../requirements/SD-OUT-01.md#acceptance) · [E2](../requirements/SD-OUT-02.md#acceptance) · [E3](../requirements/SD-OUT-03.md#acceptance)

[G03 local comparison](csv-02-review.md#g03) · Identical bytes took distinct document and managed paths. Check the row and delivery decisions separately. Trace readers of retained originals as well as E1–E3. Local E1 and E2 round trips establish field fidelity for one mapping. Live E3 and spreadsheet use remain unqualified. No bypass was established.

<a id="g04"></a>
## G04 · Restore and deletion

[P2](../requirements/SD-STATE-02.md#acceptance) · [P3](../requirements/SD-STATE-03.md#acceptance) · [P5](../requirements/SD-STATE-05.md#acceptance) · [C4](../requirements/SD-CSV-04.md#acceptance) · [O2](../requirements/SD-OPS-02.md#acceptance) · [O7](../requirements/SD-OPS-07.md#acceptance) · [E3](../requirements/SD-OUT-03.md#acceptance)

Rehearse [coordinated recovery](../../guides/daemon-operations.md#backup-and-recovery) with all writers stopped. Include both DBs with sidecars and WAL, file journals, owned sources, snapshots, referenced workspaces, pinned slices, matching binaries and config including external paths. Separate rebuildable projections. Check integrity and foreign keys, then application invariants and recovery objectives in P3. Keep automatic purge excluded under FIND-OPS-71 until O7 evidence exists.

[G04 local exercise](state-03-review.md#g04) · One staged delivery recovered. All five unsuitable sets passed per-file SQLite checks. The separate offline comparison supplies limited evidence for P3 B-02. Target admission and removal remain open.

<a id="g05"></a>
## G05 · Peer and freshness

[S1](../requirements/SD-SMB-01.md#acceptance) · [O3](../requirements/SD-OPS-03.md#acceptance) · [E2](../requirements/SD-OUT-02.md#acceptance) · [E3](../requirements/SD-OUT-03.md#acceptance) · [P4](../requirements/SD-STATE-04.md#acceptance) · [L4](../requirements/SD-LIB-04.md#acceptance) · [O5](../requirements/SD-OPS-05.md#acceptance)

[O3.3](ops-03-review.md#g05) covers data and notification sessions. THR-SMB-05/06 link to O3 and O5. The [E2/E3 comparison](out-03-review.md#g05) separated discovery from verification and compared an intact older generation after restart in a local fixture. Verify independent origin, peer revocation, missed updates, clock uncertainty, authorized rollback and recovery with the actual receiver. Keep ING-16 open.

<a id="g06"></a>
## G06 · Combined resource limits

[S1](../requirements/SD-SMB-01.md#acceptance) · [S2](../requirements/SD-SMB-02.md#acceptance) · [S3](../requirements/SD-SMB-03.md#acceptance) · [D1](../requirements/SD-DOC-01.md#acceptance) · [C1](../requirements/SD-CSV-01.md#acceptance) · [P5](../requirements/SD-STATE-05.md#acceptance) · [P6](../requirements/SD-STATE-06.md#acceptance) · [O6](../requirements/SD-OPS-06.md#acceptance) · [L1](../requirements/SD-LIB-01.md#acceptance) · [L2](../requirements/SD-LIB-02.md#acceptance)

Run S1 B-06 and S3 B-05 together. Record total bytes per volume and JVM, key and worker counts, cancellation latency and retained files at saturation. Check alert delivery before reserve loss, restart and fair progress after cleanup. Assess current global FIFO separately from proposed source queues. The [notification rule](smb-import-queue-review.md#escalation) is agreed. Timing values and delivery mechanism remain open.

[Local G06 evidence](smb-pilot-review.md#g06) · A document waiter remained blocked after interruption. Two JVMs shared document reservations while CSV snapshots used separate accounting. The target joint case remains open.

<a id="g07"></a>
## G07 · SQL and stored copies

[P1](../requirements/SD-STATE-01.md#acceptance) · [P2](../requirements/SD-STATE-02.md#acceptance) · [P3](../requirements/SD-STATE-03.md#acceptance) · [P5](../requirements/SD-STATE-05.md#acceptance) · [O5](../requirements/SD-OPS-05.md#acceptance)

[G07](state-01-review.md#g07) maps statement families and compares two schemas and unrelated records. No SQL injection was established. Complete B-01 for the remaining writers. [P3.3](state-03-review.md#g07) records observed copy modes. Target permissions, independent integrity, retention and media protection remain open.

<a id="g08"></a>
## G08 · Operator authority and audit

[O1](../requirements/SD-OPS-01.md#acceptance) · [O2](../requirements/SD-OPS-02.md#acceptance) · [O3](../requirements/SD-OPS-03.md#acceptance) · [O4](../requirements/SD-OPS-04.md#acceptance) · [O5](../requirements/SD-OPS-05.md#acceptance) · [D2](../requirements/SD-DOC-02.md#acceptance) · [C4](../requirements/SD-CSV-04.md#acceptance) · [L2](../requirements/SD-LIB-02.md#acceptance) · [L3](../requirements/SD-LIB-03.md#acceptance) · [O7](../requirements/SD-OPS-07.md#acceptance)

[G08](ops-05-review.md#g08) compares status, resume, replay, activation and removal duties. Check [override coverage](ops-01-review.md#g08) and [loss of queue visibility](csv-04-review.md#g08). OPS-10 remains open. Loopback does not identify a user. Verify host permissions, durable intent and independent alerts.

<a id="g09"></a>
## G09 · Build and distribution trust

[O6](../requirements/SD-OPS-06.md#acceptance) · [BLD1](../requirements/SD-BUILD-01.md#acceptance) · [BLD2](../requirements/SD-BUILD-02.md#acceptance) · [BLD3](../requirements/SD-BUILD-03.md#acceptance) · [BLD4](../requirements/SD-BUILD-04.md#acceptance) · [BLD5](../requirements/SD-BUILD-05.md#acceptance)

2026-12-14 · `440b1d51` · SI-2 · Compared [packaged bytes](build-01-review.md#g09), [CI checks](build-02-review.md#g09), [both reports](build-03-review.md#g09) and [one installation](ops-06-review.md#g09). GitHub access for the [release](build-04-review.md#g09) and [libraries](build-05-review.md#g09) was read-only. The v0.3.0 archive matched its record. The host ran a separate build. Input provenance, feed currency, failed draft repair and withdrawal at clients remain open. No clearance.

## Evidence and reference points

The [local run](service-review.md#gates) predates the additions. Existing tests and static review do not qualify new B/C cases. Record exact revision, enabled profile, actor, inputs, pre/post state, observed outcome, timing, cleanup and remaining uncertainty. Review failures and skipped cases before re-rating. The sources below inform the questions. G01–G09 and the risk scale are local.

- G01–G09 · [OWASP Threat Modeling](https://cheatsheetseries.owasp.org/cheatsheets/Threat_Modeling_Cheat_Sheet.html) · [NIST SSDF 1.1 PW.1, PW.2, PW.8](https://nvlpubs.nist.gov/nistpubs/SpecialPublications/NIST.SP.800-218.pdf)
- G03, G07, G08 · [OWASP ASVS 5.0.0 · 1.2.10, 1.2.4, V14, V16](https://raw.githubusercontent.com/OWASP/ASVS/v5.0.0/5.0/docs_en/OWASP_Application_Security_Verification_Standard_5.0.0_en.csv)
- G04, G09 · [NIST CSF 2.0 · PR.DS-11, RC.RP-03, PR.PS-05](https://nvlpubs.nist.gov/nistpubs/CSWP/NIST.CSWP.29.pdf) · [SQLite WAL](https://www.sqlite.org/wal.html)
- G05 · [Microsoft SMB](https://learn.microsoft.com/en-us/windows-server/storage/file-server/smb-security) · [TUF](https://theupdateframework.github.io/specification/latest/)
- G06 · [MITRE CWE-770](https://cwe.mitre.org/data/definitions/770.html)
- G07 · [OWASP SQL](https://cheatsheetseries.owasp.org/cheatsheets/SQL_Injection_Prevention_Cheat_Sheet.html) · [SQLite WAL](https://www.sqlite.org/wal.html)
- G08 · [OWASP Logging](https://cheatsheetseries.owasp.org/cheatsheets/Logging_Cheat_Sheet.html)
- G09 · [SLSA 1.2](https://slsa.dev/spec/v1.2/verifying-artifacts) · [GitHub](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-protected-branches/about-protected-branches)
