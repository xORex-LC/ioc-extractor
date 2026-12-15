# SD-OPS-06 · Installed execution boundary

[Русская версия](../ru/requirements/SD-OPS-06.md) · [Review](../verification/ops-06-review.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-06)

| Field | Value |
| --- | --- |
| Design | Draft · 2026-12-14 · SI-3 · 440b1d51 |
| Owner for all clauses | Packaging and host operations |
| Sources | [SECURITY-OBJECTIVES](../SECURITY-OBJECTIVES.md#ops-06) · [RISK-REGISTER](../RISK-REGISTER.md#ops-06) |
| Delivery | Existing path under review. No exceptions or API changes proposed. |

<a id="scope"></a>
## 1. Scope

B3 B5 B6 · Privileged installer → release pair and JDK → systemd service and parser. Trust verified distribution and controlled host identities.

<a id="requirements"></a>
## 2. Guarantees

| Clause | Obligation | Risk | Required outcome |
| --- | --- | --- | --- |
| SD-OPS-06.1 | TRUST · MUST · Critical | RISK-OPS-61 | Verify pair and runtime provenance before activation. Stop on mismatch or missing approval. |
| SD-OPS-06.2 | RES · MUST · High | RISK-OPS-62 | Enforce approved unit limits and deny service writes to release files. Review CLI limits separately. |
| SD-OPS-06.3 | TRUST · MUST · High | RISK-OPS-63 | Withhold activation of any selected runtime without a current advisory disposition tied to its exact vendor build and supported use. |

<a id="owners"></a>
## 3. Responsibilities and options

Define currency with the release owner. Invalidate evidence on image or relevant advisory change. Require separate confirmation for the build JVM. Central package updates reduce pin maintenance but still require process restart and verification.

Operations chooses pinned or centrally managed JDK with separate inventory and advisory review outside Maven. Reconcile BLD4 and D1.

<a id="failure"></a>
## 4. Failure and recovery

Require serialized installation. Reject mismatched bundles. ExecCondition validates configuration, restart on failure excludes exit 78.

<a id="trace"></a>
## 5. Implementation and evidence

| Clause | Control or dependency | Related tests | Open cases |
| --- | --- | --- | --- |
| .1 | [install.sh](../../../packaging/install.sh), [install-layout.sh](../../../packaging/install-layout.sh) | [packaging-contract-test.sh](../../../packaging/tests/packaging-contract-test.sh), [ParserBundleIT](../../../bootstrap/ioc-app/src/test/java/com/iocextractor/bootstrap/ParserBundleIT.java) | B-01, C-01 |
| .2 | [ioc-extractor.service](../../../packaging/templates/ioc-extractor.service) | [packaging-contract-test.sh](../../../packaging/tests/packaging-contract-test.sh) | B-02, C-01 |
| .3 | Installer selects a runtime. Major version and archive digest do not establish patch status. | ParserBundleIT qualifies the pair only. | B-03, C-01 |

[TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#ops-06) · [Controls, tests and limits](../verification/ops-06-review.md#evidence)

<a id="acceptance"></a>
## 6. Proposed acceptance cases

| Case | Clause | Action and expected result |
| --- | --- | --- |
| B-01 | .1 | Compare verified pair to missing worker and wrong archive digest. Only verified installation reaches activation. Compare receipt fields to the manifest and verify the release reference independently of the archive channel. |
| B-02 | .2 | Check allowed workspace writes, refused release writes and resource accounting including child JVM after restart. |
| B-03 | .3 | Compare approved, outdated, unknown and mismatched image inventories against a dated advisory decision. Hold missing, expired or applicable unresolved blocking results. C-01 compares running images after restart with that decision. |
| C-01 | All | Operations records selected Java build, approved origin, active unit restrictions and parser readiness on each supported host profile. Distinguish fresh, reused and system Java. Record the actual parent and worker images and repeat after updates. |

<a id="release"></a>
## 7. Release and CI

[Decision](../verification/ops-06-review.md#decision) · [Verification rules](../verification/service-review.md#gates)

<a id="history"></a>
## 8. History

2026-12-13 · First draft. Reopen when the flow, privileges, dependency behavior or recovery assumptions change.

2026-12-14 · Refined proposed checks after the [local review](../verification/ops-06-review.md#residual).

2026-12-14 · SI-3 baseline review. Proposed .3 and [B-03](../verification/ops-06-review.md#advisories). Owner approval and execution pending.
