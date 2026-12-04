package com.iocextractor.adapter.out.store.jdbc;

import com.iocextractor.application.artifact.ArtifactIdentityDefinition;
import com.iocextractor.application.artifact.DocumentPreparationSeal;
import com.iocextractor.application.artifact.lifecycle.ObservationId;
import com.iocextractor.application.artifact.policy.ArtifactWritePolicy;
import com.iocextractor.application.ingest.admission.DocumentRejection;
import com.iocextractor.application.port.in.ExtractionCommand;
import com.iocextractor.application.port.out.artifact.ArtifactIdentityResolver;
import com.iocextractor.application.port.out.artifact.DocumentPreparationWorkspace;
import com.iocextractor.application.port.out.artifact.DocumentPreparationWorkspaceFactory;
import com.iocextractor.application.port.out.sync.LandingCapacity;
import com.iocextractor.common.IocExtractorException;
import com.iocextractor.diagnostics.DiagnosticException;
import com.iocextractor.diagnostics.codes.SourceDiagnosticCodes;
import com.iocextractor.platform.diagnostics.DiagnosticFactory;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.Semaphore;

/**
 * Owns private pins and aggregate memory/disk admission; cleanup never touches a live lease.
 * The composition root creates one factory per workspace root in this JVM. File locks
 * coordinate other processes; they do not make overlapping factories in one JVM safe.
 */
public final class JdbcDocumentPreparationWorkspaceFactory implements DocumentPreparationWorkspaceFactory {
    private static final int MAXIMUM_PINS = 128;
    private static final int SOURCE_BUDGET_DIVISOR = 4;
    private static final int MAXIMUM_IDENTITY_CHARACTERS = 32 * 1024;
    private static final int MAXIMUM_IDENTITY_BYTES = 128 * 1024;
    private static final int MAXIMUM_EXTENSION_CHARACTERS = 32;
    private static final String OWNER_MARKER = "ioc-document-workspace-v1\n";
    private static final String DISCARDED_PREFIX = ".discarded-";
    private static final String ADMISSION_LEASE = ".admission";
    private static final long DEFAULT_DISK_HEADROOM = 64L * 1024 * 1024;
    private static final String TRANSFER_PREFIX = ".transfer-";
    private static final String TRANSFER_SUFFIX = ".lease";
    private final Path root;
    private final DocumentPreparationLimits limits;
    private final ArtifactIdentityResolver identities;
    private final String fingerprint;
    private final Duration retention;
    private final long sourceBytes;
    private final long parserScratchBytes;
    private final long diskHeadroom;
    private final Semaphore leases;
    private final java.util.function.Supplier<Optional<Instant>> retentionNow;
    private final Set<Path> active = new HashSet<>();
    private final int leaseLimit;
    private volatile long lastCheckedDiskBytes;
    private volatile int activeWorkspaceCount;

    public JdbcDocumentPreparationWorkspaceFactory(Path root, DocumentPreparationLimits limits,
            ArtifactIdentityResolver identities, String fingerprint) {
        this(root, limits, identities, fingerprint, Duration.ofDays(1));
    }

    public JdbcDocumentPreparationWorkspaceFactory(Path root, DocumentPreparationLimits limits,
            ArtifactIdentityResolver identities, String fingerprint, Duration retention) {
        this(root, limits, identities, fingerprint, retention, Long.MAX_VALUE);
    }

    public JdbcDocumentPreparationWorkspaceFactory(Path root, DocumentPreparationLimits limits,
            ArtifactIdentityResolver identities, String fingerprint, Duration retention, long maximumSourceBytes) {
        this(root, limits, identities, fingerprint, retention, maximumSourceBytes, 0, DEFAULT_DISK_HEADROOM);
    }

    public JdbcDocumentPreparationWorkspaceFactory(Path root, DocumentPreparationLimits limits,
            ArtifactIdentityResolver identities, String fingerprint, Duration retention,
            long maximumSourceBytes, long parserScratchBytes, long diskHeadroom) {
        this(root, limits, identities, fingerprint, retention, maximumSourceBytes, parserScratchBytes, diskHeadroom,
                () -> Optional.of(Instant.now()));
    }

