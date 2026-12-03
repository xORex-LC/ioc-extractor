package com.iocextractor.platform.time;

import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Configuration for explicitly enabled ordinary NTP polling. NTP responses are unauthenticated.
 *
 * @param endpoints operator-approved peers, with at most eight endpoints
 * @param nameServer optional resolved address of an approved DNS resolver
 * @param quorum minimum number of independent source groups required
 * @param probeTimeout time limit for one endpoint, including DNS
 * @param cycleTimeout total time limit for one polling round
 * @param refreshInterval delay after a successful polling round
 * @param maxBackoff maximum delay between unsuccessful rounds
 * @param maxSourceError maximum allowed server-reported error and local exchange bound
 */
public record NtpConfiguration(List<Endpoint> endpoints, Optional<InetSocketAddress> nameServer,
                               int quorum, Duration probeTimeout, Duration cycleTimeout,
                               Duration refreshInterval, Duration maxBackoff, Duration maxSourceError) {
    /** Rejects unresolved DNS resolver addresses and invalid or unbounded polling budgets. */
    public NtpConfiguration {
        endpoints = List.copyOf(endpoints);
        Objects.requireNonNull(nameServer, "nameServer").ifPresent(address -> {
            if (address.isUnresolved() || address.getPort() == 0) {
                throw new IllegalArgumentException("Expected numeric DNS endpoint with a port");
            }
        });
        limit(probeTimeout, Duration.ofSeconds(5));
        limit(cycleTimeout, Duration.ofSeconds(15));
        limit(refreshInterval, Duration.ofDays(1));
        limit(maxBackoff, Duration.ofDays(1));
        limit(maxSourceError, Duration.ofSeconds(30));
        if (endpoints.isEmpty() || endpoints.size() > 8 || quorum < 1
                || endpoints.stream().map(Endpoint::sourceGroup).distinct().count() < quorum
                || refreshInterval.compareTo(maxBackoff) > 0) {
            throw new IllegalArgumentException("Invalid NTP polling configuration");
        }
    }

    private static void limit(Duration value, Duration maximum) {
        if (value.isNegative() || value.isZero() || value.compareTo(maximum) > 0) {
            throw new IllegalArgumentException("Invalid NTP duration");
        }
    }

    /**
     * An endpoint and its clock group. Aliases serving one clock must use the same group.
     *
     * @param host IPv4, IPv6 or an absolute DNS name
     * @param port UDP destination port
     * @param sourceGroup an operator-defined, non-sensitive identifier for the clock
     */
    public record Endpoint(String host, int port, String sourceGroup) {
        /** Requires a nonempty host, a valid UDP port and a bounded source label. */
        public Endpoint {
            TimeEvidence.requireLabel(host);
            TimeEvidence.requireLabel(sourceGroup);
            if (port < 1 || port > 65_535) {
                throw new IllegalArgumentException("Invalid NTP port");
            }
        }
    }
}
