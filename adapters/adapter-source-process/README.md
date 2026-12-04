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

The installed app and CLI share parser slots in the installation workspace.
The worker holds an OS lock through exit, so a parent crash cannot release a
live worker's slot. The watchdog bounds worker execution and monitors scratch
usage while the caller writes to storage. Independent probes use a small
fixture from the affected supported format family. The
[ingestion lifecycle](../../docs/dev/ingestion.md#parser-outage-and-rejection)
owns recovery and retry decisions. `ProcessSourceReaderIT` exercises bounded
failure, slot ownership, diagnostics and cleanup with test workers.
