# SD-BUILD-03 · Dependency assessment

[Русская версия](../ru/verification/build-03-review.md) · [SD-BUILD-03](../requirements/SD-BUILD-03.md) · [TRACEABILITY-MATRIX](../TRACEABILITY-MATRIX.md#build-03)

1 · Retrospective review of existing controls · SI-2 · 2026-12-14 · 398bdba1 · CI and security maintainers

2–3 · [THREAT-MODEL](../THREAT-MODEL.md#build-03) · [THREAT-REGISTER](../THREAT-REGISTER.md#build-03) · [RISK-REGISTER](../RISK-REGISTER.md#build-03)

4–6 · [Design options](../requirements/SD-BUILD-03.md#owners) · [Recovery](../requirements/SD-BUILD-03.md#failure)

<a id="evidence"></a>
## 7–8. Sources and verification

Workflow restricts manual candidates to main and release-* branches. Update uses SECURITY CHECKS. Offline scan disables autoUpdate, Assembly and OSS Index analyzers and requests HTML/JSON with CVSS threshold 7.0. O6 owns the JDK separately. Maven may still resolve build dependencies.

[dependabot.yml](../../../.github/dependabot.yml), [dependency-security.yml](../../../.github/workflows/dependency-security.yml), [dependency-security.sh](../../../tools/ci/dependency-security.sh), [consumer-security.py](../../../tools/ci/consumer-security.py), [pom.xml](../../../pom.xml)

Shell contracts check missing database and missing key handling. CI owner must attest feed currency, coverage and suppression decisions separately.

[tools-contract-test.sh](../../../tools/tests/tools-contract-test.sh)

**FIND-BUILD-31** · Medium · CI and security maintainers · Confirmed evidence gap. See the mapped case limits above. [Execution record](service-review.md#build-03) · [Return criteria](../requirements/SD-BUILD-03.md#acceptance)

<a id="g09"></a>
### G09 · What the two reports cover

2026-12-14 · `440b1d51` · SI-2 · A separate checkout ran `make security-scan` with a copied advisory database and no update key. Both reports record NVD API last checked on 2026-12-02 at 04:45:48 UTC. The CVSS 7.0 gate passed against those data.

- Reactor · 138 dependency entries. The seven Medium matches on three entries have the same identifiers as the [earlier triage](service-review.md#inventory). Reassess applicability on the candidate.
- Standalone consumers · Ten fixture/profile resolutions yielded 75 runtime JAR paths and 27 distinct hashes. All 27 were in the consumer report with zero matches. Maven warned about missing checksums in the temporary local repository. Coverage of the resolved files leaves their origin to [BLD5](build-05-review.md#g09).

The SECURITY CHECKS environment allowed main and release branches. Only the refresh step references the NVD key in the workflow. No credential or feed was refreshed. CI owners still need a protected run, an approved maximum age and rejection of expired or incomplete evidence. Assess system and builder JDKs, native code and plugins separately.

<a id="reports"></a>
### B-01 · Reconcile the run, target and reports

2026-12-14 · The [successful schedule](https://github.com/xORex-LC/ioc-extractor/actions/runs/49308504767) skipped scanning on the alternate-day calendar. In the [preceding run](https://github.com/xORex-LC/ioc-extractor/actions/runs/49116099408) on December 13 both scan jobs failed. Both downloaded archives matched GitHub SHA-256 digests. Source records identify workflow revision `3af92f84` for both targets. Times below record NVD API last checked in UTC.

| Target and revision | Checked | Reactor | Standalone consumers |
| --- | --- | --- | --- |
| main · `3af92f84` | Dec 13 13:35:07 | 138 entries, 9 Medium and 3 High | 27 hashes, zero matches |
| release-0.3.0 · `569b2b7b` | Dec 13 13:37:31 | 138 entries, 9 Medium and 3 High | Absent. The [target script](https://github.com/xORex-LC/ioc-extractor/blob/569b2b7b1c5d1f35c1f787f7209153ff8a66868a/tools/ci/dependency-security.sh) ends at aggregate |
| Local · `398bdba1` | Dec 2 04:45:48 | 138 entries, 7 Medium | 27 hashes, zero matches |

The local scan used copied data without refresh. For main and local, all 75 runtime paths across ten fixture/profile combinations yielded exactly the 27 hashes in each respective consumer report. Seven project JARs had different hashes across builds. The two reactor reports shared all 110 available hashes. Another 28 entries in each lacked a SHA-256. Counts alone cannot identify a candidate.

Both CI reports assigned the three threshold matches to `camel-core-engine-4.22.1.jar`. Apache names specific components in its advisories for [Undertow · CVE-2026-105966 · 8.2](https://camel.apache.org/security/CVE-2026-105966.html), [Saxon · CVE-2026-90885 · 7.5](https://camel.apache.org/security/CVE-2026-90885.html), [Netty HTTP · CVE-2026-105968 · 7.1](https://camel.apache.org/security/CVE-2026-105968.html). The engine hash matched the local packaged application. Neither the application with its 120 nested libraries nor the parser worker showed those component artifacts or corresponding classes in the inspected paths. This supports a candidate-specific applicability review. It grants no suppression or clearance for distributed binaries.

<a id="refresh"></a>
### B-02 · Refresh authority and C-01 limits

The SECURITY CHECKS environment allowed `main` and `release-*`. Only the update step supplies the key. Code from the selected branch runs during refresh. Review that revision and its build inputs before granting access. With stub executables, missing credentials stopped update. The synthetic key reached update via the environment. Only its variable name appeared in arguments. The marker was absent from captured output and both scan calls. This exercise cannot attest runner logs or third-party plugins.

An explicitly selected missing database stopped analysis. Either simulated scanner failure failed the script while both calls ran. Two zero exits passed with stub reports absent. The real consumer script also checks inventory and digest coverage. Artifact upload warns on missing files. Require separate review of both reports before clearance.

FIND-BUILD-31 remains open. Withhold clearance pending a protected candidate run, an agreed age limit, negative checks for missing or expired evidence and recorded dispositions at or above [CVSS 7.0](https://dependency-check.github.io/DependencyCheck/dependency-check-maven/configuration.html). The failed scans demonstrate threshold enforcement. No release decision or exception was observed.

With simulated Maven output, `consumer-security.py` rejected missing JSON and one omitted digest out of ten. It accepted full coverage. The [reactor suppression](../../../dependency-check-suppressions.xml) at `398bdba1` covers only CVE-2018-1000840 on the internal Camel adapter 0.3.0 until 2027-01-31. The match on `ioc-processing` remained visible. Review each coordinate separately. Weekly Dependabot updates for Maven and Actions and enabled alerts complement candidate checks.

<a id="decision"></a>
## 6 and 9. Decision pending

Design Gate · **NOT VERIFIED**. Resolve the open finding and residual estimates before approval.

Project owner retains risk decisions. No merge or release decision.
