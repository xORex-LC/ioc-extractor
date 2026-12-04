# ioc-platform-trusted-time 0.3.0

[Русская версия](ru/ioc-platform-trusted-time-0.3.0.md) ·
[Consumer guide](../../docs/guides/libraries/trusted-time.md)

First published and qualified from both repositories on 2026-12-04. The
component shares the application version. Its Maven coordinate is `io.github.xorex-lc:ioc-platform-trusted-time:0.3.0`,
with tag `ioc-platform-trusted-time-v0.3.0` on `release-0.3.0`.

## Contract

Java 21 callers supply externally validated UTC observations and consume
confirmed or bounded holdover estimates. The library owns observation age,
uncertainty, correction limits and checkpoint recovery. The Linux adapter uses
JNA 5.19.1. Application-specific evidence admission and transaction policies
stay with the consumer. This release establishes the initial published API baseline.

## Qualification

| Release identity | Value |
|---|---|
| Source commit | `b97284778ba86f9100f70d4b5997431c192ca8fa` |
| Protected branch | `release-0.3.0` |
| Validation | [47313323801](https://github.com/xORex-LC/ioc-extractor/actions/runs/47313323801) |
| Publication and both consumers | [47316130515](https://github.com/xORex-LC/ioc-extractor/actions/runs/47316130515) |
| Central deployment | `8a0b223b-b0e9-43d0-bd9d-9b534b775127` |
| Signing fingerprint | `F69BA7E0F7494982E6E1B483DF54073D8BBFA9F9` |
| Signed manifest SHA-256 | `84300640353a612d2c3cef3a540266eecaece4b3efa81f74ad1676000667b5ea` |
| Bundle retained from validation | `15831322876` |
| Candidate API inventory | `15830882425` |
| Repository consumer evidence | `15831971964` |

| File | SHA-256 |
|---|---|
| POM | `50ad9132e711ebf89e7b686d94dee0b9ac2d8714232c040665cd89200ba33d96` |
| JAR | `bb042436a9b69f9d0595c13ec6d4622b17736af63ef769e49df137aef6e50a54` |
| Sources JAR | `2074e5f77be7fa7a1cca4771ee5190643b5d232c0a83ed2e55c253018a2af9ab` |
| Javadoc JAR | `37d2f7fd4f6c115c29bcdacf8493076b7d427a79fe14be17e0abef43d605b0c0` |

The validation run signed a single bundle. The publication run reused it and
the existing Central deployment. The repositories matched the 20 files in
the signed manifest, and their separate Maven consumers resolved the four
primary files from the selected repository. Both ran the guide example on
Java 21 and checked restart behavior in separate JVMs. The JAR and POM serve
as the first pinned Roseau baseline. Download from [Maven Central](https://repo.maven.apache.org/maven2/io/github/xorex-lc/ioc-platform-trusted-time/0.3.0/)
or use the authenticated [GitHub Packages Maven repository](https://maven.pkg.github.com/xorex-lc/ioc-extractor).

An isolated IOC build at the tagged source excluded the Trusted Time reactor
module and resolved this version from Central. The nested library JAR matched
the signed digest. Six document promotion and recovery integration tests and
the packaged parser probe passed with that dependency.
