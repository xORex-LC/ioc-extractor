# CI tools

## Purpose and entry points

These noninteractive leaves are shared by the [Makefile](../../Makefile) and
[workflows](../../.github/workflows). Workflows invoke leaves directly; local Make
is the developer facade. Each script locates the checkout from its own file.
Environment setup is explicit and separate from gate execution.

| Source | Contract |
|---|---|
| [github/](github/README.md) | GitHub contribution checks, local metadata intake and protected issue publication |
| [build.sh](build.sh) | Full Maven `verify` and atomic local verification receipt |
| [pmd.sh](pmd.sh) `policy\|watchlist` | Adopted PMD policy or separate deferred-rule review |
| [packaging.sh](packaging.sh) | ShellCheck across packaging/tools, then packaging and tools shell contracts |
| [docs.sh](docs.sh) | Offline lychee links for published docs, tools, release records and listed root/module READMEs |
| [third-party-notices.sh](third-party-notices.sh) `check\|update` | Generate the Maven dependency license inventory and check it against the committed file or replace that file |
| [release-licenses.py](release-licenses.py) | Verify and assemble licensing materials for the packaged application and parser |
| [codecov.sh](codecov.sh) `verify-input\|require-report` | Project-owned coverage revalidation or presence check of downloaded aggregate XML |
| [test-pilots.sh](test-pilots.sh) `mutation\|stability` | Opt-in PIT domain pilot or seeded cohort repetitions |
| [dependency-security.sh](dependency-security.sh) `update\|scan\|report` | Explicit NVD refresh, scan without data updates, or retained report paths |
| [library-publication.py](library-publication.py) | Component admission, bundle validation, signing, distribution and consumer execution |
| [library-api.py](library-api.py) | Compare a prepared library bundle with a pinned published API baseline |
| [library-publication-groups.txt](library-publication-groups.txt) | Reviewed public group allowlist for standalone consumer repository routes |

Requirements follow the leaf: Java 21+/Maven wrapper for builds; ShellCheck and
shell-contract prerequisites for packaging; lychee for links; Python 3.11+/GnuPG for
publication contracts. The [root reference](../README.md) explains bootstrap and
platform support. Analyzer internals and registries belong to
[build-support](../../build-support/README.md).

## Local parity and receipt semantics

`make ci-build`, `make ci-pmd`, `make ci-packaging` and `make ci-docs` select the
matching leaf. `make ci`/`make pre-push` run PMD → verify → notices → packaging → docs
sequentially. Separate CI library-consumer jobs, reporting jobs, security refresh
and pilots are not part of that chain.

The notice check uses the License Maven Plugin version and scope configured in
the [root POM](../../pom.xml). It resolves external project dependencies across
the default reactor, including transitive and test dependencies.
`make third-party-notices` refreshes the [committed inventory](../../THIRD-PARTY-NOTICES.txt).
CI regenerates it in a temporary directory and fails on a diff. The generator
also fails when a license is missing. For missing or incorrect upstream metadata,
add a version-specific correction with upstream evidence in
[third-party-licenses.properties](third-party-licenses.properties).
The [release license check](../../packaging/licenses/README.md) runs after the
Maven build and separately checks the actual pair produced by the reactor.

`build.sh` executes `./mvnw -B -ntp -T 1C verify`. `pmd.sh policy` selects
`build-support/pmd-report` with upstreams and skipped tests/JaCoCo/SpotBugs;
this avoids competing aggregate mojos. Policy and watchlist output live under
that report module's `target/`; watchlist does not update the policy receipt.

Build and PMD policy atomically replace `.dev/state/last-verify.env` and
`last-pmd.env` (or a validated `DEV_STATE_ROOT`). Records contain result, commit,
worktree fingerprint and UTC completion time. If the tree changes during the run,
the result becomes `invalidated`; these two leaves still return Maven's exit
status, so exit zero alone is insufficient. Check result, commit and freshness
with `make context` before claiming current evidence. Failed or invalidated runs
replace the previous receipt. Ignored files are outside the fingerprint; a local
receipt does not replace the release's exact-source/binary/CI evidence.

