# Contributing to IOC Extractor

Bug reports, documentation fixes and code changes are welcome. Read the
[Code of Conduct](CODE_OF_CONDUCT.md) before participating. Send suspected
vulnerabilities through the [private reporting process](.github/SECURITY.md).

## Propose a change

Open an issue for a change that affects a public API, configuration, storage
format or release behavior so the maintainer can discuss the scope with you.
For a bug, include the application version, environment, expected behavior and
a minimal sanitized example. Use synthetic indicators and remove credentials
and private source data from fixtures and logs.

Before implementation, record the [security impact](docs/conventions/security-engineering-convention.md#impact)
and check the [requirements register](docs/security/requirements/README.md).
For SI-2 and SI-3 use the [review template](docs/security/verification/review-template.md)
and obtain the maintainer’s design decision first. For SI-0 and SI-1 a
short assessment in the change description usually suffices.

## Build and check

Use JDK 21, the committed Maven wrapper and a supported Linux environment.
Start with `make doctor-core`. [Developer tools](tools/README.md) lists the
commands and prerequisites for the individual checks.

- Run `make test-module MODULE=path/to/module` for focused Java changes.
- Run `make pre-push` for the reactor, PMD, shell contracts and documentation.
- For dependency changes, run `make third-party-notices`. Check new or changed
  license entries against the upstream license and notice files for that
  version. Include the updated [Third-party notices](THIRD-PARTY-NOTICES.txt)
  with the dependency change.
- For a published Java API change, document the consumer impact and follow the
  [library development guide](docs/guides/libraries/development.md).

Follow the project's [architecture](docs/ARCHITECTURE.md),
[conventions](docs/CONVENTIONS.md) and [testing policy](docs/TESTING.md).
Update the affected documentation and cover bug fixes with regression tests.

## Submit a pull request

Target the relevant active branch and describe the problem, your change and
what you verified. For compatibility changes, include any required operator
actions. Keep generated build outputs, local runtime state and secrets out of
commits. The maintainer reviews the PR and CI results before merge.
Identify affected design cards, revisions and clauses with their checks
and any missing evidence, or explain why security guarantees are unaffected.
Include the [acceptance recommendation](docs/conventions/security-engineering-convention.md#gates) and
link the design decision where applicable.

Submit changes you have the right to contribute under the project's
[MIT license](LICENSE). Preserve attribution on any third-party material.
