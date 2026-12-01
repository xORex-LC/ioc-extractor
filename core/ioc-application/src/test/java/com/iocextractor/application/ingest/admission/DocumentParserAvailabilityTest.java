package com.iocextractor.application.ingest.admission;

import com.iocextractor.diagnostics.DiagnosticException;
import com.iocextractor.diagnostics.codes.SourceDiagnosticCodes;
import com.iocextractor.platform.diagnostics.DiagnosticFactory;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentParserAvailabilityTest {
    @Test
    void restoresAvailabilityOnlyAfterEveryQueuedFormatPassesItsOwnProbe() {
        var clock = new ProbeClock();
        var checked = new ArrayList<ProbeFormat>();
        var published = new ArrayList<DocumentParserAvailability.Snapshot>();
        var retry = Duration.ofSeconds(5);
        var parser = new DocumentParserAvailability(clock, format -> {
            checked.add(format);
            if (format == ProbeFormat.PDF && clock.instant().equals(Instant.EPOCH)) {
                throw new DiagnosticException(new DiagnosticFactory(clock).create(SourceDiagnosticCodes.PARSER_CAPACITY)
                        .with("source", "fixture").with("reason", "occupied slot").build());
            }
            return true;
        }, retry, published::add, true);

        parser.announce();
        parser.requestCheck(ProbeFormat.PDF);
        parser.requestCheck(ProbeFormat.PDF);
        parser.check();
        assertThat(parser.snapshot().state()).isEqualTo(DocumentParserAvailability.State.CHECKING);
        assertThat(parser.lastSuccessfulProbe(ProbeFormat.HTML)).isEqualTo(Instant.EPOCH);
        assertThat(parser.lastSuccessfulProbe(ProbeFormat.PDF)).isNull();

        parser.check();
        assertThat(parser.snapshot().state()).isEqualTo(DocumentParserAvailability.State.CAPACITY_PAUSED);
        parser.check();
        assertThat(checked).containsExactly(ProbeFormat.HTML, ProbeFormat.PDF);

        clock.now = Instant.EPOCH.plus(retry);
        parser.check();
        parser.check();
        assertThat(checked).containsExactly(ProbeFormat.HTML, ProbeFormat.PDF, ProbeFormat.PDF);
        assertThat(parser.lastSuccessfulProbe(ProbeFormat.PDF)).isEqualTo(clock.instant());
        assertThat(parser.snapshot().available()).isTrue();
        assertThat(published.getLast()).isEqualTo(parser.snapshot());
    }

    private static final class ProbeClock extends Clock {
        private Instant now = Instant.EPOCH;

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return Clock.fixed(now, zone); }
        @Override public Instant instant() { return now; }
    }
}
