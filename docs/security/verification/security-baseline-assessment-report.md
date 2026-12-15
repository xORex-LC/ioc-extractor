# IOC Extractor security baseline assessment

14 December 2026 · [Coverage, architecture and requirement review](baseline-coverage.md) · [Findings and remediation](baseline-findings.md) · [Traceability](../TRACEABILITY-MATRIX.md)

## Executive summary

Use this baseline to plan remediation and compare future changes. **Recommendation for security acceptance of the full reviewed scope · FAIL.** The accepted SMB document contract requires exclusive publication and detection of updated content even under unchanged metadata. Both remain open. Neither a passing build nor a protected network session can establish those guarantees. Hold the affected operations in the [roadmap](baseline-findings.md#prioritized-remediation-roadmap) until the owners review the evidence. No merge, exception, target or release approval is granted.

The assessment added five scenarios, four proposed clauses and seven finding records. The consolidated inventory has **78 records** including existing evidence gaps, OPS-12 and three documentation records. Severity totals are 0 Critical, 23 High, 52 Medium, 3 Low and 0 Informational. Two documentation records were corrected in English. A Critical **risk estimate** can coexist with a Medium finding about missing evidence. These counts do not measure vulnerabilities or security maturity.

## Scope, revision and method

- Branch `ssdlc/baseline`, HEAD `440b1d516bcf5f0f1ff0ff3a2fedae80208fb22c`, project version 0.3.0. The incoming checkout was 14 commits ahead of its local tracking ref. It included 155 modified documentation files. Initial `git diff --binary` SHA-256 was `be9b57390bf0b6d442fff320659c84a67980c97c35f35c90cdaace02c7831f45`. Both isolated Git verification copies reproduced that digest. The review includes those documents. No upstream or release identity is implied by the version.
- [Secure Design](../../conventions/security-engineering-convention.md) steps 1–9, SI-3 depth for historical and proposed changes in authority across processes, consumers and delivery. The actual change is security documentation only. Steps 6 and 9 are recommendations for maintainers. Follow the [security policy](../../SECURITY-ENGINEERING.md), [release process](../../RELEASE-PROCESS.md) and [private reporting process](../../../.github/SECURITY.md) before disclosure.
- Inspect entry points forward and sensitive effects backward. Compare defaults, enabled routes, failures, retries and owners with the [objectives](../SECURITY-OBJECTIVES.md), [scenarios](../THREAT-REGISTER.md), [risks](../RISK-REGISTER.md), ADRs, tests and actual settings. Use STRIDE for coverage and the project likelihood × impact matrix for decisions. Retain the date and scope of previous probes. See the [component matrix](baseline-coverage.md) for all eleven domains, method, status and exclusions.
- Named findings describe observations or assurance gaps. Proposed treatments are conditional. No acceptance or waiver was inferred from incomplete evidence. No tests against production systems, live SMB operations, attack simulation, external publication or changes to code, tests, dependencies, deployment, provider policy or automation.

### Multi-agent assessment

A reconstructed architecture and privilege boundaries. B independently compared threats, IOC semantics and consumers. C checked standards. D examined every incoming card and its links. E challenged test assertions and qualifications. F checked the complete documentation inventory and sampled narrative consistency. The coordinator ran verification, inspected CI and dependencies, correlated results and alone integrated the repository changes. A–C and D–F worked in overlapping groups within the available slots. G reviewed the integrated result separately. These are automated reviews. Responsible human review remains required.

## Architecture, controls and attack surface

The [reconstructed inventory](baseline-coverage.md#component-and-domain-coverage) covers the 34 child modules, seven reusable libraries, two executables, eight standalone consumer projects, packaging and eight workflows. The packaged profile assumes a trusted operator on a single-tenant Linux host. Default classpath oneshot and installed daemon profiles differ. Review managed import, sync, Trusted Time and alternate engines only with their enabling settings. Do not assign operator privileges to ordinary input writers.

1. Untrusted document bytes cross an admission and parser boundary. The fresh worker constrains parsing failures but shares service authority. The parent applies refanging, capture, attribution, classification, routing and policy. Document promotion can commit per artifact. The managed route uses a distinct claim, contract, workspace and cross-artifact transaction. A file's extension alone cannot establish its admission rules.
2. SMB fetch, notification, managed import and publication share infrastructure. Encryption is required by default. It leaves producer identity, share ACLs and receiver use to separate decisions. The global import head, shared sessions and shared volumes couple otherwise independent sources. ADR 0052 describes the target scheduling model.
3. SQLite plus journals and receipts govern durable state. Bounded execution, keyed exclusion and reconciliation protect different scopes. Lifecycle expiry changes membership without forcing an immutable slice. Consumers cannot infer withdrawal from transport success. Backups and recovery need the correct database pair, journals and trustworthy time.
4. CLI, config activation, unit startup and recovery exercise different authority. Component health, HTTP status, aggregate health and continued processing are separate observations. Editing a profile can also change the destination for pending deliveries. Inspect [configuration activation](ops-02-review.md), [delivery binding](out-03-review.md#binding) and [health callers](ops-04-review.md#callers) together.
5. The wrapper, build plugins, downloaded tools and workflows execute before users receive the archive. Checksums bind bytes to a reference. Approval of that reference and runtime maintenance require independent evidence. Repository settings, local execution and target enforcement are recorded separately.

## Threat model and previously undocumented scenarios

The following additions distinguish causes with different treatments. Each has a linked asset, owner, clause, case and forecast in the [matrix](../TRACEABILITY-MATRIX.md). Exposure estimates apply to the stated assumptions. They are neither measured frequencies nor accepted risks.

| Scenario | Current exposure and disposition | Remaining decision |
|---|---|---|
| [THR-DOC-43](doc-04-review.md#scope-check) | Medium for enrichment. Lexical detection, exact-cell checks and match scope can disagree. Partially mitigated. | Approve SD-DOC-04.3 and compare receiver semantics. Keep automatic blocking under RISK-OUT-41. |
| [THR-OUT-43](out-04-review.md#fields) | Medium with restricted readers. An authorized host recipient might receive restricted URL components. Avoid unapproved distribution. | Apply SD-OUT-04.1 to field contents. Owner and receiver verify access to retained copies. |
| [THR-OPS-43](ops-04-review.md#callers) | Low on trusted loopback. A large health reply can disrupt probes. Additional mitigation proposed. | Size and approve SD-OPS-04.3 for both clients. |
| [THR-OPS-63](ops-06-review.md#advisories) | High for an unassessed older runtime in production. Authentic images can be outdated. Investigate applicability and mitigate. | Approve SD-OPS-06.3 and qualify the actual runtime image. |
| [THR-BUILD-23](build-02-review.md#policy-change) | Medium given privileged merge and unjustified trust in a changed policy. Additional mitigation proposed. | Approve SD-BUILD-02.3 or establish equivalent independent authorization. |

Cross-checks avoided double counting. Activation callers extend THR-OPS-42. The SMB fixture limits evidence under THR-SMB-19. Early rejection and release from disputed ownership remain separate from cleanup of a replay parent. A syntactically valid false IOC, an ambiguous match and a correct IOC retained beyond expiry require different checks. No external rule execution or actual disclosure was observed.

## Requirements, traceability and documentation quality

The [card review](baseline-coverage.md#requirement-quality-and-coverage-at-intake) assesses quality, applicability and verification of all 38 initial cards. SD-SMB-01 revision 3 is accepted. The other 37 cards remain drafts, including clauses with separately recorded agreements. The new proposals change no accepted text. Preserve independent evidence per outcome for compound clauses, particularly G01. Approve missing limits, directions of authority, time semantics and host assumptions before assigning a pass.

After reconciliation, 38 cards contain 110 numbered clauses and 176 local cases. The matrix includes 95 asset IDs, 95 objective IDs, 106 threat IDs and 106 risk IDs from their registers. All 74 product FIND IDs have matrix references. Presence is a structural measure. Deployment conditions, prose scenarios and controls can span multiple cases. An index link is insufficient proof of a particular clause. No new ADR or approved [exception](../SECURITY-EXCEPTIONS.md) was created.

The documented review denominator is 180 pre-existing Markdown files under `docs/security` (92 English and 88 Russian). Structural inspection covered all files and semantic checks focused on canonical claims and selected pairs. Before edits the 88 pairs agreed on explicit ID and anchor sets. All 6,078 inline local paths resolved and 272 numeric line links were in range. Of 202 explicit English risk equations, all 192 in the risk register agreed with the convention. The issue intake review underestimated one inherent rating. The [change register](#change-register) records the correction. After integration all 212 explicit English equations agreed. Local link checks (`make docs`), a separate comparison of changed document anchors, per-card case ID uniqueness and `git diff --check` passed. External link availability and semantic translation parity remain outside these checks.

## Standards and best practices assessment

Sources checked on 2026-12-14. The project convention governs decisions. External recommendations inform review, API specifications constrain implementation, and draft SD clauses still require approval. The comparisons below cover selected outcomes only.

| Source and applicability | Repository evidence | Remaining work or decision |
|---|---|---|
| [NIST SP 800-218, SSDF 1.1 final](https://csrc.nist.gov/projects/ssdf) and [NIST practice summary](https://csrc.nist.gov/csrc/media/presentations/2026/ssdf-update-and-devsecops-project/20260520-ogata-ssdf-devsecops.pdf#page=8). The [1.2 initial public draft](https://csrc.nist.gov/pubs/sp/800/218/r1/ipd) is outside this mapping. | The convention maps design and challenge to PW.1 and PW.2, code analysis and executable tests to PW.7 and PW.8. SEC-GOV-3 records manual review. SEC-VER-1 and SEC-VER-3 remain planned. | Keep code inspection separate from runtime results. Protect the release reference, rehearse private response under `.github/SECURITY.md` and trace recurrence prevention to regression evidence. |
| [OWASP SAMM v2](https://owaspsamm.org/model/) and [Threat Modeling Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Threat_Modeling_Cheat_Sheet.html), process guidance | Design records identify owners and scenarios. SI and A/B/C are local scales. STRIDE alone cannot answer whether a syntactically valid IOC should authorize blocking. | Compare independent design reviews, case executions and unresolved target decisions over successive releases. No organization-wide maturity level established. |
| [CISA Secure by Design, October 2023](https://www.cisa.gov/sites/default/files/2023-10/SecureByDesign_508c.pdf#page=3), customer outcomes | SEC-DATA-4 defaults to encrypted sessions. SD-OUT-04 distinguishes enrichment from automatic blocking. | Require receiver evidence before claiming rule correction or withdrawal. A delivery receipt stops at the delivery boundary. |
| [OWASP ASVS v5.0.0-1.2.5](https://owasp.org/www-project-application-security-verification-standard/) applied by analogy to OS calls, [Java SE 21 ProcessBuilder](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/ProcessBuilder.html) and [Apache Tika robustness guidance](https://cwiki.apache.org/confluence/spaces/TIKA/pages/148647830/The%2BRobustness%2Bof%2BApache%2BTika) | `ParserChild.start` constructs an argument list and clears the inherited environment. The paired JVM limits shared heap failures under ADR 0049. | Check executable and worker identity, effective privileges and cleanup under SD-DOC-01 and SD-OPS-06. Process separation alone gives no distinct OS principal. No web ASVS level claimed. |
| [Java SE 21 Files.move](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/nio/file/Files.html) and [SEI CERT Java validation guidance, 2011](https://www.sei.cmu.edu/library/the-cert-oracle-secure-coding-standard-for-java-input-validation-and-data-sanitization/) | `RemoteFetchService.fetchAdmitted` and `StrictAtomicFileOwnership.claim` move files atomically. Replacement of an existing target with ATOMIC_MOVE depends on the provider. | Prove exclusive ownership through publication under concurrent writers for SD-SMB-01.8. Assess the private claim directory separately under SD-CSV-01.1. Input checks cannot guarantee future name ownership. |
| [MITRE CWE-770, catalog 5.0](https://cwe.mitre.org/data/definitions/770.html) and [CAPEC-130, catalog 3.9](https://capec.mitre.org/data/definitions/130.html), classification prompts | SD-SMB-01.1–.3 distinguish per-transfer accounting from shared reservations. SD-DOC-01.2 addresses worker limits. | Check concurrent pressure, abandoned work and headroom before assigning a weakness to a specific allocation. No exploitability inference. |
| [Spring Boot 4.0 Actuator](https://docs.spring.io/spring-boot/4.0/reference/actuator/endpoints.html) and [Debian 12 systemd.exec](https://manpages.debian.org/bookworm/systemd/systemd.exec.5.en.html), platform behavior | `packaging/templates/application.yml` selects loopback, health and info with detailed health. `ioc-extractor.service` sets strict filesystem protection and service limits. The CLI runs a separate transient unit. | SD-OPS-04 and SD-OPS-06 need effective listener, audience, namespace support and resource checks for each profile. HTTP 200 can include DEGRADED. |
| [OWASP logging](https://cheatsheetseries.owasp.org/cheatsheets/Logging_Cheat_Sheet.html) and [CSV injection](https://owasp.org/www-community/attacks/CSV_Injection), sink-specific guidance | SEC-LOG-1 masks selected fields. SEC-OUT-1 limits its applicability claim to defaults. | Check control characters, causes and suppressed exceptions at each sink. If spreadsheet use enters scope, qualify locale and save/reopen behavior separately from machine value fidelity. |
| [GitHub secure use](https://docs.github.com/en/actions/reference/security/secure-use) and [required checks](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-protected-branches/about-protected-branches) | `.github/workflows/ci.yml` lines 20–35 pin actions but execute checkout scripts. The branch ruleset snapshot lines 15–34 selects contexts and provider with zero approvals required. GitHub can accept skipped and neutral results. | Verify actual execution under SD-BUILD-02.2 and independently authorize changes to the criteria themselves. Distinguish provider settings, intended policy and observed runs. |
| [OWASP Dependency-Check](https://owasp.org/www-project-dependency-check/) and [SLSA 1.2, approved verification guidance](https://slsa.dev/spec/v1.2/verifying-artifacts) | SEC-SCA-3 uses component matching. SEC-REL-1 binds release identity. SEC-REL-3 and SEC-REL-4 remain planned. | Reconcile matches to loaded code and vendor advice, inventory the installed runtime separately and check provenance against an independent trust reference. No SLSA level inferred. |

The NIST practice identifiers were cross-checked against the agency summary. CISA was available through indexed agency text. Living guides describe principles and platform behavior, without qualifying the exact installation or dependency patch.

## Verification results and limitations

Local Linux, Maven 3.9.9 on Temurin 21.0.11+10. The assessment used the
incoming tree for production, tests and build inputs. The later English
documentation edits change its fingerprint. The only changes since the isolated build are documentation edits.

- `make doctor-core` passed. The first `make verify` failed in platform-etl when the raw SpotBugs XML was missing. I ran SCA in the same workspace concurrently. The consumer scan invokes package and the POM clears report directories at initialize, making interference probable. This failed run earns no credit. A separate clone with the incoming diff ran `MAVEN_ARGS=-o JAVA_TOOL_OPTIONS=-XX:ActiveProcessorCount=4 make verify`. See the execution result below.
- Separate `make pmd-analysis` passed with PMD 7.26.0, zero blocking and 19/19 advisory findings. Equality is a count check. `make ci-packaging`, `make github-contract-test` (31) and `make library-publication-test` (247) passed. Local activation, test keys and simulated repositories cannot qualify real deployment or signing.
- `./mvnw -o -B -ntp dependency:tree -Dverbose` passed. One omitted conflict, test ASM 9.7.1 resolved to 9.10.1. `make dependency-analysis` passed with 29 used-undeclared, 30 unused-declared and eight test-only scope warning **headings**. Review bytecode use, dependency management, service loading, reflection and Boot starters before pruning. No comprehensive latest-version survey or clean-cache provenance verification.
- `make security-scan` used copied local data. The default cache was from July. A newer copy produced a reactor report in a source export, but standalone packaging required Git identity. A full rerun in a separate Git clone succeeded with Dependency-Check 12.2.2. Both JSON reports give NVD API last checked **2026-12-02 04:45:48 UTC**. The update key was unavailable. No refresh performed. CVSS 7 threshold passed for that snapshot only. The scan disabled Assembly and OSS Index. Maven used temporary repository artifacts with missing-checksum warnings. No origin assurance from resolution.
- The newer reactor report has 138 entries and seven Medium matches. The five Camel 4.22.1 matches, local ioc-processing match and jbig2-imageio 3.0.5 match agree with [prior triage](../../../.github/release-evidence/0.3.0.md#src-3-release-scan-triage). Inspection of the local pair including 120 Boot libraries found no matching Camel Keycloak, Docling, AWS2 S3 or CoAP packages, Processing Foundation core or PDFBox examples. Worker metadata identifies PDFBox 3.0.8 and 24 org.apache.tika entries. An embedded rome-utils 2.1.0 resource matched the cached JAR by SHA-256. These observations support the earlier component mismatch analysis. They do not settle new advisories or dynamic loading. Consumer report coverage was 27/27 distinct runtime hashes from 75 paths across ten resolutions, zero matches. Verify the [JVM separately](ops-06-review.md#advisories).
- Local comparison digests, independent of the published 0.3.0 release, are `aa75a3904df57c96590fddae40563bfab9b71ca27f9ef932acfac21913736755` for ioc-app-0.3.0.jar and `8b2943971e103061d500da39aa0a26580760fb1f942ab99dfbcbe089334b0d0f` for ioc-parser-worker.jar. Generated evidence is local and transient. Bind new results to the exact candidate before release.

### Execution evidence

The isolated `make verify` **passed** at 12:35:48 UTC. Its worktree fingerprint
was `9b787e874520a8ba8d420b1f4f1ef00dcdea4beae1ba3da9572f4bb19b1e5cd1`.
The original checkout retains the separate failed receipt. After documentation
edits `make context` reports both local verification and PMD as stale.
The aggregate reports show 92.27% lines and 86.71% branches. SpotBugs
4.10.3.0 matched 140 accepted identities with zero visible drift.
The raw report includes 57 nonconstant prepared-statement and eight other
nonconstant SQL warnings. Follow [P1](state-01-review.md#g07) for reviewed
binding limits. CPD counted 22/22 groups. PMD reported seven cognitive
complexity, seven parameter count, three NPath and two unused assignment
items. These counts cannot certify absence of other weaknesses.

In the isolated copy, 241 Surefire XML reports contained 1,933 executed
tests. The 90 Failsafe reports contained 1,005 cases including eight skips.
Total executed was 2,930 with zero test failures or errors. The skips cover
one JDBC load case and seven SMB cases across four suites, including the
[ACL fixture](smb-import-copy-review.md#fixture). No target ACL, load or third-party server qualification follows. These are counts of
repository tests, independent of the 176 security case rows.

## Consolidated findings and implementation deficiencies

The [register](baseline-findings.md) separates implementation, design, control,
testing, operational, documentation and process work. In addition to SMB fetch,
prior local evidence shows historical replay can renew or reactivate an IOC,
retention can remove its prerequisite, a dry run can affect existing rows,
a failed transaction can impair further writes and retries can use an old
publication directory. Configuration validation and startup can see different
profile inputs. Purge can remove backups without proving shutdown. These
are separate from the new observation that the installer can report component
success without checking aggregate health. None was repaired by changing the
documentation.

The release owner should separate immediate operational holds from the
[ordered implementation and verification work](baseline-findings.md#prioritized-remediation-roadmap).
Require a new review after remediation. Project owners decide draft clauses,
profile scope, trusted authorities, response and feed limits, residual risks
and exceptions. The security convention remains unchanged.

## Independent review results

G used a fresh context and compared the incoming Git clone, changed documents
and source on 2026-12-14. The reviewer independently confirmed the following.

- [SD-SMB-01](../requirements/SD-SMB-01.md) remained byte-identical.
  `RemoteObject.identity` uses source, path, size and modification time.
  [RemoteFetchService](../../../core/ioc-application/src/main/java/com/iocextractor/application/sync/RemoteFetchService.java#L109)
  skips settled keys before downloading. Its absence check at line 220
  precedes publication at line 159. Neither .8 nor .9 is established.
  No specific overwrite or .5 violation was inferred.
- Component-only startup checks differ from the aggregate CLI path. G
  challenged the initial omission of standalone installer recovery.
  [FIND-OPS-72](ops-07-review.md#installer-recovery) now records a possible
  restart after incomplete restoration even though the installer returns
  failure. G verified its matrix entry and priority separately from purge.
- An identically named column holds a code in masks and can hold a URL
  in the aggregate. [E4 B-03](../requirements/SD-OUT-04.md#acceptance)
  now distinguishes artifact, transformation, field and recipient.
- G rechecked the five added risk calculations, ID sets, severity totals
  and change register. No factual disagreement remained on sampled paths.
  G did not independently verify advisory applicability, actual hosts,
  concurrency, translation parity or the completed Java run. Identifier
  coverage does not establish a reverse mapping for every SEC control.

The independent recommendation was to use the baseline for planning and
retain FAIL for security acceptance. This review does not replace qualified
maintainer review or any target evidence.

## Final assessment

| Dimension | Judgment and basis |
|---|---|
| Architecture accuracy | Substantial for repository structure. The revised diagram separates worker, host, delivery and caller authority. Installed topology remains unverified. |
| Threat model coverage | Broad with limits. Five additional scenarios capture distinct harms. Actual receivers, concurrent failures and dependency internals remain partial. |
| Requirements quality | Mixed. Stable clauses and owners exist. Compound outcomes, undefined limits and draft decisions prevent uniform acceptance. |
| Control coverage | Partial. Default encryption, protocol checks and durable recovery coexist with confirmed gaps in handoff and recovery. |
| Verification coverage | Partial. Existing tests and local probes support selected outcomes. Target evidence and security-specific automation are incomplete. |
| Standards alignment | Selected practices supported. No compliance assessment, certification or maturity score. |
| Traceability | Structurally strong for registered IDs. Planned checks and conditional controls still need outcome-level evidence. |
| Documentation consistency | Improved English baseline. Translation parity and a tools inventory correction remain open. |
| Residual risk visibility | Actionable but conditional. Projected controls cannot justify downgrading current risk. No approved exceptions used. |
| Baseline readiness | Suitable for engineering and remediation planning. Full-scope security acceptance remains FAIL. Bilingual publication and individual target claims remain NOT VERIFIED. |

## Change register

The register covers 21 modified and three new files. Paths are relative to `docs/security/`. **Draft** means a proposed obligation
requiring project owner approval. **Cases** means an acceptance-plan change
requiring owner review. **Record** means factual or assessment changes only,
with no normative amendment or special approval beyond maintainer review.
All changes are English-only as requested. The usual paired translations
remain pending before bilingual publication. Existing local edits are excluded
from this register.

| File | Change and reason | Finding and evidence | Effect |
|---|---|---|---|
| SECURITY-OBJECTIVES.md | Add accountable objectives for five new scenarios | DOC-43, OUT-43, OPS-43/63, BUILD-23 in the matrix | Record |
| THREAT-MODEL.md | Correct privilege, queue, replay, health and recovery flows | BASE-01, component review and G01–G09 | Record |
| THREAT-REGISTER.md | Add five threats, correct classifications and overbroad guarantees | BASE-01/02, S2/S3, P5, O2 | Record |
| RISK-REGISTER.md | Rate five additions with conditional treatments | New rows and linked reviews, project matrix | Record |
| TRACEABILITY-MATRIX.md | Connect new findings, cases and issue authority | Seven new product IDs and BLD2 | Record |
| requirements/README.md | Align dates with revised drafts | BASE-02, Design fields | Record |
| requirements/SD-DOC-04.md | Qualify actionable match scope and B-03 | DOC-43, parser and mask policy | Draft |
| requirements/SD-OUT-04.md | Exercise field-level authorization under .1 | OUT-43, lower-host mapping | Cases |
| requirements/SD-OPS-04.md | Extend activation comparison and bound replies | OPS-42/43, HealthCommand and release-bundle.sh | Draft |
| requirements/SD-OPS-06.md | Separate patch eligibility from origin | OPS-63, installer and OpenJDK | Draft |
| requirements/SD-BUILD-02.md | Protect effective mandatory criteria | BUILD-23, ruleset and CI | Draft |
| verification/README.md | Index this evidence and limitations | BASE-02, verification inventory | Record |
| verification/doc-04-review.md | Compare lexical and complete-cell behavior | DOC-43, feature extractor and exact parser | Record |
| verification/ops-07-review.md | Distinguish incomplete installer recovery from deployment rollback | OPS-72, install.sh and deploy-local-root.sh | Record |
| verification/out-04-review.md | Document full-value preservation | OUT-43, LowerHostTransformTest | Record |
| verification/ops-04-review.md | Separate activation checks and revise recommendation | OPS-42/43, caller chain | Record |
| verification/ops-06-review.md | Identify the default JVM advisory gap | OPS-63, six publisher bulletins | Record |
| verification/build-02-review.md | Record independent approval gap | BUILD-23, main and ruleset read-back | Record |
| verification/smb-import-copy-review.md | Limit target evidence and identify cleanup risk | SMB-10, hardening fixture | Record |
| verification/github-issues-review.md | Correct inherent rating, retain assumptions | BASE-02, convention arithmetic | Record |
| verification/service-review.md | Connect earlier probe to later paired observation | BASE-01, C4 and O4 | Record |
| verification/baseline-coverage.md | New component, test, gate and card assessment | BASE-01/02, A–F evidence | Record |
| verification/baseline-findings.md | New consolidated inventory and roadmap | All rows, linked reviews | Record |
| verification/security-baseline-assessment-report.md | New scope, methods, results and decision | All rows and execution evidence | Record |
