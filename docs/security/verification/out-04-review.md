# SD-OUT-04 · IOC eligibility by purpose

[Русская версия](../ru/verification/out-04-review.md) · [SD-OUT-04](../requirements/SD-OUT-04.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#out-04)

1 · SI-3 · 2026-12-13 · 6899d35d · Data owner and receiving integration · New authority to affect an external decision.

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#out-04) · [THREAT-REGISTER](../THREAT-REGISTER.md#out-04) · [RISK-REGISTER](../RISK-REGISTER.md#out-04)

4–6 · [Options](../requirements/SD-OUT-04.md#owners) · [Failure](../requirements/SD-OUT-04.md#failure)

<a id="evidence"></a>
## 7–8. Verification

[D4](doc-04-review.md) and [C3](csv-03-review.md) constrain attribution and writes. Neither establishes factual accuracy. [P4](state-04-review.md) governs local validity. Expiry alone creates no new immutable slice. [E3](out-03-review.md) ends at delivery.

**FIND-OUT-41** · Medium · Data owner. Authorization by purpose is unverified. Document permitted combinations and independent approval evidence. B-01 and C-01 pending.

**FIND-OUT-42** · Medium · Receiver. Correction feedback remains unverified. Record revision, time and target outcome for B-02 and C-01. No credit for the future agent.

[G02](coverage-review.md#g02) · [E4](service-review.md#out-04) · [B-01, B-02, C-01](../requirements/SD-OUT-04.md#acceptance)

<a id="fields"></a>
### B-03 · Recipient and field authorization

2026-12-14 · `440b1d51` · **FIND-OUT-43 · Medium · High Confidence** for missing recipient evidence.
`LowerHostTransformTest` checks preservation of URL suffixes. The
[masks mapping](../../../packaging/templates/application.yml#L226) carries values into
local output even with SMB publication disabled. Check
[forbidden_url](../../../packaging/templates/application.yml#L263) via
`AddressUrlValueProvider` and [aggregate url_match](../../../packaging/templates/application.yml#L288)
for eligible detailed addresses. In masks, `MatchUrlValueProvider` supplies
a match code in the identically named column. In the aggregate the column
can carry the IOC itself. Review all [three profiles](../../../packaging/templates/application.yml#L479).
Marker, checksum, CSV quoting and
session encryption leave reader authorization to the profile owner. No actual
disclosure established. Review grants, destinations and retention on each change.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **FAIL**. Projected High for RISK-OUT-41 remains unaccepted. Hold authorization of the affected automatic profile pending qualified SI-3 review, evidence and owner disposition. Reassess enrichment separately. No release decision.
