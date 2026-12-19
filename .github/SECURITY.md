# Security policy

## Reporting a vulnerability

Use [Report a vulnerability](https://github.com/xORex-LC/ioc-extractor/security/advisories/new)
to submit a private report to the maintainers. Keep vulnerability details in the
private report while the maintainers investigate. Use public issues for ordinary
bugs and support questions.

Please include:

- The affected application release or Maven library coordinate and version.
- The affected component, environment and configuration relevant to the issue.
- A minimal description of how to observe the issue using synthetic data, its
  expected impact and any mitigation you know of.
- Sanitized logs or diagnostics when they help explain the impact.

Remove credentials, personal information and production data from attachments.

## Scope and response

Reports are welcome for the latest stable application release, current
development and published libraries, including release candidates. For older
deliveries, include the exact version so maintainers can assess the impact,
check whether the issue persists and identify a fixed version and upgrade path.

Fixes, including emergency fixes, ship only in new versions of the
[current line](../docs/RELEASE-PROCESS.md#support-line). The project does
not backport fixes to earlier branches or versions.

Maintainers use the private report to confirm affected versions, discuss fixes
or workarounds and coordinate disclosure with the reporter. Published findings
and remediation details appear in
[GitHub Security Advisories](https://github.com/xORex-LC/ioc-extractor/security/advisories).
See the [engineering security policy](../docs/SECURITY-ENGINEERING.md) for
development and release controls.
