# К01–К04 · Input, authority and limits

[Русская версия](../../ru/secure-coding/rules/input.md) · [C1–C8](../../../conventions/secure-coding-convention.md#criteria) · [Sources](../README.md#sources)

Edition 1. Follow the ID to the rule and its status. The checks describe how to distinguish outcomes. They do not report test results. C7 illustrates one approach. For a distributed guarantee, also name the end-to-end owner in the review.

<a id="group01"></a>
## К01 · Authority

<a id="k01-1"></a>
### [К01.1](../../../conventions/secure-coding-convention.md#k01-1) · Authority over the action and object

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | The service uses its privileges to change someone else’s object. |
| C2 · Basis | Security Engineering principle 3 and import permissions. |
| C3 · Scope | Claiming an SMB file on behalf of a source. |
| C4 · Necessity | Authentication alone does not authorize every operation on every file. |
| C5 · Violation | Substituting the target object expands the initiator’s authority. |
| C6 · Check | Keep the same account and substitute the target. Expect rejection before the move. |
| C7 · One approach | Check the source, permitted operation and namespace in one decision. |
| C8 · Ownership | The operation owner checks authority. К05.1 covers preserving the object’s identity until the action. |

<a id="k01-2"></a>
### [К01.2](../../../conventions/secure-coding-convention.md#k01-2) · Authority to resume

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A caller resumes someone else’s publication using its ID. |
| C2 · Basis | Library publication recovery and draft [SD-BUILD-05.2](../../requirements/SD-BUILD-05.md). |
| C3 · Scope | A later run resumes an interrupted release. |
| C4 · Necessity | Permission to release a component does not authorize an arbitrary earlier bundle. |
| C5 · Violation | The system accepts another operation’s ID because it is valid for the same target. |
| C6 · Check | Compare two attempts for one component. Check that neither attempt sends the other’s bundle. |
| C7 · One approach | Check the original authorization and its link to the stored operation identity. |
| C8 · Ownership | The owner of the resume operation checks permission to continue. К09.1 covers prior effects. |

<a id="group02"></a>
## К02 · Settings and management interfaces

<a id="k02-1"></a>
### [К02.1](../../../conventions/secure-coding-convention.md#k02-1) · Effective settings

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A late override removes a limit. |
| C2 · Basis | [SEC-CFG-1](../../../SECURITY-ENGINEERING.md) and Spring Boot property precedence. |
| C3 · Scope | Loading application settings and changing the source of values. |
| C4 · Necessity | Checking one file leaves the effective value unchecked. |
| C5 · Violation | The application uses the winning value without validating it. |
| C6 · Check | Set different limits in YAML and on the CLI. An invalid effective limit prevents the feature from starting. |
| C7 · One approach | Validate the effective snapshot before passing it to the component that uses it. |
| C8 · Ownership | The feature owner defines what a parameter means. The library inspector checks the form of property names. |

<a id="k02-2"></a>
### [К02.2](../../../conventions/secure-coding-convention.md#k02-2) · Units at the point of use

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Rounding disables a limit. |
| C2 · Basis | SMBJ timeouts and duration conversion. |
| C3 · Scope | Converting SMB timeouts to milliseconds. |
| C4 · Necessity | A positive value can become zero and take on a different meaning. |
| C5 · Violation | An out-of-range value reaches the call. |
| C6 · Check | Check values near the boundaries, including a positive fraction of a millisecond. Expect rejection when zero is invalid. |
| C7 · One approach | Check the units and range the recipient accepts. |
| C8 · Ownership | The adapter checks the representation it passes on. К04.3 covers arithmetic. |

<a id="k02-3"></a>
### [К02.3](../../../conventions/secure-coding-convention.md#k02-3) · Trust in configuration sources

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | An unapproved import changes behavior before settings are validated. |
| C2 · Basis | Spring Boot `prepareEnvironment` and [SEC-CFG-1](../../../SECURITY-ENGINEERING.md). |
| C3 · Scope | Spring Boot profiles, initial sources and imports. |
| C4 · Necessity | A late rejection cannot prevent a load that has already occurred. |
| C5 · Violation | An unauthorized source influences startup. |
| C6 · Check | Supply a test source outside the profile. Check that neither its values nor its handler take effect. |
| C7 · One approach | Restrict initial startup channels and authorize each subsequent load before it begins. |
| C8 · Ownership | The loader owner determines which sources to trust. К02.1 covers validation of the result. |

<a id="k02-4"></a>
### [К02.4](../../../conventions/secure-coding-convention.md#k02-4) · Unknown property names

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A typo in a security setting leaves an unexpected mode in effect. |
| C2 · Basis | [SEC-CFG-1](../../../SECURITY-ENGINEERING.md) and [ADR 0016](../../../ADR/0016-config-preflight-strict-binding.md). |
| C3 · Scope | Declarations of `ioc.*` in files, environment variables, system properties and CLI arguments. |
| C4 · Necessity | Typed binding can overlook an unknown name. |
| C5 · Violation | A supported channel accepts an unknown key. |
| C6 · Check | Introduce an invalid name in each channel, including an overridden declaration. Expect rejection before startup. |
| C7 · One approach | Check the form of declarations from all supported channels before using the effective model. |
| C8 · Ownership | The name inspector reports coverage. The application enforces rejection. |

<a id="k02-5"></a>
### [К02.5](../../../conventions/secure-coding-convention.md#k02-5) · HTTP management interfaces

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Details of internal state reach unauthorized readers. |
| C2 · Basis | [SEC-OPS-2](../../../SECURITY-ENGINEERING.md) and Actuator. |
| C3 · Scope | The daemon’s HTTP management port and its overrides. |
| C4 · Necessity | Without an effective profile check, the main port can remain local while the management port is exposed. |
| C5 · Violation | The listener exposes an unauthorized operation or extra detail. |
| C6 · Check | Check the effective address, separate management port and access for different reader roles. Detailed responses are unavailable outside the permitted profile. |
| C7 · One approach | Validate the profile before accepting requests and confirm actual reachability on the target. |
| C8 · Ownership | The bootstrap component controls exposure. The operator confirms the network boundary. |

<a id="group03"></a>
## К03 · Data meaning and structure

<a id="k03-1"></a>
### [К03.1](../../../conventions/secure-coding-convention.md#k03-1) · Meaning of an IOC field

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A change in match scope causes incorrect blocking. |
| C2 · Basis | The Public Suffix List, RFC 3986 and draft [SD-DOC-04.3](../../requirements/SD-DOC-04.md). |
| C3 · Scope | Transforming an IOC’s host, path and query when building a mask. |
| C4 · Necessity | Losing meaningful distinctions merges distinct targets. |
| C5 · Violation | Two targets that the contract distinguishes receive the same mask. |
| C6 · Check | Compare results for a private suffix, two subdomains and paths differing in case against the profile’s reference results. |
| C7 · One approach | Transform address components separately and check the rules for each field. |
| C8 · Ownership | The domain and profile owners define equivalence. К03.4 covers interpretation of the output. |

<a id="k03-2"></a>
### [К03.2](../../../conventions/secure-coding-convention.md#k03-2) · JDBC parameters

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Data changes the condition that selects rows for a read or write. |
| C2 · Basis | [SEC-INP-3](../../../SECURITY-ENGINEERING.md) for writes, JDBC in Java 21 and ASVS V1.2.4. |
| C3 · Scope | Key values in receipt lookups and row updates. |
| C4 · Necessity | Where parameters are supported, binding makes the separation of structure and values verifiable at the JDBC boundary. |
| C5 · Violation | A dynamic value appears directly in SQL text where a parameter could be bound. |
| C6 · Check | Inspect query construction and supply a string with a quote. Check the query structure and the expected selection of rows. |
| C7 · One approach | Use JDBC parameters or equivalent binding through Spring JDBC. |
| C8 · Ownership | The JDBC adapter owner checks the binding mechanism. К03.5 defines the general property. |

[Worked example](../guidance/examples.md#k03-2)

<a id="k03-3"></a>
### [К03.3](../../../conventions/secure-coding-convention.md#k03-3) · Dynamic SQL structure

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Valid SQL accesses a table outside the authorized scope. |
| C2 · Basis | [SEC-INP-3](../../../SECURITY-ENGINEERING.md) and the `DataframeColumn` catalog. |
| C3 · Scope | Column names, table names and structural fragments in dynamic SQL. |
| C4 · Necessity | Binding values leaves identifier selection unrestricted. |
| C5 · Violation | A syntactically valid but unauthorized name reaches statement preparation. |
| C6 · Check | Supply the name of a different artifact. Check that no statement targeting it is prepared. |
| C7 · One approach | Choose the structure from an approved mapping and render it according to the SQL dialect. |
| C8 · Ownership | The SQL builder owns structural positions independently of К03.2. |

<a id="k03-4"></a>
### [К03.4](../../../conventions/secure-coding-convention.md#k03-4) · Interpretation by the recipient

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | The recipient executes field text as an instruction. |
| C2 · Basis | [SEC-OUT-1](../../../SECURITY-ENGINEERING.md) and ASVS V1.2.10. |
| C3 · Scope | CSV for machine consumers and profiles that interpret formulas. |
| C4 · Necessity | A syntactically valid field can still change the consumer’s behavior. |
| C5 · Violation | The recipient executes the value or receives a distorted IOC. |
| C6 · Check | Read a test field with an independent consumer. Verify its exact value and the absence of execution. |
| C7 · One approach | Separate the profiles and reject output when their requirements conflict. |
| C8 · Ownership | Export owns the output contract. К03.8 covers source permissions on input. |

<a id="k03-5"></a>
### [К03.5](../../../conventions/secure-coding-convention.md#k03-5) · Separating data from syntax

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Data changes the structure of a query or expression. |
| C2 · Basis | ASVS V1.2.4–5 and V1.2.9. |
| C3 · Scope | SQL, program invocation and expression processing. |
| C4 · Necessity | Escaping at the first step alone cannot constrain later parsing. |
| C5 · Violation | An input value introduces a new syntactic construct. |
| C6 · Check | Follow the input through the last declared interpreter. Verify that the application still determines the structure. |
| C7 · One approach | Separate the operation template from the data at every handoff. |
| C8 · Ownership | The integration owner is responsible for the whole chain. К06.1 covers program invocation. |

<a id="k03-6"></a>
### [К03.6](../../../conventions/secure-coding-convention.md#k03-6) · Input completeness

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Different readers reach different decisions from the same document. |
| C2 · Basis | ASVS V1.5.3. |
| C3 · Scope | Release plans, manifests and evidence of completion. |
| C4 · Necessity | Partial or ambiguous input can grant permission in error. |
| C5 · Violation | One valid fragment grants permission despite an invalid remainder. |
| C6 · Check | Test truncated input and an extra root object. Neither permits the operation. |
| C7 · One approach | Check the full schema, consumption of the entire input and significant values before any effect. |
| C8 · Ownership | The protocol owner checks completeness and meaning. К03.9 specifies when to check keys. |

<a id="k03-7"></a>
### [К03.7](../../../conventions/secure-coding-convention.md#k03-7) · CSV recognition

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Columns from a different contract change canonical data. |
| C2 · Basis | [SEC-INP-4](../../../SECURITY-ENGINEERING.md). |
| C3 · Scope | Recognizing managed CSV before passing rows on. |
| C4 · Necessity | Picking the first matching contract arbitrarily is unsafe. |
| C5 · Violation | Import proceeds with zero or two matches. |
| C6 · Check | Compare a valid example with an ambiguous header and a different dialect. Only the valid example proceeds. |
| C7 · One approach | Use a strict decoder, enumerate matching contracts and check sizes. |
| C8 · Ownership | The import owner selects the contract. The CSV adapter enforces its syntax. |

<a id="k03-8"></a>
### [К03.8](../../../conventions/secure-coding-convention.md#k03-8) · Formulas after transformation

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A transformation exposes a formula the source lacks permission to supply. |
| C2 · Basis | [SEC-INP-4](../../../SECURITY-ENGINEERING.md). |
| C3 · Scope | A cleaned field value in a managed CSV row. |
| C4 · Necessity | A check before transformation misses a newly exposed leading character. |
| C5 · Violation | Import preserves a formula without source authorization. |
| C6 · Check | Test both modes with a formula marker exposed by prefix removal. Preservation requires permission. |
| C7 · One approach | Apply the policy to the final value using the source’s permissions. |
| C8 · Ownership | Import checks permission. Export checks К03.4 separately. |

<a id="k03-9"></a>
### [К03.9](../../../conventions/secure-coding-convention.md#k03-9) · Unambiguous JSON and YAML keys

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A duplicate key hides a value that controls a decision. |
| C2 · Basis | Python `json`, PyYAML and Jackson. |
| C3 · Scope | JSON and YAML plans, configuration and manifests. |
| C4 · Necessity | Collapsing two values into one dictionary entry can erase all evidence of ambiguity. |
| C5 · Violation | The reader accepts a repeated significant key, even when both values are equal. |
| C6 · Check | Repeat a nested key. Expect rejection before the reader accepts the map. |
| C7 · One approach | Enable strict checking of key-value pairs during parsing or use a representation that retains the pairs. |
| C8 · Ownership | The reader owner preserves the original pairs. |

<a id="group04"></a>
## К04 · Limits and time

<a id="k04-1"></a>
### [К04.1](../../../conventions/secure-coding-convention.md#k04-1) · Copy limit

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A copy uses more storage than allowed. |
| C2 · Basis | [SD-SMB-01.1](../../requirements/SD-SMB-01.md), revision 3, for document fetch. |
| C3 · Scope | Transfers with a hard limit on bytes written. |
| C4 · Necessity | The declared length alone cannot enforce the quota. |
| C5 · Violation | For a required whole-object transfer, any part of an oversized chunk reaches the writer. |
| C6 · Check | For that transfer, start with 3 bytes left in each of two trials. A 4-byte chunk writes zero bytes. A 3-byte chunk writes exactly 3. |
| C7 · One approach | Count bytes actually read and compare the count with the remaining budget before passing data to the writer. |
| C8 · Ownership | The copy operation owner checks each chunk. К04.2 covers carrying usage across attempts. |

<a id="k04-2"></a>
### [К04.2](../../../conventions/secure-coding-convention.md#k04-2) · Usage across attempts

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Each retry restores an exhausted quota. |
| C2 · Basis | [SD-SMB-01.1](../../requirements/SD-SMB-01.md), revision 3, for document fetch. |
| C3 · Scope | One document download spanning several attempts. |
| C4 · Necessity | Usage on the previous connection still counts toward the operation. |
| C5 · Violation | Reconnecting makes the full original limit available again. |
| C6 · Check | With a total limit of 8 and 5 already used, test two separate continuations. Expect 3 to be accepted and 4 to be rejected. |
| C7 · One approach | Keep the remaining budget with the operation owner outside each attempt. |
| C8 · Ownership | The retry coordinator defines which attempts belong to the same operation. |

[Worked example](../guidance/examples.md#k04-2)

<a id="k04-3"></a>
### [К04.3](../../../conventions/secure-coding-convention.md#k04-3) · Arithmetic overflow

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Overflow makes excess usage appear to fit. |
| C2 · Basis | Oracle DOS-3 and CERT NUM. |
| C3 · Scope | Calculating a frame length or the total number of bytes retained. |
| C4 · Necessity | Checking an already corrupted sum is unreliable. |
| C5 · Violation | An overflowed calculation allows an allocation or write. |
| C6 · Check | Test calculations on both sides of the type’s limit or prove the range is safe. |
| C7 · One approach | Use checked arithmetic or compare against the remainder within a safe range. |
| C8 · Ownership | The author of the calculation ensures that values are representable regardless of quota size. |

<a id="k04-4"></a>
### [К04.4](../../../conventions/secure-coding-convention.md#k04-4) · Buffer allocation

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A single input frame exhausts memory. |
| C2 · Basis | Parser protocol v2. |
| C3 · Scope | Sizing a buffer from a length in a header. |
| C4 · Necessity | Rejection after allocation comes too late. |
| C5 · Violation | The reader requests a buffer before checking its size. |
| C6 · Check | Supply a length above the remaining budget and trace the reader to confirm that no allocation depends on that length. |
| C7 · One approach | Check the length before creating the array or read in bounded chunks. |
| C8 · Ownership | The frame reader controls individual allocations. К04.5 covers aggregate retention. |

<a id="k04-5"></a>
### [К04.5](../../../conventions/secure-coding-convention.md#k04-5) · Aggregate retention

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Many small records exhaust memory or disk space. |
| C2 · Basis | [SEC-INP-2](../../../SECURITY-ENGINEERING.md), [SEC-INP-4](../../../SECURITY-ENGINEERING.md), Spring Integration queues and WAL retention. |
| C3 · Scope | Queues, retained snapshots and temporary storage for external input. |
| C4 · Necessity | Limiting the size of one item still allows an unlimited number of items. |
| C5 · Violation | Retention exceeds the specified limit when the consumer stops. |
| C6 · Check | Delay the consumer and increase the number of keys. Measure peak retention and the capacity released afterward. |
| C7 · One approach | Use an aggregate quota or bound both item count and maximum item size. Pause or reject work at capacity. |
| C8 · Ownership | The owner of the component that holds the data accounts for concurrent usage. |

<a id="k04-7"></a>
### [К04.7](../../../conventions/secure-coding-convention.md#k04-7) · Operation duration

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Connection setup, retries or a late response bypass the overall deadline. |
| C2 · Basis | `System.nanoTime` and [SD-SMB-01.2](../../requirements/SD-SMB-01.md), revision 3. |
| C3 · Scope | A document download with a finite admission deadline. |
| C4 · Necessity | A timeout on one request cannot bound the entire operation. |
| C5 · Violation | A successful response after expiry grants admission. |
| C6 · Check | Simulate a delay before retry and a response at the deadline. Check that a late result is rejected. |
| C7 · One approach | Use one monotonic start point and check the remaining time before the effect. |
| C8 · Ownership | The operation coordinator controls duration. К04.8 covers absolute deadlines. |

<a id="k04-8"></a>
### [К04.8](../../../conventions/secure-coding-convention.md#k04-8) · Absolute deadline

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Replaying an old timestamp extends trust in the data. |
| C2 · Basis | [ADR 0020](../../../ADR/0020-canonical-record-expiration-lifecycle.md) and draft [SD-STATE-04.1](../../requirements/SD-STATE-04.md). |
| C3 · Scope | Validity of records and Trusted Time evidence. |
| C4 · Necessity | Even a precise comparison against untrusted time cannot establish a safe decision. |
| C5 · Violation | The reader returns an expired record as active. |
| C6 · Check | Check just before, at and after the deadline. An IOC record is already inactive at equality. |
| C7 · One approach | Obtain the estimate and trust state from the agreed source and preserve the original timestamp. |
| C8 · Ownership | The time library supplies the estimate. The deadline owner sets the boundary and makes the decision. |

<a id="k04-11"></a>
### [К04.11](../../../conventions/secure-coding-convention.md#k04-11) · Total decompressed size

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A small container exhausts resources as it expands. |
| C2 · Basis | Tika, POI and Oracle DOS. |
| C3 · Scope | Processing untrusted containers with nested content. |
| C4 · Necessity | Archive size and output text size cannot bound intermediate expansion. |
| C5 · Violation | A nested handler receives the full limit again. |
| C6 · Check | Use parts that each fit the budget but exceed it together. Verify that further output stops and the operation fails. |
| C7 · One approach | Use one counter before handing off decompressed data. If reads are hidden, use a handler that permits a limit or exclude the format from admission. |
| C8 · Ownership | The decompression owner checks actual expansion. К04.5 limits the amount retained at once. |

<a id="k04-12"></a>
### [К04.12](../../../conventions/secure-coding-convention.md#k04-12) · RE2/J compatibility

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | Required patterns stop working after an engine switch. |
| C2 · Basis | [SEC-INP-1](../../../SECURITY-ENGINEERING.md). |
| C3 · Scope | Configurable patterns for extracting IOCs. |
| C4 · Necessity | The existing contract requires support for both engines. |
| C5 · Violation | Only the JDK engine accepts a pattern. |
| C6 · Check | Compile the entire catalog with RE2/J. Use a pattern accepted only by the JDK as a negative example. |
| C7 · One approach | Check patterns with a shared validator before choosing the engine. |
| C8 · Ownership | The pattern catalog owner ensures compatibility. К04.13 covers cost. |

<a id="k04-13"></a>
### [К04.13](../../../conventions/secure-coding-convention.md#k04-13) · Cost of a series of matches

| Criterion | Rationale for selection |
|---|---|
| C1 · Harm | A long series of matches blocks processing. |
| C2 · Basis | RE2/J 1.8 and JDK `Pattern`. Draft [SD-DOC-04.2](../../requirements/SD-DOC-04.md) covers compatibility. The cost limit is a separate proposal. |
| C3 · Scope | Searching external text with each supported engine. |
| C4 · Necessity | Syntax compatibility establishes no bound on the cost of the entire series. |
| C5 · Violation | The search continues to consume resources after reaching the declared limit. |
| C6 · Check | Check the work bound for the worst supported input and a series with no matches. Verify rejection when the limit is exceeded. Timing one string is insufficient. |
| C7 · One approach | Bound the input, pattern set and repetitions and justify an upper bound, or run the search where it can be forcibly stopped. |
| C8 · Ownership | The search owner accounts for the engine’s total work. |