## Coverage reporting and diagnostic pilots

`codecov.sh verify-input` requires the verifier compiled by the build and reruns
the same fail-closed `CoverageVerifier verify-reports` against scope, ratchets,
floors and aggregate/local reports. `require-report` only checks that the
artifact-downloaded aggregate XML exists and is nonempty. Neither uploads data.
The separate best-effort reporting job grants OIDC permissions only to the
uploader, which does not execute the reactor. Codecov status cannot replace
project-owned [coverage integrity and floors](../../docs/TESTING.md).

`test-pilots.sh mutation` runs only `core/ioc-domain`, retaining stable HTML/XML
under its `target/pit-reports/` and a summary under `target/test-pilots/`.
Zero mutation thresholds keep survivors diagnostic; tool/test failures still fail.
Broader adoption remains [TOOL-5](../../docs/KNOWN-ISSUES.md#tool-5).

`test-pilots.sh stability --seed 42 --repeat 3` runs functional modules sequentially
with Surefire/Failsafe and JUnit random ordering, incrementing the seed per run.
Each successful cohort passes the exact source/report-union verifier; XML and seed
are archived before the next lifecycle cleanup. The first failure stops execution
without retry and retains partial evidence under `target/test-pilots/stability/`.
A new invocation replaces that diagnostic output directory; preserve needed evidence.

## Security data boundary

Only `dependency-security.sh update` requires `NVD_API_KEY`; Maven receives its
environment-variable name. `scan` uses `autoUpdate=false`, HTML/JSON output and
a CVSS 7 failure threshold, with Assembly and OSS Index analyzers disabled.
`DEPENDENCY_CHECK_DATA` selects an isolated cache; a missing explicit cache fails
with an update instruction. Without an override, Maven's default data directory
applies. The reactor report covers application modules. The same command builds
the current library bundles and resolves each standalone consumer in a separate
Maven cache, with the publication harness's repository rules. Dependency-Check
scans the resolved runtime JARs for the default configuration and the
`application-bom` profile where present. It writes the input inventory and
HTML/JSON reports to `target/consumer-security/`. Both scans enforce CVSS 7.
The advisory database is read without updates. Maven can download the artifacts
it needs to build and resolve the consumers.

The workflow checks its cadence daily at 08:17 Asia/Irkutsk and scans on
even-numbered UTC days since the Unix epoch, preserving the two-day interval
across month/year boundaries. Explicit candidate runs always scan. GitHub's
scheduler can delay or drop a run; this is not a guaranteed 48-hour execution SLA.
Schedule changes take effect after the workflow reaches the default branch.

The scheduled target list in [dependency-security.yml](../../.github/workflows/dependency-security.yml)
selects `main` and the active release branch. Update that explicit list when the
active release changes; historical release branches are not selected automatically.
Manual dispatch scans only its selected `main`/`release-*` branch. Target jobs run
sequentially, continue after another target fails, and use separate cache keys
and report artifact names. Each report includes `security-scan-source.json` with
the checked-out commit, target ref, workflow commit and run ID. Reports retain
their existing 30-day lifetime; they are not permanent release evidence.

The `SECURITY CHECKS` environment permits `main` and branches matching `release-*`
without reviewer approval, independently of their branch-protection status. It
retains the step-local NVD key. The workflow caches
`.dependency-check-data/` and runs update and scan as separate steps. `report`
only prints existing reactor and consumer report paths. It does not establish their
freshness.

## Library publication tooling

The descriptor table `COMPONENTS` in [library-publication.py](library-publication.py)
is the executable authority for module, package markers, exact published POM
closure, fixtures and admission. `module`/`artifact` print selectors; `prepare`
copies already built main/POM/sources/Javadoc files into a new bundle and records
hashes/source identity. `check` validates the retained bundle; `--signed` additionally
requires signed metadata and a clean recorded source. The Make `library-bundle`
target builds before `prepare`; it refuses to overwrite an existing bundle.

Version admission uses ASCII `X.Y.Z` with no leading zeros, optional `-rc.N`
starting at `N=1`, or development-only `-SNAPSHOT`. Other SemVer prerelease/build
suffixes are outside the admitted publication format. Component tags and
`release-X.Y.Z` branches use the same numeric rules as application releases.

`consume` uses the [standalone fixtures](../fixtures/README.md) with temporary
settings/projects/caches, actual guide examples and per-file hash/origin checks.
All own artifacts stay on the selected local/Central/GitHub route; public groups
and plugins use separate reviewed Central routes. Resolver rules cover original
and mirrored repository IDs, including the same-URL Central case. Own groups must
never enter the public allowlist. Revisit filters, graph expectations and origin
checks together when updating Maven/Resolver or dependencies.

The admitted selectors are `concurrency`, `diagnostics`, `logging`, `configuration`,
`events` and `events-spring`. Logging runs two consumers; Spring events requires
`--dependency-bundle` for the exact same-version events core. Local assembly uses
one temporary repository containing both bundles, not the developer Maven cache.
JDK-only components remain dependency-free; required framework APIs, scopes and
versions are checked exactly. The harness writes a temporary POM when testing
incompatible or unavailable dependency versions. The BOM profile qualifies
resolution under the application dependency management.

`sign`, `central` and `github` are effectful release operations. `check-core-release`
checks core tag/run provenance and repository bytes before adapter admission;
`record-qualification` binds successful two-repository consumer logs to the
original bundle. Adapter release/recovery retains the qualified signed core and
its receipt. Recovery preserves signed bytes and deployment identity, skipping
rebuild/re-signing. `central` may create/upload a deployment even without
`--publish`; that flag controls automatic publication, not a dry run.

Signing and disposable-key tests share `gpg_command`/`gpg_home`. GPG operations
run once (900-second signing or 30-second fixture timeout); failures retain a
bounded stderr report, operation/outcome, elapsed time and allowlisted context.
Version probes run only on failure, with a separate two-second bound for each of
GPG, agent and gpgconf. Captured stdout is never reported; complete stdin and
known credential values are masked in stderr, not arbitrary sensitive text.
Agent-stop has a ten-second timeout. Cleanup failure alone fails before signed
metadata is committed; with a primary failure it becomes a visible exception
note, including in the CLI, while preserving the original exception identity.
Temporary homes are removed on exit; partial unsigned outputs after failure
are not qualified recovery bundles. No automatic retry is performed.

Use the [publication procedure](../../docs/guides/library-publication.md) for
credentials, protected workflow admission, network actions and recovery. Accepted
independent version ownership is distinct from the still-shared Maven revision
([TOOL-9](../../docs/KNOWN-ISSUES.md#tool-9)). Historical component evidence belongs
to release records; a local test does not renew remote qualification or close
[configuration CI recovery](../../docs/KNOWN-ISSUES.md#tool-8).

## Library API compatibility

[ADR 0050](../../docs/ADR/0050-library-api-compatibility.md) records the choice
of standalone Roseau. Install it explicitly with `tools/dev/bootstrap.sh roseau`.
The bootstrap checks the release archive's SHA-256 from
[`tool-versions.env`](../tool-versions.env). The comparator checks the installed
version and the JAR/POM hashes in [the baseline registry](library-api-baselines.json).
Each POM resolves its compile classpath through Maven in an isolated cache.
The events adapter uses its baseline core on the old side and the supplied
matching core bundle on the new side.

The output directory must be new. It holds JSON, CSV and HTML reports, two
API models, stdout/stderr and a JSON receipt with the input and dependency
digests. An unresolved input, Roseau diagnostic on stderr, invalid or missing
report, or empty public API fails the check. Exit 0 indicates no reported
breaking changes, exit 1 indicates an incompatibility and exit 2 indicates a
failed check. Review the report and compatibility policy before changing an
API baseline. The current gate rejects all reported breaks.

CI checks the six bundles in the consumer jobs and the selected bundle in a
fresh publication build. Compatibility diagnostics are retained on failure.
The check resolves published input over the network and runs outside Maven's
regular offline verification lifecycle.
