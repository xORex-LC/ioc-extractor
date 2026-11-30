package com.iocextractor.bootstrap.worker;

import com.iocextractor.application.tck.junit.IntegrationTest;
import com.iocextractor.sourceprotocol.ParserProtocol;
import com.iocextractor.sourceprotocol.ParserProtocol.Outcome;
import com.iocextractor.sourceprotocol.ParserProtocol.Request;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
@Timeout(30)
class ParserWorkerIT {
    @TempDir
    Path directory;

    @ParameterizedTest
    @CsvSource({"input.txt,SUCCESS", "input.csv,SUCCESS", "missing.txt,OPEN_FAILED", "limited.txt,TEXT_LIMIT"})
    void streamsTextAndReportsControlledOutcomes(String filename, Outcome expected) throws IOException {
        Path source = directory.resolve(filename);
        if (expected != Outcome.OPEN_FAILED) {
            Files.writeString(source, "signal,198.51.100.42\nnext,line\n");
        }
        int budget = expected == Outcome.TEXT_LIMIT ? 1 : 1000;
        var bytes = new ByteArrayOutputStream();
        ParserWorker.parse(new Request(source.toString(), "UTF-8", 8192, budget), new DataOutputStream(bytes));

        var input = new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()));
        var units = new char[8192];
        var text = new StringBuilder();
        for (;;) {
            var frame = ParserProtocol.readFrame(input, units, budget);
            if (frame.outcome() != null) {
                assertThat(frame.outcome()).isEqualTo(expected);
                break;
            }
            text.append(units, 0, frame.length());
        }
        if (expected == Outcome.SUCCESS) {
            assertThat(text.toString()).contains("198.51.100.42", "next", "line");
        } else {
            assertThat(text).isEmpty();
        }
        assertThat(input.read()).isEqualTo(-1);
    }
}
