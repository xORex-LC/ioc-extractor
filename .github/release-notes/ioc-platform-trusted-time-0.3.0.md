# ioc-platform-trusted-time 0.3.0

[Русская версия](ru/ioc-platform-trusted-time-0.3.0.md) ·
[Consumer guide](../../docs/guides/libraries/trusted-time.md)

First publication approved on 2026-12-04. The component shares the application
version. Its Maven coordinate is `io.github.xorex-lc:ioc-platform-trusted-time:0.3.0`,
with planned tag `ioc-platform-trusted-time-v0.3.0` on `release-0.3.0`.

## Contract

Java 21 callers supply externally validated UTC observations and consume
confirmed or bounded holdover estimates. The library owns observation age,
uncertainty, correction limits and checkpoint recovery. The Linux adapter uses
JNA 5.19.1. Application-specific evidence admission and transaction policies
stay with the consumer. This is the initial published API baseline after
repository qualification.

## Qualification

The protected publication record is pending. Retain the source commit, original
signed bundle and four primary hashes, Central validation and deployment ID,
both repository consumer results and candidate API inventory. Pin the verified
Central JAR and POM hashes for future Roseau comparisons.
