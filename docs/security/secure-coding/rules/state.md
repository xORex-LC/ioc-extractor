# К05–К09 · Files, execution and state

[Русская версия](../../ru/secure-coding/rules/state.md) · [C1–C8](../../../conventions/secure-coding-convention.md#criteria) · [Sources](../README.md#sources)

Edition 1. Follow the ID to the rule and its status. The checks describe how to distinguish outcomes. They do not report test results. C7 illustrates one approach. For a distributed guarantee, also name the end-to-end owner in the review.

<a id="group05"></a>
## К05 · File operations

<a id="k05-1"></a>
### [К05.1](../../../conventions/secure-coding-convention.md#k05-1) · Ownership of the object being modified

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Changing the object a name refers to can cause deletion of someone else’s file. |
| C2 · Basis | [SEC-DATA-2](../../../SECURITY-ENGINEERING.md), [SEC-DATA-3](../../../SECURITY-ENGINEERING.md), CWE-367 |
| C3 · Scope | Cleanup of a file owned by managed import. |
| C4 · Necessity | A path check can become stale before the operation. |
| C5 · Violation | The operation modifies a replacement object after the check. |
| C6 · Check | Pause before the operation and change the target. Verify that the replacement file remains intact. |
| C7 · One approach | Act through a retained handle or in a namespace protected against substitution. Verify ACL assumptions separately. |
| C8 · Ownership | The file operation owner retains authority over the actual object at the time of the change. |

<a id="k05-3"></a>
### [К05.3](../../../conventions/secure-coding-convention.md#k05-3) · Exclusive claim to a name

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Another writer displaces a file already accepted. |
| C2 · Basis | [SD-SMB-01.8](../../requirements/SD-SMB-01.md), Files.move |
| C3 · Scope | Claiming an inbox name exclusively. |
| C4 · Necessity | Checking name availability in advance leaves a race. |
| C5 · Violation | The second writer overwrites the first writer’s file. |
| C6 · Check | Have two writers compete for the same name at once. Exactly one succeeds and its data stays intact. |
| C7 · One approach | Use an operation verified to prevent replacement on that provider or refuse this mode. |
| C8 · Ownership | The publisher handles collisions. Check atomic visibility separately under [SD-SMB-01.4](../../requirements/SD-SMB-01.md). |

<a id="k05-5"></a>
### [К05.5](../../../conventions/secure-coding-convention.md#k05-5) · Namespace boundary

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | An external name points to data outside the permitted tree. |
| C2 · Basis | [SEC-DATA-3](../../../SECURITY-ENGINEERING.md), MS-FSCC |
| C3 · Scope | Listing and then reading objects on SMB shares and local filesystems. |
| C4 · Necessity | Lexical normalization misses how the recipient resolves the name. |
| C5 · Violation | An alias grants access to an internal service object. |
| C6 · Check | Test links, name collisions and the internal service tree on the relevant provider. Verify that no unauthorized read succeeds. |
| C7 · One approach | Resolve components relative to a controlled root using the server’s naming rules. |
| C8 · Ownership | The adapter enforces the namespace boundary on every access. К05.1 covers ownership during modification. |

<a id="k05-6"></a>
### [К05.6](../../../conventions/secure-coding-convention.md#k05-6) · Privacy of temporary data

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A temporary copy exposes content before publication or after a failure. |
| C2 · Basis | [SD-SMB-01.4](../../requirements/SD-SMB-01.md), [SEC-DATA-2](../../../SECURITY-ENGINEERING.md) |
| C3 · Scope | Private snapshots and working directories. |
| C4 · Necessity | Final permissions leave a window at creation. |
| C5 · Violation | Another principal reads a snapshot before its creator closes it. |
| C6 · Check | Attempt to read from an unrelated account at creation and after a crash. Verify that both attempts fail. |
| C7 · One approach | Use a protected directory tree, set permissions at creation and verify host permissions separately. |
| C8 · Ownership | The snapshot creator protects privacy throughout the snapshot’s lifetime. The operator owns root directory permissions. |

<a id="group06"></a>
## К06 · Execution and parsing

<a id="k06-1"></a>
### [К06.1](../../../conventions/secure-coding-convention.md#k06-1) · Program arguments

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A value selects an option or an additional file. |
| C2 · Basis | picocli, ASVS V1.2.5 |
| C3 · Scope | CLI parsing and passing arguments to handlers. |
| C4 · Necessity | An argument array alone leaves the program’s own interpretation in effect. |
| C5 · Violation | The program interprets a value as an option or an instruction to read a file. |
| C6 · Check | Compare early and main parsing with a test filename. Verify that neither adds parameters. |
| C7 · One approach | Disable unnecessary expansion or separate literal values according to the program’s contract. |
| C8 · Ownership | The launcher also checks the receiving program’s rules. К12.2 limits shell substitutions. |

<a id="k06-2"></a>
### [К06.2](../../../conventions/secure-coding-convention.md#k06-2) · Child process privileges

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A document handler gains unnecessary access to the service. |
| C2 · Basis | Security Engineering principle 3, [ADR 0049](../../../ADR/0049-isolated-document-parser.md) |
| C3 · Scope | Launching the parser JVM as a child process. |
| C4 · Necessity | Inheriting all privileges increases the impact of a failure. |
| C5 · Violation | The child can access a secret outside its role. |
| C6 · Check | Give the parent a test marker. Verify that the child’s environment lacks the marker and the child cannot access a prohibited resource. |
| C7 · One approach | Pass a restricted environment and use verified OS isolation. |
| C8 · Ownership | The parent determines which resources the child needs. The operator verifies effective permissions. |

<a id="k06-3"></a>
### [К06.3](../../../conventions/secure-coding-convention.md#k06-3) · Protocol completion

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | The receiver accepts an interrupted exchange as a complete document. |
| C2 · Basis | Parser protocol v2, draft [SD-DOC-01.4](../../requirements/SD-DOC-01.md) |
| C3 · Scope | Admitting a parser response for processing. |
| C4 · Necessity | A process can fail after sending a valid data frame. |
| C5 · Violation | Processing starts with only some of the required completion signals. |
| C6 · Check | Omit the final message, end of stream and successful exit in turn. Verify that no case counts as success. |
| C7 · One approach | Combine completion signals into a verifiable protocol state. |
| C8 · Ownership | The receiver checks completion of the exchange. К03.6 covers the meaning of the input. |

<a id="k06-4"></a>
### [К06.4](../../../conventions/secure-coding-convention.md#k06-4) · Resources beyond the heap

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Memory and disk use outside the heap escape control. |
| C2 · Basis | [SEC-OPS-1](../../../SECURITY-ENGINEERING.md), [SEC-INP-2](../../../SECURITY-ENGINEERING.md) |
| C3 · Scope | The parser and child processes of the service. |
| C4 · Necessity | A heap limit covers only part of the resource set. |
| C5 · Violation | A required limit applies only to the parent. |
| C6 · Check | Compare limits with the actual process group. Check aggregate consumption and verify that processing stops when a limit is exceeded. |
| C7 · One approach | Use application and host controls to limit which processes run, their number, group memory and temporary data. |
| C8 · Ownership | The launcher starts the process under the specified profile. The operations team ensures that the limits take effect. |

<a id="k06-5"></a>
### [К06.5](../../../conventions/secure-coding-convention.md#k06-5) · Input object types

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | An external description causes creation of a prohibited object. |
| C2 · Basis | ASVS V1.5.2, Tika |
| C3 · Scope | Selecting an attachment handler or a type during deserialization. |
| C4 · Necessity | A permitted container can hold prohibited types. |
| C5 · Violation | An allowed root leads to creation of an unsupported nested type. |
| C6 · Check | Supply two documents with different attachment permissions. Verify that the prohibited handler is never instantiated. |
| C7 · One approach | Restrict types and attachments before materializing them. |
| C8 · Ownership | The schema owner restricts data types. К06.6 covers code provenance. |

<a id="k06-6"></a>
### [К06.6](../../../conventions/secure-coding-convention.md#k06-6) · Provenance of loaded code

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A substituted provider runs with the process’s privileges. |
| C2 · Basis | Oracle INJECT, JNA Library Loading |
| C3 · Scope | Loading SPI providers and native libraries. |
| C4 · Necessity | A name check cannot establish provenance. |
| C5 · Violation | The loader selects a library with the same name from a writable location. |
| C6 · Check | Compare the search order and the actual path of the loaded provider with the trusted set. |
| C7 · One approach | Fix the permitted search paths and protect the set of distributed components. |
| C8 · Ownership | The owner of the loading mechanism controls the source of executable code. |

<a id="k06-7"></a>
### [К06.7](../../../conventions/secure-coding-convention.md#k06-7) · Permitted routes

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Input selects a prohibited route. |
| C2 · Basis | Camel 4.22.1, plan registries |
| C3 · Scope | Compiling a processing plan and selecting a recipient. |
| C4 · Necessity | A syntactically valid URI can address a different operation. |
| C5 · Violation | A source selects a known branch outside its permissions. |
| C6 · Check | Supply an ID from another plan. Verify that routing fails without invoking the operation. |
| C7 · One approach | Map IDs permitted for the plan to predefined operations. |
| C8 · Ownership | The plan compiler controls which actions are reachable. К01.1 covers the initiator’s authority. |

<a id="k06-8"></a>
### [К06.8](../../../conventions/secure-coding-convention.md#k06-8) · External access during parsing

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Parsing a document discloses a file or calls an external service. |
| C2 · Basis | ASVS V1.5.1, XML and OOXML |
| C3 · Scope | Detecting and parsing a compound document. |
| C4 · Necessity | Checking the result comes too late to prevent access that already occurred. |
| C5 · Violation | The detector accesses a resource without permission. |
| C6 · Check | Monitor a test file and a network endpoint during detection and attachment parsing. Verify that the parser accesses neither. |
| C7 · One approach | Restrict reference resolution and handler permissions from the first stage. |
| C8 · Ownership | The parser adapter defines permitted access. Isolation adds another barrier. |

<a id="k06-9"></a>
### [К06.9](../../../conventions/secure-coding-convention.md#k06-9) · Native memory in JNA

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A native call writes out of bounds or returns an incorrect time. |
| C2 · Basis | JNA, Oracle JNI-4 |
| C3 · Scope | LinuxBootTime and Linux time structures. |
| C4 · Necessity | A Java check after the call comes too late to bound native writes. |
| C5 · Violation | The call uses an incompatible structure or a freed buffer. |
| C6 · Check | Compare size and offsets with the system ABI on Linux x86-64 and AArch64. Verify that an error return produces no estimate. |
| C7 · One approach | Specify supported layouts and retain the allocation until the call completes. |
| C8 · Ownership | The Trusted Time maintainer owns binary compatibility. The application decides how to use the estimate. |

<a id="group07"></a>
## К07 · Ownership and state

<a id="k07-1"></a>
### [К07.1](../../../conventions/secure-coding-convention.md#k07-1) · Stability of validated data

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A validated value changes before execution. |
| C2 · Basis | Oracle MUTABLE, DiagnosticBatch |
| C3 · Scope | Diagnostic contexts and handoff of mutable objects. |
| C4 · Necessity | A list copy can still share nested state. |
| C5 · Violation | Changing a buffer after validation changes the output. |
| C6 · Check | Modify both the original and the returned objects after handoff. Verify that the relevant result stays the same. |
| C7 · One approach | Take a protected snapshot before validation or ensure exclusive ownership. |
| C8 · Ownership | The API defines ownership. The sender follows the contract for nested values. |

<a id="k07-2"></a>
### [К07.2](../../../conventions/secure-coding-convention.md#k07-2) · Selecting a protection mode

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A read error selects a weaker mode. |
| C2 · Basis | [SEC-CFG-1](../../../SECURITY-ENGINEERING.md) and SMB policy |
| C3 · Scope | Choosing a protective setting when a value is missing or erroneous. |
| C4 · Necessity | Missing and invalid values can have different permitted outcomes. |
| C5 · Violation | The system silently treats an error as absence. |
| C6 · Check | Compare an omitted value, an empty value, an invalid value and a read failure against the admission decision table. |
| C7 · One approach | Represent distinct outcomes explicitly before applying a default. |
| C8 · Ownership | The setting owner defines what absence means. |

<a id="k07-3"></a>
### [К07.3](../../../conventions/secure-coding-convention.md#k07-3) · Resource release

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A resource leaks or cleanup removes someone else’s work. |
| C2 · Basis | [SD-SMB-01.6](../../requirements/SD-SMB-01.md), ownership during a move |
| C3 · Scope | Ending a transfer, including when an exception occurs. |
| C4 · Necessity | Losing track of ownership makes cleanup unsafe to complete. |
| C5 · Violation | A controlled exit leaves the resource without an owner or a way to reconcile it. |
| C6 · Check | Cause release to fail. Verify that the owner and object remain available for safe completion. |
| C7 · One approach | Tie release to the ownership period and retain information about unfinished cleanup. |
| C8 · Ownership | The current owner releases the resource or explicitly transfers ownership. |

<a id="k07-4"></a>
### [К07.4](../../../conventions/secure-coding-convention.md#k07-4) · Secondary cleanup failure

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A secondary failure prompts a repeat of a completed write. |
| C2 · Basis | JLS 14.20.3, handling multiple errors |
| C3 · Scope | Closing a resource after an operation with an external effect. |
| C4 · Necessity | Cleanup status cannot establish the write outcome. |
| C5 · Violation | Two errors obscure a previously known outcome of the operation. |
| C6 · Check | Compare close failures after a commit and after a failure before writing. Verify that the retry decisions remain distinguishable. |
| C7 · One approach | Keep the operation outcome separate from release diagnostics. |
| C8 · Ownership | The operation owner preserves the primary outcome. К07.3 covers what happens to the resource. |

<a id="k07-6"></a>
### [К07.6](../../../conventions/secure-coding-convention.md#k07-6) · Reusing a JDBC statement

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | The next write inherits another operation’s parameter or batch. |
| C2 · Basis | Java 21 JDBC PreparedStatement |
| C3 · Scope | Repeated execution of parameterized SQL. |
| C4 · Necessity | Even correctly bound values can survive an execution. |
| C5 · Violation | A missing field in the second record takes its value from the first. |
| C6 · Check | Test an incomplete second parameter set and a batch failure. Verify that no values carry over from another operation and no commands repeat. |
| C7 · One approach | Check binding completeness and clear the batch, or create a new statement. |
| C8 · Ownership | The statement owner manages state between executions. |

<a id="k07-7"></a>
### [К07.7](../../../conventions/secure-coding-convention.md#k07-7) · Returning a connection to the pool

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A new client inherits the previous client’s transaction or temporary data. |
| C2 · Basis | Xerial SQLiteConnection, HikariCP |
| C3 · Scope | Returning a JDBC connection to the pool. |
| C4 · Necessity | Resetting the mode can itself commit the rest of a transaction. |
| C5 · Violation | The pool reissues a connection after unconfirmed cleanup. |
| C6 · Check | Simulate failure of rollback or TEMP cleanup. Verify that the next client does not receive the previous session. |
| C7 · One approach | End the transaction before resetting the mode and evict a connection whose state is uncertain. |
| C8 · Ownership | The connection owner maintains the boundary between clients. |

<a id="k07-8"></a>
### [К07.8](../../../conventions/secure-coding-convention.md#k07-8) · SQLite settings

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Replacing a connection loses a required database guarantee. |
| C2 · Basis | SQLite PRAGMA, physical connection settings |
| C3 · Scope | Opening and replacing SQLite connections. |
| C4 · Necessity | A command can succeed while leaving the mode unchanged. |
| C5 · Violation | A new physical connection lacks a required setting. |
| C6 · Check | Replace a connection and read its effective state before first use. Verify that an unconfirmed setting blocks the operation. |
| C7 · One approach | Check required properties when and where they apply. |
| C8 · Ownership | The database adapter owns effective settings. К07.7 covers residual client state. |

<a id="group08"></a>
## К08 · Concurrency

<a id="k08-1"></a>
### [К08.1](../../../conventions/secure-coding-convention.md#k08-1) · Consistency between check and change

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Two participants acquire the same exclusive right at once. |
| C2 · Basis | CERT LCK, CWE-362 |
| C3 · Scope | Competing writers and slot acquisition. |
| C4 · Necessity | A local lock leaves other processes outside its scope. |
| C5 · Violation | Two contenders pass the same availability check. |
| C6 · Check | Synchronize attempts at the decision point, including a second process where applicable. Verify that only one contender succeeds. |
| C7 · One approach | Couple the check and change through a transaction, an arbiter or an atomic operation. |
| C8 · Ownership | The shared state owner defines the scope of synchronization. |

<a id="k08-2"></a>
### [К08.2](../../../conventions/secure-coding-convention.md#k08-2) · End of ownership

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A previous writer changes a resource after reassignment. |
| C2 · Basis | ExecutorService, [SD-SMB-01.2](../../requirements/SD-SMB-01.md) and [SD-SMB-01.6](../../requirements/SD-SMB-01.md) |
| C3 · Scope | Cancelling parser work, executor tasks or downloads. |
| C4 · Necessity | Execution can continue after an interrupt request. |
| C5 · Violation | The resource changes hands while the previous owner still has access. |
| C6 · Check | Delay exit after cancellation. Observe the actual handoff. Require confirmed end of use or irrevocable loss of access before reassignment, and confirmed process exit where required. |
| C7 · One approach | Wait for completion or revoke access reliably where the contract permits it. |
| C8 · Ownership | The resource allocation coordinator controls the change of owner. |

<a id="k08-3"></a>
### [К08.3](../../../conventions/secure-coding-convention.md#k08-3) · Rejection of required work

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A rejected task silently disappears from required work. |
| C2 · Basis | ThreadPoolExecutor and the keyed executor |
| C3 · Scope | Queue submission and executor shutdown. |
| C4 · Necessity | Successful local queuing cannot guarantee subsequent handoff. |
| C5 · Violation | Executor rejection leaves a task without an outcome or an owner. |
| C6 · Check | Fill the queue, then initiate shutdown. Verify that rejection is observable or the task is recovered. |
| C7 · One approach | Define an explicit rejection policy and keep unfinished work with its owner. |
| C8 · Ownership | The queue owner handles admission and handoff. The service handles recovery. |

<a id="k08-4"></a>
### [К08.4](../../../conventions/secure-coding-convention.md#k08-4) · MDC context

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Another request sees the previous task’s context. |
| C2 · Basis | SLF4J MDC, Logback |
| C3 · Scope | Thread reuse and nested calls. |
| C4 · Necessity | Removing a key can destroy valid outer context. |
| C5 · Violation | After scope exit, a field from another context remains or a value from the outer scope is missing. |
| C6 · Check | Run a nested call that throws and then another task on the same thread. Check the fields in both log entries. |
| C7 · One approach | Save the permitted context and restore it during guaranteed cleanup. |
| C8 · Ownership | The task owner limits the lifetime of the diagnostic context. |

<a id="k08-5"></a>
### [К08.5](../../../conventions/secure-coding-convention.md#k08-5) · Circular wait

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Required work waits indefinitely for a resource it holds. |
| C2 · Basis | CERT LCK, callbacks |
| C3 · Scope | Waiting for a nested task under the same key or for the only connection. |
| C4 · Necessity | Mutual exclusion alone cannot guarantee progress. |
| C5 · Violation | Completion depends on the waiting participant releasing a resource it holds. |
| C6 · Check | Draw a graph of resources held and awaited. Test a nested call with a single worker and a time limit. |
| C7 · One approach | Define an acquisition order or wait only after releasing the resource. |
| C8 · Ownership | The coordinator prevents cycles among participants, including the code they call. |

<a id="k08-6"></a>
### [К08.6](../../../conventions/secure-coding-convention.md#k08-6) · Continuity of periodic reconciliation

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | When periodic checks stop, missed events remain unprocessed. |
| C2 · Basis | ScheduledExecutorService, PeriodicDaemonCycle |
| C3 · Scope | Periodic reconciliation of delivery and export. |
| C4 · Necessity | An active scheduler alone cannot establish that a specific series continues. |
| C5 · Violation | Reconciliation stops after an error while dependent operations still appear healthy. |
| C6 · Check | Simulate a failed cycle and a lost notification. Verify that the next cycle actually runs or the dependent action is blocked. |
| C7 · One approach | Monitor the series and make termination visible to the admission decision. |
| C8 · Ownership | The reconciliation owner handles the series once accepted. К08.3 covers handoff. |

<a id="group09"></a>
## К09 · Admission and recovery

<a id="k09-1"></a>
### [К09.1](../../../conventions/secure-coding-convention.md#k09-1) · Uncertain outcome

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A confirmed write or transfer runs again. |
| C2 · Basis | [G01.1–5](../../requirements/SD-STATE-02.md#g01), [SEC-DATA-2](../../../SECURITY-ENGINEERING.md) |
| C3 · Scope | Resuming import after losing a response. |
| C4 · Necessity | A commit exception cannot establish that rollback occurred. |
| C5 · Violation | A retry starts while the result is still unknown. |
| C6 · Check | Break the connection after commit. If the commit is confirmed, finish bookkeeping without a second write. If uncertainty remains, stop. |
| C7 · One approach | Match the operation identity against the receipt in the authoritative store. |
| C8 · Ownership | The retry owner decides whether to repeat the effect. |

<a id="k09-3"></a>
### [К09.3](../../../conventions/secure-coding-convention.md#k09-3) · Missing confirmation

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Missing evidence becomes permission to proceed. |
| C2 · Basis | Security Engineering principle 4 |
| C3 · Scope | Admitting a canonical write after a required check. |
| C4 · Necessity | Proceeding without confirmation defeats the admission guarantee. |
| C5 · Violation | A failure to read confirmation leads to approval. |
| C6 · Check | Compare an explicit refusal with a missing required result. Verify that both prevent the effect. |
| C7 · One approach | Allow the dependent action only after establishing a positive result. |
| C8 · Ownership | The admission owner handles unsuccessful outcomes. К09.7 covers response interpretation. |

<a id="k09-5"></a>
### [К09.5](../../../conventions/secure-coding-convention.md#k09-5) · Effects spanning multiple changes

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A partially executed plan appears complete. |
| C2 · Basis | [SEC-DATA-1](../../../SECURITY-ENGINEERING.md), [SEC-DATA-2](../../../SECURITY-ENGINEERING.md), [G01.3–6](../../requirements/SD-STATE-02.md#g01) |
| C3 · Scope | Changing data and recording confirmation across two stores. |
| C4 · Necessity | Safe completion of an interrupted plan depends on distinguishing its stages. |
| C5 · Violation | The operation reports success before a required write or its confirmation. |
| C6 · Check | Interrupt the transition between databases and recover only the missing work. Check confirmation IDs and counts. |
| C7 · One approach | Use one transaction for indivisible writes and a stage journal for operations that permit staged execution. |
| C8 · Ownership | The plan owner coordinates the databases. The adapter guarantees local atomicity. |

<a id="k09-6"></a>
### [К09.6](../../../conventions/secure-coding-convention.md#k09-6) · Retention of confirmations

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Cleanup destroys the evidence needed to confirm a completed change. |
| C2 · Basis | [G01.3](../../requirements/SD-STATE-02.md#g01), draft [SD-STATE-05.1](../../requirements/SD-STATE-05.md) |
| C3 · Scope | Deleting receipts while runs remain unfinished. |
| C4 · Necessity | Record age alone cannot establish that dependent work has finished. |
| C5 · Violation | Cleanup deletes evidence an unfinished operation still needs. |
| C6 · Check | Create two records of the same age and retain a dependency on one. Verify that the required record remains available after restart. |
| C7 · One approach | Select cleanup candidates according to dependency state and guard against concurrent creation of new dependencies. |
| C8 · Ownership | The cleanup owner preserves evidence until the decision under К09.1. |

<a id="k09-7"></a>
### [К09.7](../../../conventions/secure-coding-convention.md#k09-7) · Application outcome

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A response from another target or a single component allows work to proceed. |
| C2 · Basis | Draft [SD-OPS-04.2](../../requirements/SD-OPS-04.md), Actuator |
| C3 · Scope | Activation based on service health and confirmation of publication. |
| C4 · Necessity | Successful response delivery cannot establish application success. |
| C5 · Violation | Admission relies on another instance or partial success. |
| C6 · Check | Test an overall failure with HTTP 200 and a healthy component, then a response from another target. Verify that neither permits admission. |
| C7 · One approach | Pin the target identity and parse the overall result according to the contract. |
| C8 · Ownership | The client determines whether the result suffices. The operation profile sets the readiness criterion. |

<a id="k09-8"></a>
### [К09.8](../../../conventions/secure-coding-convention.md#k09-8) · Database recovery set

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Restoration loses confirmed operations or loads an incompatible schema. |
| C2 · Basis | Draft [SD-STATE-03](../../requirements/SD-STATE-03.md), SQLite WAL |
| C3 · Scope | Restoring the service and dataframe databases as a consistent pair. |
| C4 · Necessity | Individually sound databases can represent different recovery points. |
| C5 · Violation | An inconsistent pair is open for application writes. |
| C6 · Check | Combine two valid snapshots from different times with conflicting receipts. Verify that admission stays closed. |
| C7 · One approach | Compare the version catalog, recovery point and associated journals before opening normal access. |
| C8 · Ownership | The recovery owner checks compatibility of the set. К09.5 covers the atomicity of a migration step. |
