package com.iocextractor.bootstrap;

import com.iocextractor.IocExtractorApplication;
import com.iocextractor.adapter.in.cli.ApplicationBuildInfoReader;
import com.iocextractor.adapter.out.source.process.ProcessSourceReader;
import com.iocextractor.platform.diagnostics.DiagnosticFactory;
import org.springframework.boot.system.ApplicationHome;
import org.springframework.util.ResourceUtils;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.Objects;

/** Performs a bounded, configuration-free smoke check of the staged executable pair. */
public final class ParserReleaseCheck {
    private ParserReleaseCheck() {}

    /**
     * Checks the worker handshake and a small HTML parse through the normal process adapter.
     * The check owns its temporary files and opens no application storage or network adapters.
     *
     * @return zero on success or 78 when the staged pair cannot parse
     */
    public static int run() {
        var settings = new ProcessSourceReader.Settings(null, 4096, 4096,
                Duration.ofSeconds(10), Duration.ofSeconds(10),
                Duration.ofSeconds(5), Duration.ofSeconds(3));
        try {
            var build = new ApplicationBuildInfoReader().read();
            var commit = build.commit().orElse("development");
            var builtAt = build.builtAt().orElseThrow(() -> new IllegalStateException("Missing build timestamp"));
            var reader = new ProcessSourceReader(releaseDirectory().resolve("ioc-parser-worker.jar"),
                    settings, new DiagnosticFactory(Clock.systemUTC()));
            var protocol = reader.checkReleaseBuild(build.version(), commit);
            if (protocol.isPresent()) {
                System.out.println("build.version=" + build.version());
                System.out.println("build.commit=" + commit);
                System.out.println("build.time=" + builtAt);
                System.out.println("parser.protocol=" + protocol.getAsInt());
                return 0;
            }
        } catch (IOException | IllegalStateException unavailable) {
            return unavailable();
        }
        return unavailable();
    }

    private static int unavailable() {
        System.err.println("SOURCE.PARSER_UNAVAILABLE: staged parser check failed");
        return 78;
    }

    /** Resolves the release containing the launched executable or reactor class directory. */
    static Path releaseDirectory() throws IOException {
        var app = IocExtractorApplication.class;
        var source = Objects.requireNonNull(app.getProtectionDomain().getCodeSource(), "application code source");
        var location = source.getLocation();
        if ("file".equals(location.getProtocol())) {
            // Reactor classes and a plain launch JAR both have the worker next to them.
            var entry = ResourceUtils.getFile(location).getCanonicalFile().toPath();
            return Objects.requireNonNull(entry.getParent(), "application release directory");
        }
        return new ApplicationHome(app).getDir().getCanonicalFile().toPath();
    }
}
