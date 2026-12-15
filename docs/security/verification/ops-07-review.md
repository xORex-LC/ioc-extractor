# SD-OPS-07 · Upgrade, recovery and removal

[Русская версия](../ru/verification/ops-07-review.md) · [SD-OPS-07](../requirements/SD-OPS-07.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-07)

1 · Retrospective review of existing controls · SI-3 · 2026-12-14 · 398bdba1 · Release maintainer and operations

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#ops-07) · [THREAT-REGISTER](../THREAT-REGISTER.md#ops-07) · [RISK-REGISTER](../RISK-REGISTER.md#ops-07)

4–6 · [Design options](../requirements/SD-OPS-07.md#owners) · [Recovery](../requirements/SD-OPS-07.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Local deployment locks activation and configuration, archives stopped databases and retains five completed backups by default. Installer recovery lacks equivalent DB rollback. Uninstall preserves data unless purge is explicit.

[install.sh](../../../packaging/install.sh), [deploy-local-root.sh](../../../packaging/deploy-local-root.sh), [uninstall.sh](../../../packaging/uninstall.sh), [README.md](../../../packaging/README.md)

Activation fixtures check recovery order and retention of interrupted sets. Marker tests reject user mismatch. Operations lacks proof of failed-stop protection for purge.

[deploy-local-activation-test.sh](../../../packaging/tests/deploy-local-activation-test.sh), [packaging-contract-test.sh](../../../packaging/tests/packaging-contract-test.sh)

Static review on 2026-12-13 · `deploy-local-root.sh` (353–358, 384–386) stores rollback sets under `${PREFIX}/backups`. Even a successful stop leaves those sets inside the tree removed by `uninstall.sh` (77–81). The script does not check for a recoverable copy outside it. No live removal or restore was performed.

**FIND-OPS-71** · High · Release maintainer and operations · Confirmed design gap for .2 at uninstall.sh lines 67–81. The script tolerates a failed stop and can still purge with a valid marker. Live state could be lost. Require independent shutdown and backup evidence before purge. Keep automated purge out of use pending remediation and B-02 and C-01. [Execution record](service-review.md#ops-07) · [Return criteria](../requirements/SD-OPS-07.md#acceptance)

[G04](state-03-review.md#g04) recovered one local import from a stopped copy. The exercise did not verify installation rollback, stop enforcement or survival of an external backup.

<a id="installer-recovery"></a>
### B-01 · Installer recovery and release rollback

2026-12-14 · `440b1d51` · SI-3 challenge · **FIND-OPS-72 · High · Confirmed**
gap against draft SD-OPS-07.1. Packaging and operations own the response.

[Installer recovery](../../../packaging/install.sh#L79) stops on a failed
candidate stop. After that check, errors restoring the link, unit or daemon
configuration can be ignored. If the service was previously active the
installer can try to start it without confirming the restored identity,
database compatibility or readiness. The installation still exits with
failure. The concern is an uncertain running set during recovery. No such
start was observed on a host.

By comparison, [local deployment](../../../packaging/deploy-local-root.sh#L241)
checks restoration errors and probes a previously active service, subject to
[component-only health limits](ops-04-review.md#callers). Stop automatic
recovery on disputed identity and retain evidence for manual repair.
For B-01 independently fail link restoration, unit restoration and reload
after candidate failure. Expect no start of an uncertain set. Confirm the
original pair, active unit, configuration and both databases before restart.
O7 C-01 covers restoration before purge. Also propose a joint O4/O7
target exercise for rollback identity and aggregate readiness.

<a id="restart"></a>
### B-01 · Which set receives the start request?

2026-12-14 · `398bdba1` · SI-3 follow-up. An unprivileged fixture executed the installer error and exit traps against redirected files. A recorder represented systemd and distinguished the link, unit file and loaded unit. Each installation failed. The relevant observation was the subsequent start request.

| Independent condition | Recorded result |
| --- | --- |
| Candidate stop failed or previous service inactive | No start in either case |
| Restoration succeeded | Previous link and unit selected |
| Link restoration failed | Candidate link remained with previous unit |
| Unit copy failed | Previous link with candidate unit |
| Reload failed | Files restored, simulated manager still held candidate unit |
| Changed configuration and DB markers | Both markers remained changed despite restoring link and unit |

The last four cases still requested start. File markers model state only. The [exit handler](../../../packaging/install.sh#L108) removed the temporary unit backup even after a failed copy. Preserve the recovery material until identity and readiness are confirmed. Keep the service stopped on any discrepancy.

The [local activation fixture](../../../packaging/tests/deploy-local-activation-test.sh#L269) used real SQLite and tar with simulated host operations. With an additional reload failure during rollback, the original DB contents and host files returned, the attempt stayed incomplete and the previous service received no start. With successful restoration it received a start and three component checks. [O4](ops-04-review.md#activation) limits what these checks establish. Reconcile [profile overrides](ops-02-review.md#profile) before reusing a previous configuration.

<a id="removal"></a>
### B-02 · Removal decisions

The fixture retained the real marker checks in [uninstall.sh](../../../packaging/uninstall.sh#L52). It recorded service, account and removal requests without deleting anything. The unprivileged control refused. Other cases simulated operator authority within the fixture. A mismatched marker stopped processing. Default removal preserved the tree and account.

With a matching marker, explicit purge requested both deletions after a failed stop and separately without a systemd stop. It made the same requests with no copy, only an internal copy, a different external file or a matching external file. No check established recoverability. FIND-OPS-71 remains open. Actual deletion, concurrent writers and target access controls were outside the exercise.

<a id="external"></a>
### C-01 · Partial external restore

Following [NIST CSF 2.0 RC.RP-03 and RC.RP-05](https://nvlpubs.nist.gov/nistpubs/CSWP/NIST.CSWP.29.pdf), check the copy before use and the recovered state before admission. A tar archive outside the fixture installation contained the stopped [P3 test state](state-03-review.md#restore-set). The recipient remained separate. The archive matched its source and retained its digest through recovery.

All four restores passed SQLite integrity and foreign key checks and matched the import receipt. Omitting the [service WAL](https://www.sqlite.org/howtocorrupt.html) lost both publication rows. Changing the route or omitting the retained slice preserved both rows but broke delivery prerequisites. An independent inventory rejected all three incomplete sets. This comparison belongs to the exercise. The scripts do not enforce it.

Only the complete set ran the Java publication service with a simulated recipient. It sent the pending slice once and left the completed slice unchanged. A second call attempted zero deliveries. Full host identity, secret access, effective configuration and the installed pair still require a target rehearsal.

`make lint-shell` passed. The focused JDK 21 run passed 161 Surefire and 129 Failsafe tests in 32 classes without skips. These results cover selected paths. Independent review of the new evidence remains open.

<a id="decision"></a>
## 6 and 9. Partial design agreement

2026-12-13 · The project owner [agreed to .2](../requirements/SD-OPS-07.md#history) (MUST · High). Clause .1 remains open. On 2026-12-14 the independent review identified FIND-OPS-72. Recommend FAIL for the present installer recovery design pending B-01 and the proposed joint exercise. No change to the agreement on .2.

Design Gate · **FAIL · SD-OPS-07.1 / SD-OPS-07.2**. FIND-OPS-71 remains open for SSDLC remediation and [B-02 and C-01](../requirements/SD-OPS-07.md#acceptance). The owner has not accepted [RISK-OPS-72](../RISK-REGISTER.md#ops-07). No exception, merge or release approval.

2026-12-14 · FIND-OPS-72 also blocks .1. Require B-01 and joint verification with O4. The owner agreement on .2 is unchanged.
