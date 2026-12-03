package com.iocextractor.bootstrap;

import com.iocextractor.adapter.out.store.jdbc.JdbcTrustedTimeCheckpoint;
import com.iocextractor.adapter.out.store.jdbc.TrustedLifecycleObservation;
import com.iocextractor.common.IocExtractorException;
import com.iocextractor.platform.time.CheckpointStore;
import com.iocextractor.platform.time.LinuxElapsedClock;
import com.iocextractor.platform.time.NtpSynchronizer;
import com.iocextractor.platform.time.TimeObservation;
import com.iocextractor.platform.time.TrustedTime;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.SQLException;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

/** Owns the sole clock worker and checkpoint writer for one canonical database. */
final class TrustedTimeRuntime implements AutoCloseable {
    private final TrustedTime clock;
    private final Optional<NtpSynchronizer> synchronizer;

    TrustedTimeRuntime(DataSource source, JdbcTrustedTimeCheckpoint checkpoint, TrustedTimeProperties config,
                       Clock wall) throws SQLException, IOException {
        var elapsed = new LinuxElapsedClock();
        var policy = config.policy();
        var ntp = config.synchronization();
        FileChannel lease = acquireLease(source);
        try {
            clock = new TrustedTime(elapsed, wall, policy, new DatabaseStore(checkpoint, lease), false);
            synchronizer = ntp.map(settings -> NtpSynchronizer.start(clock, settings));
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
            synchronizer.ifPresent(NtpSynchronizer::close);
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
