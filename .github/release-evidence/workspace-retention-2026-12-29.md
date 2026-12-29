# Reading historical workspace references · 2026-12-29

[Russian version](ru/workspace-retention-2026-12-29.md)

This clarification covers the [0.3.0 qualification record](0.3.0.md) and the
[component records](../release-notes/README.md) at
`5e7b2bbaf84ea43e55a215a0d058333e3ddfe440`. Local paths in those records
describe where operators kept raw reports. They cannot be followed from a
fresh checkout. Preserve the original records and use the revision-specific
measurements, failures, artifact identities and limits in Git.

The first SRC-2 load on `d60ec8c3` stopped with incomplete delivery. The
[replacement candidate](0.3.0.md#src-2-candidate-f661de51) on `f661de51`
delivered all five files under the recorded profile. Load evidence and the
privileged install, upgrade and rollback rehearsal were recorded separately
in `5adc10d2` and `a6090e64`. Neither run qualifies another build.
Use the [application release](../release-notes/v0.3.0.md) for the published
artifact.

A local Git object check found the seven historical worknote targets pinned
to `1ad9f8b483575c136c2eb5529869fb01fa53ad00` across the release record and
ADR 0025. A full history is required to read those objects offline. This check
did not reproduce the raw measurements, verify external retention or authorize
disposal. For publication recovery, confirm the exact original signed files
and deployment identity before proceeding. A recorded digest alone cannot
restore the files.
