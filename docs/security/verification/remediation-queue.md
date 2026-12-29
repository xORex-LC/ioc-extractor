# SSDLC-01 and SSDLC-02 · Remediation queue

[Русская версия](../ru/verification/remediation-queue.md) · [Assessment](security-baseline-assessment-report.md) · [Original inventory](baseline-findings.md) · [Traceability](../TRACEABILITY-MATRIX.md)

2026-12-14 · `ssdlc/baseline` · `398bdba1` with local documentation. This proposal reconciles the [38-card assessment](baseline-coverage.md#requirement-quality-and-coverage-at-intake) on `440b1d51` with later checks. Production sources, packaging and workflows match across those revisions. Historical results retain their original scope. No change to release acceptance, approved obligations, exceptions or CI enforcement.

## Reconciliation

- All 38 designs remain open for further approval. 27 FAIL and 11 NOT VERIFIED. Only SD-SMB-01 revision 3 has whole-card agreement. Preserve the individual decisions on other cards. The five additions are threat scenarios within existing designs. Both languages now cover 110 clauses, 176 cases, 95 assets, 95 objectives and 106 threat/risk pairs.
- Of 78 inventory records, FIND-BASE-01 and FIND-BASE-02 record documentation corrections. On 2026-12-14 the queue contained 74 product FIND IDs, the separate issue OPS-12 and FIND-BASE-03. Open severities totaled 23 High, 51 Medium and 2 Low. The count includes evidence gaps. It cannot be used as a vulnerability count.
- Three [risk estimates](../RISK-REGISTER.md) need special attention. RISK-DOC-04 and RISK-STATE-21 remain provisionally Critical. Start [G01](state-02-review.md#g01) recovery checks alongside the first repairs. RISK-OUT-41 is Critical under automatic blocking from a single source. Keep that use on hold. No finding received Critical severity.
- [D4](doc-04-review.md#scope-check), [O4](ops-04-review.md#callers), [O6](ops-06-review.md#advisories) and [BLD2](build-02-review.md#policy-change) propose a third clause. [E4](out-04-review.md#fields) extends the field authorization case under .1. Approval remains open. The [O4 activation](ops-04-review.md#activation) and [O7 recovery](ops-07-review.md#restart) checks support the existing findings. Only O4 moved from NOT VERIFIED to FAIL in the working matrix.
- [BLD3](build-03-review.md#reports) recorded two failed scans and a subsequent skipped job. A local scan with older data cannot clear those results. [O6](ops-06-review.md#advisories) requires a separate JVM decision. On December 14 ruleset 27737840 and main protection required strict `build`, `packaging-contracts` and `doc-links` with zero mandatory approving reviews. This does not establish independent approval of policy changes.

## How to use the queue

P0 is a hold on the specified action. P1 covers high-priority work, P2 planned qualification and P3 maintenance. These labels preserve the [original priorities](baseline-findings.md#prioritized-remediation-roadmap). A prerequisite can move ahead of its batch. Keep live ACL exercises off shared targets, preview on disposable copies and restricted data out of unapproved feeds immediately. Revisit G02 and E4 with the first delivery integration. The approach follows [NIST SSDF 1.1 RV.2](https://nvlpubs.nist.gov/nistpubs/SpecialPublications/NIST.SP.800-218.pdf) for prioritizing risk responses.

**2026-12-20** · [OPS-10](csv-04-review.md#ops-10-integration) resolved one High P0 finding, FIND-CSV-41. The queue now contains 75 open records (22 High, 51 Medium and 2 Low). Independent alerting under FIND-SMB-05 and activation under FIND-OPS-42 require separate checks.

Each row names the lead. Follow the finding to its evidence and the scenario to its acceptance cases. Preserve the [card owners](../requirements/README.md) and review any library API impact separately. Application admission, durable identity and recipient policy stay with the service.

<a id="p0"></a>
## P0 · Conditional holds · 20

| Lead | Records and evidence | Cases | Dependency and required result |
|---|---|---|---|
| Packaging and operations | [FIND-OPS-71](ops-07-review.md) · [FIND-STATE-31](state-03-review.md) · [FIND-STATE-33](state-03-review.md) | [O7](../requirements/SD-OPS-07.md#acceptance) · [P3](../requirements/SD-STATE-03.md#acceptance) | Exclude automatic purge. P3 must restore both stores, WAL and retained work independently. O7 B-02 must refuse each uncertain precondition. C-01 requires a verified external restore before any deletion. |
| Installer and operations | [FIND-OPS-72](ops-07-review.md#installer-recovery) | [O7](../requirements/SD-OPS-07.md#acceptance) | Keep a disputed set stopped. Preserve the unit backup. After the restore checks and O2/O4, fail link, unit copy and reload separately. O7 B-01 must start only a verified pair with matching configuration, data and aggregate readiness. |
| Document intake and storage | [OPS-12](smb-fetch-review.md) · [FIND-SMB-11](smb-fetch-review.md) · [FIND-SMB-01](smb-fetch-review.md) · [FIND-SMB-02](smb-fetch-review.md) | [S1](../requirements/SD-SMB-01.md#acceptance) | Resolve publication ownership before relying on updating sources. S1 B-05, B-08–12 and C-01–04 must show no overwrite, no admission on refusal, changed bytes detected despite equal metadata, cleanup and later progress. |
| Managed import and SMB | [FIND-SMB-13](smb-import-queue-review.md) · [FIND-SMB-03](smb-import-queue-review.md) · [FIND-SMB-04](smb-import-queue-review.md) | [S2](../requirements/SD-SMB-02.md#acceptance) | Hold disputed ownership across restart. Agree permanent refusal and quarantine without a snapshot. After isolated S3 setup, exercise S2 B-01–03 and C-01/02. A second source must progress without releasing the disputed item. |
| Import and lifecycle | [FIND-SMB-12](smb-import-queue-review.md) · [FIND-STATE-52](state-05-review.md) · [FIND-CSV-42](csv-04-review.md) | [S2](../requirements/SD-SMB-02.md#acceptance) · [P5](../requirements/SD-STATE-05.md#acceptance) · [C4](../requirements/SD-CSV-04.md#acceptance) | Hold historical replay. Set age versus count precedence, pin parent evidence and agree supplier eligibility. Race cleanup and replay both ways in P5 B-03 and C4 B-02. Reject missing evidence and renewal from replay time alone. |
| Runtime and operations | [FIND-OPS-61](ops-06-review.md) · [FIND-OPS-63](ops-06-review.md) | [O6](../requirements/SD-OPS-06.md#acceptance) | Hold default runtime clearance. Inventory builder, parent and worker separately. O6 B-03/C-01 needs dated vendor dispositions for the precise images, qualification of replacements and post-restart identity. |
| CI and security | [FIND-BUILD-31](build-03-review.md) | [BLD3](../requirements/SD-BUILD-03.md#acceptance) | Require both dependency reports for the actual candidate. Set maximum feed age. BLD3 B-01/02 and C-01 must reject skipped, stale, mixed or incomplete evidence. Resolve threshold matches individually before clearance. |
| SMB publication and storage | [FIND-OUT-32](out-03-review.md) | [E3](../requirements/SD-OUT-03.md#acceptance) | Hold route changes with pending work. In E3 B-02 compare the complete destination before retry, accounting and cleanup. After restart require either delivery to the agreed location or retained work awaiting resolution. |
| Data owner and receiver | [FIND-OUT-41](out-04-review.md) · [FIND-OUT-42](out-04-review.md) | [E4](../requirements/SD-OUT-04.md#acceptance) | Hold automatic use now. Resume G02/E4 design with the first integration. Require purpose, field and recipient grants, independent revision history, correction and withdrawal evidence in E4 B-01–03 and C-01. |

<a id="p1"></a>
## P1 · High-priority work · 40

| Lead | Records and evidence | Cases | Dependency and required result |
|---|---|---|---|
| SMB qualification | [FIND-SMB-10](smb-import-copy-review.md) | [S3](../requirements/SD-SMB-03.md#acceptance) | Before any shared-resource exercise isolate an empty target, prove fixture ownership, require a specific denial with positive control and verify exact cleanup in S3 C-02. An unrelated error leaves the result open. |
| Monitoring and activation | [FIND-SMB-05](smb-import-queue-review.md) · [FIND-OPS-41](ops-04-review.md) · [FIND-OPS-42](ops-04-review.md) | [S2](../requirements/SD-SMB-02.md#acceptance) · [O4](../requirements/SD-OPS-04.md#acceptance) | After C4 B-03 prove the alert survives monitor failure. O4 B-01/02 must require intended service identity, successful HTTP and top-level aggregate UP on activation and rollback. Reject contradictory or nested-only success. |
| Bootstrap and packaging | [FIND-OPS-11](ops-01-review.md) · [FIND-OPS-21](ops-02-review.md) · [FIND-OPS-22](ops-02-review.md) · [FIND-OPS-23](ops-02-review.md) | [O1](../requirements/SD-OPS-01.md#acceptance) · [O2](../requirements/SD-OPS-02.md#acceptance) | Use the installed filenames, source order and profile siblings at validation. In O1/O2 compare bound settings before and after activation. Fail rollback preparation and verify that the live file survives. |
| Application and JDBC | [FIND-DOC-02](document-intake-review.md) · [FIND-STATE-11](state-01-review.md) · [FIND-STATE-12](state-01-review.md) · [FIND-STATE-21](state-02-review.md) | [D1](../requirements/SD-DOC-01.md#acceptance) · [P1](../requirements/SD-STATE-01.md#acceptance) · [P2](../requirements/SD-STATE-02.md#acceptance) | Start G01 recovery evidence alongside the first fixes. Cover D1, C3 and P1/P2. Retire uncertain connections, restore capacity and retry in process. Verify receipts against actual per-artifact effects and atomic import across both stores. |
| Processing and lifecycle | [FIND-DOC-51](doc-05-review.md) · [FIND-DOC-53](doc-05-review.md) | [D5](../requirements/SD-DOC-05.md#acceptance) | Limit preview to a disposable copy until D5 B-03 proves no change to existing rows or projections. Repeat policy rejection during concurrent work and shutdown. |
| Ingestion and journals | [FIND-DOC-01](document-intake-review.md) · [FIND-DOC-21](doc-02-review.md) · [FIND-DOC-31](doc-03-review.md) · [FIND-DOC-33](doc-03-review.md) | [D1](../requirements/SD-DOC-01.md#acceptance) · [D2](../requirements/SD-DOC-02.md#acceptance) · [D3](../requirements/SD-DOC-03.md#acceptance) | After G01, verify parser limits, stable capture and release under both journal profiles. In D1–D3 check every supported terminal refusal, restart and progress of the next item. |
| SMB and workspace | [FIND-SMB-06](smb-import-copy-review.md) · [FIND-SMB-07](smb-import-copy-review.md) · [FIND-SMB-08](smb-import-copy-review.md) · [FIND-SMB-09](smb-import-copy-review.md) | [S3](../requirements/SD-SMB-03.md#acceptance) | After target isolation qualify S3 and G06. Bound listings, retained names, total bytes and elapsed time. Exercise concurrent sources and JVMs. Require cancellation, reclaimed capacity and no partial publication. |
| CSV intake and canonical storage | [FIND-CSV-11](csv-01-review.md) · [FIND-CSV-21](csv-02-review.md) · [FIND-CSV-31](csv-03-review.md) | [C1](../requirements/SD-CSV-01.md#acceptance) · [C2](../requirements/SD-CSV-02.md#acceptance) · [C3](../requirements/SD-CSV-03.md#acceptance) | After ownership decisions, exercise C1–C3 with interrupted claim, ambiguous dialect and conflicting authorities. Compare exact expected rows, slots and receipts on commit and refusal. |
| Maintenance and scheduling | [FIND-STATE-51](state-05-review.md) · [FIND-STATE-53](state-05-review.md) · [FIND-STATE-61](state-06-review.md) | [P5](../requirements/SD-STATE-05.md#acceptance) · [P6](../requirements/SD-STATE-06.md#acceptance) | After protecting replay parents, P5/P6 must advance beyond a protected prefix without deleting live inputs. Prove reconciliation after lost events, cancellation and restart. |
| Transport and host | [FIND-OPS-31](ops-03-review.md) · [FIND-OPS-33](ops-03-review.md) | [O3](../requirements/SD-OPS-03.md#acceptance) | On the isolated O3 target verify effective encryption, peer identity, permissions and revocation on existing data and notification sessions. Confirm subsequent trusted polling. |
| CLI and operations | [FIND-DOC-22](doc-02-review.md) · [FIND-OPS-51](ops-05-review.md) · [FIND-OPS-53](ops-05-review.md) · [FIND-OPS-54](ops-05-review.md) | [D2](../requirements/SD-DOC-02.md#acceptance) · [O5](../requirements/SD-OPS-05.md#acceptance) | Use D2/O5 and G08 to distinguish read failure from an empty queue. Check paths, URLs, archives and failures for private markers. Bind intent to the authorized operator despite loss of one output. |
| Repository and CI | [FIND-BUILD-11](build-01-review.md) · [FIND-BUILD-21](build-02-review.md) · [FIND-BUILD-23](build-02-review.md) | [BLD1](../requirements/SD-BUILD-01.md#acceptance) · [BLD2](../requirements/SD-BUILD-02.md#acceptance) | Before trusting modified checks, compare wrapper, tooling and policy with independently approved inputs. In BLD1/2 exercise changed criteria, stale approval, untrusted jobs and exact revision binding. |
| Release and libraries | [FIND-BUILD-41](build-04-review.md) · [FIND-BUILD-43](build-04-review.md) · [FIND-BUILD-51](build-05-review.md) | [BLD4](../requirements/SD-BUILD-04.md#acceptance) · [BLD5](../requirements/SD-BUILD-05.md#acceptance) | After input verification, compare every asset before the first repair write. In BLD4/5 bind signatures, publication and clean consumption to identical bytes. Rehearse withdrawal with independent confirmation. |

<a id="p2"></a>
## P2 · Planned qualification · 13

| Lead | Records and evidence | Cases | Dependency and required result |
|---|---|---|---|
| Data and profile owners | [FIND-DOC-41](doc-04-review.md) · [FIND-DOC-43](doc-04-review.md) · [FIND-CSV-23](csv-02-review.md) · [FIND-OUT-43](out-04-review.md) | [D4](../requirements/SD-DOC-04.md#acceptance) · [C2](../requirements/SD-CSV-02.md#acceptance) · [E4](../requirements/SD-OUT-04.md#acceptance) | Before expanding use, compare both engines, exact CSV parsing, attribution and match scope with independent labels. Check full URLs, restricted recipients and spreadsheet readers across every retained copy in D4/C2/E4. |
| Export, receiver and time owners | [FIND-OUT-11](out-01-review.md) · [FIND-OUT-21](out-02-review.md) · [FIND-OUT-31](out-03-review.md) · [FIND-OUT-33](out-03-review.md) · [FIND-STATE-41](state-04-review.md) | [E1](../requirements/SD-OUT-01.md#acceptance) · [E2](../requirements/SD-OUT-02.md#acceptance) · [E3](../requirements/SD-OUT-03.md#acceptance) · [P4](../requirements/SD-STATE-04.md#acceptance) | For P4 and E1–E3 verify source time, checkpoints, projection generation, slot reuse and covered revisions. Compare actual remote bytes and independent receiver history after lost acknowledgement and restart. |
| Library and caller owners | [FIND-LIB-11](lib-01-review.md) · [FIND-LIB-21](lib-02-review.md) · [FIND-LIB-31](lib-03-review.md) · [FIND-LIB-41](lib-04-review.md) | [L1](../requirements/SD-LIB-01.md#acceptance) · [L2](../requirements/SD-LIB-02.md#acceptance) · [L3](../requirements/SD-LIB-03.md#acceptance) · [L4](../requirements/SD-LIB-04.md#acceptance) | Qualify published artifacts with independent L1–L4 consumers. Exercise cancellation, callback failures, context cleanup, sensitive names, incomplete inspection and trust recovery. Review compatibility before any API change. |

<a id="p3"></a>
## P3 · Maintenance · 2

| Lead | Records and evidence | Cases | Dependency and required result |
|---|---|---|---|
| Health clients | [FIND-OPS-43](ops-04-review.md) | [O4](../requirements/SD-OPS-04.md#acceptance) | Agree the byte limit first. Exercise O4 B-03 around the limit on both clients with interrupted reads and a following valid response. |
| Build documentation | [FIND-BASE-03](baseline-findings.md#documentation-and-process-discrepancies) | [tools](../../../tools/README.md) · [fixtures](../../../tools/fixtures/README.md) | Align both tools inventories with the publication registry. Recount eight standalone projects, seven reusable libraries and ten fixture/profile resolutions after changes. |

## Closure

The lead records the applicable clause and profile, reproducer or evidence gap, revision, expected failure and recovery, executed cases and remaining limits. A code repair needs a regression test. A target claim needs a dated target result. Preserve inconclusive or skipped checks as open. Run the existing gates for the changed scope. Reopen on changes to authority, code, settings, runtime, recipient or evidence. The responsible human decides acceptance and any exception under the [convention](../../conventions/security-engineering-convention.md#gates).

## Local lookup

Use the [public export](../../../tools/security-debt/README.md) to look up IDs,
priorities and related designs at a specific commit. This queue owns the active
membership and priority of its rows. A linked issue card owns its own status.
Keep the original assessment and dated verification history when the queue
changes. A match identifies a review candidate. Check the actual operation,
profile, affected consumers and individual clauses before acting. An empty
public result cannot establish that all obligations have been reviewed.
