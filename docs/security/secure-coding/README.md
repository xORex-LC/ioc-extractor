# Secure coding · Edition 1

[All of edition 1 is in force](adoption.md#scope). Start with an operation or
standalone API contract in a specific profile. Follow the [practical guide](guidance/examples.md#practice)
from design to a recommendation for the requested action.

| Task | English | Russian |
|---|---|---|
| Select applicable requirements | [Standard](../../conventions/secure-coding-convention.md) | [RU](../../conventions/ru/secure-coding-convention.md) |
| Check scope, changes and existing debt | [Adoption record](adoption.md#scope) | [RU](../ru/secure-coding/adoption.md#scope) |
| Apply the rules to a feature or change | [Practical guide](guidance/examples.md#practice) | [RU](../ru/secure-coding/guidance/examples.md#practice) |
| Determine review depth and follow the nine steps | [Impact](../../conventions/security-engineering-convention.md#impact), [workflow](../../conventions/security-engineering-convention.md#workflow) | [Impact](../../conventions/ru/security-engineering-convention.md#impact), [workflow](../../conventions/ru/security-engineering-convention.md#workflow) |
| Review authority, settings, data, limits and time | [К01–К04](rules/input.md) | [RU](../ru/secure-coding/rules/input.md) |
| Review files, execution, ownership, concurrency and recovery | [К05–К09](rules/state.md) | [RU](../ru/secure-coding/rules/state.md) |
| Review diagnostics, external trust, operations, release and CI | [К10–К14](rules/delivery.md) | [RU](../ru/secure-coding/rules/delivery.md) |
| Compare outcomes | [Retry](guidance/examples.md#k04-2), [JDBC](guidance/examples.md#k03-2), [readiness](guidance/examples.md#readiness) | [Retry](../ru/secure-coding/guidance/examples.md#k04-2), [JDBC](../ru/secure-coding/guidance/examples.md#k03-2), [readiness](../ru/secure-coding/guidance/examples.md#readiness) |
| Qualify a new automated check | [Automation](adoption.md#automation) | [RU](../ru/secure-coding/adoption.md#automation) |
| Record the review and decision | [Review template](../verification/review-template.md) | [RU](../ru/verification/review-template.md) |

## Following a rule

Each ID uses Cyrillic `К` in both languages and a stable ASCII anchor.
For example, [К04.2](../../conventions/secure-coding-convention.md#k04-2) links to
[its card](rules/input.md#k04-2). The rule owner explains the failure and the
observation that distinguishes it. Follow the return link to check the exact
scope of the obligation before evaluating an implementation.

The 83 cards describe the selected wording against [C1–C8](../../conventions/secure-coding-convention.md#criteria).
Selection retained 58 original formulations and clarified 25.
Two further [candidate IDs](../../conventions/secure-coding-convention.md#reserved)
are outside edition 1. There is no separate recommendations catalog for this edition.

<a id="sources"></a>
## Reading the sources

Check numbered principles and `SEC-` references in the [project policy](../../SECURITY-ENGINEERING.md).
Read [requirement status by clause](../requirements/README.md), including
[document fetch revision 3](../requirements/SD-SMB-01.md#requirements) and
[recovery conditions G01](../requirements/SD-STATE-02.md#g01).
A draft can explain a failure mechanism without making it mandatory.
The [release process](../../RELEASE-PROCESS.md) owns publication and recovery decisions.

| Area | Sources for the card rationales |
|---|---|
| Selection and review | [NIST SSDF 1.1, PW.5 and PW.7](https://nvlpubs.nist.gov/nistpubs/SpecialPublications/NIST.SP.800-218.pdf), [OWASP Secure Code Review](https://cheatsheetseries.owasp.org/cheatsheets/Secure_Code_Review_Cheat_Sheet.html), [ASVS 5.0.0, V1](https://raw.githubusercontent.com/OWASP/ASVS/v5.0.0/5.0/docs_en/OWASP_Application_Security_Verification_Standard_5.0.0_en.csv) |
| Input and interpretation | [RFC 3986](https://www.rfc-editor.org/rfc/rfc3986), [Spring configuration](https://docs.spring.io/spring-boot/4.0/reference/features/external-config.html), [RE2/J](https://github.com/google/re2j), [JDBC binding](https://docs.oracle.com/en/java/javase/21/docs/api/java.sql/java/sql/PreparedStatement.html), [Python JSON](https://docs.python.org/3.12/library/json.html#repeated-names-within-an-object) |
| Java and filesystem | [Oracle Secure Coding Guidelines](https://www.oracle.com/java/technologies/javase/seccodeguide.html), [CERT Java](https://www.sei.cmu.edu/library/the-cert-oracle-secure-coding-standard-for-java/), [Java 21 file operations](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/nio/file/Files.html), [stream reads](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/io/InputStream.html), [resource handling](https://docs.oracle.com/javase/specs/jls/se21/html/jls-14.html#jls-14.20.3) |
| State and transport | [SQLite transactions](https://www.sqlite.org/lang_transaction.html), [PRAGMA](https://www.sqlite.org/pragma.html), [WAL](https://www.sqlite.org/wal.html), [SMBJ](https://github.com/hierynomus/smbj), [SMB encryption policy](../../ADR/0026-fail-closed-smb-encryption-policy.md) |
| Operations and delivery | [Bash pipelines](https://www.gnu.org/software/bash/manual/html_node/Pipelines.html), [argument quoting](https://www.shellcheck.net/wiki/SC2086), [Python subprocess](https://docs.python.org/3.12/library/subprocess.html#security-considerations), [GitHub Actions](https://docs.github.com/en/actions/reference/security/secure-use), [Central Portal](https://central.sonatype.org/publish/publish-portal-api/) |

External guidance supports the rationale. It does not certify the project, prove a
particular target configuration or establish a CI check. Check the [build](../../../pom.xml)
and the actual runtime and tool versions for the revision being assessed.
