package com.iocextractor.bootstrap;

import com.iocextractor.adapter.out.store.jdbc.JdbcTrustedTimeCheckpoint;
import com.iocextractor.adapter.out.store.jdbc.TrustedLifecycleObservation;
import com.iocextractor.common.IocExtractorException;
import com.iocextractor.platform.time.CheckpointStore;
import com.iocextractor.platform.time.LinuxElapsedClock;
import com.iocextractor.platform.time.TimeEvidence;
import com.iocextractor.platform.time.TimeObservation;
import com.iocextractor.platform.time.TrustedTime;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/** Owns host evidence refresh and the sole checkpoint writer for one canonical database. */
final class TrustedTimeRuntime implements AutoCloseable {
    private final TrustedTime clock;
    private final Optional<PeriodicDaemonCycle> refresh;
    private volatile HostEvidenceStatus hostEvidenceStatus = HostEvidenceStatus.OFFLINE;

    TrustedTimeRuntime(DataSource source, JdbcTrustedTimeCheckpoint checkpoint, TrustedTimeProperties config,
                       Clock wall) throws SQLException, IOException {
        var elapsed = new LinuxElapsedClock();
        var policy = config.policy();
        var evidence = config.evidencePath().map(HostTimeEvidenceFile::new);
        FileChannel lease = acquireLease(source);
        try {
            clock = new TrustedTime(elapsed, wall, policy, new DatabaseStore(checkpoint, lease), false,
                    config.restartPolicy());
            refresh = evidence.map(file -> new PeriodicDaemonCycle("ioc-host-time", Duration.ofSeconds(1),
                    () -> refreshEvidence(file, checkpoint, config.recoveryProof())));
            refresh.ifPresent(cycle -> {
                cycle.runOnce();
                cycle.start();
            });
        } catch (RuntimeException | Error failure) {
            try {
                lease.close();
            } catch (IOException cleanup) {
                failure.addSuppressed(cleanup);
            }
            throw failure;
        }
    }

    Optional<TrustedLifecycleObservation> observe() {
        var sample = clock.observe();
        return sample.bounds().map(bounds -> new TrustedLifecycleObservation(
                sample.proof().orElseThrow(), sample.estimate().orElseThrow(), bounds.earliest(), bounds.latest()));
    }

    TimeObservation inspect() {
        return clock.inspect();
    }

    HostEvidenceStatus hostEvidenceStatus() {
        return hostEvidenceStatus;
    }

    Optional<UUID> revokedProof() {
        return clock.revokedProof();
    }

    private void refreshEvidence(HostTimeEvidenceFile file, JdbcTrustedTimeCheckpoint checkpoint, UUID recoveryProof) {
        TimeEvidence evidence;
        try {
            evidence = file.read();
        } catch (NoSuchFileException missing) {
            sourceUnavailable(HostEvidenceStatus.MISSING);
            return;
        } catch (IOException unreadable) {
            sourceUnavailable(HostEvidenceStatus.UNREADABLE);
            return;
        } catch (IllegalArgumentException invalid) {
            sourceUnavailable(HostEvidenceStatus.INVALID);
            return;
        }
        try {
            hostEvidenceStatus = acceptEvidence(evidence, checkpoint, recoveryProof);
            if (hostEvidenceStatus == HostEvidenceStatus.REJECTED) {
                clock.sourceUnavailable();
            }
        } catch (IOException | SQLException failure) {
            hostEvidenceStatus = HostEvidenceStatus.CHECKPOINT_FAILED;
        }
    }

    private HostEvidenceStatus acceptEvidence(TimeEvidence evidence, JdbcTrustedTimeCheckpoint checkpoint,
                                              UUID recoveryProof) throws SQLException, IOException {
        if (recoveryProof != null && clock.revokedProof().filter(recoveryProof::equals).isPresent()) {
            if (!checkpoint.coversLifecycleFloor(evidence.latest())) {
                return HostEvidenceStatus.RECOVERY_BEHIND_FLOOR;
            }
            return clock.rebase(evidence, recoveryProof) ? HostEvidenceStatus.ACCEPTED : HostEvidenceStatus.REJECTED;
        }
        return clock.confirm(evidence) ? HostEvidenceStatus.ACCEPTED : HostEvidenceStatus.REJECTED;
    }

    private void sourceUnavailable(HostEvidenceStatus status) {
        clock.sourceUnavailable();
        hostEvidenceStatus = status;
    }

    enum HostEvidenceStatus {
        OFFLINE, MISSING, UNREADABLE, INVALID, ACCEPTED, REJECTED, RECOVERY_BEHIND_FLOOR, CHECKPOINT_FAILED
    }

    private static FileChannel acquireLease(DataSource source) throws SQLException, IOException {
        Path database;
        try (var connection = source.getConnection();
             var statement = connection.prepareStatement("SELECT file FROM pragma_database_list WHERE name = 'main'");
             var result = statement.executeQuery()) {
            if (!result.next() || result.getString(1).isBlank()) {
                throw new IOException("Trusted Time requires a file-backed canonical database");
            }
            database = Path.of(result.getString(1)).toRealPath();
        }
        Path lockPath = database.resolveSibling(database.getFileName() + ".trusted-time.lock");
        FileChannel lease = FileChannel.open(lockPath, StandardOpenOption.CREATE, StandardOpenOption.WRITE,
                LinkOption.NOFOLLOW_LINKS);
        try {
            if (lease.tryLock() == null) {
                throw new IOException("The canonical database already has a Trusted Time owner");
            }
            return lease;
        } catch (IOException | OverlappingFileLockException failure) {
            try {
                lease.close();
            } catch (IOException cleanup) {
                failure.addSuppressed(cleanup);
            }
            throw new IOException("Cannot acquire the canonical Trusted Time lease", failure);
        }
    }

    @Override
    public void close() throws IOException {
        try {
            refresh.ifPresent(PeriodicDaemonCycle::stop);
        } finally {
            clock.close();
        }
    }

    private record DatabaseStore(JdbcTrustedTimeCheckpoint checkpoint, FileChannel lease) implements CheckpointStore {
        @Override
        public Optional<byte[]> load() throws IOException {
            try {
                return checkpoint.load();
            } catch (SQLException failure) {
                throw new IOException("Cannot read canonical clock checkpoint", failure);
            }
        }

        @Override
        public void save(byte[] contents) throws IOException {
            save(contents, Optional.empty());
        }

        @Override
        public void save(byte[] contents, Optional<UUID> usableProof) throws IOException {
            try {
                checkpoint.save(contents, usableProof);
            } catch (IocExtractorException failure) {
                throw new IOException("Cannot commit canonical clock checkpoint", failure);
            }
        }

        @Override
        public void close() throws IOException {
            lease.close();
        }
    }
}
