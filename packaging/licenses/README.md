# Release licenses

The repository's [Maven notice inventory](../../THIRD-PARTY-NOTICES.txt) covers
external dependencies throughout the default reactor. It includes test
dependencies and retains the license names reported by Maven.

The application release uses a separate inventory. After `make verify` or
a clean package build, `make release-licenses` produces
`target/release-licenses/THIRD-PARTY-RELEASE.txt` and
`target/release-licenses/THIRD-PARTY-LICENSES.zip`. Tagged archive preparation
regenerates both files from the staged executables and records their hashes
in the archive manifest.

## Packaged scope

- The application inventory examines the nested JARs in `BOOT-INF/lib` and
  accounts for the Spring Boot launcher copied into the executable. The
  same-version Spring Boot jarmode artifact supplies the launcher license
  and project notice.
- The worker inventory uses the external runtime JARs Maven supplies to Shade.
  It reconciles the captured coordinates against the shaded JAR's internal
  metadata and checks class bytes for dependencies that omit Maven metadata.
- The ZIP contains the project's MIT license, applicable license texts and
  upstream attribution resources present in the input JARs or supplied by the
  reviewed files below. The index identifies their component and archive.
  The separately provisioned JDK follows its own distribution's licensing.

## Review and maintenance

The CI build regenerates the [Maven notice inventory](../../THIRD-PARTY-NOTICES.txt)
and checks the packaged closure separately. Update the reactor inventory with
`make third-party-notices`. The [release policy data](policy.json) maps known
upstream labels to SPDX identifiers. A missing, unfamiliar, multiple or
potentially restrictive license in the release requires a version-specific
record with upstream evidence. A new component version or a changed set of
labels cannot reuse that record. `LicenseRef-` identifies custom terms
whose text is included in the ZIP.

Review upstream files for the exact version, including any independently
licensed code bundled by the publisher. Use `OR` and `AND` according to
the evidenced grants. Record which option is relied on and check any source,
attribution or redistribution obligations before publishing. Retain the
publisher's attribution resources even when only one alternative is used.
The inventory check validates coverage and recorded evidence. License
compatibility and redistribution decisions belong to the maintainer.

## Text sources

The standard text files come from [SPDX License List Data 3.28.0](https://github.com/spdx/license-list-data/tree/v3.28.0/text).
The ZIP supplements those texts with original notices from the binaries and
the following files from upstream source releases. Line endings and trailing
spaces are normalized for the checked-in copies.

| Component | Source |
|---|---|
| CurvesAPI 1.08 | [license.txt](https://github.com/virtuald/curvesapi/blob/a39c6d234bd1b70a324a8cf4f5a2b0e1f2780c7f/license.txt) |
| Apache Harmony components in CurvesAPI | [Upstream NOTICE](https://github.com/apache/harmony/blob/trunk/NOTICE) |
| dd-plist 1.29 | [LICENSE.txt](https://github.com/3breadt/dd-plist/blob/d8238286a0653186a7751c94154d199c964c44d2/LICENSE.txt) |
| Java UnRAR 7.6.1 | [LICENSE](https://github.com/junrar/junrar/blob/v7.6.1/LICENSE) |
| JMatIO 1.5 | [LICENSE.txt](https://github.com/tballison/jmatio/blob/cca8399a970aee98bcc0415795205ba7b17bfa4d/LICENSE.txt) |
| juniversalchardet 2.5.0 | [LICENSE](https://github.com/albfernandez/juniversalchardet/blob/v2.5.0/LICENSE) |
| Logback 1.5.38 | [LICENSE.txt](https://github.com/qos-ch/logback/blob/v_1.5.38/LICENSE.txt) |
| MBassador 1.3.0 | [LICENSE](https://github.com/bennidi/mbassador/blob/1.3.0/LICENSE) |
| RE2/J 1.8 | [LICENSE](https://github.com/google/re2j/blob/re2j-1.8/LICENSE) |
| Istack 4.1.2 | [LICENSE.md](https://github.com/eclipse-ee4j/jaxb-istack-commons/blob/4.1.2/LICENSE.md) |
| LatencyUtils 2.0.3 | [LICENSE](https://github.com/LatencyUtils/LatencyUtils/blob/LatencyUtils-2.0.3/LICENSE) |
| Reactive Streams 1.0.4 | [LICENSE](https://github.com/reactive-streams/reactive-streams-jvm/blob/v1.0.4/LICENSE) |
| XZ for Java 1.12 | [COPYING](https://github.com/tukaani-project/xz-java/blob/v1.12/COPYING) |

Additional notices come from the Java headers in the exact Maven source
archives for [ASM 9.10.1](https://repo.maven.apache.org/maven2/org/ow2/asm/asm/9.10.1/asm-9.10.1-sources.jar),
[Brotli 0.1.2](https://repo.maven.apache.org/maven2/org/brotli/dec/0.1.2/dec-0.1.2-sources.jar),
[CurvesAPI 1.08](https://repo.maven.apache.org/maven2/com/github/virtuald/curvesapi/1.08/curvesapi-1.08-sources.jar),
[dd-plist 1.29](https://repo.maven.apache.org/maven2/com/googlecode/plist/dd-plist/1.29/dd-plist-1.29-sources.jar)
and [JHighlight 1.1.1](https://repo.maven.apache.org/maven2/org/codelibs/jhighlight/1.1.1/jhighlight-1.1.1-sources.jar).
Adobe XMPCore attribution comes from the manifest of the
[6.1.11 binary JAR](https://repo.maven.apache.org/maven2/com/adobe/xmp/xmpcore/6.1.11/xmpcore-6.1.11.jar).
