# adapter-source-tika

## Purpose and boundary

Internal `com.iocextractor:ioc-adapter-source-tika` converts documents to
Unicode text inside the [parser worker](../../bootstrap/ioc-parser-worker/README.md).
It owns Tika configuration and progressive HTML parsing. The parent application
owns refanging, IOC extraction, attribution and canonical commits.

## Structure and dependencies

| Location | Responsibility |
|---|---|
| [pom.xml](pom.xml) | Parent-managed integration dependencies and test-support dependency |
| [Source package](src/main/java/com/iocextractor/adapter/out/source/README.md) | Public reader, internal progressive HTML parser, decoding, ownership and failure boundary |
| [Test package](src/test/java/com/iocextractor/adapter/out/source/README.md) | Synthetic formats, charset/diagnostic contracts and complete-text streaming comparisons |

Production dependencies include the shared diagnostic API,
IOC diagnostics and IOC observability. The external integration family is Tika
core/standard parsers, jsoup and SLF4J API. Standard parsers bring format-specific
implementations such as POI/PDFBox and their transitive closure; this is broader
than HTML/DOCX alone. Versions belong to root dependency management. The TCK's
composed test annotations are test-only. This is an internal adapter JAR, outside
the reusable-library publication catalog.

## Entry points and supported behavior

`TikaDocumentParser.readDocument` streams decoded text into a caller-owned
writer and returns the detected format and extension mismatch. The older
`readText` overloads retain the behavior used by parity tests.
The production document path uses
[ReadSourceStreamStage](../../core/ioc-application/src/main/java/com/iocextractor/application/pipeline/stage/ReadSourceStreamStage.java).

[AppConfig](../../bootstrap/ioc-app/src/main/java/com/iocextractor/bootstrap/AppConfig.java)
binds `ioc.source.charset` and the
[ordinary parser limits](../../docs/guides/configuration.md#source-reading).
The HTML region limit is measured in UTF-16 code units. A separate cumulative
limit applies to the whole decoded document.

Content detection selects the ordinary worker's supported reader for HTML,
TXT, CSV, DOC, DOCX, XLS, XLSX or PDF. HTML uses progressive jsoup parsing
with completed subtree pruning. DOCX uses Tika's SAX extractor. The worker
skips embedded documents and extracts only the PDF text layer. Daemon inbox
extension admission is separately owned by ingestion.

The reader reports `SOURCE.UNSUPPORTED_FORMAT` for a directly reported Tika
`UnsupportedFormatException` and `SOURCE.READ_FAILED` for other caught read or
parse exceptions. The `DiagnosticException` carries the path and a controlled
reason or extension hint. The adapter drops the original exception and its
message. The caller owns rollback, rejection, retries and disposal of partial
text already written to its writer.

## Resource and security limits

HTML admission rejects excessive region read/retained characters, node counts,
nesting and embedded `srcdoc` or `src=data:` input. Repair-sensitive regions stay
intact until complete. Rejection does not truncate to a successful result or fall
back to a full DOM. The application owns disposal of partial scratch and the
pre-commit checkpoint. ZIP entry count and declared expanded size are checked
before parsing an Office container. The
[process adapter](../adapter-source-process/README.md) bounds worker time and
monitors scratch use. The dated dependency advisory intake remains
[SRC-3](../../docs/KNOWN-ISSUES.md#src-3); a green parser test is not fresh security
qualification.

## Verification and related docs

From the repository root:

```bash
make test-integration-module MODULE=adapters/adapter-source-tika
make verify
```

All four local suites are Failsafe integration tests; `make test-module` alone
will not execute them. See the test-package map for the distinction between
complete-text equivalence, synthetic format witnesses and operational capacity.
[Processing](../../docs/dev/processing.md), [native capacity](../../docs/dev/native-capacity.md)
and [ADR 0039](../../docs/ADR/0039-streamed-document-source-processing.md) own the
cross-module flow, measurement scope and historical rationale.
