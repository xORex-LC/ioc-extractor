# adapter-source-process

Parent-side implementation of
[SourceReader](../../core/ioc-application/src/main/java/com/iocextractor/application/port/out/SourceReader.java).
It launches the paired parser executable, streams decoded text into the
borrowed writer and reports stable source diagnostics.

[ProcessSourceReader](src/main/java/com/iocextractor/adapter/out/source/process/ProcessSourceReader.java)
validates protocol/build identity, text bounds, terminal result, EOF and exit
status. [ParserChild](src/main/java/com/iocextractor/adapter/out/source/process/ParserChild.java)
owns the worker, private scratch and watchdog. The calling application owns
input snapshots and discards unsealed output on failure. Worker stderr goes to
a sink to keep raw parser details out of operator diagnostics.

The parity implementation admits one active child per parent JVM. The
watchdog can terminate the child while the caller writes to storage.
Installation-wide reservations and daemon recovery policy belong to the
subsequent SRC-2 work tracked in [known issues](../../docs/KNOWN-ISSUES.md#src-2).
`ProcessSourceReaderIT` exercises bounded failure and cleanup with test workers.
