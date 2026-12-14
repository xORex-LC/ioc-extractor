# SD-STATE-02 · Recovering durable admissions

[Русская версия](../ru/verification/state-02-review.md) · [SD-STATE-02](../requirements/SD-STATE-02.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#state-02)

1 · Retrospective review of existing controls · SI-2 · 2026-12-13 · 6899d35d · Application and JDBC

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#state-02) · [THREAT-REGISTER](../THREAT-REGISTER.md#state-02) · [RISK-REGISTER](../RISK-REGISTER.md#state-02)

4–6 · [Design options](../requirements/SD-STATE-02.md#owners) · [Recovery](../requirements/SD-STATE-02.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Journal replace matches occurrence, version and phase. Import recovery reconciles claims before processing the global head, with separate bounds per stage (template batch 100). Document promotion compares actual commits to the plan.

[DocumentPromotionCoordinator](../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/DocumentPromotionCoordinator.java), [DataframeImportRecoveryService](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportRecoveryService.java), [JdbcDocumentAdmissionJournal](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentAdmissionJournal.java), [JdbcImportDeliveryLedger](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportDeliveryLedger.java), [JdbcImportCommitEvidenceStore](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportCommitEvidenceStore.java)

Tests cover durable document boundaries, bounded import drain and stale registration finalization. JDBC owner to verify mixed recovery under contention.

[DocumentPromotionRecoveryIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/DocumentPromotionRecoveryIT.java), [DataframeImportRecoveryServiceTest](../../../core/ioc-application/src/test/java/com/iocextractor/application/dataframeimport/DataframeImportRecoveryServiceTest.java), [JdbcObservationRegistrationStoreIT](../../../adapters/adapter-store-jdbc/src/test/java/com/iocextractor/adapter/out/store/jdbc/JdbcObservationRegistrationStoreIT.java)

**FIND-STATE-21** · Medium · Application and JDBC · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#state-02) · [Return criteria](../requirements/SD-STATE-02.md#acceptance)

<a id="g01"></a>
### G01 · Can an interrupted operation change the result?

2026-12-13 · `440b1d516bcf5f0f1ff0ff3a2fedae80208fb22c` · SI-2. This review checks the existing [recovery contract](../requirements/SD-STATE-02.md#g01). The caller can supply a document or a delivery. The service and authorized operator can change recovery state. Suppliers need no such access. Assume one consistent installation, exclusive access to private files and no independent rollback of either database. Revisit these assumptions under [G04](coverage-review.md#g04).

**Document.** Start from a canonical row and follow its artifact marker back to the observation, source, lifecycle mode and plan. [JdbcDocumentCommitMarkers](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcDocumentCommitMarkers.java#L23) checks this identity. [JdbcRunLedger](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcRunLedger.java#L145) binds the plan to the registered run. [Promotion](../../../core/ioc-application/src/main/java/com/iocextractor/application/ingest/DocumentPromotionCoordinator.java#L216) requires a current claim and STARTED before writing missing parts. It checks the full set before advancing the run, then checks projection coverage and archives the source. A completed run can finish its admission handshake without writing rows again. A new CLI invocation creates a [new ID](../../../adapters/adapter-cli-picocli/src/main/java/com/iocextractor/adapter/in/cli/ExtractCommand.java#L67). Daemon recovery evidence cannot establish recovery of an interrupted registered oneshot.

**Managed import.** Local and SMB deliveries, including separately authorized re-imports, reach the same [promotion step](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportPromotionService.java#L62). Follow a slot or row back through `import_commit` to the delivery, sequence, observation, source, snapshot, contract and sealed stage. The [writer](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriter.java#L180) checks [identity](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcCanonicalImportWriter.java#L1313) before reuse and checks again under write ownership on a miss. Rows, slots, revisions and receipt commit together. Only then can PROMOTING advance. During [finalization](../../../core/ioc-application/src/main/java/com/iocextractor/application/dataframeimport/DataframeImportProcessingService.java#L225) a missing receipt contradicts the committed state. A read failure defers the operation. The report reader looks up the delivery ID. Full identity validation belongs to promotion. Check consistency through finalization separately after restore.

| Case and owner | Observed against uninterrupted execution | Remaining evidence |
|---|---|---|
| [D1 B-03](../requirements/SD-DOC-01.md#acceptance) · intake and storage | A local HTML document produced five rows across five planned artifacts, including one empty artifact. With fixed validity and either file or JDBC admission, stopping before hashes left earlier commits intact. Restart after writes but before service acknowledgement preserved the plan and the first marker. Both final states matched in business fields, source occurrences, revisions, projected generations and one complete receipt. | Complete D1 A-04 and B-01–02 through the callers. Verify interrupted CLI handling separately, including ordered fields. |
| [P1 B-02](../requirements/SD-STATE-01.md#acceptance) · storage | The writer suite rolled back the last artifact on contradictory receipt evidence. In both document comparisons every deadline was exactly 12 hours after its own artifact confirmation. No repeat confirmation. Reserved IDs could have gaps. | Exercise competing writers and real disk recovery. Compare absolute deadlines for surviving commits and apply the configured TTL at the first successful write for missing parts. |
| [C3 B-02](../requirements/SD-CSV-03.md#acceptance) · import and JDBC | Two branches, one requested slot. Before commit neither branch, provenance, slot nor receipt survived. After commit, recovery without the stage reused the receipt. After reopening both pools twice, each branch had one source occurrence and revision 1. One receipt, slot 7 and both 12-hour deadlines matched the fixed-time control even on later retries. | The fixture used the compatibility constructor without ordered registration. Combine registration, missing cells, NULL, explicit values, terminal disposition and a full daemon restart. |
| [P2 B-01](../requirements/SD-STATE-02.md#acceptance) · application and JDBC | With a conflicting JDBC plan token, three markers remained, hashes stayed absent and the run stayed STARTED without terminal success. Restoring the original fixture allowed completion. With the dataframe pool closed, import stayed PROMOTING on both sides of commit. A readable absence allowed the first write. Matching proof prevented another. | Verify mixed recovery under contention and contradictions through terminal acknowledgement. Operations owns C-01 for the installed local and SMB profiles, including the selected journals, retained files and both databases. |

**Evidence limits.** Two filtered offline Maven runs on JDK 21.0.11 passed 143 and 208 tests respectively, with zero skips. They include [worker failures](../../../adapters/adapter-source-process/src/test/java/com/iocextractor/adapter/out/source/process/ProcessSourceReaderIT.java#L151), document recovery, [lifecycle and import writer contracts](../requirements/SD-STATE-01.md#trace), journal transitions and import processing. Separate temporary comparisons used the document recovery and JDBC import fixtures, synthetic data and direct database reads. Application contexts or pools were reopened within a JVM. No power loss, installed service, real SMB, full release gate or independent review of this addition was demonstrated.

**Recommendation for the [risk register](../RISK-REGISTER.md#state-02).** Reassess both likelihoods. An interruption alone does not establish Medium likelihood of harm. Keep the existing Critical ratings provisional pending the remaining checks and owner decisions. Low × Critical = High is conditional for each.

- **RISK-DOC-04.** A truncated response must also pass completion and policy checks, or recovery must accept inconsistent proof. The paired reader rejects partial output, trailing bytes and failed exit. With protected inputs and matching journal evidence, a further control failure would be unusual. Accepting an incomplete plan as complete would undermine canonical integrity across lists. Intake must verify the combined caller and storage paths.
- **RISK-STATE-21.** A missed acknowledgement normally causes reconciliation. A duplicate effect would also require loss or misassociation of durable proof despite the transaction and identity checks. That is unusual with a coherent recovery set. A silent second confirmation could change lineage and renew validity without a new observation, breaking the authority of the canonical record. Application and operations must verify the actual recovery set before lowering the rating.

Read these as overlapping scenarios. The same interruption can affect both. A blocked retry alone is an availability issue. Reopen on changes to intake, ownership, retention, storage or restore procedures. The project owner retains both risk decisions. No exception or new CI rule.

<a id="residual"></a>
### P2 · Which evidence survives a restart?

2026-12-14 · `440b1d51` · SI-2 · Partial B-01 and B-02. Local daemon test profiles `golden` and `selected-import-production`, fixed 12-hour validity, JDBC, synthetic CSV. The initial JVM used configured services with background intake stopped. Each case then started two fresh JVMs on the same files. Three inputs coalesced into two masks. Compared with an uninterrupted control and read both databases independently.

| Last durable boundary before restart | First startup |
|---|---|
| Write failed before `import_commit`. PROMOTING, no masks, provenance, revision or receipt. | Committed once. [Reserved IDs](state-01-review.md#residual) left a gap. |
| Service acknowledgement failed after commit. PROMOTING, two masks and one receipt. Sealed stage removed. | Reused the receipt without changing canonical rows or confirming again. |
| Registration acknowledgement failed. FINALIZING, terminal dataframe registration and service outcome SUCCEEDED with `registration_finalized=0`. | Completed the [registration handshake](../../../core/ioc-application/src/main/java/com/iocextractor/application/observation/ManagedImportObservationAdmission.java) and reached TERMINAL. |

All four cases reached SUCCEEDED with one archived source and one report per case. Within each set, namespace, rank, delivery, source, sequence, snapshot, contract and stage identity matched. Every snapshot from the first successful commit onward showed the same receipt, rows, deadlines, one source occurrence per row and revision 1. The second restart preserved terminal state. The final file count cannot establish how many publication attempts occurred.

Separately two JDBC pools attempted a claim transition and a retry against one version of a reserved delivery. The [ledger](../../../adapters/adapter-store-jdbc/src/main/java/com/iocextractor/adapter/out/store/jdbc/JdbcImportDeliveryLedger.java#L228) applied the retry and rejected the transition with `CONFLICT`. After reopening, version advanced once and sequence was unchanged. This covers one interleaving and one queue entry. The application and JDBC own recovery across stores. No shared library contract changes.

**RISK-STATE-21.** Retain provisional Critical. With coherent evidence, an acknowledgement failure alone did not duplicate a change. A mismatched restore could associate a valid outcome with the wrong operation. Verify the [recovery set](state-03-review.md#g04) before trusting the final report. High remains conditional on that check. For RISK-STATE-22 verify mixed owners, multiple ranks, contradictory evidence and progress of the next delivery. Keep FIND-STATE-21 open.

**Scope for D1, C3, P1 and P2.** Filtered offline Maven run on JDK 21.0.11, 171 Surefire and 104 Failsafe tests across 27 classes, no failures or skips. Temporary comparisons were separate. Handled failures and orderly JVM restarts do not cover power loss, installed services, live SMB or independent review. No new approval or exception.

<a id="decision"></a>
## 6 and 9. Decision pending

2026-12-13 · The owner agreed to [G01](../requirements/SD-STATE-02.md#g01). Verify B-01 and C-01 against the affected profile before reassessing FIND-STATE-21. The current assessment remains Critical and the projected residual High.

Design Gate · **FAIL · RISK-STATE-21**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
