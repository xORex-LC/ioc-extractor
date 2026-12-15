# ioc-extractor

*Extract Indicators of Compromise from documents and deliver canonical CSV reputation lists.*

[![CI](https://github.com/xORex-LC/ioc-extractor/actions/workflows/ci.yml/badge.svg)](https://github.com/xORex-LC/ioc-extractor/actions/workflows/ci.yml)
[![Codecov](https://codecov.io/gh/xORex-LC/ioc-extractor/branch/release-0.3.0/graph/badge.svg?precision=2)](https://app.codecov.io/gh/xORex-LC/ioc-extractor/tree/release-0.3.0)
![Java](https://img.shields.io/badge/Java-21-orange)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue)](LICENSE)

**ioc-extractor** is an ETL service for turning document-based threat intelligence
into reputation lists. It restores defanged values such as `hxxp[:]//` and `[.]`,
extracts indicators, attributes them to document section headers and prepares
configured output artifacts. Mapping and identity policies control normalization
and deduplication for each artifact. SQLite stores the canonical records and
their provenance. CSV files provide the output for downstream systems.

Run it as a CLI for individual jobs or as a daemon that watches an inbox and
fetches or publishes files over SMB. The repository also contains reusable Java
libraries for diagnostics, logging, configuration inspection, concurrency,
control events and trusted time.

This README describes the active `0.3.0` development line. For a released
installation, use the documentation and packaging files from its matching tag.
[Releases](https://github.com/xORex-LC/ioc-extractor/releases) ·
[Documentation](docs/README.md) · [Operator guides in Russian](docs/guides/ru/README.md) ·
[Library catalog](docs/guides/libraries/README.md) · [Security](#security)

```text
local document or SMB source
          │
          ▼
text extraction → refang → detect → attribute → classify and map
          │
          ▼
canonical SQLite records → generated CSV projections
                         └→ immutable export slices → optional SMB delivery
```

## What it does

- **Extracts IPv4 addresses, domains, URLs, MD5, SHA-1 and SHA-256 hashes.**
  Ordered refang rules, RE2/J patterns and source section markers are configurable.
- **Reads document text.** The parser admits HTML/HTM, TXT, CSV, DOC, DOCX, XLS,
  XLSX and text-bearing PDF. Automated parser tests cover these formats.
  Image-only PDFs, encrypted documents and unsupported media types are rejected.
  Embedded documents are skipped and OCR is disabled.
- **Prepares independent CSV artifacts.** Configure schemas, filters, field
  transforms and processing routes for network masks, IP lists, address
  blacklists, hashes and an aggregate IOC feed. Network classification uses
  the Public Suffix List to distinguish domains and subdomains.
- **Accumulates durable data.** Canonical identity, per-field update policies,
  source provenance and recovery ledgers govern repeated and interrupted work.
- **Runs unattended.** File stability checks, retry/backoff, recovery and
  retention support daemon ingestion. A supervised parser JVM and configurable
  source, execution and workspace budgets bound document processing.
- **Supports fixed record validity.** Optional TTL, renewal, expiry and retained
  history control active records. Immutable exports use reusable delivery IDs
  scoped to a profile and artifact.
- **Imports structured CSV deliveries.** Opt-in managed import validates declared
  contracts from local or SMB inboxes and recovers interrupted deliveries.
- **Exports and synchronizes files.** Create complete immutable profile snapshots,
  fetch documents over SMB and publish completed slices with durable ledgers and
  periodic reconciliation. Remote sync is disabled by default.
- **Exposes operational status.** Typed diagnostics, ECS JSON logs, CLI health and
  loopback HTTP health/info endpoints support troubleshooting.

The default inbox filename filter includes the formats listed above. Configure
the filter for the documents you intend to ingest. Document limits and measured
bulk profiles are described in
[resource sizing](docs/guides/bulk-resource-sizing.md).

## Quick start from source

Use GNU/Linux or WSL with Git, Bash, GNU Make and a full JDK 21. The committed
Maven Wrapper downloads Maven and dependencies on the first build. See
[developer prerequisites](tools/README.md#environment-and-first-checks).

```bash
git clone --branch release-0.3.0 https://github.com/xORex-LC/ioc-extractor.git
cd ioc-extractor
make doctor-core
make package

# Generate a small synthetic document, extract its IOCs and export a profile.
make fixture SIZE=1000 SEED=42
make extract SOURCE=.dev/fixtures/ioc-1000-seed-42.html
make export PROFILE=reputation-lists
```

`make package` builds the application and its parser without running tests.
`make verify` runs the full deterministic Maven quality gate.

The extraction and export examples share an isolated workspace under
`.dev/oneshot`. Inspect its `dataframe/` directory for generated CSV projections,
`var/db/` for the databases and `var/export/` for immutable profile slices.
The default `reputation-lists` profile exports masks, IPv4 addresses and hashes.
Separate `address-blacklist` and `ioc-aggregate` profiles export the other artifacts.

Repeated extraction accumulates data in the workspace. To use another document
or a separate dataset, pass `SOURCE=/absolute/path/to/document.docx` and
`ONESHOT_WORKSPACE=.dev/my-dataset` to the relevant Make commands. Use another
fixture output path or `FORCE=1` to regenerate an existing synthetic fixture.

For direct CLI use after building:

```bash
APP_VERSION="$(./mvnw -q help:evaluate -Dexpression=project.version -DforceStdout)"
APP_JAR="bootstrap/ioc-app/target/ioc-app-${APP_VERSION}.jar"
java -jar "${APP_JAR}" --version
java -jar "${APP_JAR}" --help
java -jar "${APP_JAR}" extract --help
```

Keep `ioc-parser-worker.jar` beside the application JAR. Direct CLI commands use
the current directory for runtime files. `extract --dry-run` prepares results
without committing canonical rows. Exit code `3` means completion with error
diagnostics; the configured failure policy determines which valid rows can commit.

## Continuous ingestion

For an isolated development daemon, use the same synthetic document:

```bash
make runtime-up
make submit SOURCE=.dev/fixtures/ioc-1000-seed-42.html
make runtime-status
make runtime-down
```

The helper uses `.dev/runtime` and loopback port `18081` by default. The daemon
claims stable files from its inbox, processes them and archives them under
`var/done` or `var/failed`. Full polling is the default detection mechanism.
Export scheduling and configured remote sync run in the same service.
See [daemon operations](docs/guides/daemon-operations.md) for health, failed work,
retention and recovery.

## Data, configuration and integration

SQLite holds the canonical records. Generated files under `dataframe/` are
projections of those records. Each artifact has its own schema, identity and
mapping. Immutable export slices contain a consistent profile snapshot with a
manifest and completion marker for delivery consumers.

| Task | Guide |
|---|---|
| Configure output schemas, processing routes and field policies | [IOC processing routes](docs/guides/ioc-processing-routes.md) |
| Consume the aggregate feed | [IOC aggregate](docs/guides/ioc-aggregate.md) |
| Import recognized CSV deliveries | [Managed dataframe import](docs/guides/dataframe-import.md) |
| Set up SMB document intake and export delivery | [Remote storage synchronization](docs/guides/remote-storage-sync.md) |
| Activate record validity on an existing database | [Canonical record lifecycle](docs/guides/canonical-record-lifecycle.md) |
| Choose resource limits for bulk input | [Resource sizing](docs/guides/bulk-resource-sizing.md) |

Embedded defaults can be overridden with `./configs/application.yml`, environment
variables, JVM properties and CLI properties. Installed deployments use
`<prefix>/etc/application.yml`. Unknown `ioc.*` keys fail validation. List
overrides replace the whole list, so supply every required element and field.
The [configuration guide](docs/guides/configuration.md) owns the complete reference;
[application.yml](packaging/templates/application.yml) is the production template.

Classpath defaults disable record validity. Fresh production templates select
fixed 12-hour validity. Enabling it on an existing database requires an explicit
cutover. Managed import and SMB sync each require their own configuration.

## Installation and upgrades

The production scripts target GNU/Linux hosts with systemd. Debian 11 and 12 are
the documented installer baselines; additional hosts need target qualification.
The installation uses a dedicated account, Java 21, immutable release directories
and operator-owned configuration.

Obtain the application archive, its trusted checksum and the matching packaging
files from the selected [release](https://github.com/xORex-LC/ioc-extractor/releases).
The archive contains both executables and the release license materials.
Follow [deployment](docs/guides/deployment.md) for checksum verification,
installation, configuration review, startup and coordinated backup/rollback.

For deployment from a local checkout to a Debian/WSL test host, run as an
ordinary user:

```bash
./packaging/deploy-local.sh --prefix /srv/ioc-extractor
```

This runs a full Maven verification on a private source copy, then requests
`sudo` for installation or upgrade with a health gate and rollback.
[Packaging reference](packaging/README.md)

## Reusable Java libraries

Libraries are published under the Maven group `io.github.xorex-lc` and require
Java 21. The [catalog](docs/guides/libraries/README.md) links to the dependency
coordinates, published versions, examples and qualification limits for each
library. They cover keyed concurrency, structured diagnostics, typed SLF4J logging,
Spring Boot property inspection, local control events and recoverable UTC estimates.

## Security

**[Report a suspected vulnerability privately](https://github.com/xORex-LC/ioc-extractor/security/advisories/new).**
Keep details out of public issues and pull requests. The [security policy](.github/SECURITY.md)
explains which versions are in scope and what to include in a report.

IOC Extractor parses untrusted documents in a separate JVM with resource limits.
The host controls which files and network services the parser can access.
See the [threat model](docs/security/THREAT-MODEL.md) for trust boundaries and
the [security controls](docs/SECURITY-ENGINEERING.md) for deployment assumptions.
The [security records](docs/security/README.md) link requirements to checks and known gaps.

## Development and contribution

Start with [Contributing](CONTRIBUTING.md) and the [Code of Conduct](CODE_OF_CONDUCT.md).
Use issues for ordinary bugs and feature proposals.

```bash
make test
make test-integration
make test-module MODULE=core/ioc-domain
make test-one MODULE=core/ioc-domain TEST=DefaultIndicatorNormalizerTest#strips_trailing_semicolon
make bootstrap  # install the pinned local link checker
make pre-push
```

`make pre-push` runs PMD, reactor verification, license inventories, shell contracts
and local documentation links. GitHub CI also qualifies independent library
consumers; security scans have a separate workflow. See [Testing](docs/TESTING.md),
[build quality](docs/dev/build-quality.md) and [developer commands](tools/README.md).

## Project and documentation map

The Maven reactor follows Clean Hexagonal architecture with dependencies pointing
inward. Framework integrations live in adapters and bootstrap.

| Directory | Responsibility |
|---|---|
| [core/](core/README.md) | IOC domain, processing, use cases, ports and contract tests |
| [platform/](platform/README.md) | Reusable libraries and IOC support components |
| [adapters/](adapters/README.md) | Parsing, routing, CSV, SQLite, SMB, ingestion and CLI integrations |
| [bootstrap/](bootstrap/README.md) | Spring Boot application and private parser executable |
| [packaging/](packaging/README.md) | Installation, deployment and systemd templates |
| [tools/](tools/README.md) | Development, smoke, security and CI commands |
| [build-support/](build-support/README.md) | Build verification and aggregate quality reports |
| [docs/](docs/README.md) | Architecture, capability docs, decisions and operator guides |

Read the [architecture](docs/ARCHITECTURE.md) and [module map](docs/MODULARIZATION.md)
for system boundaries, [ADRs](docs/ADR/README.md) for decisions and
[release process](docs/RELEASE-PROCESS.md) for release rules. Open defects and
qualification limits are tracked in [Known issues](docs/KNOWN-ISSUES.md).
English guides link to their Russian counterparts.

## License

[MIT](LICENSE) © 2026 Misyurkeev Denis.

[Third-party notices](THIRD-PARTY-NOTICES.txt) records Maven dependencies and their
declared licenses, including test dependencies. Application releases include a
separate inventory of packaged components, license texts and upstream notices.
[Release license materials](packaging/licenses/README.md)
