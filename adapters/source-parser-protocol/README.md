# source-parser-protocol

Private, JDK-only IPC exchanged by the
[process source adapter](../adapter-source-process/README.md) and the
[parser worker](../../bootstrap/ioc-parser-worker/README.md).

[ParserProtocol](src/main/java/com/iocextractor/sourceprotocol/ParserProtocol.java)
defines the framing, protocol/build identity, bounded request and typed outcome.
The terminal result carries the detected format and extension-mismatch flag.
Text frames carry UTF-16 code units so frame boundaries preserve Java string
positions. The protocol stays private to executables from the same build.
`ParserProtocolTest` verifies encoding and bound checks.