    /** Uses an optional conservative UTC cutoff for age pruning. */
    public JdbcDocumentPreparationWorkspaceFactory(Path root, DocumentPreparationLimits limits,
            ArtifactIdentityResolver identities, String fingerprint, Duration retention,
            long maximumSourceBytes, long parserScratchBytes, long diskHeadroom,
            java.util.function.Supplier<Optional<Instant>> retentionNow) {
        this.retentionNow = Objects.requireNonNull(retentionNow, "retentionNow");
        sourceBytes = Math.min(maximumSourceBytes, limits.workspaceBytes() / SOURCE_BUDGET_DIVISOR);
        this.parserScratchBytes = parserScratchBytes;
        this.diskHeadroom = diskHeadroom;
        this.root = root.toAbsolutePath().normalize();
        this.limits = Objects.requireNonNull(limits, "limits");
        this.identities = Objects.requireNonNull(identities, "identities");
        this.fingerprint = Objects.requireNonNull(fingerprint, "fingerprint");
        this.retention = Objects.requireNonNull(retention, "retention");
        if (retention.isNegative() || retention.isZero()) { throw new IllegalArgumentException("Pin retention must be positive"); }
        leaseLimit = Math.toIntExact(Math.min(MAXIMUM_PINS, limits.memoryBytes() / limits.leaseBytes()));
        this.leases = new Semaphore(leaseLimit, true);
    }

    @Override
    public int maximumConcurrentWorkspaces() { return leaseLimit; }

    @Override
    public DocumentPreparationWorkspace open(ExtractionCommand command, Map<String, ArtifactWritePolicy> policies) {
        return openWorkspace(command, policies, false);
    }

    @Override
    public DocumentPreparationWorkspace reopen(ExtractionCommand command, Map<String, ArtifactWritePolicy> policies) {
        return openWorkspace(command, policies, true);
    }

