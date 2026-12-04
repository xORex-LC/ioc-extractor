package com.iocextractor.sourceprotocol;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ParserProtocolTest {
    @Test
    void roundTripsBuildRequestAndExactUtf16Units() throws IOException {
        var bytes = new ByteArrayOutputStream();
        var request = new ParserProtocol.Request("/owned/источник.html", "UTF-8", 8, 7);
        var output = new DataOutputStream(bytes);
        ParserProtocol.writeHello(output);
        ParserProtocol.writeRequest(output, request);
        ParserProtocol.writeText(output, new char[]{'\r', '\n', '\uD83D'}, 3);
        ParserProtocol.writeText(output, new char[]{'\uDE80'}, 1);
        ParserProtocol.writeOutcome(output, ParserProtocol.Outcome.SUCCESS);

        var input = input(bytes.toByteArray());
        ParserProtocol.verifyHello(input);
        assertThat(ParserProtocol.readRequest(input)).isEqualTo(request);
        char[] buffer = new char[3];
        assertThat(ParserProtocol.readFrame(input, buffer, 4).length()).isEqualTo(3);
        assertThat(buffer).containsExactly('\r', '\n', '\uD83D');
        assertThat(ParserProtocol.readFrame(input, buffer, 1).length()).isOne();
        assertThat(buffer[0]).isEqualTo('\uDE80');
        assertThat(ParserProtocol.readFrame(input, buffer, 0).outcome()).isEqualTo(ParserProtocol.Outcome.SUCCESS);
        assertThat(input.read()).isEqualTo(-1);
    }

    @Test
    void rejectsInvalidLengthsBeforeReadingTheBody() {
        for (int invalidLength : new int[]{Integer.MAX_VALUE, -1, 0, 4}) {
            var header = ByteBuffer.allocate(5).put((byte) 1).putInt(invalidLength);
            var input = input(header.array());
            assertThatThrownBy(() -> ParserProtocol.readFrame(input, new char[3], 3))
                    .isInstanceOf(IOException.class).hasMessageContaining("text length");
        }
        assertThatThrownBy(() -> ParserProtocol.readRequest(input(ByteBuffer.allocate(4).putInt(4097).array())))
                .isInstanceOf(IOException.class).hasMessageContaining("field length");
    }

    @Test
    void rejectsUnexpectedFrameOutcomeAndBuild() throws IOException {
        var badResult = ByteBuffer.allocate(7).put((byte) 2).putInt(1).putChar('X');
        assertThatThrownBy(() -> ParserProtocol.readFrame(input(badResult.array()), new char[1], 1))
                .isInstanceOf(IOException.class).hasMessageContaining("terminal outcome");
        assertThatThrownBy(() -> ParserProtocol.readFrame(input(new byte[]{3}), new char[1], 1))
                .isInstanceOf(IOException.class).hasMessageContaining("frame type");
        var hello = new ByteArrayOutputStream();
        ParserProtocol.writeHello(new DataOutputStream(hello));
        byte[] modified = hello.toByteArray();
        modified[modified.length - 1] ^= 1;
        assertThatThrownBy(() -> ParserProtocol.verifyHello(input(modified)))
                .isInstanceOf(IOException.class).hasMessageContaining("build mismatch");
    }

    @Test
    void rejectsInvalidOutboundValues() {
        var output = new DataOutputStream(new ByteArrayOutputStream());
        assertThatThrownBy(() -> ParserProtocol.writeText(output, new char[0], 0))
                .isInstanceOf(IOException.class);
        var oversized = new ParserProtocol.Request("x".repeat(4097), "", 1, 1);
        assertThatThrownBy(() -> ParserProtocol.writeRequest(output, oversized)).isInstanceOf(IOException.class);
        assertThatThrownBy(() -> new ParserProtocol.Request("", "UTF-8", 0, 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void validatesFormatReportsAndArchiveLimits() throws IOException {
        var bytes = new ByteArrayOutputStream();
        ParserProtocol.writeOutcome(new DataOutputStream(bytes), ParserProtocol.Outcome.SUCCESS, ParserProtocol.Format.PDF, true);
        assertThat(ParserProtocol.readFrame(input(bytes.toByteArray()), new char[0], 0))
                .isEqualTo(new ParserProtocol.Frame(0, ParserProtocol.Outcome.SUCCESS, ParserProtocol.Format.PDF, true));
        byte[] invalid = bytes.toByteArray();
        invalid[invalid.length - 1] = 2;
        assertThatThrownBy(() -> ParserProtocol.readFrame(input(invalid), new char[0], 0))
                .isInstanceOf(IOException.class).hasMessageContaining("terminal report");
        bytes.reset();
        ParserProtocol.writeOutcome(new DataOutputStream(bytes), ParserProtocol.Outcome.SUCCESS,
                ParserProtocol.Format.UNKNOWN, true);
        assertThatThrownBy(() -> ParserProtocol.readFrame(input(bytes.toByteArray()), new char[0], 0))
                .isInstanceOf(IOException.class).hasMessageContaining("terminal report");
        assertThatThrownBy(() -> new ParserProtocol.Request("input.docx", "", 0, 1, 1, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ParserProtocol.Request("input.docx", "", 1, 0, 1, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ParserProtocol.Request("input.docx", "", 1, 1, 0, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ParserProtocol.Request("input.docx", "", 1, 1, 1, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static DataInputStream input(byte[] bytes) {
        return new DataInputStream(new ByteArrayInputStream(bytes));
    }
}
