package com.iocextractor.platform.time;

import org.apache.commons.net.ntp.NtpV3Impl;
import org.apache.commons.net.ntp.TimeStamp;
import org.xbill.DNS.AAAARecord;
import org.xbill.DNS.ARecord;
import org.xbill.DNS.Address;
import org.xbill.DNS.DClass;
import org.xbill.DNS.Message;
import org.xbill.DNS.Name;
import org.xbill.DNS.Rcode;
import org.xbill.DNS.Section;
import org.xbill.DNS.SimpleResolver;
import org.xbill.DNS.Type;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

final class NtpClient {
    private static final int PACKET_BYTES = 48;
    private static final Instant LAST_SUPPORTED = Instant.parse("2100-01-01T00:00:00Z");
    private final ElapsedClock elapsed;
    private final NtpConfiguration configuration;
    private final SecureRandom requests = new SecureRandom();
    private final AtomicReference<Runnable> cancelActive = new AtomicReference<>();
    private volatile boolean closed;

    NtpClient(ElapsedClock elapsed, NtpConfiguration configuration) {
        this.elapsed = elapsed;
        this.configuration = configuration;
    }

    Sample probe(NtpConfiguration.Endpoint endpoint, long deadline) throws IOException {
        var address = resolve(endpoint.host(), deadline);
        var outbound = new NtpV3Impl();
        outbound.setMode(3);
        outbound.setVersion(4);
        var nonce = new TimeStamp(requests.nextLong() | 1L);
        outbound.setTransmitTime(nonce);
        var reply = new DatagramPacket(new byte[PACKET_BYTES + 1], PACKET_BYTES + 1);
        try (var socket = new DatagramSocket()) {
            cancelActive.set(socket::close);
            if (closed) {
                throw new IOException("NTP client closed");
            }
            socket.connect(address, endpoint.port());
            socket.setSoTimeout(Math.toIntExact(Math.max(1,
                    TimeUnit.NANOSECONDS.toMillis(remaining(deadline)))));
            long sent = elapsed.readNanos();
            socket.send(outbound.getDatagramPacket());
            socket.receive(reply);
            long received = elapsed.readNanos();
            remaining(deadline);
            return new Sample(address, validate(reply, nonce, sent, received, endpoint.sourceGroup()));
        } finally {
            cancelActive.set(null);
        }
    }

    static long remaining(long deadline) throws SocketTimeoutException {
        long nanos = deadline - System.nanoTime();
        if (nanos <= 0) {
            throw new SocketTimeoutException("NTP deadline exceeded");
        }
        return nanos;
    }

    private InetAddress resolve(String host, long deadline) throws IOException {
        byte[] literal = Address.toByteArray(host, Address.IPv4);
        if (literal == null) {
            literal = Address.toByteArray(host, Address.IPv6);
        }
        if (literal != null) {
            return InetAddress.getByAddress(literal);
        }
        var resolverAddress = configuration.nameServer().orElseThrow(() -> new IOException("No approved DNS resolver"));
        if (!host.endsWith(".")) {
            throw new IOException("Expected an absolute DNS name");
        }
        var resolver = new SimpleResolver(resolverAddress);
        var name = Name.fromString(host);
        var ipv4 = lookup(resolver, name, Type.A, deadline);
        if (ipv4.isPresent()) {
            return ipv4.orElseThrow();
        }
        return lookup(resolver, name, Type.AAAA, deadline)
                .orElseThrow(() -> new IOException("NTP name has no address"));
    }

    private static Optional<InetAddress> lookup(SimpleResolver resolver, Name name, int type, long deadline)
            throws IOException {
        resolver.setTimeout(Duration.ofNanos(remaining(deadline)));
        var question = org.xbill.DNS.Record.newRecord(name, type, DClass.IN);
        var answer = resolver.send(Message.newQuery(question));
        remaining(deadline);
        if (answer.getRcode() != Rcode.NOERROR || !question.equals(answer.getQuestion())) {
            throw new IOException("DNS response does not correspond to the NTP endpoint");
        }
        for (var record : answer.getSection(Section.ANSWER)) {
            if (!record.getName().equals(name) || record.getDClass() != DClass.IN) {
                continue;
            }
            if (type == Type.A && record instanceof ARecord a) {
                return Optional.of(a.getAddress());
            }
            if (type == Type.AAAA && record instanceof AAAARecord aaaa) {
                return Optional.of(aaaa.getAddress());
            }
        }
        return Optional.empty();
    }

    private TimeEvidence validate(DatagramPacket reply, TimeStamp nonce, long sent, long received, String source)
            throws IOException {
        if (reply.getLength() != PACKET_BYTES || sent < 0 || received < sent) {
            throw new IOException("Invalid NTP response size or elapsed ticks");
        }
        var sample = new NtpV3Impl();
        sample.setDatagramPacket(reply);
        if (sample.getMode() != 4 || sample.getVersion() != 4 || sample.getLeapIndicator() != 0
                || sample.getStratum() < 1 || sample.getStratum() > 15
                || !nonce.equals(sample.getOriginateTimeStamp())
                || sample.getRootDelay() < 0 || sample.getRootDispersion() < 0) {
            throw new IOException("NTP response not accepted");
        }
        Instant reference = stamp(sample.getReferenceTimeStamp());
        Instant serverReceive = stamp(sample.getReceiveTimeStamp());
        Instant transmit = stamp(sample.getTransmitTimeStamp());
        long roundTrip = received - sent;
        Duration serverDuration = Duration.between(serverReceive, transmit);
        if (reference.isAfter(transmit) || serverDuration.isNegative()
                || serverDuration.compareTo(Duration.ofNanos(roundTrip).plusMillis(1)) > 0) {
            throw new IOException("Invalid NTP timestamp order");
        }
        long rootError = (long) Math.ceil((sample.getRootDelayInMillisDouble() / 2
                + sample.getRootDispersionInMillisDouble()) * 1_000_000);
        // Keep the entire measured interval, including server processing, as a bound.
        long allowance = TimeAnchor.uncertainty(roundTrip, 100_000);
        long error = rootError + 1_000_000;
        long budget = configuration.maxSourceError().toNanos();
        if (roundTrip > budget || error > budget || allowance + roundTrip > budget - error) {
            throw new IOException("NTP exchange outside the configured uncertainty budget");
        }
        return new TimeEvidence(elapsed.basis(), received, transmit.minusNanos(error),
                transmit.plusNanos(roundTrip + allowance + error), source);
    }

    private static Instant stamp(TimeStamp stamp) throws IOException {
        Instant value = Instant.ofEpochMilli(stamp.getTime());
        if (stamp.ntpValue() == 0 || value.isBefore(Instant.EPOCH.plusSeconds(60)) || !value.isBefore(LAST_SUPPORTED)) {
            throw new IOException("NTP timestamp absent or outside supported era");
        }
        return value;
    }

    void close() {
        closed = true;
        Runnable cancel = cancelActive.getAndSet(null);
        if (cancel != null) {
            cancel.run();
        }
    }

    record Sample(InetAddress address, TimeEvidence evidence) {
    }
}