    private DocumentPreparationWorkspace openWorkspace(ExtractionCommand command,
            Map<String, ArtifactWritePolicy> policies, boolean recovery) {
        Objects.requireNonNull(command, "command");
        Objects.requireNonNull(policies, "policies");
        String observation = command.lifecycleWriteContext() != null
                ? command.lifecycleWriteContext().observationId().value()
                : command.registration() != null ? command.registration().observationId().value() : command.runId();
        Path directory = root.resolve(ArtifactIdentityDefinition.sha256(observation));
        try { leases.acquire(); }
        catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IocExtractorException("Document workspace admission interrupted", failure);
        }
        Lease lease = null;
        boolean admitted = false;
        try {
            // Reserve the whole workspace budget before releasing the installation admission lock.
            synchronized (this) {
                try (var ignored = acquireAdmission()) {
                    pruneExpired();
                    admitWorkspace(directory, recovery);
                    privateDirectory(directory);
                    lease = new Lease(directory.resolve("lease"), false);
                    active.add(directory);
                    activeWorkspaceCount = active.size();
                    admitted = true;
                }
            }
            Path snapshot = recovery ? reopenSource(command, directory, observation)
                    : pinSource(command, directory, observation);
            if (!recovery) { checkDisk(directory); }
            Lease owner = lease;
            return new JdbcDocumentPreparationWorkspace(directory, snapshot, limits, identities, policies,
                    () -> checkDisk(directory), () -> release(directory, owner));
        } catch (IOException | RuntimeException | Error failure) {
            closeFailedLease(directory, lease, failure);
            if (admitted) { synchronized (this) { active.remove(directory); activeWorkspaceCount = active.size(); } }
            leases.release();
            if (failure instanceof Error fatal) { throw fatal; }
            if (failure instanceof DiagnosticException diagnostic) { throw diagnostic; }
            if (failure instanceof DocumentWorkspaceFiles.SourceSizeExceeded limit) {
                throw sourceSizeExceeded(limit.observed());
            }
            throw new IocExtractorException("Cannot open private document workspace", failure);
        }
    }

    private void admitWorkspace(Path directory, boolean recovery) throws IOException {
        if (active.contains(directory)) {
            throw new IocExtractorException("Document workspace is already leased");
        }
        if (!recovery) {
            reserveDisk(directory);
            return;
        }
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)
                || !DocumentWorkspaceRecovery.pinned(directory)
                || !Files.isRegularFile(directory.resolve("seal"), LinkOption.NOFOLLOW_LINKS)) {
            throw new IocExtractorException("Pinned document recovery workspace is missing");
        }
    }

    @Override
    public void discardPlan(ObservationId observation, DocumentPreparationSeal seal) {
        discardWorkspace(observation, Objects.requireNonNull(seal, "seal"), null);
    }

    @Override
    public void discardUnlinkedPlan(ObservationId observation, String runId) {
        discardWorkspace(observation, null, Objects.requireNonNull(runId, "runId"));
    }

    private synchronized void discardWorkspace(ObservationId observation, DocumentPreparationSeal seal,
                                                String unlinkedRunId) {
        Objects.requireNonNull(observation, "observation");
        String key = ArtifactIdentityDefinition.sha256(observation.value());
        Path directory = root.resolve(key);
        Path discarded = root.resolve(DISCARDED_PREFIX + key);
        try {
            if (!Files.exists(root, LinkOption.NOFOLLOW_LINKS)) { return; }
            try (var ignoredAdmission = acquireAdmission()) {
                deleteDiscarded(discarded);
                if (!Files.exists(directory, LinkOption.NOFOLLOW_LINKS)) { return; }
                if (active.contains(directory) || !Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
                    throw new IocExtractorException("Cannot discard document recovery workspace while it is leased or invalid");
                }
                try (var ignoredOwner = new Lease(directory.resolve("lease"), false)) {
                    if (seal != null) {
                        DocumentWorkspaceRecovery.verify(directory, seal);
                    } else {
                        if (!DocumentWorkspaceRecovery.pinned(directory)) { return; }
                        DocumentWorkspaceRecovery.verifyUnlinkedRun(directory, unlinkedRunId);
                    }
                    Files.move(directory, discarded, StandardCopyOption.ATOMIC_MOVE);
                    DocumentWorkspaceFiles.syncDirectory(root);
                    deleteDiscarded(discarded);
                }
            }
        } catch (IOException failure) {
            throw new IocExtractorException("Cannot discard document recovery workspace", failure);
        }
    }

    private static void closeFailedLease(Path directory, Lease lease, Throwable failure) {
        // Without a lease this attempt cannot safely delete an existing pin. Retention
        // pruning reclaims abandoned directories; sealed pins remain available for replay.
        if (lease == null) { return; }
        if (!Files.exists(directory.resolve("seal")) && !DocumentWorkspaceRecovery.pinned(directory)) {
            try { deletePrivateDirectory(directory); } catch (IOException error) { failure.addSuppressed(error); }
        }
        try { lease.close(); } catch (IOException error) { failure.addSuppressed(error); }
    }

    private Path pinSource(ExtractionCommand command, Path directory, String observation) throws IOException {
        Path snapshot = sourceSnapshot(command, directory);
        long size = Files.readAttributes(command.source(), BasicFileAttributes.class,
                LinkOption.NOFOLLOW_LINKS).size();
        if (size > sourceBytes) {
            throw sourceSizeExceeded(size);
        }
        long capacity = sourceBytes;
        Path pin = directory.resolve("identity");
        boolean existing = Files.exists(pin, LinkOption.NOFOLLOW_LINKS);
        String sourceHash = existing ? DocumentWorkspaceFiles.hashSource(command.source(), capacity)
                : DocumentWorkspaceFiles.copy(command.source(), snapshot, capacity);
        String identity = identity(command, observation, sourceHash);
        if (identity.length() > MAXIMUM_IDENTITY_CHARACTERS) { throw new IocExtractorException("Document pin identity exceeds limit"); }
        if (existing) {
            Path recordedSnapshot = recordedSnapshot(command, directory, snapshot);
            if (Files.isSymbolicLink(pin) || Files.size(pin) > MAXIMUM_IDENTITY_BYTES || !Files.readString(pin).equals(identity)
                    || !sourceHash.equals(DocumentWorkspaceFiles.hashSource(recordedSnapshot, capacity))) {
                throw new IocExtractorException("Document preparation pin identity mismatch");
            }
            if (!recordedSnapshot.equals(snapshot)) {
                if (DocumentWorkspaceRecovery.pinned(directory)) { return recordedSnapshot; }
                Files.move(recordedSnapshot, snapshot, StandardCopyOption.ATOMIC_MOVE);
                DocumentWorkspaceFiles.syncDirectory(directory);
            }
        } else {
            DocumentWorkspaceFiles.write(pin, identity);
        }
        return snapshot;
    }

    private DiagnosticException sourceSizeExceeded(long observed) {
        var budget = new DocumentRejection.Budget(
                DocumentRejection.Resource.SOURCE_BYTES, sourceBytes, observed);
        var factory = new DiagnosticFactory(Clock.systemUTC());
        return new DiagnosticException(factory.create(
                SourceDiagnosticCodes.PARSER_LIMIT)
                .with("source", "document snapshot").with("reason", "document source snapshot exceeds workspace quota")
                .with("budget", budget.encode()).build());
    }

    private Path reopenSource(ExtractionCommand command, Path directory, String observation) throws IOException {
        Path pin = directory.resolve("identity");
        if (!Files.isRegularFile(pin, LinkOption.NOFOLLOW_LINKS) || Files.size(pin) > MAXIMUM_IDENTITY_BYTES) {
            throw new IocExtractorException("Document preparation pin identity is missing or invalid");
        }
        String recorded = Files.readString(pin);
        String prefix = identityPrefix(observation);
        int hashEnd = prefix.length() + 64;
        if (!recorded.startsWith(prefix) || recorded.length() < hashEnd) {
            throw new IocExtractorException("Document preparation pin identity mismatch");
        }
        String sourceHash = recorded.substring(prefix.length(), hashEnd);
        Path snapshot = recordedSnapshot(command, directory, sourceSnapshot(command, directory));
        if (!sourceHash.matches("[a-f0-9]{64}") || !recorded.equals(identity(command, observation, sourceHash))
                || !Files.isRegularFile(snapshot, LinkOption.NOFOLLOW_LINKS)) {
            throw new IocExtractorException("Document preparation pin identity mismatch");
        }
        return snapshot;
    }

    private String identity(ExtractionCommand command, String observation, String sourceHash) {
        return identityPrefix(observation) + sourceHash + "\n" + command.registration() + "\n"
                + command.lifecycleWriteContext();
    }

    private String identityPrefix(String observation) {
        return "document-workspace-v1\n" + observation + "\n" + fingerprint + "\n";
    }

    private static Path sourceSnapshot(ExtractionCommand command, Path directory) {
        return directory.resolve("source" + extension(command.sourceFilename()));
    }

    private static Path recordedSnapshot(ExtractionCommand command, Path directory, Path preferred) {
        if (Files.exists(preferred, LinkOption.NOFOLLOW_LINKS)) { return preferred; }
        // Older pins used the suffix of the physical claim. Sealed recovery keeps
        // those bytes and uses the existing plan without parsing it again.
        String claimedFilename = Objects.toString(command.source().getFileName(), "");
        return directory.resolve("source" + extension(claimedFilename));
    }

    private Lease acquireAdmission() throws IOException {
        if (Files.isSymbolicLink(root)) { throw new IOException("Private workspace is a symlink"); }
        Files.createDirectories(root);
        var lease = new Lease(root.resolve(ADMISSION_LEASE), true);
        try {
            initializeRoot();
            return lease;
        } catch (IOException | RuntimeException | Error failure) {
            try { lease.close(); } catch (IOException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }

    private void initializeRoot() throws IOException {
        Path marker = root.resolve(".owner");
        if (!Files.exists(marker, LinkOption.NOFOLLOW_LINKS)) {
            try (var contents = Files.list(root)) {
                if (contents.anyMatch(entry -> !entry.equals(root.resolve(ADMISSION_LEASE)))) {
                    throw new IOException("Document workspace root must be empty or owned");
                }
            }
            DocumentWorkspaceFiles.write(marker, OWNER_MARKER);
        } else if (Files.isSymbolicLink(marker) || Files.size(marker) != OWNER_MARKER.length()
                || !OWNER_MARKER.equals(Files.readString(marker))) {
            throw new IOException("Invalid document workspace ownership marker");
        }
        privateDirectory(root);
    }

    private final ConcurrentMap<Path, Long> activeTransfers = new ConcurrentHashMap<>();

    /** Reserves staging bytes against the same admission lock as document workspaces. */
    public synchronized Optional<LandingCapacity.Reservation>
            reserveLanding(Path directory, long bytes) throws IOException {
        Path staging = directory.toAbsolutePath().normalize();
        if (Files.isSymbolicLink(staging)) { throw new IOException("Landing directory is a symlink"); }
        Files.createDirectories(staging);
        try (var ignored = acquireAdmission()) {
            var landingStore = Files.getFileStore(staging);
            if (!landingStore.equals(Files.getFileStore(root))) {
                return reserveSeparateLanding(landingStore, staging, bytes);
            }
            var capacity = reservations(null);
            if (!diskAllows(capacity.bytes(), bytes)) { return Optional.empty(); }
            return Optional.of(reserveTransfer(staging, bytes));
        }
    }

    private Optional<LandingCapacity.Reservation>
            reserveSeparateLanding(FileStore store, Path staging, long bytes) throws IOException {
        long committed = transferReservations();
        long total = Math.addExact(committed, bytes);
        return total <= limits.totalDiskBytes() && store.getUsableSpace() - diskHeadroom >= total
                ? Optional.of(reserveTransfer(staging, bytes)) : Optional.empty();
    }

    private long transferReservations() throws IOException {
        long reserved = 0;
        try (var paths = Files.newDirectoryStream(root, TRANSFER_PREFIX + "*" + TRANSFER_SUFFIX)) {
            for (var path : paths) { reserved = Math.addExact(reserved, reservedTransfer(path)); }
        }
        return reserved;
    }

    private LandingCapacity.Reservation reserveTransfer(Path staging, long bytes) throws IOException {
        Path reservation = Files.createTempFile(root, TRANSFER_PREFIX, TRANSFER_SUFFIX);
        try {
            DocumentWorkspaceFiles.write(reservation, bytes + "\n" + staging);
            var lease = new Lease(reservation, false);
            activeTransfers.put(reservation, bytes);
            return new TransferReservation(staging, reservation, lease);
        } catch (IOException | RuntimeException failure) {
            try { Files.deleteIfExists(reservation); }
            catch (IOException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }

    private final class TransferReservation implements LandingCapacity.Reservation {
        private final Path directory;
        private final Path reservation;
        private final Lease lease;

        private TransferReservation(Path directory, Path reservation, Lease lease) {
            this.directory = directory;
            this.reservation = reservation;
            this.lease = lease;
        }

        @Override
        public Path stage(Path staging) throws IOException {
            if (!directory.equals(staging.toAbsolutePath().normalize()) || Files.isSymbolicLink(directory)) {
                throw new IOException("Invalid landing directory");
            }
            return Files.createFile(partialFile(directory, reservation));
        }

        @Override
        public void close() throws IOException {
            try {
                try {
                    deletePartial(directory, reservation);
                    Files.deleteIfExists(reservation);
                } finally {
                    lease.close();
                }
            } finally {
                activeTransfers.remove(reservation);
            }
        }
    }

    private static Path partialFile(Path directory, Path reservation) {
        String filename = Objects.requireNonNull(reservation.getFileName(), "reservation filename").toString();
        String id = filename.substring(TRANSFER_PREFIX.length(), filename.length() - TRANSFER_SUFFIX.length());
        return directory.resolve("fetch-" + id + ".part");
    }

    private static void deletePartial(Path directory, Path reservation) throws IOException {
        if (Files.isSymbolicLink(directory)) { throw new IOException("Landing directory is a symlink"); }
        Files.deleteIfExists(partialFile(directory, reservation));
    }

    private boolean diskAllows(long reserved, long next) throws IOException {
        long total = Math.addExact(reserved, next);
        long available = Files.getFileStore(root).getUsableSpace() - diskHeadroom;
        return total <= limits.totalDiskBytes() && available >= parserScratchBytes && available - parserScratchBytes >= total;
    }

    private void reserveDisk(Path directory) throws IOException {
        var current = reservations(directory);
        if (current.pins() >= MAXIMUM_PINS && !Files.exists(directory)
                || !diskAllows(current.bytes(), limits.workspaceBytes())) {
            var factory = new DiagnosticFactory(Clock.systemUTC());
            throw new DiagnosticException(factory.create(
                    SourceDiagnosticCodes.PARSER_CAPACITY)
                    .with("source", "document workspace").with("reason", "document preparation disk admission exhausted").build());
        }
    }

    private record DiskReservations(long bytes, int pins) { }

    private DiskReservations reservations(Path directory) throws IOException {
        long reserved = 0;
        int pins = 0;
        try (var paths = Files.list(root)) {
            var iterator = paths.iterator();
            while (iterator.hasNext()) {
                Path path = iterator.next();
                String name = Objects.requireNonNull(path.getFileName(), "workspace entry filename").toString();
                if (name.startsWith(TRANSFER_PREFIX) && name.endsWith(TRANSFER_SUFFIX)) {
                    reserved = Math.addExact(reserved, reservedTransfer(path));
                    continue;
                }
                if (!Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) { continue; }
                pins++;
                if (!path.equals(directory)) {
                    reserved = Math.addExact(reserved, leased(path) ? limits.workspaceBytes() : bytes(path));
                }
            }
        }
        return new DiskReservations(reserved, pins);
    }

    private long reservedTransfer(Path file) throws IOException {
        Long local = activeTransfers.get(file);
        if (local != null) { return local; }
        try (var ignored = new Lease(file, false)) {
            String[] columns = readTransfer(file);
            if (columns.length == 2) {
                Path staging = Path.of(columns[1]);
                if (!staging.isAbsolute() || !staging.equals(staging.normalize())) {
                    throw new IOException("Invalid recorded landing directory");
                }
                deletePartial(staging, file);
            }
            Files.deleteIfExists(file);
            return 0;
        } catch (OverlappingFileLockException | BusyLeaseException activeTransfer) {
            try {
                return Long.parseLong(readTransfer(file)[0]);
            } catch (NoSuchFileException completed) {
                return 0;
            }
        }
    }

    private static String[] readTransfer(Path file) throws IOException {
        try (var input = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
            var data = input.readNBytes(8193);
            if (data.length > 8192) { throw new IOException("Invalid landing reservation"); }
            return new String(data, StandardCharsets.UTF_8).split("\n", 2);
        }
    }

    private boolean leased(Path directory) throws IOException {
        if (active.contains(directory)) { return true; }
        try (var ignored = new Lease(directory.resolve("lease"), false)) { return false; }
        catch (OverlappingFileLockException | BusyLeaseException busy) { return true; }
    }

    private void pruneExpired() throws IOException {
        var cutoff = retentionNow.get().map(now -> now.minus(retention));
        try (var paths = Files.list(root)) {
            var iterator = paths.iterator();
            while (iterator.hasNext()) {
                Path path = iterator.next();
                String filename = Objects.requireNonNull(path.getFileName(), "pin filename").toString();
                if (filename.matches("\\.discarded-[a-f0-9]{64}")) {
                    deleteDiscarded(path);
                } else if (cutoff.isPresent() && expiredUnpinnedWorkspace(path, filename, cutoff.orElseThrow())) {
                    discardExpiredWorkspace(path);
                }
            }
        }
    }

    private boolean expiredUnpinnedWorkspace(Path path, String filename, Instant cutoff) throws IOException {
        if (!filename.matches("[a-f0-9]{64}") || active.contains(path)
                || !Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)
                || DocumentWorkspaceRecovery.pinned(path)) {
            return false;
        }
        Path seal = path.resolve("seal");
        Path age = Files.exists(seal) ? seal : path;
        return Files.getLastModifiedTime(age).toInstant().isBefore(cutoff);
    }

    private void discardExpiredWorkspace(Path path) throws IOException {
        try (var ignored = new Lease(path.resolve("lease"), false)) {
            if (!DocumentWorkspaceRecovery.pinned(path)) {
                deletePrivateDirectory(path);
            }
        } catch (OverlappingFileLockException | BusyLeaseException ignored) {
            // A live lease owns the workspace.
        }
    }

    private void deleteDiscarded(Path discarded) throws IOException {
        if (Files.isDirectory(discarded, LinkOption.NOFOLLOW_LINKS)) {
            deletePrivateDirectory(discarded);
            DocumentWorkspaceFiles.syncDirectory(root);
        }
    }

    private static String extension(String filename) {
        int dot = filename.lastIndexOf('.');
        String extension = dot < 0 ? "" : filename.substring(dot);
        if (extension.length() > MAXIMUM_EXTENSION_CHARACTERS) { throw new IocExtractorException("Document extension exceeds limit"); }
        return extension;
    }

    private synchronized void release(Path directory, Lease lease) {
        try { lease.close(); }
        catch (IOException failure) { throw new IocExtractorException("Cannot release document workspace lease", failure); }
        finally { active.remove(directory); activeWorkspaceCount = active.size(); leases.release(); }
    }

    /** Counts retained pins as well as active workspaces; the active map alone is insufficient. */
    private synchronized void checkDisk(Path directory) {
        try {
            long workspaceBytes = bytes(directory);
            lastCheckedDiskBytes = bytes(root);
            if (workspaceBytes > limits.workspaceBytes() || lastCheckedDiskBytes > limits.totalDiskBytes()) {
                throw new IocExtractorException("Document preparation disk quota exhausted");
            }
        } catch (IOException failure) { throw new IocExtractorException("Cannot account document workspace disk", failure); }
    }

    private static long bytes(Path directory) throws IOException {
        return DocumentWorkspaceDiskUsage.bytes(directory);
    }

    /** Cached pressure from quota checks; health never scans or locks an active source copy. */
    public Pressure pressure() {
        return new Pressure(activeWorkspaceCount, leaseLimit,
                lastCheckedDiskBytes, limits.totalDiskBytes(), limits.memoryBytes());
    }

    public record Pressure(int leasedWorkspaces, int leaseLimit, long lastCheckedDiskBytes,
                           long diskLimitBytes, long memoryLimitBytes) { }

    /** Owned workspaces are flat. Delete entries directly and never follow symlink targets. */
    static void deletePrivateDirectory(Path directory) throws IOException {
        try (var paths = Files.list(directory)) {
            var iterator = paths.iterator();
            while (iterator.hasNext()) { Files.delete(iterator.next()); }
        }
        Files.delete(directory);
    }

    private static void privateDirectory(Path directory) throws IOException {
        if (Files.isSymbolicLink(directory)) { throw new IOException("Private workspace is a symlink"); }
        Files.createDirectories(directory);
        if (Files.getFileStore(directory).supportsFileAttributeView("posix")) {
            Files.setPosixFilePermissions(directory, PosixFilePermissions.fromString("rwx------"));
        }
    }

    private static final class Lease implements AutoCloseable {
        private final FileChannel channel;
        private final FileLock lock;
        private Lease(Path path, boolean blocking) throws IOException {
            if (Files.isSymbolicLink(path)) { throw new IOException("Document lease is a symlink"); }
            channel = FileChannel.open(path, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            try {
                lock = blocking ? channel.lock() : channel.tryLock();
                if (lock == null) { throw new BusyLeaseException(); }
            } catch (IOException | RuntimeException failure) {
                try { channel.close(); } catch (IOException error) { failure.addSuppressed(error); }
                throw failure;
            }
        }
        public void close() throws IOException {
            try { lock.release(); } finally { channel.close(); }
        }
    }
    private static final class BusyLeaseException extends IOException { }
}
