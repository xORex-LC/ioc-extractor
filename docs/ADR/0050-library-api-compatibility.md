# ADR 0050: Compare published Java APIs with Roseau

Status: Accepted, 2026-12-02.

[Русская версия](ru/0050-library-api-compatibility.md)

## Context

Consumers exercise examples and selected behavior. A change to an unused
public method can pass those tests and still break another project. TOOL-6
requires source and binary comparison against published library artifacts.
The application and library builds use Java 21.

## Decision

Run the standalone Roseau CLI on the six admitted library JARs. Its bundled
runtime allows Java 21 to compile and test the candidates. Compare the prepared
publication bundle with a named release whose JAR and POM digests are recorded.
Resolve the dependency classpath of each side from its own consumer POM.

```mermaid
flowchart LR
    Old["Published JAR and POM"] --> Compare["Roseau"]
    New["Prepared publication bundle"] --> Compare
    Compare --> Reports["API inventories and breaking changes"]
    Reports --> Gate["Library CI and release build"]
```

The check reports and blocks findings on either compatibility axis. A missing
or invalid input and an incomplete analysis also fail. The release build
checks the bundle before signing. Historical recovery continues from the
original signed bundle. Base the first comparison on the published 0.3.0-rc.1
of each component. Changing the baseline or admitting an intentional break
requires a reviewed decision under the existing release policy.

## Alternatives and consequences

japicmp and Revapi also compare published artifacts. Roseau provides individual
source and binary classifications, API model exports and structured reports
from one CLI invocation sequence. Running the Maven plug-in would require Maven
to run on Roseau's newer Java runtime. The separate CLI permits the reactor to
retain its existing toolchain and gives the check the exact prepared files.

The library jobs need the pinned distribution and Maven Central. The offline
reactor gate has no API download step. Contract tests and repository consumers
continue to cover behavior, dependency mediation and publication. Release
versioning follows the project policy and the family decision in
[ADR 0048](0048-independent-library-versions-and-reuse.md).

See the [tool reference](../../tools/ci/README.md#library-api-compatibility)
and [Roseau CLI documentation](https://alien-tools.github.io/roseau/stable/reference/cli/).
