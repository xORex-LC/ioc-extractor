package com.iocextractor.application.port.out.sync;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/** Holds staging capacity until a transfer has landed or its partial file has been removed. */
@FunctionalInterface
public interface LandingCapacity {
    Optional<Reservation> reserve(Path directory, long bytes) throws IOException;

    @FunctionalInterface
    interface Reservation extends AutoCloseable {
        /** Creates the partial file owned by this reservation in the supplied staging directory. */
        default Path stage(Path directory) throws IOException {
            return Files.createTempFile(directory, "fetch-", ".part");
        }

        @Override
        void close() throws IOException;
    }
}
