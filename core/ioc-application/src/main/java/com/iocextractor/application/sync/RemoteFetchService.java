package com.iocextractor.application.sync;

import com.iocextractor.application.port.in.sync.FetchRemoteObjectsCommand;
import com.iocextractor.application.port.in.sync.RemoteFetchCommand;
import com.iocextractor.application.port.in.sync.RemoteFetchResult;
import com.iocextractor.application.port.in.sync.RemoteFetchUseCase;
import com.iocextractor.application.port.out.sync.FileTransport;
import com.iocextractor.application.port.out.sync.LandingCapacity;
import com.iocextractor.application.port.out.sync.RemoteFetchLedger;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;

/**
 * Fetches remote regular files into the local ingestion inbox through an atomic landing protocol.
 */
public final class RemoteFetchService implements RemoteFetchUseCase {

    private static final String STAGING_DIR = ".sync-staging";
    private static final int MAX_INBOX_NAME_BYTES = 255;

    private final FileTransport transport;
    private final RemoteFetchLedger ledger;
    private final List<RemoteFetchSource> sources;
    private final Path inbox;
    private final Retrier retrier;
    private final Clock clock;
    private final SyncDiagnosticReporter diagnosticReporter;
    private final java.util.function.BooleanSupplier mayStart;
    private final DownloadBudget.Limits downloadLimits;
    private final LandingCapacity landingCapacity;

    /** Creates a framework-free read-only remote fetch use case. */
    public RemoteFetchService(FileTransport transport,
                              RemoteFetchLedger ledger,
                              List<RemoteFetchSource> sources,
                              Path inbox,
                              Retrier retrier,
                              Clock clock,
                              SyncDiagnosticReporter diagnosticReporter) {
        this(transport, ledger, sources, inbox, retrier, clock, diagnosticReporter, () -> true);
    }

    /** Admits each transfer independently so a pause takes effect within an already queued batch. */
    public RemoteFetchService(FileTransport transport, RemoteFetchLedger ledger, List<RemoteFetchSource> sources,
                              Path inbox, Retrier retrier, Clock clock, SyncDiagnosticReporter diagnosticReporter,
                              java.util.function.BooleanSupplier mayStart) {
        this(transport, ledger, sources, inbox, retrier, clock, diagnosticReporter, mayStart, null, (directory, bytes) -> java.util.Optional.of(() -> { }));
    }

    public RemoteFetchService(FileTransport transport, RemoteFetchLedger ledger, List<RemoteFetchSource> sources,
                              Path inbox, Retrier retrier, Clock clock, SyncDiagnosticReporter diagnosticReporter,
                              java.util.function.BooleanSupplier mayStart, DownloadBudget.Limits downloadLimits,
                              LandingCapacity landingCapacity) {
        this.landingCapacity = Objects.requireNonNull(landingCapacity, "landingCapacity");
        this.downloadLimits = downloadLimits;
        this.mayStart = Objects.requireNonNull(mayStart, "mayStart");
        this.transport = Objects.requireNonNull(transport, "transport");
        this.ledger = Objects.requireNonNull(ledger, "ledger");
        this.sources = List.copyOf(Objects.requireNonNull(sources, "sources"));
        this.inbox = Objects.requireNonNull(inbox, "inbox").toAbsolutePath().normalize();
        this.retrier = Objects.requireNonNull(retrier, "retrier");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.diagnosticReporter = Objects.requireNonNull(diagnosticReporter, "diagnosticReporter");
    }

    @Override
    public RemoteFetchResult fetch(RemoteFetchCommand command) {
        Objects.requireNonNull(command, "command");
        FetchCounters counters = new FetchCounters();
        for (RemoteFetchSource source : RemoteFetchSources.selected(sources, command)) {
            RemoteFetchSources.SourceMatchers matchers = RemoteFetchSources.compileMatchers(source);
            for (RemoteObject object : list(source)) {
                if (!matchers.matches(object)) {
                    counters.skipped++;
                    continue;
                }
                fetchOne(source, object, command.dryRun(), counters);
            }
        }
        return counters.toResult();
    }

    @Override
    public RemoteFetchResult fetch(FetchRemoteObjectsCommand command) {
        Objects.requireNonNull(command, "command");
        RemoteFetchSource source = source(command);
        FetchCounters counters = new FetchCounters();
        for (RemoteObject object : command.objects()) {
            fetchOne(source, object, command.dryRun(), counters);
        }
        return counters.toResult();
    }

    private void fetchOne(RemoteFetchSource source, RemoteObject object, boolean dryRun, FetchCounters counters) {
        RemoteObjectIdentity identity = object.identity(source.sourceId());
        if (ledger.find(identity)
                .filter(RemoteFetchRecord::settled)
                .isPresent()) {
            counters.skipped++;
            return;
        }
        if (dryRun) {
            counters.skipped++;
            return;
        }
        if (!mayStart.getAsBoolean()) {
            counters.deferred++;
            return;
        }
        if (downloadLimits != null && object.size() > downloadLimits.sourceBytes()) {
            ledger.markSkipped(identity, DownloadBudget.Limit.SOURCE_BYTES.name(), clock.instant());
            counters.skipped++;
            return;
        }
        try {
            long reserved = downloadLimits == null ? object.size() : downloadLimits.sourceBytes();
            Path stagingDir = inbox.resolve(STAGING_DIR);
            var lease = landingCapacity.reserve(stagingDir, reserved);
            if (lease.isEmpty()) {
                counters.deferred++;
                return;
            }
            var reservation = lease.orElseThrow();
            try (reservation) {
                fetchAdmitted(source, object, identity, stagingDir, reservation, counters);
            }
        } catch (IOException failure) {
            if (ledger.find(identity).filter(RemoteFetchRecord::settled).isEmpty()) {
                ledger.markFailed(identity, "LANDING_CAPACITY_IO", clock.instant());
                counters.failed++;
            }
        }
    }

