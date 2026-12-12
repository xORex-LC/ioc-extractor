# Secure Design standard

[Русская версия](ru/SECURE-DESIGN.md) · [Requirements register](dev/secure-design/README.md) ·
[Card template](dev/secure-design/template.md) · [SD-SMB-01](dev/secure-design/sd-smb-01.md)

This is the project's manual design review procedure for the application,
libraries, packaging and automation. A requirement states what must remain
true when a feature succeeds, fails or recovers. Its card belongs to the
scenario owner and follows the feature across releases.

## When to use a card

Screen every feature and change for effects on inputs, trust boundaries,
privileges, secrets, defaults, resource use, persistence, external actions,
recovery and supported environments. Include changed dependencies and
alternative entry points. If none change, give the reason in the change
description. If an existing requirement still applies unchanged, cite its
ID and affected clauses. Update the card when its assumptions or obligations
change. Create a card for a new independently reviewable guarantee.

For **new work**, complete design review before implementation. Start from
intended behavior and name planned enforcement points and checks. For an
**existing feature**, start from a specific revision and effective profile.
Trace callers, configuration, code and tests. Separate observed behavior
from the required outcome. Record gaps and their owners even when the fix
will be scheduled separately.

<a id="workflow"></a>
## Procedure

| Step | Responsible role and action | Required result |
|---|---|---|
| 1. Scope | Feature owner follows each entry to its effects and traces privileged effects back to callers. | Scenario, assets, trust boundaries, supported modes, external assumptions and exclusions. |
| 2. Define the guarantee | Owner states observable success, forbidden effects and safe defaults. | Stable clause IDs, measurable limits, units, accounting scope and behavior at equality where applicable. |
| 3. Assign responsibility | Owner checks existing module and library contracts with operators. | One accountable owner, per-layer duties, caller assumptions, operational checks and any API, migration or publication impact. |
| 4. Review failures | Reviewer considers invalid inputs, resource pressure, retries, parallel work, interruption and restart around each irreversible effect. | Allowed state changes, recovery authority, cleanup, observable outcome and remaining risk. Feed material scenarios to the [threat model](THREAT-MODEL.md) and revise the card when that review changes assumptions. |
| 5. Plan acceptance | Owner maps each clause to controls, code or proposed location, cases and release consequence. | Independent expected outcomes for normal, boundary, rejection and recovery cases. Identify what needs a real target. |
| 6. Decide | Reviewer challenges missing paths, evidence and compatibility. Maintainer records the design decision, date and revision. | Accepted card and register entry, or a draft with outstanding questions, owners and return conditions. |
| 7. Implement and verify | During the implementation task, developers and reviewers follow the accepted clauses through the diff and tests. | PR cites card revision, affected clauses, results, missing checks and dispositions. Update affected contracts, control register and operator guides. |
| 8. Qualify and maintain | Release owner checks applicable evidence and exceptions. Feature owner revisits the card after changes, incidents or new findings. | Decision for the exact candidate and target, with regression work or a revised design where necessary. |

**Design acceptance.** The maintainer can accept a design when steps 1–5
are complete, each clause has a responsible party and an observable test,
and remaining work has an owner and a review trigger. Unresolved authority,
an ambiguous failure outcome or an untestable guarantee keeps the design
open. An unbuilt check can have a complete specification. Acceptance alone
confers no implementation, risk acceptance, release approval or CI status.

**Example review note for a proposed retry change**

> [SD-SMB-01](dev/secure-design/sd-smb-01.md#acceptance), revision 1,
> clauses .1 and .2. Check cumulative bytes with A-06 and elapsed time
> across retries with B-02. Both results are pending. Reopen the design
> if retries would receive independent budgets.

## Maintaining requirements

- Use `SD-AREA-NN` with a stable uppercase area and the next unused number
  in the [register](dev/secure-design/README.md). Use `.1`, `.2` for clauses
  and card-local case IDs such as `A-01`. Preserve identifiers across edits.
  Use a separate card if ownership, protected effect or release decision
  can change independently.
- Keep the card in `docs/dev/secure-design/<lowercase-id>.md` with its
  [translation](CONVENTIONS.md#languages-and-translations). Maintain both
  versions and the register together. The card owns the requirement.
  The register provides discovery and the latest accepted revision.
- A new card starts as `Draft`. The maintainer records `Accepted` with a
  revision number starting at 1. Propose substantive changes in review
  against the last accepted revision. On acceptance increment the revision,
  record the change, rationale and impact, and reassess affected evidence.
  Editorial changes and evidence references alone keep the revision.
  Keep a `Retired` entry with reason and successor if applicable. Never
  recycle an ID. Git history preserves earlier texts.
- [Security Engineering](SECURITY-ENGINEERING.md) owns control states
  (`SEC-*`), risk handling and gates. The [threat model](THREAT-MODEL.md)
  owns threats and residual risk. Link defects to [known issues](KNOWN-ISSUES.md)
  or the [private reporting process](../.github/SECURITY.md). Use an ADR for
  consequential architecture or compatibility decisions. Keep secrets,
  sensitive findings and raw logs out of cards.

<a id="evidence"></a>
## Verification and release

Use the applicable levels in the [test lifecycle](TESTING.md). **A** checks
one policy or component deterministically. **B** follows the integrated
flow through observable effects and recovery. **C** qualifies a real
deployment or external service. These labels describe scope and add no
test tags. Explain omitted levels and when to reconsider them.

Record each result in the PR or [release evidence](../.github/release-evidence/README.md)
with card revision, clauses and case IDs, date, commit, effective profile,
command or run, expected and observed effects, skips and cleanup. Include
artifact digest and target identity when applicable. A result applies only
to that scope. Record failed, missing, skipped, cancelled, stale and
inapplicable checks separately. Only an executed matching check can pass.

For a proposed CI rule, specify trigger, candidate, command, expected report,
pass condition, freshness, handling of missing results and decision owner.
Pilot it and verify both success and failure on the intended branch before
claiming enforcement. Until then, use manual review and existing gates.
The [release process](RELEASE-PROCESS.md#3-run-the-quality-gate) governs
blocking checks and permitted dispositions. Record the scope, rationale,
compensating measure, owner, approver and review condition of any allowed
exception. A card cannot waive a required gate.

This procedure adapts [NIST SSDF 1.1 PW.1 and PW.2](https://nvlpubs.nist.gov/nistpubs/SpecialPublications/NIST.SP.800-218.pdf#page=20)
and [OWASP SAMM Security Requirements](https://owaspsamm.org/model/design/security-requirements/).
IDs, approval states and verification levels are project conventions.
