package com.iocextractor.platform.time;

import static com.iocextractor.platform.time.ClockFixtures.POLICY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.apache.commons.net.ntp.NtpV3Impl;
import org.apache.commons.net.ntp.TimeStamp;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.xbill.DNS.ARecord;
import org.xbill.DNS.DClass;
import org.xbill.DNS.Flags;
import org.xbill.DNS.Message;
import org.xbill.DNS.Section;

@Tag("integration")
@Timeout(25)
class NtpTransportIT {
    private static final Duration SECOND = Duration.ofSeconds(1);

    @Test
    void confirmsLocalEvidenceThroughApprovedDnsWithIncorrectHostUtcAndAcrossThe2036Era()
            throws Exception {
        Instant future = Instant.parse("2036-03-01T00:00:00Z");
        try (var dns = server(); var ntp = server(); var workers = Executors.newFixedThreadPool(2);
             var clock = clock()) {
            var answeredDns = workers.submit(() -> {
                DatagramPacket query = receive(dns);
                var request = new Message(java.util.Arrays.copyOf(query.getData(), query.getLength()));
                var reply = new Message(request.getHeader().getID());
                reply.getHeader().setFlag(Flags.QR);
                reply.addRecord(request.getQuestion(), Section.QUESTION);
                reply.addRecord(new ARecord(request.getQuestion().getName(), DClass.IN,
                        0, InetAddress.getByAddress(new byte[]{127, 0, 0, 1})), Section.ANSWER);
                dns.send(new DatagramPacket(reply.toWire(), reply.numBytes(), query.getSocketAddress()));
                return true;
            });
            var answeredNtp = workers.submit(() -> {
                sendReply(ntp, future, true);
                return true;
            });
            var config = config("clock.test.", ntp.getLocalPort(), Optional.of((InetSocketAddress) dns.getLocalSocketAddress()));
            try (var poll = NtpSynchronizer.start(clock, config)) {
                assertThat(answeredDns.get(8, TimeUnit.SECONDS)).isTrue();
                assertThat(answeredNtp.get(8, TimeUnit.SECONDS)).isTrue();
                var result = waitFor(clock, TimeObservation.Trust.CONFIRMED);
                assertThat(result.estimate().orElseThrow()).isBetween(future, future.plusSeconds(12));
                assertThat(clock.inspect().issue()).isEqualTo(TimeObservation.Issue.WALL_CLOCK_DIVERGED);
            }
        }
    }

    @Test
    void rejectsUnmatchedReplyThenStopsWithoutWaitingForTheNextTimeout() throws Exception {
        try (var ntp = server(); var workers = Executors.newSingleThreadExecutor(); var clock = clock()) {
            var observed = new CountDownLatch(1);
            var replied = workers.submit(() -> {
                sendReply(ntp, ClockFixtures.UTC, false);
                receive(ntp);
                observed.countDown();
                return true;
            });
            try (var poll = NtpSynchronizer.start(clock, config("127.0.0.1", ntp.getLocalPort(), Optional.empty()))) {
                assertThat(observed.await(12, TimeUnit.SECONDS)).isTrue();
                assertThat(clock.observe().trust()).isEqualTo(TimeObservation.Trust.UNAVAILABLE);
                assertThat(clock.observe().issue()).isEqualTo(TimeObservation.Issue.SOURCE_UNAVAILABLE);
            }
            assertThat(replied.get(3, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void timesOutAgainstAnApprovedDnsServerThatDoesNotRespond() throws IOException {
        try (var dns = server()) {
            var config = config("clock.test.", 123, Optional.of((InetSocketAddress) dns.getLocalSocketAddress()));
            var client = new NtpClient(elapsed(), config);
            try {
                assertThatThrownBy(() -> client.probe(config.endpoints().getFirst(),
                        System.nanoTime() + Duration.ofMillis(150).toNanos())).isInstanceOf(IOException.class);
            } finally {
                client.close();
            }
        }
    }

    private static TrustedTime clock() {
        return new TrustedTime(elapsed(), Clock.fixed(Instant.EPOCH, ZoneOffset.UTC), POLICY,
                new ClockFixtures.Store(), false);
    }

    private static ElapsedClock elapsed() {
        long initial = System.nanoTime();
        return new ElapsedClock() {
            @Override
            public String basis() {
                return "ntp-test";
            }

            @Override
            public long readNanos() {
                return System.nanoTime() - initial;
            }
        };
    }

    private static NtpConfiguration config(String host, int port, Optional<InetSocketAddress> resolver) {
        return new NtpConfiguration(List.of(new NtpConfiguration.Endpoint(host, port, "fixture")),
                resolver, 1, Duration.ofSeconds(5), Duration.ofSeconds(12),
                Duration.ofMillis(200), SECOND, Duration.ofSeconds(5));
    }

    private static DatagramSocket server() throws IOException {
        var socket = new DatagramSocket(0, InetAddress.getByAddress(new byte[]{127, 0, 0, 1}));
        socket.setSoTimeout(10_000);
        return socket;
    }

    private static DatagramPacket receive(DatagramSocket socket) throws IOException {
        var request = new DatagramPacket(new byte[512], 512);
        socket.receive(request);
        return request;
    }

    private static void sendReply(DatagramSocket server, Instant utc, boolean matched) throws IOException {
        var request = receive(server);
        var packet = new NtpV3Impl();
        packet.setDatagramPacket(request);
        var reply = new NtpV3Impl();
        reply.setVersion(4);
        reply.setMode(4);
        reply.setStratum(2);
        reply.setOriginateTimeStamp(matched ? packet.getTransmitTimeStamp() : new TimeStamp(0));
        reply.setReferenceTime(TimeStamp.getNtpTime(utc.minusSeconds(1).toEpochMilli()));
        reply.setReceiveTimeStamp(TimeStamp.getNtpTime(utc.toEpochMilli()));
        reply.setTransmitTime(TimeStamp.getNtpTime(utc.toEpochMilli()));
        reply.getDatagramPacket().setSocketAddress(request.getSocketAddress());
        server.send(reply.getDatagramPacket());
    }

    private static TimeObservation waitFor(TrustedTime clock, TimeObservation.Trust trust) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(8).toNanos();
        TimeObservation current = clock.observe();
        while (current.trust() != trust && deadline - System.nanoTime() > 0) {
            Thread.sleep(10);
            current = clock.observe();
        }
        assertThat(current.trust()).isEqualTo(trust);
        return current;
    }
}
