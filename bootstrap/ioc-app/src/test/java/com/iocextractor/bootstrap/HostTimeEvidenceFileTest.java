package com.iocextractor.bootstrap;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

@EnabledOnOs(OS.LINUX)
class HostTimeEvidenceFileTest {
    @TempDir Path root;

    @Test
    void readsTheRecordedElapsedTickAndUtcInterval() throws IOException {
        var path = Files.writeString(root.resolve("observation"), "ioc-host-time-v1\nbasis\n10\n1000\n1200\n");
        var evidence = new HostTimeEvidenceFile(path).read();
        assertThat(evidence.basis()).isEqualTo("basis");
        assertThat(evidence.tickNanos()).isEqualTo(10);
        assertThat(evidence.earliest()).isEqualTo(Instant.EPOCH.plusNanos(1000));
        assertThat(evidence.latest()).isEqualTo(Instant.EPOCH.plusNanos(1200));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "wrong-version\nbasis\n10\n1000\n1200\n",
            "ioc-host-time-v1\nbasis\nnot-a-tick\n1000\n1200\n", "ioc-host-time-v1\nbasis\n10\n1200\n1000\n",
            "ioc-host-time-v1\nbasis\n10\n1000\n1200\nextra\n"})
    void rejectsMalformedObservations(String content) throws IOException {
        var path = Files.writeString(root.resolve("observation"), content);
        assertThatIllegalArgumentException().isThrownBy(() -> new HostTimeEvidenceFile(path).read());
    }

    @Test
    void refusesLinksWritableFilesAndUnboundedContent() throws IOException {
        var sample = Files.writeString(root.resolve("sample"), "ioc-host-time-v1\nbasis\n10\n1000\n1200\n");
        var link = Files.createSymbolicLink(root.resolve("link"), sample);
        assertThatIllegalArgumentException().isThrownBy(() -> new HostTimeEvidenceFile(link).read());
        Files.setPosixFilePermissions(sample, PosixFilePermissions.fromString("rw-rw-r--"));
        assertThatIllegalArgumentException().isThrownBy(() -> new HostTimeEvidenceFile(sample).read());
        Files.setPosixFilePermissions(sample, PosixFilePermissions.fromString("rw-r--r--"));
        Files.writeString(sample, "x".repeat(513));
        assertThatIllegalArgumentException().isThrownBy(() -> new HostTimeEvidenceFile(sample).read());
    }
}
