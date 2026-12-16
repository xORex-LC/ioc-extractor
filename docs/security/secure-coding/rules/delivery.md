# К10–К14 · Diagnostics, trust and delivery

[Русская версия](../../ru/secure-coding/rules/delivery.md) · [C1–C8](../../../conventions/secure-coding-convention.md#criteria) · [Sources](../README.md#sources)

Edition 1. Follow the ID to the rule and its status. The checks describe how to distinguish outcomes. They do not report test results. C7 illustrates one approach. For a distributed guarantee, also name the end-to-end owner in the review.

<a id="group10"></a>
## К10 · Diagnostics

<a id="k10-1"></a>
### [К10.1](../../../conventions/secure-coding-convention.md#k10-1) · Secrets in output and source code

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Source code, a process or an error can expose a secret. |
| C2 · Basis | Security Engineering principle 6, [SEC-LOG-1](../../../SECURITY-ENGINEERING.md) and [SEC-CI-2](../../../SECURITY-ENGINEERING.md) |
| C3 · Scope | SMB credentials, CI keys and signing keys |
| C4 · Necessity | Hiding only the main message leaves other channels open. |
| C5 · Violation | A test marker appears in at least one prohibited output. |
| C6 · Check | Check source code, arguments, logs and reports for both primary and nested failures. |
| C7 · One approach | Supply the secret through an approved channel and restrict output where it originates. |
| C8 · Ownership | Each producer controls its output channel. The launcher controls child processes. |

<a id="k10-2"></a>
### [К10.2](../../../conventions/secure-coding-convention.md#k10-2) · Event boundaries

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | An external field can create a false event. |
| C2 · Basis | CWE-117 and log processing |
| C3 · Scope | A document name in diagnostic output |
| C4 · Necessity | Even text free of secrets can break record boundaries. |
| C5 · Violation | The receiver parses one record as two independent events. |
| C6 · Check | Send a multiline field and count events at the receiver. Expect one record. |
| C7 · One approach | Encode fields with the standard serializer for the receiver’s format. |
| C8 · Ownership | The format designer owns event boundaries. К10.4 covers fields within the event. |

<a id="k10-3"></a>
### [К10.3](../../../conventions/secure-coding-convention.md#k10-3) · Permitted forms of disclosure

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A sensitive IOC can reach readers outside the permitted mode. |
| C2 · Basis | [SEC-LOG-1](../../../SECURITY-ENGINEERING.md) and the observability disclosure rules |
| C3 · Scope | An event log, a report or a failure message |
| C4 · Necessity | Sensitive business data can require protection even when it grants no access. |
| C5 · Violation | A protected value reaches another channel in its original form. |
| C6 · Check | Compare output at the permitted levels, including errors. Expect only the permitted representation wherever protection applies. |
| C7 · One approach | Apply the established policy before composing messages and restrict the fields included. |
| C8 · Ownership | The schema owner defines permitted representations. The producer enforces them on each output. |

<a id="k10-4"></a>
### [К10.4](../../../conventions/secure-coding-convention.md#k10-4) · Field conflicts

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Overwriting a field can hide the actual event status. |
| C2 · Basis | Logback, SLF4J and Spring Boot ECS |
| C3 · Scope | A single record combining MDC, event fields and an exception |
| C4 · Necessity | A single event can still contain ambiguous keys. |
| C5 · Violation | Readers obtain different values for the same protected field. |
| C6 · Check | Create a collision between a nested path and a flat name. Expect a strict reader to obtain one value of the expected type. |
| C7 · One approach | Define the source and type of each field and resolve conflicts before serialization. |
| C8 · Ownership | The formatter and schema owner resolve collisions. К08.4 limits the lifetime of the context. |

<a id="group11"></a>
## К11 · External trust

<a id="k11-1"></a>
### [К11.1](../../../conventions/secure-coding-convention.md#k11-1) · SMB encryption

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A session with inadequate protection can expose confidential data. |
| C2 · Basis | [SEC-DATA-4](../../../SECURITY-ENGINEERING.md) and [ADR 0026](../../../ADR/0026-fail-closed-smb-encryption-policy.md) |
| C3 · Scope | SMB connections in `required` mode, including notifications |
| C4 · Necessity | Requesting encryption in configuration does not establish whether the session is encrypted. |
| C5 · Violation | The client opens a share when encryption is off or its status is unknown. |
| C6 · Check | Verify that both session factories refuse access before opening the share. Repeat on reconnect. Confirm encryption separately on the target. |
| C7 · One approach | Restrict the dialects and check the session’s encryption state before share access. |
| C8 · Ownership | The transport controls admission for each session. The operator confirms the server settings. |

<a id="k11-2"></a>
### [К11.2](../../../conventions/secure-coding-convention.md#k11-2) · Authorized credential recipients

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A redirect can transfer authority to another recipient. |
| C2 · Basis | `urllib.request` and `SafeReadRedirect` |
| C3 · Scope | Repository requests carrying authorization information |
| C4 · Necessity | The initial check does not automatically cover a new host. |
| C5 · Violation | An unauthorized recipient sees the credential marker. |
| C6 · Check | Vary the port, address and channel protection. Verify that the marker is absent on a prohibited hop. |
| C7 · One approach | Reject the hop or recheck the permitted scope before attaching credentials. |
| C8 · Ownership | The network client owner checks the destination. К11.1 covers a separate SMB property. |

<a id="k11-3"></a>
### [К11.3](../../../conventions/secure-coding-convention.md#k11-3) · Authenticity of signed bytes

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | An unauthorized key can produce a valid signature on a substituted artifact. |
| C2 · Basis | GnuPG and the library release guide |
| C3 · Scope | File authorship checks that require a digital signature |
| C4 · Necessity | Cryptographic verification alone cannot establish the key’s authority. |
| C5 · Violation | The verifier accepts a signature from an unrelated key as proof of the authorized signer’s authorship. |
| C6 · Check | Test the authorized key, an unrelated key and a modified file. Accept only the original file and signature from the authorized key. |
| C7 · One approach | Check signature status, trust scope and key identity against an independent source of trust. |
| C8 · Ownership | The authorship verifier and the checksum owner have separate responsibilities. |

<a id="group12"></a>
## К12 · Operations

<a id="k12-1"></a>
### [К12.1](../../../conventions/secure-coding-convention.md#k12-1) · Privileged launch environment

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A privileged command can load substituted code. |
| C2 · Basis | Bash invocation and the systemd environment |
| C3 · Scope | Entry into the installer and utility wrappers |
| C4 · Necessity | Cleaning the environment inside a loaded script can come too late. |
| C5 · Violation | An environment variable changes which code runs before the installer’s first action. |
| C6 · Check | Use an isolated wrapper to compare actual paths and loaded files with the permitted set. |
| C7 · One approach | Launch through a controlled entry point with defined paths and environment. |
| C8 · Ownership | The launcher sets the conditions before startup. The operator protects the directories. |

<a id="k12-2"></a>
### [К12.2](../../../conventions/secure-coding-convention.md#k12-2) · Shell arguments

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Expansion can select extra files or options. |
| C2 · Basis | Bash, POSIX `sh` and SC2086 |
| C3 · Scope | Paths and user parameters in packaging scripts |
| C4 · Necessity | Word splitting and filename expansion can change the argument count. |
| C5 · Violation | An empty value disappears or one field becomes several arguments. |
| C6 · Check | Use a stub receiver to capture the exact argument list, including an empty field, a space and a wildcard character. |
| C7 · One approach | Use quoting with Bash arrays or `sh` positional parameters. |
| C8 · Ownership | The script author controls argument boundaries before launch. К06.1 covers how the program interprets them. |

<a id="k12-3"></a>
### [К12.3](../../../conventions/secure-coding-convention.md#k12-3) · Activation set

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Automatic startup can launch a partially restored installation. |
| C2 · Basis | Draft [SD-OPS-06](../../requirements/SD-OPS-06.md) and draft clause [SD-OPS-07.1](../../requirements/SD-OPS-07.md) |
| C3 · Scope | Initial activation, version replacement and rollback through systemd |
| C4 · Necessity | A manual check does not cover startup after a reboot. |
| C5 · Violation | The launched set differs from the verified set. |
| C6 · Check | Switch the active link between verification and startup, then test automatic startup after an interrupted rollback. Verify that an unverified set cannot start in either case. |
| C7 · One approach | Tie startup to the confirmed image, configuration and verified activation state. |
| C8 · Ownership | The activation owner protects the transition between sets. К09.7 defines when a service response indicates success. |

<a id="k12-4"></a>
### [К12.4](../../../conventions/secure-coding-convention.md#k12-4) · Stopping writers

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Deletion during a write or restart can destroy data. |
| C2 · Basis | Agreed clause [SD-OPS-07.2](../../requirements/SD-OPS-07.md) |
| C3 · Scope | Uninstallation and other destructive operations requiring exclusive access |
| C4 · Necessity | Stopping a process once does not exclude a new writer. |
| C5 · Violation | A writer can reopen files while the directory tree is being removed. |
| C6 · Check | Leave a writer running and, in a separate case, allow automatic startup. Expect deletion to be blocked in both cases. |
| C7 · One approach | Serialize shutdown and the destructive operation, blocking new starts until completion. |
| C8 · Ownership | The owner of the destructive action coordinates exclusive access. For removal under [SD-OPS-07.2](../../requirements/SD-OPS-07.md), the release maintainer owns script checks and refusal. Operations prevents writes and restarts throughout removal. Other removal conditions still apply. |

<a id="k12-5"></a>
### [К12.5](../../../conventions/secure-coding-convention.md#k12-5) · Command exit statuses

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | An intermediate process can fail while the script reports success. |
| C2 · Basis | POSIX 2.9.2, Bash and `dash` |
| C3 · Scope | Bundle verification pipelines and process substitution |
| C4 · Necessity | The last command’s exit status cannot establish the outcome of every participant. |
| C5 · Violation | Admission succeeds despite interruption of the data producer. |
| C6 · Check | Make the first command fail and the last succeed. Verify that the overall check fails in the shell in use. |
| C7 · One approach | Collect and interpret the exit status of each relevant command explicitly, accounting for permitted codes. |
| C8 · Ownership | The script owner tracks completion of the chain. К09.3 governs the decision on failure. |

<a id="group13"></a>
## К13 · Checks and release

<a id="k13-1"></a>
### [К13.1](../../../conventions/secure-coding-convention.md#k13-1) · Signing input

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A signature can authenticate a substituted component. |
| C2 · Basis | Draft [SD-BUILD-05.1](../../requirements/SD-BUILD-05.md) and POM verification |
| C3 · Scope | Preparing a signed library bundle |
| C4 · Necessity | An inventory supplied by the bundle itself is insufficient. |
| C5 · Violation | The signer accepts an altered file set and a local manifest adjusted to match. |
| C6 · Check | Change the version or add a file. Verify that the signer is never called. |
| C7 · One approach | Compare coordinates, revision and file set with the authorized release plan before granting access to signing. |
| C8 · Ownership | The bundle builder owns the signing input. К11.3 covers subsequent verification of authorship. |

<a id="k13-2"></a>
### [К13.2](../../../conventions/secure-coding-convention.md#k13-2) · Retransmitting a bundle

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A retry can substitute a different bundle for the original release. |
| C2 · Basis | Release procedure for library publication recovery |
| C3 · Scope | Resending signed files after a partial failure |
| C4 · Necessity | Rebuilding the same version does not guarantee identical bytes. |
| C5 · Violation | A substitute bundle with the same version number passes the transfer check. |
| C6 · Check | Replace a file along with the local inventory. Expect recovery to stop before any write. |
| C7 · One approach | Obtain the reference from the trusted original attempt and compare the entire file set and hashes. |
| C8 · Ownership | The recovery owner retains the original. К13.1 applies before signing. |

<a id="k13-3"></a>
### [К13.3](../../../conventions/secure-coding-convention.md#k13-3) · State of each publication target

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Publishing again to one target can conceal a conflict at another. |
| C2 · Basis | Draft [SD-BUILD-05.2](../../requirements/SD-BUILD-05.md) and the release procedure |
| C3 · Scope | Reconciliation of Maven Central and GitHub Packages |
| C4 · Necessity | One target’s response says nothing about the other. Silence does not establish that a file is absent. |
| C5 · Violation | A read failure or mismatched bytes allow another transfer. |
| C6 · Check | Confirm a match at one target. At the other, test absence, conflict and an interrupted connection in turn. Expect separate decisions. |
| C7 · One approach | Keep each target’s reconciliation outcome and allow transitions under that target’s contract. |
| C8 · Ownership | The repository client classifies target state. К09.1 governs repeating an effect. |

<a id="k13-4"></a>
### [К13.4](../../../conventions/secure-coding-convention.md#k13-4) · External command timeout

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A stalled command can retain authority during the next attempt. |
| C2 · Basis | Python `subprocess` and GPG agent shutdown |
| C3 · Scope | External commands that determine admission |
| C4 · Necessity | A child process can continue working after the caller stops waiting. |
| C5 · Violation | A timeout counts as success or a second owner receives the same authority concurrently. |
| C6 · Check | Delay exit beyond the timeout. Verify that the outcome explicitly indicates incomplete work and that authority remains unavailable for reassignment. |
| C7 · One approach | Set a finite timeout, supervise child processes and confirm termination. |
| C8 · Ownership | The launcher owner sets the limit. К04.7 governs time measurement and К08.2 governs release. |

<a id="k13-5"></a>
### [К13.5](../../../conventions/secure-coding-convention.md#k13-5) · Archive extraction

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Extraction can change another owner’s object or replace a previously verified file. |
| C2 · Basis | GNU tar, package policy and GitHub Actions |
| C3 · Scope | Unpacking the distribution and the JVM bundle |
| C4 · Necessity | Checking only a name leaves the entry type and link target free to change the result on disk. |
| C5 · Violation | After path transformation, multiple entries write to the same destination in violation of policy. |
| C6 · Check | Compare the inventory with the resulting tree for a repeated name and a prohibited link. Verify that no writes escape the permitted boundary. |
| C7 · One approach | Check final names and types and use a private area with controls on each write. |
| C8 · Ownership | The extractor handles interactions between archive members. К05.5 covers the permitted path namespace. |

<a id="k13-6"></a>
### [К13.6](../../../conventions/secure-coding-convention.md#k13-6) · Checks that can be disabled

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Optimization can disable a required admission check. |
| C2 · Basis | JLS 14.10 and Python `-O` |
| C3 · Scope | Java and Python verification programs |
| C4 · Necessity | A check inside a construct that can be disabled is absent in some supported runs. |
| C5 · Violation | One execution mode accepts a prohibited value. |
| C6 · Check | Trace the condition in code and verify rejection with assertions enabled and disabled in both environments. |
| C7 · One approach | Perform required actions in ordinary control flow with explicit rejection on failure. |
| C8 · Ownership | Each verifier’s owner preserves the required behavior across execution modes. |

<a id="k13-7"></a>
### [К13.7](../../../conventions/secure-coding-convention.md#k13-7) · Application release identity

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | The approved version of a distribution can change between release jobs. |
| C2 · Basis | Draft [SD-BUILD-04.1](../../requirements/SD-BUILD-04.md) and `git rev-parse` |
| C3 · Scope | Handoff from preparation to creation of an application release draft |
| C4 · Necessity | Two tag objects can point to the same commit. |
| C5 · Violation | A new checkout leads to acceptance of different tag contents or release notes. |
| C6 · Check | Change the tag object while keeping the commit fixed. Expect rejection before draft creation. |
| C7 · One approach | Bind the identities of the tag, revision and notes to the prepared archive’s checksum. |
| C8 · Ownership | The owner of the handoff between jobs protects application release identity. К13.2 covers resuming library publication. |

<a id="group14"></a>
## К14 · Build and CI

<a id="k14-1"></a>
### [К14.1](../../../conventions/secure-coding-convention.md#k14-1) · Privilege isolation

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | An untrusted build can gain publication rights. |
| C2 · Basis | [SEC-CI-2](../../../SECURITY-ENGINEERING.md), [SEC-CI-3](../../../SECURITY-ENGINEERING.md) and GitHub’s secure use reference |
| C3 · Scope | Executing candidate code and then producing a report |
| C4 · Necessity | Restricting only the key passed explicitly leaves other job privileges available. |
| C5 · Violation | Untrusted code can certify its own result as trusted or request a privileged token. |
| C6 · Check | Inspect effective job permissions, environment access and the ability to obtain credentials. Verify that the privileged operation is unavailable. |
| C7 · One approach | Run the code and certify the result in separate, isolated jobs with a verifiable handoff. |
| C8 · Ownership | The CI owner separates producer privileges. К14.2 covers verification of the resulting evidence. |

<a id="k14-2"></a>
### [К14.2](../../../conventions/secure-coding-convention.md#k14-2) · Result provenance

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A successful check on a different set of inputs can authorize a release. |
| C2 · Basis | Draft [SD-BUILD-02](../../requirements/SD-BUILD-02.md) and GitHub Actions evidence |
| C3 · Scope | Automated decisions based on build reports |
| C4 · Necessity | A success code alone can conceal a missing required check. |
| C5 · Violation | The decision credits a report from another attempt or incomplete coverage of the required set. |
| C6 · Check | Keep the commit fixed. Change only the attempt in one trial and omit one required result in another. Expect rejection in each trial. |
| C7 · One approach | Match the expected producer, run, attempt and revision. Compare the results with an independently defined set of expected checks. |
| C8 · Ownership | The evidence consumer checks completeness and relevance to the decision. |

<a id="k14-5"></a>
### [К14.5](../../../conventions/secure-coding-convention.md#k14-5) · External operation ID and bundle identity

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | An incorrect ID can enter the trusted recovery history. |
| C2 · Basis | Central Portal and draft [SD-BUILD-05.2](../../requirements/SD-BUILD-05.md) |
| C3 · Scope | Recording a receipt for a resumed publication |
| C4 · Necessity | Matching repository files can belong to another operation. |
| C5 · Violation | An unrelated ID enters a confirmed record before reconciliation. |
| C6 · Check | Supply another bundle’s ID when the target files match. Verify that no trusted record appears. |
| C7 · One approach | Record the ID after reconciliation or keep the unconfirmed observation separate. |
| C8 · Ownership | The ledger owner controls when information becomes part of the record. К13.3 covers the files at the target. |

<a id="k14-7"></a>
### [К14.7](../../../conventions/secure-coding-convention.md#k14-7) · Cache provenance

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Cached executables can bring another party’s code into a more privileged job. |
| C2 · Basis | Maven Wrapper and GitHub Actions caches |
| C3 · Scope | Reuse of previously downloaded build tools |
| C4 · Necessity | A cache key alone cannot authenticate the producer or the contents. |
| C5 · Violation | A job obtains an executable from a less trusted owner without approved verification. |
| C6 · Check | Keep the key fixed and change the origin. Expect rejection or recovery from trusted input before execution. |
| C7 · One approach | Separate trust domains and verify the retrieved bytes against an independent reference. |
| C8 · Ownership | The loader’s owner controls the cache boundary before execution. |

<a id="k14-8"></a>
### [К14.8](../../../conventions/secure-coding-convention.md#k14-8) · Pinning GitHub Actions

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | An external step can be replaced or use excessive privileges. |
| C2 · Basis | [SEC-CI-3](../../../SECURITY-ENGINEERING.md) and pinned versions |
| C3 · Scope | Remote actions in GitHub workflows |
| C4 · Necessity | The project already requires immutable references and minimum permissions. The version comment supports cross-checking. |
| C5 · Violation | A job uses a mutable reference or excessive permissions. |
| C6 · Check | Compare the full SHA and version comment with the selected dependency, then check each job’s permissions. |
| C7 · One approach | Pin the full SHA and explicitly set permissions for the operations each job performs. |
| C8 · Ownership | The workflow author owns pinning and permissions for each job. К14.1 covers isolation between trust levels. |

<a id="k14-9"></a>
### [К14.9](../../../conventions/secure-coding-convention.md#k14-9) · GitHub command files

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | External text can change the next step’s environment. |
| C2 · Basis | GitHub Actions command files |
| C3 · Scope | Writing multiline outputs and variables for use across steps |
| C4 · Necessity | Shell argument boundaries alone cannot preserve command file structure. |
| C5 · Violation | A single permitted field introduces a second name. |
| C6 · Check | Include a line equal to the candidate delimiter. Verify the exact key, complete multiline value and absence of extra records at the receiver, or safe refusal before writing. |
| C7 · One approach | Use verified serialization. If safe encoding is impossible, pass a data file. |
| C8 · Ownership | The command file producer owns the transfer structure. К10.2 covers logs. |
