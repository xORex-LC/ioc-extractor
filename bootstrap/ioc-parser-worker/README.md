# ioc-parser-worker

Private Java executable assembled from the
[Tika parser component](../../adapters/adapter-source-tika/README.md) and
[parser protocol](../../adapters/source-parser-protocol/README.md).
It receives one request over stdin, streams frames over stdout and exits.
The control pipe allows the worker to terminate when its parent disappears.
With an installation slot, the worker verifies its generation and holds the
slot guard through process exit.
The worker uses PDF text extraction with OCR disabled. Its executable omits
the Tesseract and generic external-parser service registrations.

Maven `package` creates the standalone `exec` classifier. The application
module stages it as `ioc-parser-worker.jar` beside the Boot JAR for local
runs and integration qualification. The [release archive](../../packaging/README.md)
ships the same layout. Both use Java 21. The handshake verifies
the protocol and Maven build identity. Release builds supply the source commit
through `build.commit`. Local builds default to `development`. Use the
application's source adapter to run a parser.
`ParserWorkerIT` covers text decoding and controlled outcomes.