    private void fetchAdmitted(RemoteFetchSource source, RemoteObject object, RemoteObjectIdentity identity,
                               Path stagingDir, LandingCapacity.Reservation reservation, FetchCounters counters) {
        try {
            Path finalPath = finalPathFor(identity);
            Files.createDirectories(inbox);
            Files.createDirectories(stagingDir);
            try (var staging = new StagedDownload(reservation.stage(stagingDir))) {
                download(source, object, staging.path());
                forceFile(staging.path());
                forceDirectory(stagingDir);
                Files.move(staging.path(), finalPath, StandardCopyOption.ATOMIC_MOVE);
            }
            forceDirectory(inbox);
            ledger.markFetched(identity, finalPath.toString(), clock.instant());
            counters.fetched++;
        } catch (DownloadBudget.Exceeded failure) {
            if (failure.limit() == DownloadBudget.Limit.SOURCE_BYTES) {
                ledger.markSkipped(identity, failure.limit().name(), clock.instant());
                counters.skipped++;
            } else {
                ledger.markFailed(identity, failure.limit().name(), clock.instant());
                counters.failed++;
            }
        } catch (RemoteTransportException failure) {
            ledger.markFailed(identity, failure.getMessage(), clock.instant());
            diagnosticReporter.report(failure, source.endpoint(), object.path(), "fetch");
            counters.failed++;
        } catch (IOException | UncheckedIOException failure) {
            ledger.markFailed(identity, failure.getMessage(), clock.instant());
            counters.failed++;
        }
    }

    private void download(RemoteFetchSource source, RemoteObject object, Path staging) throws IOException {
        if (downloadLimits == null) {
            retrier.run(() -> transport.get(source.endpoint(), object.path(), staging));
            return;
        }
        var budget = new DownloadBudget(downloadLimits);
        budget.run(() -> retrier.run(() -> {
            budget.verifyTime();
            transport.get(source.endpoint(), object.path(), staging, budget);
        }));
        if (Files.size(staging) != object.size()) { throw new IOException("Remote source size changed during fetch"); }
    }

    private List<RemoteObject> list(RemoteFetchSource source) {
        try {
            return retrier.execute(() -> transport.list(source.endpoint(), source.remotePath()));
        } catch (RemoteTransportException failure) {
            diagnosticReporter.report(failure, source.endpoint(), source.remotePath(), "listing");
            throw failure;
        }
    }

    private RemoteFetchSource source(FetchRemoteObjectsCommand command) {
        return sources.stream()
                .filter(source -> source.sourceId().equals(command.source()))
                .filter(source -> source.endpoint().equals(command.endpoint()))
                .filter(source -> source.remotePath().equals(command.remotePath()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "No sync fetch source matches detected batch: " + command.source()));
    }

    private Path finalPathFor(RemoteObjectIdentity identity) throws IOException {
        String leaf = RemoteFetchSources.leafName(identity.path());
        Path candidate = inbox.resolve(landingName(leaf, identity)).normalize();
        if (!inbox.equals(candidate.getParent())) {
            throw new IllegalArgumentException("remote object leaf escapes inbox");
        }
        if (Files.exists(candidate, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Remote fetch landing name is occupied");
        }
        return candidate;
    }

    private String landingName(String leaf, RemoteObjectIdentity identity) {
        String digest = stableDigest(identity).substring(0, 32);
        int dot = leaf.lastIndexOf('.');
        String stem = dot <= 0 ? leaf : leaf.substring(0, dot);
        String extension = dot <= 0 ? "" : leaf.substring(dot);
        String suffixed = stem + "__" + digest + extension;
        if (suffixed.getBytes(StandardCharsets.UTF_8).length <= MAX_INBOX_NAME_BYTES) {
            return suffixed;
        }
        // SMB can return names that fit the filesystem limit only before suffixing.
        String shortName = (leaf.startsWith(".") ? "." : "") + digest;
        return (shortName + extension).getBytes(StandardCharsets.UTF_8).length <= MAX_INBOX_NAME_BYTES
                ? shortName + extension : shortName;
    }

    private String stableDigest(RemoteObjectIdentity identity) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(identity.sourceId().getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
            digest.update(identity.path().getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
            digest.update(Long.toString(identity.size()).getBytes(StandardCharsets.US_ASCII));
            digest.update((byte) 0);
            digest.update(identity.modifiedAt().toString().getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    private void forceFile(Path path) throws IOException {
        try (FileChannel channel = FileChannel.open(path, StandardOpenOption.WRITE)) {
            channel.force(true);
        }
    }

    private void forceDirectory(Path directory) {
        try (FileChannel channel = FileChannel.open(directory, StandardOpenOption.READ)) {
            channel.force(true);
        } catch (IOException ignored) {
            // Some filesystems/JDKs do not allow opening directories. Atomic move still keeps
            // visibility correct; this is a durability best-effort seam for supported platforms.
        }
    }

    private record StagedDownload(Path path) implements AutoCloseable {
        @Override
        public void close() throws IOException {
            Files.deleteIfExists(path);
        }
    }

    private static final class FetchCounters {
        private int fetched;
        private int skipped;
        private int failed;
        private int deferred;

        private RemoteFetchResult toResult() {
            return new RemoteFetchResult(fetched, skipped, failed, deferred);
        }
    }

}
