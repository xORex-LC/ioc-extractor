# SD-AREA-NN · [Observable outcome]

[Русская версия](../ru/secure-design/template.md) · [Standard](../../SECURE-DESIGN.md) · [Register](README.md)

| Field | Value |
|---|---|
| Design | Draft · proposed revision · date |
| Owner | Accountable role and module |
| Basis | New feature and proposal, or existing feature with revision and effective profile |
| Delivery | Current coverage, deferred work, owner and return condition |

<a id="scope"></a>
## 1. Scope and trust boundaries

Describe who initiates the operation, protected assets, entry points, inputs,
trust changes and consequential writes or external actions. State supported
modes, assumptions, exclusions and links to the capability and threat model.

<a id="requirements"></a>
## 2. Security guarantee

State the safety property in one sentence. Assign each independently
testable part a permanent ID. Include defaults, units, scope across attempts
and callers, exact boundaries and configuration overrides when applicable.

| Clause | Required observable behavior | Owner |
|---|---|---|
| SD-AREA-NN.1 | Given …, when …, the service must … | Role |

<a id="owners"></a>
## 3. Responsibilities

Assign product, adapter, operator and caller duties. Include deployment
checks, relevant shared libraries, API and release impact. Explain how
affected consumers or existing installations can adopt the change.

<a id="failure"></a>
## 4. Failure and recovery

| Condition and phase | Allowed changes and forbidden effects | Retry, cleanup, recovery authority and signal |
|---|---|---|
| Failure before / after the critical effect | Specify each outcome | State who can resume and from what evidence |

Consider interruption, pressure, restart and concurrent owners.

<a id="trace"></a>
## 5. Implementation and test mapping

| Clause | Control or planned location | Existing test and scope | Missing proof, owner and trigger |
|---|---|---|---|
| .1 | Link the implementation or label it planned | Link the assertion or mark it absent | Identify the next decision |

Link related SEC IDs and issues where applicable. Separate code inspection,
test presence and dated execution evidence.

<a id="acceptance"></a>
## 6. Acceptance cases

| Case | Clauses | Setup and action | Expected observations |
|---|---|---|---|
| A-01 | .1 | Component, effective inputs and boundary | Independently expected outcome |
| B-01 | .1 | Integrated rejection and subsequent valid work | Durable effects, preserved state and cleanup |
| C-01 | .1 | Target, artifact, permissions and failure | Measured behavior and cleanup |

Cover success, rejection, boundaries and recovery. Justify omitted levels.
Define time bounds or the decision required before claiming a time guarantee.

<a id="release"></a>
## 7. Release and CI decisions

Define release consequences by clause and scope. Specify the handling of
missing evidence and exceptions. For CI record current status, event,
candidate, command, report, threshold, freshness, failure behavior and owner.

<a id="history"></a>
## 8. Review triggers and decisions

List changes that reopen the review. Record unresolved questions with
owners and triggers. Keep a dated decision for each substantive revision.

| Revision | Date | Decision and responsible role | Reason, impact and evidence to revisit |
|---|---|---|---|
| Proposed | YYYY-MM-DD | Draft by feature owner | Initial scope and open questions |
