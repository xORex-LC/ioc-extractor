# Contributing to IOC Extractor

Bug reports, documentation fixes and code changes are welcome. Read the
[Code of Conduct](CODE_OF_CONDUCT.md) before participating. Send suspected
vulnerabilities through the [private reporting process](.github/SECURITY.md).

See the [GitHub contribution workflow](docs/conventions/github-contribution-convention.md) for triage and review.

## Propose a change

Search [existing issues](https://github.com/xORex-LC/ioc-extractor/issues)
first. [Choose a form](https://github.com/xORex-LC/ioc-extractor/issues/new/choose)
for a bug, change proposal, documentation correction or usage question.
For a bug, include the version, environment and minimal steps to reproduce it.
Compare the expected and actual results. Keep examples synthetic and remove
credentials, personal information and production data from text and attachments.

Open an issue before changing a public API, configuration, storage format or
release behavior. Describe the outcome a user can verify and discuss the scope
with the maintainer. A small editorial fix can go straight to a pull request.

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
- For changes to GitHub templates, contribution workflows or issue tooling,
  run `make github-bootstrap` once and `make github-contract-test` separately
  from `make pre-push`. See the [tooling guide](tools/ci/github/README.md).
- To update the [registry](docs/KNOWN-ISSUES.md), edit the
  [English and Russian cards](docs/known-issues/README.md#updating-the-registry)
  and regenerate both catalogs. Filing an issue through a form requires no registry edit.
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

Target the relevant active branch and keep the PR focused on one outcome.
Use `Refs #123` for user reports, registry items, partial work and release
branches. The maintainer closes user reports after checking the outcome.
Use `Closes #123` only for independent tasks completed by merging into `main`.

Use the [PR template](.github/pull_request_template.md) for the change,
operator actions, security impact, checks and
[merge recommendation](docs/conventions/security-engineering-convention.md#gates).
Link the design decision where applicable. Map each affected requirement
revision and clause to its checks and gaps, or explain why guarantees are
unchanged. For an editorial fix a sentence per section is enough.
If a bot supplies the description, the maintainer can add the assessment
in a review comment. Update evidence when the revision changes.
Keep generated build outputs, local runtime state and secrets out of commits.
The maintainer reviews the diff and current CI results and records the merge decision.

Submit changes you have the right to contribute under the project's
[MIT license](LICENSE). Preserve attribution on any third-party material.
